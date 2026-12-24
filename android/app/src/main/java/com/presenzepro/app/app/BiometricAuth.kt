package com.presenzepro.app.app

import android.content.Context
import android.content.pm.PackageManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** Sblocco biometrico tramite BiometricPrompt (equivalente di Face ID/Touch ID su iOS). */
object BiometricAuth {
    private const val AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun isAvailable(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    fun biometryName(context: Context): String = when {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_FACE) -> "riconoscimento del volto"
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) -> "impronta digitale"
        else -> "biometria"
    }

    fun authenticate(activity: FragmentActivity, onResult: (Boolean) -> Unit) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onResult(true)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onResult(false)
            }

            override fun onAuthenticationFailed() {
                // Tentativo non riuscito: il prompt resta aperto per riprovare.
            }
        }
        val prompt = BiometricPrompt(activity, executor, callback)
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Sblocca ${AppInfo.NAME}")
            .setSubtitle("Usa ${biometryName(activity)}")
            .setNegativeButtonText("Usa PIN")
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
        try {
            prompt.authenticate(info)
        } catch (_: Exception) {
            onResult(false)
        }
    }
}
