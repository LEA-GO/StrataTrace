package za.co.stratatrace.mobile.security

import androidx.appcompat.app.AppCompatActivity
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import za.co.stratatrace.mobile.R

// This opens the phone biometric check before the user continues.
class BiometricGateCoordinator(private val activity: AppCompatActivity) {
    fun authenticate(allowDeviceCredential: Boolean, onResult: (Boolean) -> Unit) {
        val authenticators = BiometricPolicy.authenticators(allowDeviceCredential && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        if (BiometricManager.from(activity).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onResult(false); return
        }
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(true)
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onResult(false)
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.biometric_unlock_title))
            .setSubtitle(activity.getString(R.string.biometric_unlock_subtitle))
            .setAllowedAuthenticators(authenticators)
            .apply { if (authenticators == BiometricManager.Authenticators.BIOMETRIC_STRONG) setNegativeButtonText(activity.getString(android.R.string.cancel)) }
            .build()
        prompt.authenticate(info)
    }
}
