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

object ContactsRepository {

    private const val TAG = "ContactsRepository"
    private const val PICKER_PHOTO_CACHE_SIZE = 64
    private const val SEARCH_INDEX_TTL_MS = 60_000L

    private val pickerPhotoCache = LruCache<String, ImageBitmap>(PICKER_PHOTO_CACHE_SIZE)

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
    }

    fun clearMemoryCaches() {
        pickerPhotoCache.evictAll()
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

        matched
            .sortedWith(compareBy<Pair<Int, CachedContact>> { it.first }.thenBy { it.second.displayName.lowercase() })
            .take(limit)
            .map { (_, cached) ->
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
                    photo = photo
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
