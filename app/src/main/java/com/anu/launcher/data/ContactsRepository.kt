package com.anu.launcher.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.components.createIconMaskPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ContactsRepository {

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadAllContacts(
        context: Context,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        limit: Int = 300
    ): List<ContactInfo> = withContext(Dispatchers.IO) {
        if (!hasContactsPermission(context) || limit <= 0) {
            return@withContext emptyList()
        }
        queryContactsFromUri(
            context = context,
            uri = ContactsContract.Contacts.CONTENT_URI,
            iconShape = iconShape,
            limit = limit,
            sortOrder = "${ContactsContract.Contacts.STARRED} DESC, ${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"
        )
    }

    suspend fun searchContacts(
        context: Context,
        query: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        limit: Int = 16
    ): List<ContactInfo> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || !hasContactsPermission(context) || limit <= 0) {
            return@withContext emptyList()
        }
        val filterUri = Uri.withAppendedPath(
            ContactsContract.Contacts.CONTENT_FILTER_URI,
            Uri.encode(trimmed)
        )
        queryContactsFromUri(
            context = context,
            uri = filterUri,
            iconShape = iconShape,
            limit = limit,
            sortOrder = "${ContactsContract.Contacts.STARRED} DESC, ${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"
        )
    }

    suspend fun loadContactByUri(
        context: Context,
        contactUri: Uri
    ): CachedContact? = withContext(Dispatchers.IO) {
        if (!hasContactsPermission(context)) return@withContext null
        val rows = queryContactsFromUri(
            context = context,
            uri = contactUri,
            iconShape = IconShapeOption.SYSTEM,
            limit = 1,
            sortOrder = null,
            loadBitmaps = false
        )
        rows.firstOrNull()?.toCachedContact()
    }

    private fun queryContactsFromUri(
        context: Context,
        uri: Uri,
        iconShape: IconShapeOption,
        limit: Int,
        sortOrder: String?,
        loadBitmaps: Boolean = true
    ): List<ContactInfo> {
        val resolver = context.contentResolver
        val projection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
            ContactsContract.Contacts.HAS_PHONE_NUMBER
        )

        val rawMatches = mutableListOf<RawContactRow>()
        val seenLookupKeys = HashSet<String>()

        runCatching {
            resolver.query(uri, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                val lookupCol = cursor.getColumnIndex(ContactsContract.Contacts.LOOKUP_KEY)
                val nameCol = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                val photoCol = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
                val hasPhoneCol = cursor.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER)

                while (cursor.moveToNext() && rawMatches.size < limit) {
                    val contactId = if (idCol >= 0) cursor.getLong(idCol) else -1L
                    val lookupKey = if (lookupCol >= 0) cursor.getString(lookupCol)?.trim().orEmpty() else ""
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                    val photoUri = if (photoCol >= 0) cursor.getString(photoCol)?.takeIf { it.isNotBlank() } else null
                    val hasPhone = if (hasPhoneCol >= 0) cursor.getInt(hasPhoneCol) > 0 else false

                    if (contactId <= 0L || lookupKey.isEmpty() || displayName.isEmpty()) continue
                    if (!seenLookupKeys.add(lookupKey)) continue

                    rawMatches.add(
                        RawContactRow(
                            contactId = contactId,
                            lookupKey = lookupKey,
                            displayName = displayName,
                            photoUri = photoUri,
                            hasPhone = hasPhone
                        )
                    )
                }
            }
        }

        if (rawMatches.isEmpty()) return emptyList()

        // Batch-fetch primary phone numbers in chunks to stay safely below SQLite parameter limits
        val phoneMap = HashMap<Long, String>()
        val idsWithPhones = rawMatches.filter { it.hasPhone }.map { it.contactId }
        val phoneProjection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.IS_PRIMARY
        )
        idsWithPhones.chunked(200).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            val selection = "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} IN ($placeholders)"
            val selectionArgs = chunk.map { it.toString() }.toTypedArray()
            runCatching {
                resolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    phoneProjection,
                    selection,
                    selectionArgs,
                    "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC, ${ContactsContract.CommonDataKinds.Phone.IS_PRIMARY} DESC"
                )?.use { pCursor ->
                    val cidCol = pCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                    val numCol = pCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (pCursor.moveToNext()) {
                        val cid = if (cidCol >= 0) pCursor.getLong(cidCol) else -1L
                        val number = if (numCol >= 0) pCursor.getString(numCol)?.trim().orEmpty() else ""
                        if (cid > 0L && number.isNotEmpty() && cid !in phoneMap) {
                            phoneMap[cid] = number
                        }
                    }
                }
            }
        }

        val iconSizePx = (64 * context.resources.displayMetrics.density).toInt().coerceIn(64, 224)

        return rawMatches.map { row ->
            val photoBmp = if (loadBitmaps) {
                row.photoUri?.let { uriStr ->
                    decodeShapedContactPhoto(context, uriStr, iconSizePx, iconShape)
                }
            } else {
                null
            }
            ContactInfo(
                lookupKey = row.lookupKey,
                contactId = row.contactId,
                displayName = row.displayName,
                primaryPhone = phoneMap[row.contactId],
                photoUri = row.photoUri,
                photo = photoBmp
            )
        }
    }

    suspend fun loadContactPhotos(
        context: Context,
        contacts: Map<String, CachedContact>,
        iconShape: IconShapeOption
    ): Map<String, ImageBitmap?> = withContext(Dispatchers.IO) {
        if (contacts.isEmpty() || !hasContactsPermission(context)) return@withContext emptyMap()
        val iconSizePx = (96 * context.resources.displayMetrics.density).toInt().coerceIn(96, 320)
        contacts.mapValues { (_, cached) ->
            cached.photoUri?.let { uriStr ->
                decodeShapedContactPhoto(context, uriStr, iconSizePx, iconShape)
            }
        }
    }

    private fun decodeShapedContactPhoto(
        context: Context,
        photoUriString: String,
        sizePx: Int,
        iconShape: IconShapeOption
    ): ImageBitmap? {
        return runCatching {
            val uri = Uri.parse(photoUriString)
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@runCatching null

            try {
                val safeSize = sizePx.coerceAtLeast(32)
                val output = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(output)
                val maskPath = createIconMaskPath(iconShape, safeSize.toFloat())
                val save = canvas.save()
                canvas.clipPath(maskPath)

                // Center-crop square from raw contact photo
                val minDim = minOf(raw.width, raw.height).coerceAtLeast(1)
                val srcLeft = (raw.width - minDim) / 2
                val srcTop = (raw.height - minDim) / 2
                val srcRect = Rect(srcLeft, srcTop, srcLeft + minDim, srcTop + minDim)
                val dstRect = Rect(0, 0, safeSize, safeSize)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(raw, srcRect, dstRect, paint)
                canvas.restoreToCount(save)
                output.asImageBitmap()
            } finally {
                raw.recycle()
            }
        }.getOrNull()
    }

    private data class RawContactRow(
        val contactId: Long,
        val lookupKey: String,
        val displayName: String,
        val photoUri: String?,
        val hasPhone: Boolean
    )
}
