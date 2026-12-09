package com.example.minimallauncher.data

import androidx.core.content.FileProvider

/**
 * Dedicated FileProvider subclass for sharing exported debug log files without colliding
 * with any other FileProvider declarations in the manifest.
 */
class DebugLogFileProvider : FileProvider()
