package com.anu.launcher.data
import com.anu.launcher.core.runQuietly

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.ContactsContract
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.ContextCompat
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.IconShapeOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.ContentUris
import com.anu.launcher.model.ContactActionDetails
import com.anu.launcher.model.ContactDynamicAction

object ContactsRepository {

    private const val TAG = "ContactsRepository"
    private const val SEARCH_INDEX_TTL_MS = 60_000L

    fun getCachedPickerPhoto(
        context: Context,
        photoUri: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM
    ): ImageBitmap? = ContactPhotoLoader.getCachedPickerPhoto(context, photoUri, iconShape)

    suspend fun loadSingleContactPhoto(
        context: Context,
        photoUri: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        contactId: Long = -1L,
        lookupKey: String = "",
        primaryPhone: String? = null
    ): ImageBitmap? = ContactPhotoLoader.loadSingleContactPhoto(
        context = context,
        photoUri = photoUri,
        iconShape = iconShape,
        contactId = contactId,
        lookupKey = lookupKey,
        primaryPhone = primaryPhone
    )

    private val PHONE_CANDIDATE_REGEX = Regex("\\+?(?:\\(\\d{1,4}\\)[\\s.-]?)?\\d(?:[\\s.-]?\\d){6,14}")

    internal fun normalizePhoneMatchKey(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 7) return null
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }

    internal fun extractPhoneMatchKeys(text: String?): Set<String> {
        if (text.isNullOrBlank()) return emptySet()
        val out = HashSet<String>(2)
        PHONE_CANDIDATE_REGEX.findAll(text).forEach { match ->
            normalizePhoneMatchKey(match.value)?.let { out.add(it) }
        }
        if (out.isEmpty()) {
            normalizePhoneMatchKey(text)?.let { out.add(it) }
        }
        return out
    }

    private data class PhoneIndexSnapshot(
        val primaryByLookup: Map<String, String>,
        val primaryById: Map<Long, String>,
        val contactIdsByPhoneKey: Map<String, Set<Long>>,
        val phoneKeysByContactId: Map<Long, Set<String>>
    )

    internal data class CachedContactIndex(
        val loadedAtElapsedMs: Long,
        val contacts: List<CachedContact>,
        val contactIdsByPhoneKey: Map<String, Set<Long>>,
        val phoneKeysByContactId: Map<Long, Set<String>>
    )

    private val indexLoadLock = Any()

    @Volatile
    private var cachedContactIndex: CachedContactIndex? = null

    fun invalidateSearchCache() {
        cachedContactIndex = null
        ContactPhotoLoader.clearMemoryCaches()
        ContactDynamicActionsResolver.clearMemoryCaches()
    }

    fun clearMemoryCaches() {
        invalidateSearchCache()
    }

    private fun loadContactIndex(resolver: ContentResolver, forceRefresh: Boolean = false): List<CachedContact> =
        loadContactIndexData(resolver, forceRefresh).contacts

    private fun loadContactIndexData(
        resolver: ContentResolver,
        forceRefresh: Boolean = false
    ): CachedContactIndex {
        val nowElapsed = SystemClock.elapsedRealtime()
        val existing = cachedContactIndex
        if (!forceRefresh && existing != null && (nowElapsed - existing.loadedAtElapsedMs) < SEARCH_INDEX_TTL_MS) {
            return existing
        }
        return synchronized(indexLoadLock) {
            val lockedExisting = cachedContactIndex
            if (!forceRefresh && lockedExisting != null && (SystemClock.elapsedRealtime() - lockedExisting.loadedAtElapsedMs) < SEARCH_INDEX_TTL_MS) {
                return@synchronized lockedExisting
            }
            val phoneSnapshot = loadPrimaryPhonesByLookupKey(resolver)
        val phonesByKey = phoneSnapshot.primaryByLookup
        val phonesById = phoneSnapshot.primaryById

        val projection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
            ContactsContract.Contacts.PHOTO_URI
        )

        val rawList = ArrayList<CachedContact>(256)
        val seenLookupKeys = HashSet<String>()
        val seenContactIds = HashSet<Long>()

        try {
            resolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                val lookupCol = cursor.getColumnIndex(ContactsContract.Contacts.LOOKUP_KEY)
                val nameCol = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                val thumbCol = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
                val photoCol = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)

                while (cursor.moveToNext()) {
                    val id = if (idCol >= 0) cursor.getLong(idCol) else -1L
                    if (id <= 0L) continue
                    val lookupKey = if (lookupCol >= 0) cursor.getString(lookupCol).orEmpty().trim() else ""
                    if (lookupKey.isEmpty()) continue
                    if (!seenLookupKeys.add(lookupKey) || !seenContactIds.add(id)) continue

                    val phone = phonesByKey[lookupKey] ?: phonesById[id]
                    val rawName = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                    val displayName = rawName.ifEmpty { phone.orEmpty() }
                    if (displayName.isEmpty()) continue

                    val photoUri = (if (photoCol >= 0) cursor.getString(photoCol) else null)
                        ?.takeIf { it.isNotBlank() }
                        ?: (if (thumbCol >= 0) cursor.getString(thumbCol) else null)?.takeIf { it.isNotBlank() }

                    rawList.add(
                        CachedContact(
                            lookupKey = lookupKey,
                            contactId = id,
                            displayName = displayName,
                            primaryPhone = phone,
                            photoUri = photoUri
                        )
                    )
                }
            }
        } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            LauncherLogger.w(TAG, "Failed to load contact index", err)
        }

        val sorted = rawList.sortedBy { it.displayName.lowercase() }
        val built = CachedContactIndex(
            loadedAtElapsedMs = SystemClock.elapsedRealtime(),
            contacts = sorted,
            contactIdsByPhoneKey = phoneSnapshot.contactIdsByPhoneKey,
            phoneKeysByContactId = phoneSnapshot.phoneKeysByContactId
        )
            cachedContactIndex = built
            built
        }
    }

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasCallPhonePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Loads every contact from the device Contacts provider without artificial row limits,
     * HAS_PHONE_NUMBER filtering, or IN_VISIBLE_GROUP filtering (which hides SIM, device-only,
     * and ungrouped account contacts on many OEMs).
     */
    suspend fun loadAllContacts(
        context: Context,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM
    ): List<ContactInfo> = withContext(Dispatchers.IO) {
        if (!hasContactsPermission(context)) return@withContext emptyList()
        val resolver = context.contentResolver
        val sorted = loadContactIndex(resolver, forceRefresh = true)
        val photoSizePx = ContactPhotoLoader.pickerPhotoSizePx(context)

        sorted.map { cached ->
            val cachedBmp = cached.photoUri?.takeIf { it.isNotBlank() }?.let { uri ->
                pickerPhotoCache.get("$uri|${iconShape.storageKey}|$photoSizePx")?.bitmap
            }
            ContactInfo(
                lookupKey = cached.lookupKey,
                contactId = cached.contactId,
                displayName = cached.displayName,
                primaryPhone = cached.primaryPhone,
                photoUri = cached.photoUri,
                photo = cachedBmp
            )
        }
    }

    fun matchRank(
        contact: CachedContact,
        query: String,
        digitsQuery: String = query.filter { it.isDigit() }
    ): Int {
        val nameRank = AppSearchMatcher.labelOrPackageMatchRank(contact.displayName, "", query)
        val phone = contact.primaryPhone
        val phoneRank = if (!phone.isNullOrBlank()) {
            val phoneDigits = phone.filter { it.isDigit() }
            when {
                digitsQuery.length >= 2 && phoneDigits.startsWith(digitsQuery) -> 1
                phone.contains(query, ignoreCase = true) -> 2
                digitsQuery.length >= 2 && phoneDigits.contains(digitsQuery) -> 2
                else -> -1
            }
        } else {
            -1
        }
        return when {
            nameRank >= 0 && phoneRank >= 0 -> minOf(nameRank, phoneRank)
            nameRank >= 0 -> nameRank
            else -> phoneRank
        }
    }

    suspend fun searchContacts(
        context: Context,
        query: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        limit: Int = 16
    ): List<ContactInfo> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty() || limit <= 0 || !hasContactsPermission(context)) return@withContext emptyList()
        val resolver = context.contentResolver
        val digitsQuery = q.filter { it.isDigit() }
        val contactIndex = loadContactIndexData(resolver)
        val matched = ArrayList<Pair<Int, CachedContact>>()

        for (contact in contactIndex.contacts) {
            val bestRank = matchRank(contact, q, digitsQuery)
            if (bestRank >= 0) {
                matched.add(bestRank to contact)
            }
        }

        if (matched.isEmpty()) return@withContext emptyList()
        val photoSizePx = ContactPhotoLoader.pickerPhotoSizePx(context)

        val topMatches = matched
            .sortedWith(compareBy<Pair<Int, CachedContact>> { it.first }.thenBy { it.second.displayName.lowercase() })
            .take(limit)
        val dynamicActionsByContactId = ContactDynamicActionsResolver.loadDynamicActionsForContactIdsInternal(
            context = context,
            contacts = topMatches.map { it.second },
            contactIndex = contactIndex,
            iconShape = iconShape
        )

        topMatches.map { (_, cached) ->
            val photo = ContactPhotoLoader.loadBestContactPhoto(
                resolver = resolver,
                photoUri = cached.photoUri,
                contactId = cached.contactId,
                lookupKey = cached.lookupKey,
                primaryPhone = cached.primaryPhone,
                sizePx = photoSizePx,
                iconShape = iconShape
            )
            ContactInfo(
                lookupKey = cached.lookupKey,
                contactId = cached.contactId,
                displayName = cached.displayName,
                primaryPhone = cached.primaryPhone,
                photoUri = cached.photoUri,
                photo = photo,
                dynamicActions = dynamicActionsByContactId[cached.contactId].orEmpty()
            )
        }
    }

    suspend fun loadContactPhotos(
        context: Context,
        contacts: Map<String, CachedContact>,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM
    ): Map<String, ImageBitmap?> = ContactPhotoLoader.loadContactPhotos(context, contacts, iconShape)

    suspend fun refreshCachedContacts(
        context: Context,
        contacts: Map<String, CachedContact>
    ): Map<String, CachedContact> = withContext(Dispatchers.IO) {
        if (contacts.isEmpty() || !hasContactsPermission(context)) return@withContext emptyMap()
        val resolver = context.contentResolver
        val projection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
            ContactsContract.Contacts.PHOTO_URI
        )
        val changed = LinkedHashMap<String, CachedContact>()
        contacts.forEach { (storedLookupKey, existing) ->
            val liveId = resolveLiveContactId(resolver, existing)
            if (liveId <= 0L) return@forEach
            val rowUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, liveId)
            val refreshed = runCatching {
                resolver.query(rowUri, projection, null, null, null)?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val idCol = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                    val nameCol = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                    val thumbCol = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
                    val photoCol = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)

                    val resolvedId = if (idCol >= 0) cursor.getLong(idCol).takeIf { it > 0L } ?: liveId else liveId
                    val livePhone = loadPrimaryPhoneForContactId(resolver, resolvedId)
                    val rawName = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                    val liveName = rawName.ifEmpty { livePhone.orEmpty().ifEmpty { existing.displayName } }
                    val livePhotoUri = (if (photoCol >= 0) cursor.getString(photoCol) else null)
                        ?.takeIf { it.isNotBlank() }
                        ?: (if (thumbCol >= 0) cursor.getString(thumbCol) else null)?.takeIf { it.isNotBlank() }

                    CachedContact(
                        lookupKey = storedLookupKey,
                        contactId = resolvedId,
                        displayName = liveName,
                        primaryPhone = livePhone,
                        photoUri = livePhotoUri
                    )
                }
            }.getOrNull()
            if (refreshed != null && refreshed != existing) {
                changed[storedLookupKey] = refreshed
            }
        }
        changed
    }

    suspend fun loadContactByUri(
        context: Context,
        contactUri: Uri
    ): CachedContact? = withContext(Dispatchers.IO) {
        if (!hasContactsPermission(context)) return@withContext null
        val resolver = context.contentResolver
        val resolvedUri = runCatching {
            ContactsContract.Contacts.lookupContact(resolver, contactUri)
        }.getOrNull() ?: contactUri

        val projection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
            ContactsContract.Contacts.PHOTO_URI
        )

        runCatching {
            resolver.query(resolvedUri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val idCol = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                val lookupCol = cursor.getColumnIndex(ContactsContract.Contacts.LOOKUP_KEY)
                val nameCol = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                val thumbCol = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
                val photoCol = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)

                val id = if (idCol >= 0) cursor.getLong(idCol) else -1L
                val lookupKey = if (lookupCol >= 0) cursor.getString(lookupCol).orEmpty().trim() else ""
                if (id <= 0L || lookupKey.isEmpty()) return@use null

                val phone = loadPrimaryPhoneForContactId(resolver, id)
                val rawName = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                val displayName = rawName.ifEmpty { phone.orEmpty().ifEmpty { "Contact" } }
                val photoUri = (if (photoCol >= 0) cursor.getString(photoCol) else null)
                    ?.takeIf { it.isNotBlank() }
                    ?: (if (thumbCol >= 0) cursor.getString(thumbCol) else null)?.takeIf { it.isNotBlank() }

                invalidateSearchCache()
                CachedContact(
                    lookupKey = lookupKey,
                    contactId = id,
                    displayName = displayName,
                    primaryPhone = phone,
                    photoUri = photoUri
                )
            }
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to load contact by URI", err)
        }.getOrNull()
    }

    private fun loadPrimaryPhonesByLookupKey(
        resolver: ContentResolver
    ): PhoneIndexSnapshot {
        val byLookup = HashMap<String, String>(256)
        val byId = HashMap<Long, String>(256)
        val priorityByLookup = HashMap<String, Int>(256)
        val priorityById = HashMap<Long, Int>(256)
        val contactIdsByPhoneKey = HashMap<String, MutableSet<Long>>(256)
        val phoneKeysByContactId = HashMap<Long, MutableSet<String>>(256)

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.IS_PRIMARY
        )

        try {
            resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val lookupCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val numCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val superCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY)
                val primaryCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.IS_PRIMARY)

                while (cursor.moveToNext()) {
                    val number = if (numCol >= 0) cursor.getString(numCol)?.trim().orEmpty() else ""
                    if (number.isEmpty()) continue
                    val isSuper = if (superCol >= 0) cursor.getInt(superCol) != 0 else false
                    val isPrimary = if (primaryCol >= 0) cursor.getInt(primaryCol) != 0 else false
                    val score = when {
                        isSuper -> 3
                        isPrimary -> 2
                        else -> 1
                    }

                    val lk = if (lookupCol >= 0) cursor.getString(lookupCol)?.trim().orEmpty() else ""
                    if (lk.isNotEmpty() && score > (priorityByLookup[lk] ?: 0)) {
                        priorityByLookup[lk] = score
                        byLookup[lk] = number
                    }

                    val cid = if (idCol >= 0) cursor.getLong(idCol) else -1L
                    if (cid > 0L) {
                        if (score > (priorityById[cid] ?: 0)) {
                            priorityById[cid] = score
                            byId[cid] = number
                        }
                        normalizePhoneMatchKey(number)?.let { phoneKey ->
                            contactIdsByPhoneKey.getOrPut(phoneKey) { HashSet(2) }.add(cid)
                            phoneKeysByContactId.getOrPut(cid) { HashSet(2) }.add(phoneKey)
                        }
                    }
                }
            }
        } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            LauncherLogger.w(TAG, "Failed to load primary phone numbers", err)
        }
        return PhoneIndexSnapshot(
            primaryByLookup = byLookup,
            primaryById = byId,
            contactIdsByPhoneKey = contactIdsByPhoneKey,
            phoneKeysByContactId = phoneKeysByContactId
        )
    }

    private fun loadPrimaryPhoneForContactId(resolver: ContentResolver, contactId: Long): String? {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.IS_PRIMARY
        )
        var bestPhone: String? = null
        var bestScore = 0
        runQuietly {
            resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(contactId.toString()),
                null
            )?.use { cursor ->
                val numCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val superCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY)
                val primaryCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.IS_PRIMARY)
                while (cursor.moveToNext()) {
                    val number = if (numCol >= 0) cursor.getString(numCol)?.trim().orEmpty() else ""
                    if (number.isEmpty()) continue
                    val score = when {
                        superCol >= 0 && cursor.getInt(superCol) != 0 -> 3
                        primaryCol >= 0 && cursor.getInt(primaryCol) != 0 -> 2
                        else -> 1
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestPhone = number
                    }
                }
            }
        }
        return bestPhone
    }

    suspend fun loadContactActionDetails(
        context: Context,
        contact: CachedContact,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM
    ): ContactActionDetails = ContactDynamicActionsResolver.loadContactActionDetails(context, contact, iconShape)

    suspend fun resolveDynamicActionForDefault(
        context: Context,
        contact: CachedContact,
        packageName: String,
        mimeType: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM
    ): ContactDynamicAction? = ContactDynamicActionsResolver.resolveDynamicActionForDefault(
        context = context,
        contact = contact,
        packageName = packageName,
        mimeType = mimeType,
        iconShape = iconShape
    )

    fun launchContactDynamicAction(context: Context, action: ContactDynamicAction): Boolean =
        ContactDynamicActionsResolver.launchContactDynamicAction(context, action)
}
