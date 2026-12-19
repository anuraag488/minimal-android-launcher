package com.anu.launcher.data

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.SystemClock
import android.provider.ContactsContract
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.components.createIconMaskPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.ContentUris
import android.content.Intent
import android.os.Build
import com.anu.launcher.model.ContactActionDetails
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.model.ContactDynamicActionKind
import com.anu.launcher.model.ContactEmailEntry
import com.anu.launcher.model.ContactPhoneEntry
import android.content.ComponentName
import android.content.IntentFilter

object ContactsRepository {

    private const val TAG = "ContactsRepository"
    private const val PICKER_PHOTO_CACHE_SIZE = 64
    private const val ACTION_ICON_CACHE_SIZE = 32
    private const val MIME_HANDLER_CACHE_SIZE = 64
    private const val SEARCH_INDEX_TTL_MS = 60_000L
    private const val CURSOR_ITEM_PREFIX = "vnd.android.cursor.item/"
    private const val DYNAMIC_MIME_SQL_PATTERN = "vnd.android.cursor.item/%.%"

    private data class ResolvedMimeHandler(
        val packageName: String,
        val activityName: String,
        val appName: String,
        val activityLabel: String
    )

    private fun isDynamicContactMimeType(mimeType: String): Boolean {
        if (!mimeType.startsWith(CURSOR_ITEM_PREFIX)) return false
        return mimeType.substringAfter('/').contains('.')
    }

    private data class CachedMimeHandlerBox(
        val handler: ResolvedMimeHandler?
    )

    private val pickerPhotoCache = LruCache<String, ImageBitmap>(PICKER_PHOTO_CACHE_SIZE)
    private val actionAppIconCache = LruCache<String, ImageBitmap>(ACTION_ICON_CACHE_SIZE)
    private val mimeHandlerCache = LruCache<String, CachedMimeHandlerBox>(MIME_HANDLER_CACHE_SIZE)

    private fun pickerPhotoSizePx(context: Context): Int =
        (48 * context.resources.displayMetrics.density).toInt().coerceIn(48, 160)

    fun getCachedPickerPhoto(
        context: Context,
        photoUri: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM
    ): ImageBitmap? {
        if (photoUri.isBlank()) return null
        val sizePx = pickerPhotoSizePx(context)
        return pickerPhotoCache.get("$photoUri|${iconShape.storageKey}|$sizePx")
    }

    suspend fun loadSingleContactPhoto(
        context: Context,
        photoUri: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        if (photoUri.isBlank() || !hasContactsPermission(context)) return@withContext null
        val sizePx = pickerPhotoSizePx(context)
        val cacheKey = "$photoUri|${iconShape.storageKey}|$sizePx"
        pickerPhotoCache.get(cacheKey)?.let { return@withContext it }
        decodeShapedContactPhoto(context.contentResolver, photoUri, sizePx, iconShape)?.also { bmp ->
            pickerPhotoCache.put(cacheKey, bmp)
        }
    }

    private data class CachedContactIndex(
        val loadedAtElapsedMs: Long,
        val contacts: List<CachedContact>
    )

    @Volatile
    private var cachedContactIndex: CachedContactIndex? = null

    fun invalidateSearchCache() {
        cachedContactIndex = null
        mimeHandlerCache.evictAll()
    }

    fun clearMemoryCaches() {
        pickerPhotoCache.evictAll()
        actionAppIconCache.evictAll()
        invalidateSearchCache()
    }

