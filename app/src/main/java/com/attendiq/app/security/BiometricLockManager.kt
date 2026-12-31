package com.attendiq.app.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Optional privacy lock using AndroidX BiometricPrompt (fingerprint, face, or device credential).
 * Never stores biometric data directly — delegates strictly to Android Keystore / OS prompt.
 */
object BiometricLockManager {

    private const val ALLOWED_AUTH =
        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun canAuthenticate(activity: FragmentActivity): Boolean =
        BiometricManager.from(activity).canAuthenticate(ALLOWED_AUTH) == BiometricManager.BIOMETRIC_SUCCESS

    fun promptUnlock(
        activity: FragmentActivity,
        title: String = "Unlock Bunkify",
        subtitle: String = "Verify identity to view your private attendance & notes",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                onError(errString.toString())
            }
        }
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTH)
            .build()
        BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
    }
}
