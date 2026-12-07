package za.co.stratatrace.mobile.security

import androidx.biometric.BiometricManager

object BiometricPolicy {
    fun authenticators(allowDeviceCredential: Boolean): Int =
        if (allowDeviceCredential) BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        else BiometricManager.Authenticators.BIOMETRIC_STRONG
}
