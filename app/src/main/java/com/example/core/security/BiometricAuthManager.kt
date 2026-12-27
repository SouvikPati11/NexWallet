package com.example.core.security

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

sealed interface BiometricAvailability {
    data object Available : BiometricAvailability
    data class Unavailable(val reason: String, val errorCode: Int) : BiometricAvailability
}

sealed interface BiometricAuthResult {
    data object Success : BiometricAuthResult
    data object FailedAttempt : BiometricAuthResult
    data class Cancelled(val message: String) : BiometricAuthResult
    data class Error(val errorCode: Int, val message: String) : BiometricAuthResult
}

interface BiometricStatusProvider {
    fun checkAvailability(): BiometricAvailability
}

/**
 * Production AndroidX BiometricPrompt manager.
 *
 * Security rules:
 * - Never simulates biometric success.
 * - Never exposes private keys or recovery phrases during authentication.
 * - Supports fingerprint/face biometrics plus OS-managed device credential (PIN/pattern/password)
 *   fallback via BiometricManager.
 */
class BiometricAuthManager(
    private val context: Context
) : BiometricStatusProvider {

    companion object {
        fun allowedAuthenticators(): Int {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BIOMETRIC_STRONG or DEVICE_CREDENTIAL
            } else {
                BIOMETRIC_STRONG or BIOMETRIC_WEAK
            }
        }

        fun mapCanAuthenticateResult(resultCode: Int): BiometricAvailability {
            return when (resultCode) {
                BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.Available
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricAvailability.Unavailable(
                    "No biometric sensor detected on this device.",
                    resultCode
                )
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricAvailability.Unavailable(
                    "Biometric hardware is currently unavailable. Try again shortly.",
                    resultCode
                )
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.Unavailable(
                    "No fingerprint or device biometric enrolled. Add one in Android Security settings.",
                    resultCode
                )
                BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricAvailability.Unavailable(
                    "A security update is required before biometrics can be used.",
                    resultCode
                )
                else -> BiometricAvailability.Unavailable(
                    "Biometric authentication is not supported on this device.",
                    resultCode
                )
            }
        }

        fun mapAuthError(errorCode: Int, errString: CharSequence?): BiometricAuthResult {
            val text = errString?.toString().orEmpty()
            return when (errorCode) {
                BiometricPrompt.ERROR_USER_CANCELED,
                BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                BiometricPrompt.ERROR_CANCELED -> BiometricAuthResult.Cancelled(
                    text.ifBlank { "Authentication cancelled." }
                )
                BiometricPrompt.ERROR_LOCKOUT -> BiometricAuthResult.Error(
                    errorCode,
                    "Too many attempts. Biometrics temporarily locked — try again later."
                )
                BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> BiometricAuthResult.Error(
                    errorCode,
                    "Biometrics locked. Unlock your device using your screen lock PIN or password."
                )
                BiometricPrompt.ERROR_NO_BIOMETRICS -> BiometricAuthResult.Error(
                    errorCode,
                    "No biometrics enrolled on this device."
                )
                else -> BiometricAuthResult.Error(
                    errorCode,
                    text.ifBlank { "Authentication failed. Please try again." }
                )
            }
        }
    }

    override fun checkAvailability(): BiometricAvailability {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(allowedAuthenticators())
        return mapCanAuthenticateResult(result)
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Unlock NexWallet",
        subtitle: String = "Verify your identity to access protected wallet screens",
        onResult: (BiometricAuthResult) -> Unit
    ) {
        val availability = checkAvailability()
        if (availability is BiometricAvailability.Unavailable) {
            onResult(BiometricAuthResult.Error(availability.errorCode, availability.reason))
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onResult(BiometricAuthResult.Success)
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onResult(BiometricAuthResult.FailedAttempt)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                onResult(mapAuthError(errorCode, errString))
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            infoBuilder.setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
        } else {
            @Suppress("DEPRECATION")
            infoBuilder.setDeviceCredentialAllowed(true)
        }

        prompt.authenticate(infoBuilder.build())
    }
}
