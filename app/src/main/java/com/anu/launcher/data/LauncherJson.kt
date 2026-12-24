package com.anu.launcher.data

import kotlinx.serialization.json.Json

internal val LauncherJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    encodeDefaults = false
    classDiscriminator = "kind"
}

internal val LauncherPrettyJson: Json = Json(LauncherJson) {
    prettyPrint = true
}
