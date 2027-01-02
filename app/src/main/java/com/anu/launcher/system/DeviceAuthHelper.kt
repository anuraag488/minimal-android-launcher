package com.anu.launcher.system

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.data.AppLockSessionStore

/**
 * Coordinates framework BiometricPrompt (API 29+) and KeyguardManager device-credential fallback
 * authentication for App Lock and Hidden Vault without adding external Gradle dependencies.
 */
internal class DeviceAuthHelper(
    private val activity: Activity,
    private val launchCredentialIntent: (Intent) -> Unit,
    private val onShowToast: (String) -> Unit
) {
    private var pendingDeviceAuthOnSuccess: (() -> Unit)? = null
    private var activeBiometricCancelSignal: CancellationSignal? = null

    fun onDeviceCredentialResult(resultCode: Int) {
        val pending = pendingDeviceAuthOnSuccess
        pendingDeviceAuthOnSuccess = null
        if (resultCode == Activity.RESULT_OK) {
            pending?.invoke()
        }
    }

    fun cancelAndClear() {
        activeBiometricCancelSignal?.cancel()
        activeBiometricCancelSignal = null
        pendingDeviceAuthOnSuccess = null
    }

    fun authenticate(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit
    ) {
        if (activity.isDestroyed || activity.isFinishing) return
        if (!AppLockSessionStore.isDeviceSecure(activity)) {
            onSuccess()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val launchedPrompt = runCatching {
                activeBiometricCancelSignal?.cancel()
                val signal = CancellationSignal()
                activeBiometricCancelSignal = signal
                val builder = BiometricPrompt.Builder(activity)
                    .setTitle(title)
                    .setSubtitle(subtitle)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                }
                val prompt = builder.build()
                prompt.authenticate(
                    signal,
                    ContextCompat.getMainExecutor(activity),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                            if (activeBiometricCancelSignal === signal) {
                                activeBiometricCancelSignal = null
                            }
                            if (!activity.isDestroyed && !activity.isFinishing) {
                                onSuccess()
                            }
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                            if (activeBiometricCancelSignal === signal) {
                                activeBiometricCancelSignal = null
                            }
                            if (
                                errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT ||
                                errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS ||
                                errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE
                            ) {
                                launchDeviceCredentialFallback(title, subtitle, onSuccess)
                            }
                        }
                    }
                )
                true
            }.onFailure { err ->
                activeBiometricCancelSignal = null
                LauncherLogger.w(TAG, "BiometricPrompt unavailable; falling back to device credential", err)
            }.getOrDefault(false)
            if (launchedPrompt) return
        }
        launchDeviceCredentialFallback(title, subtitle, onSuccess)
    }

    private fun launchDeviceCredentialFallback(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit
    ) {
        val km = activity.getSystemService(KeyguardManager::class.java)
        if (km == null || !km.isDeviceSecure) {
            onSuccess()
            return
        }
        @Suppress("DEPRECATION")
        val confirmIntent = runCatching { km.createConfirmDeviceCredentialIntent(title, subtitle) }.getOrNull()
        if (confirmIntent == null) {
            onShowToast("Unable to verify device lock")
            return
        }
        pendingDeviceAuthOnSuccess = onSuccess
        try {
            launchCredentialIntent(confirmIntent)
        } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            pendingDeviceAuthOnSuccess = null
            LauncherLogger.e(TAG, "Failed to launch device credential prompt", err)
            onShowToast("Unable to verify device lock")
        }
    }

    companion object {
        private const val TAG = "DeviceAuthHelper"
    }
}
