package com.anu.launcher.data

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/**
 * Shared kotlinx.serialization [Json] configurations used across launcher persistence,
 * backup/restore, notification history/snooze stores, and weather API responses.
 */
object LauncherJson {

    @OptIn(ExperimentalSerializationApi::class)
    val codec: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = false
    }

    val pretty: Json = Json(codec) {
        prettyPrint = true
        prettyPrintIndent = "  "
    }
}
