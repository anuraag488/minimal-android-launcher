package com.anu.launcher.data
import com.anu.launcher.core.LauncherLogger

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.LauncherUserInfo
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import com.anu.launcher.model.AppProfileType
import com.anu.launcher.model.DeviceProfileInfo

object UserProfileRepository {

    private const val TAG = "UserProfileRepository"

    fun resolveUserHandle(context: Context, userSerialNumber: Long): UserHandle {
        if (userSerialNumber < 0L) return Process.myUserHandle()
        val um = context.applicationContext.getSystemService(UserManager::class.java)
            ?: return Process.myUserHandle()
        return runCatching { um.getUserForSerialNumber(userSerialNumber) }
            .getOrNull() ?: Process.myUserHandle()
    }

    fun resolveProfileSerialNumber(context: Context, userHandle: UserHandle): Long {
        if (userHandle == Process.myUserHandle()) return -1L
        val um = context.applicationContext.getSystemService(UserManager::class.java) ?: return -1L
        return runCatching { um.getSerialNumberForUser(userHandle) }.getOrDefault(-1L)
    }

    fun classifyProfile(
        launcherApps: LauncherApps?,
        userHandle: UserHandle
    ): Pair<AppProfileType, Boolean> {
        if (userHandle == Process.myUserHandle()) {
            return AppProfileType.PERSONAL to false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && launcherApps != null) {
            val info = runCatching { launcherApps.getLauncherUserInfo(userHandle) }.getOrNull()
            if (info != null) {
                val type = when (info.userType) {
                    UserManager.USER_TYPE_PROFILE_PRIVATE -> AppProfileType.PRIVATE
                    UserManager.USER_TYPE_PROFILE_MANAGED -> AppProfileType.WORK
                    UserManager.USER_TYPE_PROFILE_CLONE -> AppProfileType.CLONE
                    else -> AppProfileType.WORK
                }
                val entryHidden = if (Build.VERSION.SDK_INT >= 36 && type == AppProfileType.PRIVATE) {
                    runCatching {
                        info.userConfig.getBoolean(LauncherUserInfo.PRIVATE_SPACE_ENTRYPOINT_HIDDEN, false)
                    }.getOrDefault(false)
                } else {
                    false
                }
                return type to entryHidden
            }
        }
        return AppProfileType.WORK to false
    }

    fun loadProfiles(context: Context): List<DeviceProfileInfo> {
        val appCtx = context.applicationContext
        val launcherApps = appCtx.getSystemService(LauncherApps::class.java)
        val um = appCtx.getSystemService(UserManager::class.java)
        val handles = runCatching { launcherApps?.profiles }.getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(Process.myUserHandle())

        return handles.map { handle ->
            val serial = runCatching { um?.getSerialNumberForUser(handle) }.getOrNull() ?: -1L
            val (type, entryHidden) = classifyProfile(launcherApps, handle)
            val quiet = if (type == AppProfileType.PERSONAL || um == null) {
                false
            } else {
                runCatching { um.isQuietModeEnabled(handle) }.getOrDefault(false)
            }
            DeviceProfileInfo(
                serialNumber = serial,
                type = type,
                isQuietMode = quiet,
                isEntryPointHidden = entryHidden
            )
        }
    }

    fun requestQuietMode(
        context: Context,
        userSerialNumber: Long,
        enableQuietMode: Boolean
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val appCtx = context.applicationContext
        val um = appCtx.getSystemService(UserManager::class.java) ?: return false
        val handle = resolveUserHandle(appCtx, userSerialNumber)
        if (handle == Process.myUserHandle()) return false
        return runCatching {
            um.requestQuietModeEnabled(enableQuietMode, handle)
        }.onFailure { err ->
            LauncherLogger.w(TAG, "requestQuietModeEnabled($enableQuietMode) failed for serial=$userSerialNumber", err)
        }.getOrDefault(false)
    }

    fun openPrivateSpaceSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent("android.settings.PRIVATE_SPACE_SETTINGS"),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) {
                return true
            }
        }
        return false
    }
}
