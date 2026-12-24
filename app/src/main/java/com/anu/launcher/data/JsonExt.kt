package com.anu.launcher.data

import com.anu.launcher.model.StorageKeyEnum
import org.json.JSONArray
import org.json.JSONObject

internal fun JSONObject.optBooleanOrNull(key: String): Boolean? =
    if (has(key) && !isNull(key)) optBoolean(key) else null

internal fun JSONObject.optIntOrNull(key: String): Int? =
    if (has(key) && !isNull(key)) optInt(key) else null

internal fun JSONObject.optLongOrNull(key: String): Long? =
    if (has(key) && !isNull(key)) optLong(key) else null

internal fun JSONObject.optDoubleOrNull(key: String): Double? =
    if (has(key) && !isNull(key)) optDouble(key, Double.NaN).takeIf { it.isFinite() } else null

internal fun JSONObject.optStringOrNull(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

internal fun JSONObject.putNonEmptyStrings(key: String, values: Collection<String>, distinct: Boolean = true) {
    if (values.isNotEmpty()) {
        put(key, JSONArray(if (distinct) values.distinct() else values.toList()))
    }
}

internal fun JSONObject.putIfNotNull(key: String, value: Any?) {
    if (value != null) put(key, value)
}

internal fun JSONObject.putIfNotBlank(key: String, value: String?) {
    if (!value.isNullOrBlank()) put(key, value)
}

internal fun JSONObject.putIfTrue(key: String, value: Boolean) {
    if (value) put(key, true)
}

internal fun JSONObject.optStringListOrNull(key: String): List<String>? {
    if (!has(key) || isNull(key)) return null
    val arr = optJSONArray(key) ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.isNotBlank()) add(s)
        }
    }.distinct()
}

internal fun JSONObject.optNonBlankStringList(
    key: String,
    distinct: Boolean = true
): List<String> {
    val arr = optJSONArray(key) ?: return emptyList()
    val list = buildList {
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.isNotBlank()) add(s)
        }
    }
    return if (distinct) list.distinct() else list
}

internal inline fun <T> JSONObject?.optEnumList(key: String, parse: (String) -> T?): List<T> {
    val arr = this?.optJSONArray(key) ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            parse(arr.optString(i))?.let { add(it) }
        }
    }
}

internal inline fun JSONArray?.forEachObject(action: (JSONObject) -> Unit) {
    val arr = this ?: return
    for (i in 0 until arr.length()) {
        arr.optJSONObject(i)?.let(action)
    }
}

internal inline fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T?): List<T> {
    val arr = this ?: return emptyList()
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(transform)?.let(::add)
        }
    }
}

internal inline fun <T> Iterable<T>.toJsonObjectArray(serialize: JSONObject.(T) -> Unit): JSONArray {
    val arr = JSONArray()
    for (item in this) {
        arr.put(JSONObject().apply { serialize(item) })
    }
    return arr
}

// ---------------------------------------------------------------------------
// Zero-reflection declarative bidirectional JSON object codec
// ---------------------------------------------------------------------------

internal interface JsonFieldSpec<T> {
    fun readInto(obj: JSONObject, acc: T): T
    fun writeFrom(obj: JSONObject, value: T)
}

internal class JsonObjectCodec<T>(
    private val defaults: () -> T,
    private val fields: List<JsonFieldSpec<T>>
) {
    fun decode(obj: JSONObject?, seed: T = defaults()): T {
        if (obj == null) return seed
        var cur = seed
        for (i in fields.indices) {
            cur = fields[i].readInto(obj, cur)
        }
        return cur
    }

    fun encode(value: T): JSONObject = JSONObject().apply {
        for (i in fields.indices) {
            fields[i].writeFrom(this, value)
        }
    }
}

internal class JsonCodecBuilder<T> {
    private val specs = mutableListOf<JsonFieldSpec<T>>()

    fun add(spec: JsonFieldSpec<T>) {
        specs.add(spec)
    }

    fun bool(
        key: String,
        get: (T) -> Boolean,
        set: T.(Boolean) -> T,
        omitIfEqual: Boolean? = null
    ) {
        specs.add(object : JsonFieldSpec<T> {
            override fun readInto(obj: JSONObject, acc: T): T =
                if (obj.has(key) && !obj.isNull(key)) acc.set(obj.optBoolean(key, get(acc))) else acc

            override fun writeFrom(obj: JSONObject, value: T) {
                val v = get(value)
                if (omitIfEqual == null || v != omitIfEqual) obj.put(key, v)
            }
        })
    }

