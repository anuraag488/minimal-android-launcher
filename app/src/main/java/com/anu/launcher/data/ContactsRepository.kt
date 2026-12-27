package com.anu.launcher.data
import com.anu.launcher.runQuietly

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger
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
    private const val PICKER_PHOTO_CACHE_SIZE = 96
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

    private class CachedPhotoBox(
        val bitmap: ImageBitmap?
    )

    private val pickerPhotoCache = LruCache<String, CachedPhotoBox>(PICKER_PHOTO_CACHE_SIZE)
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
        return pickerPhotoCache.get("$photoUri|${iconShape.storageKey}|$sizePx")?.bitmap
    }

    suspend fun loadSingleContactPhoto(
        context: Context,
        photoUri: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        contactId: Long = -1L,
        lookupKey: String = "",
        primaryPhone: String? = null
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        if (!hasContactsPermission(context)) return@withContext null
        if (photoUri.isBlank() && contactId <= 0L && lookupKey.isBlank() && primaryPhone.isNullOrBlank()) {
            return@withContext null
        }
        val sizePx = pickerPhotoSizePx(context)
        loadBestContactPhoto(
            resolver = context.contentResolver,
            photoUri = photoUri.takeIf { it.isNotBlank() },
            contactId = contactId,
            lookupKey = lookupKey,
            primaryPhone = primaryPhone,
            sizePx = sizePx,
            iconShape = iconShape
        )
    }

    private val PHONE_CANDIDATE_REGEX = Regex("\\+?(?:\\(\\d{1,4}\\)[\\s.-]?)?\\d(?:[\\s.-]?\\d){6,14}")

    private fun normalizePhoneMatchKey(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 7) return null
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }

    private fun extractPhoneMatchKeys(text: String?): Set<String> {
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

    private data class CachedContactIndex(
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
        pickerPhotoCache.evictAll()
        mimeHandlerCache.evictAll()
        actionAppIconCache.evictAll()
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
        val photoSizePx = pickerPhotoSizePx(context)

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
        val photoSizePx = pickerPhotoSizePx(context)

        val topMatches = matched
            .sortedWith(compareBy<Pair<Int, CachedContact>> { it.first }.thenBy { it.second.displayName.lowercase() })
            .take(limit)
        val dynamicActionsByContactId = loadDynamicActionsForContactIdsInternal(
            context = context,
            contacts = topMatches.map { it.second },
            contactIndex = contactIndex,
            iconShape = iconShape
        )

        topMatches.map { (_, cached) ->
            val photo = loadBestContactPhoto(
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
    ): Map<String, ImageBitmap?> = withContext(Dispatchers.IO) {
        if (contacts.isEmpty() || !hasContactsPermission(context)) return@withContext emptyMap()
        val resolver = context.contentResolver
        val sizePx = (96 * context.resources.displayMetrics.density).toInt().coerceIn(96, 256)
        val loadedCount = AtomicInteger(0)
        val entries = contacts.entries.toList()
        val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val limiter = Semaphore(workerCount)
        val resolved = coroutineScope {
            entries.map { (key, cached) ->
                async(Dispatchers.IO) {
                    limiter.withPermit {
                        val bmp = loadBestContactPhoto(
                            resolver = resolver,
                            photoUri = cached.photoUri,
                            contactId = cached.contactId,
                            lookupKey = cached.lookupKey,
                            primaryPhone = cached.primaryPhone,
                            sizePx = sizePx,
                            iconShape = iconShape
                        )?.also { loadedCount.incrementAndGet() }
                        key to bmp
                    }
                }
            }.awaitAll()
        }
        val out = LinkedHashMap<String, ImageBitmap?>(resolved.size)
        resolved.forEach { (k, v) -> out[k] = v }
        LauncherLogger.d(TAG, "Loaded contact photos: ${loadedCount.get()}/${contacts.size} (shape=${iconShape.storageKey})")
        out
    }

    private fun loadBestContactPhoto(
        resolver: ContentResolver,
        photoUri: String?,
        contactId: Long,
        lookupKey: String,
        primaryPhone: String? = null,
        sizePx: Int,
        iconShape: IconShapeOption
    ): ImageBitmap? {
        val cleanUri = photoUri?.takeIf { it.isNotBlank() }
        if (cleanUri != null) {
            val uriKey = "$cleanUri|${iconShape.storageKey}|$sizePx"
            pickerPhotoCache.get(uriKey)?.bitmap?.let { return it }
            decodeShapedContactPhoto(resolver, cleanUri, sizePx, iconShape)?.let { bmp ->
                pickerPhotoCache.put(uriKey, CachedPhotoBox(bmp))
                return bmp
            }
        }
        val lookupCacheKey = "lookup:$lookupKey|$contactId|${iconShape.storageKey}|$sizePx"
        pickerPhotoCache.get(lookupCacheKey)?.let { return it.bitmap }

        val candidateUris = ArrayList<Uri>(3)
        val candidateIds = LinkedHashSet<Long>(4)
        var resolvedId = contactId

        if (lookupKey.isNotBlank()) {
            val lookupUri = ContactsContract.Contacts.getLookupUri(contactId.coerceAtLeast(0L), lookupKey)
            if (lookupUri != null) {
                val resolved = runCatching { ContactsContract.Contacts.lookupContact(resolver, lookupUri) }.getOrNull()
                if (resolved != null) {
                    candidateUris.add(resolved)
                    val parsedId = runCatching { ContentUris.parseId(resolved) }.getOrNull()
                    if (parsedId != null && parsedId > 0L) {
                        resolvedId = parsedId
                        candidateIds.add(parsedId)
                    }
                }
                if (resolved != lookupUri) candidateUris.add(lookupUri)
            }
        }
        if (contactId > 0L) {
            candidateIds.add(contactId)
            val idUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            if (idUri !in candidateUris) candidateUris.add(idUri)
        }

        // 1. Try ContactsContract.Contacts.openContactPhotoInputStream (high-res then thumbnail)
        for (targetUri in candidateUris) {
            for (preferHighRes in booleanArrayOf(true, false)) {
                val bytes = runCatching {
                    ContactsContract.Contacts.openContactPhotoInputStream(resolver, targetUri, preferHighRes)
                        ?.use { readPhotoBytesBounded(it) }
                }.getOrNull()
                if (bytes != null && bytes.isNotEmpty()) {
                    decodeShapedBitmapFromBytes(bytes, sizePx, iconShape)?.let { bmp ->
                        pickerPhotoCache.put(lookupCacheKey, CachedPhotoBox(bmp))
                        return bmp
                    }
                }
            }
        }

        // 2. Direct ContactsContract.Data Photo query (PHOTO_FILE_ID DisplayPhoto + PHOTO data15 BLOB)
        if (candidateIds.isNotEmpty()) {
            decodeDataTablePhotoForContactIds(resolver, candidateIds, sizePx, iconShape)?.let { bmp ->
                pickerPhotoCache.put(lookupCacheKey, CachedPhotoBox(bmp))
                return bmp
            }
        }

        // 3. Sibling contact fallback (same phone number across Google/Device/WhatsApp accounts)
        val phoneNumber = primaryPhone?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (resolvedId > 0L) loadPrimaryPhoneForContactId(resolver, resolvedId) else null
        if (!phoneNumber.isNullOrBlank()) {
            val siblingIds = LinkedHashSet<Long>()
            val siblingPhotoUris = LinkedHashSet<String>()

            val phoneKey = normalizePhoneMatchKey(phoneNumber)
            if (phoneKey != null) {
                cachedContactIndex?.contactIdsByPhoneKey?.get(phoneKey)?.forEach { cid ->
                    if (cid > 0L && cid !in candidateIds) siblingIds.add(cid)
                }
            }

            val filterUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            val lookupProj = arrayOf(
                ContactsContract.PhoneLookup.CONTACT_ID,
                ContactsContract.PhoneLookup._ID,
                ContactsContract.PhoneLookup.PHOTO_URI,
                ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
            )
            runQuietly {
                resolver.query(filterUri, lookupProj, null, null, null)?.use { cursor ->
                    val cidCol = cursor.getColumnIndex(ContactsContract.PhoneLookup.CONTACT_ID)
                    val idCol = cursor.getColumnIndex(ContactsContract.PhoneLookup._ID)
                    val pCol = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_URI)
                    val tCol = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI)
                    while (cursor.moveToNext()) {
                        val cid = when {
                            cidCol >= 0 -> cursor.getLong(cidCol)
                            idCol >= 0 -> cursor.getLong(idCol)
                            else -> -1L
                        }
                        if (cid > 0L && cid !in candidateIds) siblingIds.add(cid)
                        if (pCol >= 0) cursor.getString(pCol)?.takeIf { it.isNotBlank() }?.let { siblingPhotoUris.add(it) }
                        if (tCol >= 0) cursor.getString(tCol)?.takeIf { it.isNotBlank() }?.let { siblingPhotoUris.add(it) }
                    }
                }
            }

            for (sibUri in siblingPhotoUris) {
                if (sibUri == cleanUri) continue
                decodeShapedContactPhoto(resolver, sibUri, sizePx, iconShape)?.let { bmp ->
                    pickerPhotoCache.put(lookupCacheKey, CachedPhotoBox(bmp))
                    return bmp
                }
            }

            if (siblingIds.isNotEmpty()) {
                decodeDataTablePhotoForContactIds(resolver, siblingIds, sizePx, iconShape)?.let { bmp ->
                    pickerPhotoCache.put(lookupCacheKey, CachedPhotoBox(bmp))
                    return bmp
                }
                for (sibId in siblingIds) {
                    val sibContactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, sibId)
                    for (preferHighRes in booleanArrayOf(true, false)) {
                        val bytes = runCatching {
                            ContactsContract.Contacts.openContactPhotoInputStream(resolver, sibContactUri, preferHighRes)
                                ?.use { readPhotoBytesBounded(it) }
                        }.getOrNull()
                        if (bytes != null && bytes.isNotEmpty()) {
                            decodeShapedBitmapFromBytes(bytes, sizePx, iconShape)?.let { bmp ->
                                pickerPhotoCache.put(lookupCacheKey, CachedPhotoBox(bmp))
                                return bmp
                            }
                        }
                    }
                }
            }
        }

        pickerPhotoCache.put(lookupCacheKey, CachedPhotoBox(null))
        LauncherLogger.d(
            TAG,
            "No contact photo found for id=$resolvedId hasUri=${cleanUri != null} hasPhone=${!phoneNumber.isNullOrBlank()}"
        )
        return null
    }

    private fun decodeDataTablePhotoForContactIds(
        resolver: ContentResolver,
        contactIds: Collection<Long>,
        sizePx: Int,
        iconShape: IconShapeOption
    ): ImageBitmap? {
        if (contactIds.isEmpty()) return null
        val ids = contactIds.filter { it > 0L }.distinct()
        if (ids.isEmpty()) return null
        val placeholders = ids.joinToString(",") { "?" }
        val args = Array(ids.size + 1) { idx ->
            if (idx < ids.size) ids[idx].toString()
            else ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE
        }
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Photo.PHOTO_FILE_ID,
            ContactsContract.CommonDataKinds.Photo.PHOTO
        )
        val fileIds = ArrayList<Long>(2)
        val blobs = ArrayList<ByteArray>(2)
        runQuietly {
            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                "${ContactsContract.Data.CONTACT_ID} IN ($placeholders) AND ${ContactsContract.Data.MIMETYPE} = ?",
                args,
                null
            )?.use { cursor ->
                val fileIdCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Photo.PHOTO_FILE_ID)
                val blobCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Photo.PHOTO)
                while (cursor.moveToNext()) {
                    if (fileIdCol >= 0 && !cursor.isNull(fileIdCol)) {
                        val fid = cursor.getLong(fileIdCol)
                        if (fid > 0L) fileIds.add(fid)
                    }
                    if (blobCol >= 0 && !cursor.isNull(blobCol)) {
                        val b = cursor.getBlob(blobCol)
                        if (b != null && b.isNotEmpty()) blobs.add(b)
                    }
                }
            }
        }
        for (fid in fileIds) {
            val displayUri = ContentUris.withAppendedId(ContactsContract.DisplayPhoto.CONTENT_URI, fid)
            decodeShapedBitmapFromUri(resolver, displayUri, sizePx, iconShape)?.let { return it }
        }
        for (blob in blobs) {
            decodeShapedBitmapFromBytes(blob, sizePx, iconShape)?.let { return it }
        }
        return null
    }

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
                phones = fallbackPhones
            )
        }

        val resolver = context.contentResolver
        val resolvedId = resolveLiveContactId(resolver, contact)
        if (resolvedId <= 0L) {
            return@withContext ContactActionDetails(
                contact = contact,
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

        try {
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
        } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            LauncherLogger.w(TAG, "Failed to load contact action details for id=$resolvedId", err)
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

        val targetPhoneKeys = phones.mapNotNullTo(HashSet()) { normalizePhoneMatchKey(it.number) }
        val siblingIds = findSiblingContactIdsForPhones(
            resolver = resolver,
            excludeContactId = resolvedId,
            phoneNumbers = phones.map { it.number },
            phoneKeys = targetPhoneKeys
        )
        if (siblingIds.isNotEmpty()) {
            val (siblingPhoneKeysById, siblingDynamicRows) = loadSiblingPhoneKeysAndDynamicRows(
                resolver = resolver,
                siblingContactIds = siblingIds
            )
            siblingDynamicRows.forEach { row ->
                if (shouldIncludeSiblingDynamicRow(row, targetPhoneKeys, siblingPhoneKeysById[row.contactId])) {
                    pendingDynamicRows.add(row)
                }
            }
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
                val dedupKey = dynamicActionDedupKey(action)
                if (seenDynamicKeys.add(dedupKey)) {
                    rawDynamicActions.add(action)
                }
            }
        }

        val sortedDynamic = sortDynamicActions(rawDynamicActions)
        ContactActionDetails(
            contact = contact,
            phones = phones,
            emails = emails,
            dynamicActions = sortedDynamic
        )
    }

    suspend fun resolveDynamicActionForDefault(
        context: Context,
        contact: CachedContact,
        packageName: String,
        mimeType: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM
    ): ContactDynamicAction? {
        val pkg = packageName.trim()
        val mime = mimeType.trim()
        if (pkg.isEmpty() || mime.isEmpty()) return null
        val details = loadContactActionDetails(
            context = context,
            contact = contact,
            iconShape = iconShape
        )
        return details.dynamicActions.firstOrNull {
            it.packageName == pkg && it.mimeType.equals(mime, ignoreCase = true)
        } ?: details.dynamicActions.firstOrNull { it.packageName == pkg }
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

    private fun dynamicActionDedupKey(action: ContactDynamicAction): String {
        val phoneKey = extractPhoneMatchKeys(action.detailLabel).firstOrNull()
        val normalizedDetail = phoneKey ?: action.detailLabel.lowercase()
        return "${action.packageName}|${action.mimeType}|$normalizedDetail"
    }

    private fun shouldIncludeSiblingDynamicRow(
        row: PendingDynamicRow,
        targetPhoneKeys: Set<String>,
        siblingPhoneKeys: Set<String>?
    ): Boolean {
        if (targetPhoneKeys.isEmpty()) return false
        val unshared = if (siblingPhoneKeys.isNullOrEmpty()) {
            emptySet()
        } else {
            siblingPhoneKeys - targetPhoneKeys
        }
        if (unshared.isEmpty()) return true

        val rowKeys = HashSet<String>(4)
        rowKeys.addAll(extractPhoneMatchKeys(row.data1))
        rowKeys.addAll(extractPhoneMatchKeys(row.data3))
        if (rowKeys.isEmpty()) return true
        if (rowKeys.any { it in targetPhoneKeys }) return true
        return rowKeys.none { it in unshared }
    }

    private fun findSiblingContactIdsForPhones(
        resolver: ContentResolver,
        excludeContactId: Long,
        phoneNumbers: List<String>,
        phoneKeys: Set<String>
    ): Set<Long> {
        val siblings = LinkedHashSet<Long>()
        val cached = cachedContactIndex
        if (cached != null) {
            phoneKeys.forEach { key ->
                cached.contactIdsByPhoneKey[key]?.forEach { cid ->
                    if (cid > 0L && cid != excludeContactId) {
                        siblings.add(cid)
                    }
                }
            }
        }
        val projection = arrayOf(
            ContactsContract.PhoneLookup.CONTACT_ID,
            ContactsContract.PhoneLookup._ID
        )
        phoneNumbers.forEach { rawNumber ->
            val cleaned = rawNumber.trim()
            if (cleaned.isEmpty()) return@forEach
            val filterUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(cleaned)
            )
            runQuietly {
                resolver.query(filterUri, projection, null, null, null)?.use { cursor ->
                    val cidCol = cursor.getColumnIndex(ContactsContract.PhoneLookup.CONTACT_ID)
                    val idCol = cursor.getColumnIndex(ContactsContract.PhoneLookup._ID)
                    while (cursor.moveToNext()) {
                        val cid = when {
                            cidCol >= 0 -> cursor.getLong(cidCol)
                            idCol >= 0 -> cursor.getLong(idCol)
                            else -> -1L
                        }
                        if (cid > 0L && cid != excludeContactId) {
                            siblings.add(cid)
                        }
                    }
                }
            }
        }
        return siblings
    }

    private fun loadSiblingPhoneKeysAndDynamicRows(
        resolver: ContentResolver,
        siblingContactIds: Set<Long>
    ): Pair<Map<Long, Set<String>>, List<PendingDynamicRow>> {
        if (siblingContactIds.isEmpty()) return emptyMap<Long, Set<String>>() to emptyList()
        val phoneKeysBySibling = HashMap<Long, MutableSet<String>>(siblingContactIds.size)
        val dynamicRows = ArrayList<PendingDynamicRow>()
        val projection = arrayOf(
            ContactsContract.Data._ID,
            ContactsContract.Data.CONTACT_ID,
            ContactsContract.Data.RAW_CONTACT_ID,
            ContactsContract.Data.MIMETYPE,
            ContactsContract.Data.DATA1,
            ContactsContract.Data.DATA3
        )
        siblingContactIds.chunked(200).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            val args = Array(chunk.size + 2) { idx ->
                when {
                    idx < chunk.size -> chunk[idx].toString()
                    idx == chunk.size -> ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                    else -> DYNAMIC_MIME_SQL_PATTERN
                }
            }
            try {
                resolver.query(
                    ContactsContract.Data.CONTENT_URI,
                    projection,
                    "${ContactsContract.Data.CONTACT_ID} IN ($placeholders) AND (${ContactsContract.Data.MIMETYPE} = ? OR ${ContactsContract.Data.MIMETYPE} LIKE ?)",
                    args,
                    null
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndex(ContactsContract.Data._ID)
                    val cidCol = cursor.getColumnIndex(ContactsContract.Data.CONTACT_ID)
                    val rawIdCol = cursor.getColumnIndex(ContactsContract.Data.RAW_CONTACT_ID)
                    val mimeCol = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
                    val d1Col = cursor.getColumnIndex(ContactsContract.Data.DATA1)
                    val d3Col = cursor.getColumnIndex(ContactsContract.Data.DATA3)

                    while (cursor.moveToNext()) {
                        val rowId = if (idCol >= 0) cursor.getLong(idCol) else -1L
                        val cid = if (cidCol >= 0) cursor.getLong(cidCol) else -1L
                        if (rowId <= 0L || cid <= 0L) continue
                        val rawContactId = if (rawIdCol >= 0) cursor.getLong(rawIdCol) else -1L
                        val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol)?.trim().orEmpty() else ""
                        val data1 = if (d1Col >= 0) cursor.getString(d1Col)?.trim().orEmpty() else ""
                        val data3 = if (d3Col >= 0) cursor.getString(d3Col)?.trim().orEmpty() else ""

                        if (mimeType == ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE) {
                            normalizePhoneMatchKey(data1)?.let { key ->
                                phoneKeysBySibling.getOrPut(cid) { HashSet(2) }.add(key)
                            }
                        } else if (isDynamicContactMimeType(mimeType)) {
                            dynamicRows.add(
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
                }
            } catch (err: Throwable) {
                if (err is kotlin.coroutines.cancellation.CancellationException) throw err
                LauncherLogger.w(TAG, "Failed to load sibling contact dynamic actions", err)
            }
        }
        return phoneKeysBySibling to dynamicRows
    }

    private fun loadAccountTypesByRawContactIds(
        resolver: ContentResolver,
        rawContactIds: List<Long>
    ): Map<Long, String> {
        val distinctRawIds = rawContactIds.filter { it > 0L }.distinct()
        if (distinctRawIds.isEmpty()) return emptyMap()
        val result = HashMap<Long, String>(distinctRawIds.size)
        val projection = arrayOf(
            ContactsContract.RawContacts._ID,
            ContactsContract.RawContacts.ACCOUNT_TYPE
        )
        distinctRawIds.chunked(200).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            val args = Array(chunk.size) { idx -> chunk[idx].toString() }
            try {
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
            } catch (err: Throwable) {
                if (err is kotlin.coroutines.cancellation.CancellationException) throw err
                LauncherLogger.d(TAG, "RawContacts account_type lookup unavailable: ${err.message}")
            }
        }
        return result
    }

    private fun loadDynamicActionsForContactIdsInternal(
        context: Context,
        contacts: List<CachedContact>,
        contactIndex: CachedContactIndex,
        iconShape: IconShapeOption
    ): Map<Long, List<ContactDynamicAction>> {
        val targetContacts = contacts.filter { it.contactId > 0L }.distinctBy { it.contactId }
        if (targetContacts.isEmpty()) return emptyMap()
        val resolver = context.contentResolver

        val targetPhoneKeysById = HashMap<Long, Set<String>>(targetContacts.size)
        val siblingTargetsBySourceId = HashMap<Long, MutableSet<Long>>()
        val allQueryIds = LinkedHashSet<Long>(targetContacts.size * 2)

        targetContacts.forEach { target ->
            val cid = target.contactId
            allQueryIds.add(cid)
            val keys = HashSet<String>(4)
            contactIndex.phoneKeysByContactId[cid]?.let { keys.addAll(it) }
            normalizePhoneMatchKey(target.primaryPhone)?.let { keys.add(it) }
            targetPhoneKeysById[cid] = keys
            keys.forEach { key ->
                contactIndex.contactIdsByPhoneKey[key]?.forEach { siblingId ->
                    if (siblingId > 0L && siblingId != cid) {
                        allQueryIds.add(siblingId)
                        siblingTargetsBySourceId.getOrPut(siblingId) { LinkedHashSet(2) }.add(cid)
                    }
                }
            }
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

        allQueryIds.chunked(200).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            val args = Array(chunk.size + 1) { idx ->
                if (idx < chunk.size) chunk[idx].toString() else DYNAMIC_MIME_SQL_PATTERN
            }
            try {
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
            } catch (err: Throwable) {
                if (err is kotlin.coroutines.cancellation.CancellationException) throw err
                LauncherLogger.w(TAG, "Failed to batch-load dynamic contact actions", err)
            }
        }

        if (pendingRows.isEmpty()) return emptyMap()
        val accountTypesByRawId = loadAccountTypesByRawContactIds(
            resolver = resolver,
            rawContactIds = pendingRows.map { it.rawContactId }
        )

        val builtRows = ArrayList<Pair<PendingDynamicRow, ContactDynamicAction>>(pendingRows.size)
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
                builtRows.add(row to action)
            }
        }

        val targetIdSet = targetPhoneKeysById.keys
        val grouped = HashMap<Long, MutableList<ContactDynamicAction>>(targetContacts.size)
        val seenPerContact = HashMap<Long, MutableSet<String>>(targetContacts.size)

        // First pass: attach direct actions so each contact's own rows take precedence
        builtRows.forEach { (row, action) ->
            if (row.contactId in targetIdSet) {
                val dedupSet = seenPerContact.getOrPut(row.contactId) { HashSet() }
                if (dedupSet.add(dynamicActionDedupKey(action))) {
                    grouped.getOrPut(row.contactId) { ArrayList() }.add(action)
                }
            }
        }

        // Second pass: inherit matching actions from sibling contacts sharing a phone number
        builtRows.forEach { (row, action) ->
            val siblingTargets = siblingTargetsBySourceId[row.contactId] ?: return@forEach
            val sourcePhoneKeys = contactIndex.phoneKeysByContactId[row.contactId]
            val dedupKey = dynamicActionDedupKey(action)
            siblingTargets.forEach { targetCid ->
                val targetKeys = targetPhoneKeysById[targetCid].orEmpty()
                if (shouldIncludeSiblingDynamicRow(row, targetKeys, sourcePhoneKeys)) {
                    val dedupSet = seenPerContact.getOrPut(targetCid) { HashSet() }
                    if (dedupSet.add(dedupKey)) {
                        grouped.getOrPut(targetCid) { ArrayList() }.add(action)
                    }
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
            if (pkg.isNullOrBlank() || pkg == context.packageName || !actInfo.exported) return@filter false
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
                actInfo.exported && pkg != context.packageName && pkg.equals(accountType, ignoreCase = true)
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
        val uri = runCatching { Uri.parse(photoUri) }.getOrNull() ?: return null
        return decodeShapedBitmapFromUri(resolver, uri, sizePx, iconShape)
    }

    private fun decodeShapedBitmapFromUri(
        resolver: ContentResolver,
        uri: Uri,
        sizePx: Int,
        iconShape: IconShapeOption
    ): ImageBitmap? {
        val scheme = uri.scheme
        if (scheme != ContentResolver.SCHEME_CONTENT && scheme != ContentResolver.SCHEME_ANDROID_RESOURCE) {
            return null
        }
        val targetDim = sizePx.coerceAtLeast(32)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decodedViaImageDecoder = runCatching {
                val source = ImageDecoder.createSource(resolver, uri)
                val raw = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val minSide = minOf(info.size.width, info.size.height)
                    if (minSide > targetDim * 2) {
                        var sample = 1
                        while ((minSide / (sample * 2)) >= targetDim) {
                            sample *= 2
                        }
                        decoder.setTargetSampleSize(sample)
                    }
                }
                try {
                    shapeSquarePhoto(raw, targetDim, iconShape).asImageBitmap()
                } finally {
                    raw.recycle()
                }
            }.getOrNull()
            if (decodedViaImageDecoder != null) return decodedViaImageDecoder
        }

        val bytes = runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.createInputStream().use { readPhotoBytesBounded(it) }
            }
        }.getOrNull() ?: runCatching {
            resolver.openInputStream(uri)?.use { readPhotoBytesBounded(it) }
        }.getOrNull() ?: return null

        return decodeShapedBitmapFromBytes(bytes, targetDim, iconShape)
    }

    private fun readPhotoBytesBounded(
        stream: java.io.InputStream,
        maxBytes: Int = MAX_CONTACT_PHOTO_BYTES
    ): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun decodeShapedBitmapFromBytes(
        bytes: ByteArray,
        sizePx: Int,
        iconShape: IconShapeOption
    ): ImageBitmap? {
        if (bytes.isEmpty()) return null
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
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
            val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return@runCatching null
            try {
                shapeSquarePhoto(raw, targetDim, iconShape).asImageBitmap()
            } finally {
                raw.recycle()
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
        try {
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
        } catch (t: Throwable) {
            output.recycle()
            throw t
        }
    }

    private const val MAX_CONTACT_PHOTO_BYTES = 8 * 1024 * 1024
}
