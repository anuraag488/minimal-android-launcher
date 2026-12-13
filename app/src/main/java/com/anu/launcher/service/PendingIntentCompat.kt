package com.anu.launcher.service

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle

internal object PendingIntentCompat {

    fun buildBackgroundStartOptions(): Bundle? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        val options = ActivityOptions.makeBasic()
        val mode = if (Build.VERSION.SDK_INT >= 36) {
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
        } else {
            @Suppress("DEPRECATION")
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
        }
        options.setPendingIntentBackgroundActivityStartMode(mode)
        return options.toBundle()
    }

    fun send(
        pendingIntent: PendingIntent,
        context: Context? = null,
        fillInIntent: Intent? = null
    ) {
        val options = buildBackgroundStartOptions()
        when {
            fillInIntent != null && context != null -> {
                pendingIntent.send(context, 0, fillInIntent, null, null, null, options)
            }
            options != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                pendingIntent.send(options)
            }
            else -> {
                pendingIntent.send()
            }
        }
    }
}
