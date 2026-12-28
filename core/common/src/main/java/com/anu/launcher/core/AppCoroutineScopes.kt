package com.anu.launcher.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Shared application-lifetime coroutine scopes so background persistence and network
 * repositories do not each instantiate independent unmanaged [SupervisorJob] scopes.
 */
object AppCoroutineScopes {
    val io: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