    fun int(
        key: String,
        get: (T) -> Int,
        set: T.(Int) -> T,
        min: Int? = null,
        max: Int? = null,
        sanitize: ((Int) -> Int)? = null,
        omitDefault: Int? = null,
        sanitizeOnWrite: Boolean = false
    ) {
        fun clean(raw: Int): Int {
            val s = sanitize?.invoke(raw) ?: raw
            return when {
                min != null && max != null -> s.coerceIn(min, max)
                min != null -> s.coerceAtLeast(min)
                max != null -> s.coerceAtMost(max)
                else -> s
            }
        }
        specs.add(object : JsonFieldSpec<T> {
            override fun readInto(obj: JSONObject, acc: T): T =
                if (obj.has(key) && !obj.isNull(key)) acc.set(clean(obj.optInt(key, get(acc)))) else acc

            override fun writeFrom(obj: JSONObject, value: T) {
                val raw = get(value)
                val out = if (sanitizeOnWrite) clean(raw) else raw
                if (omitDefault == null || out != omitDefault) obj.put(key, out)
            }
        })
    }

    fun nullableInt(
        key: String,
        get: (T) -> Int?,
        set: T.(Int?) -> T,
        sanitize: ((Int) -> Int)? = null
    ) {
        specs.add(object : JsonFieldSpec<T> {
            override fun readInto(obj: JSONObject, acc: T): T {
                val v = obj.optIntOrNull(key) ?: return acc
                return acc.set(sanitize?.invoke(v) ?: v)
            }

            override fun writeFrom(obj: JSONObject, value: T) {
                val v = get(value) ?: return
                obj.put(key, sanitize?.invoke(v) ?: v)
            }
        })
    }

    fun string(
        key: String,
        get: (T) -> String,
        set: T.(String) -> T,
        trim: Boolean = false,
        omitIfBlank: Boolean = false
    ) {
        specs.add(object : JsonFieldSpec<T> {
            override fun readInto(obj: JSONObject, acc: T): T {
                if (!obj.has(key) || obj.isNull(key)) return acc
                val raw = obj.optString(key, get(acc))
                return acc.set(if (trim) raw.trim() else raw)
            }

            override fun writeFrom(obj: JSONObject, value: T) {
                val v = get(value)
                if (!omitIfBlank || v.isNotBlank()) obj.put(key, v)
            }
        })
    }

    fun <E : StorageKeyEnum> enumField(
        key: String,
        get: (T) -> E,
        set: T.(E) -> T,
        parse: (String?) -> E,
        omitDefault: E? = null
    ) {
        specs.add(object : JsonFieldSpec<T> {
            override fun readInto(obj: JSONObject, acc: T): T =
                if (obj.has(key) && !obj.isNull(key)) acc.set(parse(obj.optString(key))) else acc

            override fun writeFrom(obj: JSONObject, value: T) {
                val v = get(value)
                if (omitDefault == null || v != omitDefault) obj.put(key, v.storageKey)
            }
        })
    }

    fun <E : StorageKeyEnum> nullableEnumField(
        key: String,
        get: (T) -> E?,
        set: T.(E?) -> T,
        parse: (String?) -> E?
    ) {
        specs.add(object : JsonFieldSpec<T> {
            override fun readInto(obj: JSONObject, acc: T): T {
                val parsed = obj.optStringOrNull(key)?.let(parse) ?: return acc
                return acc.set(parsed)
            }

            override fun writeFrom(obj: JSONObject, value: T) {
                get(value)?.let { obj.put(key, it.storageKey) }
            }
        })
    }

    fun stringList(
        key: String,
        get: (T) -> List<String>,
        set: T.(List<String>) -> T,
        distinct: Boolean = true,
        omitIfEmpty: Boolean = true
    ) {
        specs.add(object : JsonFieldSpec<T> {
            override fun readInto(obj: JSONObject, acc: T): T =
                if (obj.has(key) && !obj.isNull(key)) acc.set(obj.optNonBlankStringList(key, distinct)) else acc

            override fun writeFrom(obj: JSONObject, value: T) {
                val list = get(value)
                if (!omitIfEmpty || list.isNotEmpty()) {
                    obj.put(key, JSONArray(if (distinct) list.distinct() else list))
                }
            }
        })
    }

    fun custom(
        read: (JSONObject, T) -> T,
        write: (JSONObject, T) -> Unit
    ) {
        specs.add(object : JsonFieldSpec<T> {
            override fun readInto(obj: JSONObject, acc: T): T = read(obj, acc)
            override fun writeFrom(obj: JSONObject, value: T) = write(obj, value)
        })
    }

    fun build(defaults: () -> T): JsonObjectCodec<T> = JsonObjectCodec(defaults, specs.toList())
}

internal inline fun <T> jsonObjectCodec(
    noinline defaults: () -> T,
    block: JsonCodecBuilder<T>.() -> Unit
): JsonObjectCodec<T> = JsonCodecBuilder<T>().apply(block).build(defaults)
