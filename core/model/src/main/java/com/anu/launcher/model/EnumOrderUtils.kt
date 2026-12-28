package com.anu.launcher.model

internal fun <T> sanitizeEnumOrder(raw: List<T>?, defaultOrder: List<T>): List<T> {
    if (raw.isNullOrEmpty()) return defaultOrder
    val result = LinkedHashSet<T>(defaultOrder.size)
    raw.forEach { result.add(it) }
    defaultOrder.forEach { result.add(it) }
    return result.toList()
}
