package com.anu.launcher.data

import kotlinx.serialization.json.Json

val LauncherJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    encodeDefaults = false
    classDiscriminator = "kind"
}

val LauncherPrettyJson: Json = Json(LauncherJson) {
    prettyPrint = true
}
