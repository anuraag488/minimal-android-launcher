package com.anu.launcher.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.core.createIconMaskPath
import com.anu.launcher.core.runQuietly
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.IconShapeOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.atomic.AtomicInteger

/**
 * Contact photo decoding, URI/data-table fallback resolution, icon-shape masking, and LRU caching
 * extracted from [ContactsRepository].
 */
internal object ContactPhotoLoader {

    private const val TAG = "ContactsRepository"
    private const val PICKER_PHOTO_CACHE_KB = 3 * 1024
    private const val MAX_CONTACT_PHOTO_BYTES = 8 * 1024 * 1024

    private class CachedPhotoBox(
        val bitmap: ImageBitmap?
    )

    private val pickerPhotoCache = object : LruCache<String, CachedPhotoBox>(PICKER_PHOTO_CACHE_KB) {
        override fun sizeOf(key: String, value: CachedPhotoBox): Int {
            val bmp = value.bitmap ?: return 1
            return ((bmp.width.toLong() * bmp.height.toLong() * 4L) / 1024L).toInt().coerceAtLeast(1)
        }
    }

    fun clearMemoryCaches() {
        pickerPhotoCache.evictAll()
    }

    fun pickerPhotoSizePx(context: Context): Int =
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
        if (!ContactsRepository.hasContactsPermission(context)) return@withContext null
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

    suspend fun loadContactPhotos(
        context: Context,
        contacts: Map<String, CachedContact>,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM
    ): Map<String, ImageBitmap?> = withContext(Dispatchers.IO) {
        if (contacts.isEmpty() || !ContactsRepository.hasContactsPermission(context)) return@withContext emptyMap()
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

    fun loadBestContactPhoto(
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
            ?: if (resolvedId > 0L) ContactsRepository.loadPrimaryPhoneForContactId(resolver, resolvedId) else null
        if (!phoneNumber.isNullOrBlank()) {
            val siblingIds = LinkedHashSet<Long>()
            val siblingPhotoUris = LinkedHashSet<String>()

            val phoneKey = ContactsRepository.normalizePhoneMatchKey(phoneNumber)
            if (phoneKey != null) {
                ContactsRepository.cachedContactIndex?.contactIdsByPhoneKey?.get(phoneKey)?.forEach { cid ->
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

}