    private fun loadContactIndex(resolver: ContentResolver, forceRefresh: Boolean = false): List<CachedContact> {
        val nowElapsed = SystemClock.elapsedRealtime()
        val existing = cachedContactIndex
        if (!forceRefresh && existing != null && (nowElapsed - existing.loadedAtElapsedMs) < SEARCH_INDEX_TTL_MS) {
            return existing.contacts
        }
        val phonesByLookup = loadPrimaryPhonesByLookupKey(resolver)
        val phonesByKey = phonesByLookup.first
        val phonesById = phonesByLookup.second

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

        runCatching {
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

                    val photoUri = (if (thumbCol >= 0) cursor.getString(thumbCol) else null)
                        ?.takeIf { it.isNotBlank() }
                        ?: (if (photoCol >= 0) cursor.getString(photoCol) else null)?.takeIf { it.isNotBlank() }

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
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to load contact index", err)
        }

        val sorted = rawList.sortedBy { it.displayName.lowercase() }
        cachedContactIndex = CachedContactIndex(
            loadedAtElapsedMs = SystemClock.elapsedRealtime(),
            contacts = sorted
        )
        return sorted
    }

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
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
        val photoSizePx = pickerPhotoSizePx(context)

        sorted.map { cached ->
            val cachedBmp = cached.photoUri?.takeIf { it.isNotBlank() }?.let { uri ->
                pickerPhotoCache.get("$uri|${iconShape.storageKey}|$photoSizePx")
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
        val indexedContacts = loadContactIndex(resolver)
        val matched = ArrayList<Pair<Int, CachedContact>>()

        for (contact in indexedContacts) {
            val bestRank = matchRank(contact, q, digitsQuery)
            if (bestRank >= 0) {
                matched.add(bestRank to contact)
            }
        }

        if (matched.isEmpty()) return@withContext emptyList()
        val photoSizePx = pickerPhotoSizePx(context)

        val topMatches = matched
            .sortedWith(compareBy<Pair<Int, CachedContact>> { it.first }.thenBy { it.second.displayName.lowercase() })
            .take(limit)
        val dynamicActionsByContactId = loadDynamicActionsForContactIdsInternal(
            context = context,
            contactIds = topMatches.map { it.second.contactId },
            iconShape = iconShape
        )

        topMatches.map { (_, cached) ->
            val photo = cached.photoUri?.takeIf { it.isNotBlank() }?.let { uri ->
                val cacheKey = "$uri|${iconShape.storageKey}|$photoSizePx"
                pickerPhotoCache.get(cacheKey) ?: decodeShapedContactPhoto(resolver, uri, photoSizePx, iconShape)?.also { bmp ->
                    pickerPhotoCache.put(cacheKey, bmp)
                }
            }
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
    ): Map<String, ImageBitmap?> = withContext(Dispatchers.IO) {
        if (contacts.isEmpty() || !hasContactsPermission(context)) return@withContext emptyMap()
        val resolver = context.contentResolver
        val sizePx = (96 * context.resources.displayMetrics.density).toInt().coerceIn(96, 256)
        contacts.mapValues { (_, cached) ->
            val fromUri = cached.photoUri?.takeIf { it.isNotBlank() }?.let { uri ->
                decodeShapedContactPhoto(resolver, uri, sizePx, iconShape)
            }
            if (fromUri != null) {
                fromUri
            } else {
                val lookupUri = ContactsContract.Contacts.getLookupUri(cached.contactId, cached.lookupKey)
                if (lookupUri != null) {
                    runCatching {
                        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        ContactsContract.Contacts.openContactPhotoInputStream(resolver, lookupUri, false)?.use { stream ->
                            BitmapFactory.decodeStream(stream, null, boundsOpts)
                        } ?: return@runCatching null
                        val rawW = boundsOpts.outWidth
                        val rawH = boundsOpts.outHeight
                        if (rawW <= 0 || rawH <= 0) return@runCatching null
                        val targetDim = sizePx.coerceAtLeast(32)
                        var sample = 1
                        while ((minOf(rawW, rawH) / (sample * 2)) >= targetDim) {
                            sample *= 2
                        }
                        val decodeOpts = BitmapFactory.Options().apply {
                            inSampleSize = sample
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        }
                        ContactsContract.Contacts.openContactPhotoInputStream(resolver, lookupUri, false)?.use { stream ->
                            BitmapFactory.decodeStream(stream, null, decodeOpts)?.let { raw ->
                                try {
                                    shapeSquarePhoto(raw, targetDim, iconShape).asImageBitmap()
                                } finally {
                                    raw.recycle()
                                }
                            }
                        }
                    }.getOrNull()
                } else {
                    null
                }
            }
        }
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
                val photoUri = (if (thumbCol >= 0) cursor.getString(thumbCol) else null)
                    ?.takeIf { it.isNotBlank() }
                    ?: (if (photoCol >= 0) cursor.getString(photoCol) else null)?.takeIf { it.isNotBlank() }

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
    ): Pair<Map<String, String>, Map<Long, String>> {
        val byLookup = HashMap<String, String>(256)
        val byId = HashMap<Long, String>(256)
        val priorityByLookup = HashMap<String, Int>(256)
        val priorityById = HashMap<Long, Int>(256)

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.IS_PRIMARY
        )

        runCatching {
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
                    if (cid > 0L && score > (priorityById[cid] ?: 0)) {
                        priorityById[cid] = score
                        byId[cid] = number
                    }
                }
            }
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to load primary phone numbers", err)
        }
        return byLookup to byId
    }

    private fun loadPrimaryPhoneForContactId(resolver: ContentResolver, contactId: Long): String? {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.IS_PRIMARY
        )
        var bestPhone: String? = null
        var bestScore = 0
        runCatching {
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

    private data class PendingDynamicRow(
        val rowId: Long,
        val contactId: Long,
        val rawContactId: Long,
        val mimeType: String,
        val data1: String,
        val data3: String
    )

    suspend fun loadContactActionDetails(
        context: Context,
        contact: CachedContact,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM
    ): ContactActionDetails = withContext(Dispatchers.IO) {
        val fallbackPhones = contact.primaryPhone
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { listOf(ContactPhoneEntry(number = it, typeLabel = "Phone")) }
            .orEmpty()

        if (!hasContactsPermission(context)) {
            return@withContext ContactActionDetails(
                contact = contact,
                resolvedContactId = contact.contactId,
                phones = fallbackPhones
            )
        }

        val resolver = context.contentResolver
        val resolvedId = resolveLiveContactId(resolver, contact)
        if (resolvedId <= 0L) {
            return@withContext ContactActionDetails(
                contact = contact,
                resolvedContactId = contact.contactId,
                phones = fallbackPhones
            )
        }

        val rawPhones = ArrayList<Triple<Int, String, String>>()
        val emails = ArrayList<ContactEmailEntry>()
        val seenEmailKeys = HashSet<String>()
        val pendingDynamicRows = ArrayList<PendingDynamicRow>()

        // Android 17 (API 37) removes RawContacts.ACCOUNT_TYPE from the ContactsContract.Data view.
        // Request only Data columns here (including RAW_CONTACT_ID) and resolve account types separately.
        val projection = arrayOf(
            ContactsContract.Data._ID,
            ContactsContract.Data.RAW_CONTACT_ID,
            ContactsContract.Data.MIMETYPE,
            ContactsContract.Data.DATA1,
            ContactsContract.Data.DATA2,
            ContactsContract.Data.DATA3,
            ContactsContract.Data.IS_SUPER_PRIMARY,
            ContactsContract.Data.IS_PRIMARY
        )

        runCatching {
            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                "${ContactsContract.Data.CONTACT_ID} = ?",
                arrayOf(resolvedId.toString()),
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(ContactsContract.Data._ID)
                val rawIdCol = cursor.getColumnIndex(ContactsContract.Data.RAW_CONTACT_ID)
                val mimeCol = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
                val d1Col = cursor.getColumnIndex(ContactsContract.Data.DATA1)
                val d2Col = cursor.getColumnIndex(ContactsContract.Data.DATA2)
                val d3Col = cursor.getColumnIndex(ContactsContract.Data.DATA3)
                val superCol = cursor.getColumnIndex(ContactsContract.Data.IS_SUPER_PRIMARY)
                val primaryCol = cursor.getColumnIndex(ContactsContract.Data.IS_PRIMARY)

                while (cursor.moveToNext()) {
                    val rowId = if (idCol >= 0) cursor.getLong(idCol) else -1L
                    if (rowId <= 0L) continue
                    val rawContactId = if (rawIdCol >= 0) cursor.getLong(rawIdCol) else -1L
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol)?.trim().orEmpty() else ""
                    if (mimeType.isEmpty()) continue
                    val data1 = if (d1Col >= 0) cursor.getString(d1Col)?.trim().orEmpty() else ""
                    val data2 = if (d2Col >= 0) cursor.getString(d2Col)?.trim().orEmpty() else ""
                    val data3 = if (d3Col >= 0) cursor.getString(d3Col)?.trim().orEmpty() else ""

                    when {
                        mimeType == ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                            if (data1.isNotEmpty()) {
                                val typeInt = data2.toIntOrNull() ?: ContactsContract.CommonDataKinds.Phone.TYPE_OTHER
                                val typeLabel = ContactsContract.CommonDataKinds.Phone
                                    .getTypeLabel(context.resources, typeInt, data3)
                                    .toString()
                                    .trim()
                                    .ifEmpty { "Phone" }
                                val score = when {
                                    superCol >= 0 && cursor.getInt(superCol) != 0 -> 3
                                    primaryCol >= 0 && cursor.getInt(primaryCol) != 0 -> 2
                                    else -> 1
                                }
                                rawPhones.add(Triple(score, data1, typeLabel))
                            }
                        }
                        mimeType == ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                            if (data1.isNotEmpty() && seenEmailKeys.add(data1.lowercase())) {
                                val typeInt = data2.toIntOrNull() ?: ContactsContract.CommonDataKinds.Email.TYPE_OTHER
                                val typeLabel = ContactsContract.CommonDataKinds.Email
                                    .getTypeLabel(context.resources, typeInt, data3)
                                    .toString()
                                    .trim()
                                    .ifEmpty { "Email" }
                                emails.add(ContactEmailEntry(address = data1, typeLabel = typeLabel))
                            }
                        }
                        isDynamicContactMimeType(mimeType) -> {
                            pendingDynamicRows.add(
                                PendingDynamicRow(
                                    rowId = rowId,
                                    contactId = resolvedId,
                                    rawContactId = rawContactId,
                                    mimeType = mimeType,
                                    data1 = data1,
                                    data3 = data3
                                )
                            )
                        }
                    }
                }
            }
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to load contact action details for id=$resolvedId", err)
        }

        val accountTypesByRawId = loadAccountTypesByRawContactIds(
            resolver = resolver,
            rawContactIds = pendingDynamicRows.map { it.rawContactId }
        )
        val rawDynamicActions = ArrayList<ContactDynamicAction>(pendingDynamicRows.size)
        val seenDynamicKeys = HashSet<String>()
        pendingDynamicRows.forEach { row ->
            val accountType = accountTypesByRawId[row.rawContactId].orEmpty()
            buildDynamicActionItem(
                context = context,
                rowId = row.rowId,
                mimeType = row.mimeType,
                accountType = accountType,
                data1 = row.data1,
                data3 = row.data3,
                iconShape = iconShape
            )?.let { action ->
                val dedupKey = "${action.packageName}|${action.mimeType}|${action.detailLabel.lowercase()}"
                if (seenDynamicKeys.add(dedupKey)) {
                    rawDynamicActions.add(action)
                }
            }
        }

        val phones = ArrayList<ContactPhoneEntry>()
        val seenPhoneNorm = HashSet<String>()
        rawPhones
            .sortedByDescending { it.first }
            .forEach { (_, number, typeLabel) ->
                val norm = number.filter { it.isDigit() }.ifEmpty { number.lowercase() }
                if (seenPhoneNorm.add(norm)) {
                    phones.add(ContactPhoneEntry(number = number, typeLabel = typeLabel))
                }
            }
        if (phones.isEmpty() && fallbackPhones.isNotEmpty()) {
            phones.addAll(fallbackPhones)
        }

        val sortedDynamic = sortDynamicActions(rawDynamicActions)
        ContactActionDetails(
            contact = contact,
            resolvedContactId = resolvedId,
            phones = phones,
            emails = emails,
            dynamicActions = sortedDynamic
        )
    }

    fun launchContactDynamicAction(context: Context, action: ContactDynamicAction): Boolean {
        val dataUri = ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, action.dataRowId)
        val scopedIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(dataUri, action.mimeType)
            if (action.packageName.isNotBlank()) {
                setPackage(action.packageName)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedScoped = runCatching {
            context.startActivity(scopedIntent)
            true
        }.getOrDefault(false)
        if (launchedScoped) return true

        if (action.packageName.isNotBlank() && action.activityName.isNotBlank()) {
            val explicitIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(dataUri, action.mimeType)
                component = ComponentName(action.packageName, action.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launchedExplicit = runCatching {
                context.startActivity(explicitIntent)
                true
            }.getOrDefault(false)
            if (launchedExplicit) return true
        }

        val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(dataUri, action.mimeType)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(fallbackIntent)
            true
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to launch contact action ${action.packageName}/${action.mimeType}", err)
        }.getOrDefault(false)
    }

    private fun resolveLiveContactId(resolver: ContentResolver, contact: CachedContact): Long {
        if (contact.lookupKey.isNotBlank()) {
            val lookupUri = ContactsContract.Contacts.getLookupUri(contact.contactId, contact.lookupKey)
            if (lookupUri != null) {
                val resolvedUri = runCatching {
                    ContactsContract.Contacts.lookupContact(resolver, lookupUri)
                }.getOrNull()
                val parsedId = resolvedUri?.let { runCatching { ContentUris.parseId(it) }.getOrNull() }
                if (parsedId != null && parsedId > 0L) {
                    return parsedId
                }
            }
        }
        return contact.contactId
    }

    private fun loadAccountTypesByRawContactIds(
        resolver: ContentResolver,
        rawContactIds: List<Long>
    ): Map<Long, String> {
        val distinctRawIds = rawContactIds.filter { it > 0L }.distinct()
        if (distinctRawIds.isEmpty()) return emptyMap()
        val result = HashMap<Long, String>(distinctRawIds.size)
        val placeholders = distinctRawIds.joinToString(",") { "?" }
        val args = Array(distinctRawIds.size) { idx -> distinctRawIds[idx].toString() }
        val projection = arrayOf(
            ContactsContract.RawContacts._ID,
            ContactsContract.RawContacts.ACCOUNT_TYPE
        )
        runCatching {
            resolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                projection,
                "${ContactsContract.RawContacts._ID} IN ($placeholders)",
                args,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(ContactsContract.RawContacts._ID)
                val acctCol = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_TYPE)
                while (cursor.moveToNext()) {
                    val rid = if (idCol >= 0) cursor.getLong(idCol) else -1L
                    val acct = if (acctCol >= 0) cursor.getString(acctCol)?.trim().orEmpty() else ""
                    if (rid > 0L && acct.isNotEmpty()) {
                        result[rid] = acct
                    }
                }
            }
        }.onFailure { err ->
            LauncherLogger.d(TAG, "RawContacts account_type lookup unavailable: ${err.message}")
        }
        return result
    }

    private fun loadDynamicActionsForContactIdsInternal(
        context: Context,
        contactIds: List<Long>,
        iconShape: IconShapeOption
    ): Map<Long, List<ContactDynamicAction>> {
        val distinctIds = contactIds.filter { it > 0L }.distinct()
        if (distinctIds.isEmpty()) return emptyMap()
        val resolver = context.contentResolver
        val placeholders = distinctIds.joinToString(",") { "?" }
        val args = Array(distinctIds.size + 1) { idx ->
            if (idx < distinctIds.size) distinctIds[idx].toString() else DYNAMIC_MIME_SQL_PATTERN
        }
        val projection = arrayOf(
            ContactsContract.Data._ID,
            ContactsContract.Data.CONTACT_ID,
            ContactsContract.Data.RAW_CONTACT_ID,
            ContactsContract.Data.MIMETYPE,
            ContactsContract.Data.DATA1,
            ContactsContract.Data.DATA3
        )
        val pendingRows = ArrayList<PendingDynamicRow>()

        runCatching {
            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                "${ContactsContract.Data.CONTACT_ID} IN ($placeholders) AND ${ContactsContract.Data.MIMETYPE} LIKE ?",
                args,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(ContactsContract.Data._ID)
                val contactIdCol = cursor.getColumnIndex(ContactsContract.Data.CONTACT_ID)
                val rawIdCol = cursor.getColumnIndex(ContactsContract.Data.RAW_CONTACT_ID)
                val mimeCol = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
                val d1Col = cursor.getColumnIndex(ContactsContract.Data.DATA1)
                val d3Col = cursor.getColumnIndex(ContactsContract.Data.DATA3)

                while (cursor.moveToNext()) {
                    val rowId = if (idCol >= 0) cursor.getLong(idCol) else -1L
                    val cid = if (contactIdCol >= 0) cursor.getLong(contactIdCol) else -1L
                    if (rowId <= 0L || cid <= 0L) continue
                    val rawContactId = if (rawIdCol >= 0) cursor.getLong(rawIdCol) else -1L
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol)?.trim().orEmpty() else ""
                    if (!isDynamicContactMimeType(mimeType)) continue
                    val data1 = if (d1Col >= 0) cursor.getString(d1Col)?.trim().orEmpty() else ""
                    val data3 = if (d3Col >= 0) cursor.getString(d3Col)?.trim().orEmpty() else ""
                    pendingRows.add(
                        PendingDynamicRow(
                            rowId = rowId,
                            contactId = cid,
                            rawContactId = rawContactId,
                            mimeType = mimeType,
                            data1 = data1,
                            data3 = data3
                        )
                    )
                }
            }
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to batch-load dynamic contact actions", err)
        }

        if (pendingRows.isEmpty()) return emptyMap()
        val accountTypesByRawId = loadAccountTypesByRawContactIds(
            resolver = resolver,
            rawContactIds = pendingRows.map { it.rawContactId }
        )
        val grouped = HashMap<Long, MutableList<ContactDynamicAction>>(distinctIds.size)
        val seenPerContact = HashMap<Long, MutableSet<String>>(distinctIds.size)

        pendingRows.forEach { row ->
            val accountType = accountTypesByRawId[row.rawContactId].orEmpty()
            buildDynamicActionItem(
                context = context,
                rowId = row.rowId,
                mimeType = row.mimeType,
                accountType = accountType,
                data1 = row.data1,
                data3 = row.data3,
                iconShape = iconShape
            )?.let { action ->
                val dedupSet = seenPerContact.getOrPut(row.contactId) { HashSet() }
                val dedupKey = "${action.packageName}|${action.mimeType}|${action.detailLabel.lowercase()}"
                if (dedupSet.add(dedupKey)) {
                    grouped.getOrPut(row.contactId) { ArrayList() }.add(action)
                }
            }
        }

        return grouped.mapValues { (_, list) -> sortDynamicActions(list) }
    }

    private fun buildDynamicActionItem(
        context: Context,
        rowId: Long,
        mimeType: String,
        accountType: String,
        data1: String,
        data3: String,
        iconShape: IconShapeOption
    ): ContactDynamicAction? {
        val handler = resolveMimeHandler(context, mimeType, accountType) ?: return null
        val mimeLower = mimeType.lowercase()
        val d3Lower = data3.lowercase()
        val kind = when {
            "video" in mimeLower || "video" in d3Lower -> ContactDynamicActionKind.VIDEO_CALL
            "voip" in mimeLower ||
                ".call" in mimeLower ||
                "voice" in d3Lower ||
                d3Lower.startsWith("call ") ||
                d3Lower == "call" -> ContactDynamicActionKind.VOICE_CALL
            "profile" in mimeLower ||
                "chat" in mimeLower ||
                "message" in mimeLower ||
                "im" in mimeLower ||
                d3Lower.startsWith("message") ||
                d3Lower.startsWith("chat") -> ContactDynamicActionKind.MESSAGE
            else -> ContactDynamicActionKind.OTHER
        }
        val actionLabel = when (kind) {
            ContactDynamicActionKind.MESSAGE -> "Message"
            ContactDynamicActionKind.VOICE_CALL -> "Voice call"
            ContactDynamicActionKind.VIDEO_CALL -> "Video call"
            ContactDynamicActionKind.OTHER -> data3.ifBlank { handler.activityLabel.ifBlank { handler.appName } }
        }
        val detailLabel = data3.ifBlank { data1.ifBlank { actionLabel } }
        val appIcon = loadActionAppIcon(context, handler.packageName, iconShape)
        return ContactDynamicAction(
            dataRowId = rowId,
            mimeType = mimeType,
            packageName = handler.packageName,
            appName = handler.appName,
            actionLabel = actionLabel,
            detailLabel = detailLabel,
            kind = kind,
            appIcon = appIcon,
            activityName = handler.activityName
        )
    }

    private fun hasExactMimeType(filter: IntentFilter?, mimeType: String): Boolean {
        if (filter == null) return false
        val count = filter.countDataTypes()
        for (i in 0 until count) {
            if (filter.getDataType(i).equals(mimeType, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    private fun resolveMimeHandler(
        context: Context,
        mimeType: String,
        accountType: String = ""
    ): ResolvedMimeHandler? {
        val cacheKey = "$mimeType|$accountType"
        mimeHandlerCache.get(cacheKey)?.let { return it.handler }
        val pm = context.packageManager
        val probeIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, 1L), mimeType)
        }
        val allMatches = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    probeIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.GET_RESOLVED_FILTER.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(probeIntent, PackageManager.GET_RESOLVED_FILTER)
            }
        }.getOrDefault(emptyList())

        val mimeLower = mimeType.lowercase()
        val acctLower = accountType.lowercase()

        // Strictly reject catch-all */* or vnd.android.cursor.item/* wildcard handlers (e.g. file managers,
        // browsers, or generic contact viewers) so each third-party app resolves to its actual package.
        val exactCandidates = allMatches.filter { info ->
            val actInfo = info.activityInfo ?: return@filter false
            val pkg = actInfo.packageName
            if (pkg.isNullOrBlank() || pkg == context.packageName) return@filter false
            if (!actInfo.exported && info.filter?.hasCategory(Intent.CATEGORY_DEFAULT) != true) return@filter false
            val filter = info.filter
            if (filter != null && filter.countDataTypes() > 0) {
                hasExactMimeType(filter, mimeType)
            } else {
                val pkgLower = pkg.lowercase()
                (acctLower.isNotEmpty() && pkgLower == acctLower) || pkgLower in mimeLower
            }
        }

        val candidates = if (exactCandidates.isNotEmpty()) {
            exactCandidates
        } else if (acctLower.isNotEmpty()) {
            allMatches.filter { info ->
                val actInfo = info.activityInfo ?: return@filter false
                val pkg = actInfo.packageName ?: return@filter false
                pkg != context.packageName && pkg.equals(accountType, ignoreCase = true)
            }
        } else {
            emptyList()
        }

        val chosen = candidates.maxByOrNull { info ->
            val actInfo = info.activityInfo
            val pkgLower = actInfo.packageName.lowercase()
            var score = 0
            if (acctLower.isNotEmpty() && pkgLower == acctLower) score += 100
            if (pkgLower in mimeLower) score += 50
            if (info.filter?.hasCategory(Intent.CATEGORY_DEFAULT) == true) score += 20
            if (actInfo.exported) score += 10
            score
        }

        val resolved = chosen?.let { info ->
            val actInfo = info.activityInfo
            val pkg = actInfo.packageName
            val appName = runCatching {
                pm.getApplicationLabel(actInfo.applicationInfo).toString().trim()
            }.getOrDefault(pkg).ifEmpty { pkg }
            val activityLabel = runCatching {
                info.loadLabel(pm).toString().trim()
            }.getOrDefault(appName).ifEmpty { appName }
            ResolvedMimeHandler(
                packageName = pkg,
                activityName = actInfo.name.orEmpty(),
                appName = appName,
                activityLabel = activityLabel
            )
        }
        mimeHandlerCache.put(cacheKey, CachedMimeHandlerBox(resolved))
        return resolved
    }

    private fun loadActionAppIcon(
        context: Context,
        packageName: String,
        iconShape: IconShapeOption
    ): ImageBitmap? {
        if (packageName.isBlank()) return null
        val sizePx = (36 * context.resources.displayMetrics.density).toInt().coerceIn(48, 128)
        val cacheKey = "$packageName|${iconShape.storageKey}|$sizePx"
        actionAppIconCache.get(cacheKey)?.let { return it }
        return runCatching {
            context.packageManager.getApplicationIcon(packageName).toShapedIconBitmap(
                sizePx = sizePx,
                iconShape = iconShape,
                reshapeLegacy = false,
                normalizeSize = false
            )
        }.getOrNull()?.also { bmp ->
            actionAppIconCache.put(cacheKey, bmp)
        }
    }

    private fun sortDynamicActions(actions: List<ContactDynamicAction>): List<ContactDynamicAction> =
        actions.sortedWith(
            compareBy<ContactDynamicAction> { it.appName.lowercase() }
                .thenBy { it.kind.ordinal }
                .thenBy { it.detailLabel.lowercase() }
        )

    private fun decodeShapedContactPhoto(
        resolver: ContentResolver,
        photoUri: String,
        sizePx: Int,
        iconShape: IconShapeOption
    ): ImageBitmap? {
        return runCatching {
            val uri = Uri.parse(photoUri)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: return@runCatching null

            val rawW = boundsOpts.outWidth
            val rawH = boundsOpts.outHeight
            if (rawW <= 0 || rawH <= 0) return@runCatching null

            val targetDim = sizePx.coerceAtLeast(32)
            var sample = 1
            while ((minOf(rawW, rawH) / (sample * 2)) >= targetDim) {
                sample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            resolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream, null, decodeOpts) ?: return@use null
                try {
                    shapeSquarePhoto(raw, targetDim, iconShape).asImageBitmap()
                } finally {
                    raw.recycle()
                }
            }
        }.getOrNull()
    }

    private fun shapeSquarePhoto(
        raw: Bitmap,
        sizePx: Int,
        iconShape: IconShapeOption
    ): Bitmap {
        val safeSize = sizePx.coerceAtLeast(32)
        val output = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val maskPath = createIconMaskPath(iconShape, safeSize.toFloat())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val srcW = raw.width.coerceAtLeast(1)
        val srcH = raw.height.coerceAtLeast(1)
        val minDim = minOf(srcW, srcH)
        val srcLeft = (srcW - minDim) / 2
        val srcTop = (srcH - minDim) / 2
        val srcRect = Rect(srcLeft, srcTop, srcLeft + minDim, srcTop + minDim)
        val dstRect = Rect(0, 0, safeSize, safeSize)

        val save = canvas.save()
        canvas.clipPath(maskPath)
        canvas.drawBitmap(raw, srcRect, dstRect, paint)
        canvas.restoreToCount(save)
        return output
    }
}
