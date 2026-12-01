package com.aiyu.worth.ui.lock

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aiyu.worth.ui.R

/** What the app root may show (D28). Finance data is composed only for [OPEN]. */
enum class Gate { WELCOME, LOCKED, OPEN }

fun gateFor(onboarded: Boolean, unlocked: Boolean): Gate = when {
    !onboarded -> Gate.WELCOME
    !unlocked -> Gate.LOCKED
    else -> Gate.OPEN
}

/** State of the "prove it is you" button. [deviceSecure] false means the phone has no screen lock to check against. */
class Unlocker(val deviceSecure: Boolean, val error: String?, val run: () -> Unit)

/**
 * Asks for the fingerprint, with the phone's pattern / PIN / password as the fallback. Without a screen lock there is
 * nothing to check, so [Unlocker.run] opens the security settings and [onUnlocked] is never called.
 */
@Composable
fun rememberUnlocker(onUnlocked: () -> Unit): Unlocker {
    val activity = LocalActivity.current as FragmentActivity
    fun secure() = activity.getSystemService(KeyguardManager::class.java).isDeviceSecure
    var deviceSecure by remember { mutableStateOf(secure()) }
    var error by remember { mutableStateOf<String?>(null) }
    val unlocked by rememberUpdatedState(onUnlocked)
    // The user may have added or removed a screen lock in Settings.
    LifecycleResumeEffect(Unit) {
        deviceSecure = secure()
        onPauseOrDispose { }
    }
    return Unlocker(deviceSecure, error) {
        error = null
        if (!secure()) activity.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
        else activity.promptOwner(onSuccess = { unlocked() }, onError = { error = it })
    }
}

private fun FragmentActivity.promptOwner(onSuccess: () -> Unit, onError: (String) -> Unit) {
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            // Closing the prompt is not an error worth showing.
            val dismissed = errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_CANCELED
            if (!dismissed) onError(errString.toString())
        }
    }
    // No negative button: the library forbids one when the screen lock is allowed.
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(getString(R.string.lock_prompt_title))
        .setSubtitle(getString(R.string.lock_prompt_subtitle))
        // API 28-29 do not support strong biometric together with the screen lock.
        .setAllowedAuthenticators((if (Build.VERSION.SDK_INT >= 30) BIOMETRIC_STRONG else BIOMETRIC_WEAK) or DEVICE_CREDENTIAL)
        .setConfirmationRequired(false)
        .build()
    BiometricPrompt(this, ContextCompat.getMainExecutor(this), callback).authenticate(info)
}
