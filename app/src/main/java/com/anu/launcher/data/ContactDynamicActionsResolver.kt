package com.anu.launcher.data

import android.content.ComponentName
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.core.runQuietly
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactActionDetails
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.model.ContactDynamicActionKind
import com.anu.launcher.model.ContactEmailEntry
import com.anu.launcher.model.ContactPhoneEntry
import com.anu.launcher.model.IconShapeOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Contact detail lookup (phones, emails) and third-party dynamic MIME action discovery,
 * sibling-contact merging, and launching extracted from [ContactsRepository].
 */
internal object ContactDynamicActionsResolver {

    private const val TAG = "ContactsRepository"
    private const val ACTION_ICON_CACHE_SIZE = 32
    private const val MIME_HANDLER_CACHE_SIZE = 64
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
        val suffix = mimeType.substring(CURSOR_ITEM_PREFIX.length)
        return '.' in suffix && suffix.startsWith("vnd.")
    }

    private data class CachedMimeHandlerBox(
        val handler: ResolvedMimeHandler?
    )

    private val actionAppIconCache = LruCache<String, ImageBitmap>(ACTION_ICON_CACHE_SIZE)
    private val mimeHandlerCache = LruCache<String, CachedMimeHandlerBox>(MIME_HANDLER_CACHE_SIZE)

    fun clearMemoryCaches() {
        mimeHandlerCache.evictAll()
        actionAppIconCache.evictAll()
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

        if (!ContactsRepository.hasContactsPermission(context)) {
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

        val targetPhoneKeys = phones.mapNotNullTo(HashSet()) { ContactsRepository.normalizePhoneMatchKey(it.number) }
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

    fun resolveLiveContactId(resolver: ContentResolver, contact: CachedContact): Long {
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
        val phoneKey = ContactsRepository.extractPhoneMatchKeys(action.detailLabel).firstOrNull()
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
        rowKeys.addAll(ContactsRepository.extractPhoneMatchKeys(row.data1))
        rowKeys.addAll(ContactsRepository.extractPhoneMatchKeys(row.data3))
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
        val cached = ContactsRepository.cachedContactIndex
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
                            ContactsRepository.normalizePhoneMatchKey(data1)?.let { key ->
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

    fun loadDynamicActionsForContactIdsInternal(
        context: Context,
        contacts: List<CachedContact>,
        contactIndex: ContactsRepository.CachedContactIndex,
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
            ContactsRepository.normalizePhoneMatchKey(target.primaryPhone)?.let { keys.add(it) }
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

}
