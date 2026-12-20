package com.anu.launcher.model

/**
 * Common contract for launcher configuration enums serialized by a stable [storageKey].
 */
interface StorageKeyEnum {
    val storageKey: String
}

internal inline fun <reified T> enumFromStorageKeyOrNull(key: String?): T?
    where T : Enum<T>, T : StorageKeyEnum {
    val trimmed = key?.trim()
    if (trimmed.isNullOrEmpty()) return null
    return enumValues<T>().firstOrNull { it.storageKey.equals(trimmed, ignoreCase = true) }
}

internal inline fun <reified T> enumFromStorageKey(key: String?, fallback: T): T
    where T : Enum<T>, T : StorageKeyEnum =
    enumFromStorageKeyOrNull<T>(key) ?: fallback

internal fun <T> sanitizeEnumOrder(raw: List<T>?, defaultOrder: List<T>): List<T> {
    if (raw.isNullOrEmpty()) return defaultOrder
    val result = LinkedHashSet<T>(defaultOrder.size)
    raw.forEach { result.add(it) }
    defaultOrder.forEach { result.add(it) }
    return result.toList()
}
