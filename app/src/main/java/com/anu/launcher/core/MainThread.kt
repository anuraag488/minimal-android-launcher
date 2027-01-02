package com.anu.launcher.core

import android.os.Handler
import android.os.Looper

val SharedMainHandler: Handler by lazy {
    Handler(Looper.getMainLooper())
}
