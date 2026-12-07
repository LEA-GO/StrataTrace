package za.co.stratatrace.mobile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import za.co.stratatrace.mobile.notifications.NotificationPermissionPolicy
import za.co.stratatrace.mobile.security.BiometricGateCoordinator
import za.co.stratatrace.mobile.ui.StrataTraceRoot

class MainActivity : AppCompatActivity() {
    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            Log.i(
                TAG,
                if (granted) "Notification permission granted"
                else "Notification permission not granted"
            )
        }

    private val workspaceLocked = mutableStateOf(false)
    private var biometricPromptActive = false
    private var biometricUnlockedThisForeground = false
    private var backgroundAtElapsedRealtime: Long = 0L
    // Do not demand a fresh fingerprint for short-lived external activities,
    // permission dialogs, screen transitions, or language/configuration changes.
    private val relockAfterBackgroundMs = 30_000L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        biometricUnlockedThisForeground = savedInstanceState?.getBoolean(KEY_UNLOCKED) ?: false
        enableEdgeToEdge()
        Log.i(TAG, "MainActivity created")
        requestNotificationPermissionIfNeeded()
        // Security setting must change Android window behaviour, not only DataStore.
        lifecycleScope.launch {
            (application as StrataTraceApplication).container.settingsStore.settings.collect { settings ->
                if (settings.protectScreenshots) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }

        // Snapshot and consume the one-time OAuth callback before Compose can recompose.
        val initialCallback = if (savedInstanceState == null) intent?.data else null
        intent?.data = null
        setContent {
            StrataTraceRoot(
                container = (application as StrataTraceApplication).container,
                initialAuthCallback = initialCallback,
                workspaceLocked = workspaceLocked.value,
                requestUnlock = { promptForUnlock() }
            )
        }
    }


    private fun requestNotificationPermissionIfNeeded() {
        val granted =
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED

        if (
            NotificationPermissionPolicy.shouldRequest(
                sdkInt = Build.VERSION.SDK_INT,
                permissionGranted = granted
            )
        ) {
            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val callbackUri = intent.data
        intent.data = null
        setIntent(intent)

        // This handles the login callback without printing the private code.
        Log.i(
            TAG,
            "Auth callback intent received: scheme=${callbackUri?.scheme}, host=${callbackUri?.host}"
        )

        lifecycleScope.launch {
            (application as StrataTraceApplication)
                .container
                .authCallbackBus
                .emit(callbackUri)
        }
    }

    // This runs when the Android activity changes state.
    override fun onStart() {
        super.onStart()
        Log.d(TAG, "MainActivity onStart")
    }

    override fun onResume() {
        super.onResume()
        val container = (application as StrataTraceApplication).container
        val timedOut = backgroundAtElapsedRealtime != 0L &&
            SystemClock.elapsedRealtime() - backgroundAtElapsedRealtime >= relockAfterBackgroundMs
        if (timedOut) biometricUnlockedThisForeground = false
        backgroundAtElapsedRealtime = 0L
        if (container.repository.hasSession() && !biometricUnlockedThisForeground && !biometricPromptActive) {
            // Hide workspace immediately, before async settings retrieval / prompt can finish.
            workspaceLocked.value = true
            lifecycleScope.launch {
                val settings = container.settingsStore.settings.first()
                if (settings.biometricsEnabled) promptForUnlock(settings.deviceCredentialFallback)
                else {
                    biometricUnlockedThisForeground = true
                    workspaceLocked.value = false
                }
            }
        }
    }

    private fun promptForUnlock(fallbackOverride: Boolean? = null) {
        if (biometricPromptActive) return
        lifecycleScope.launch {
            val container = (application as StrataTraceApplication).container
            val settings = container.settingsStore.settings.first()
            if (!container.repository.hasSession() || !settings.biometricsEnabled) {
                workspaceLocked.value = false
                return@launch
            }
            workspaceLocked.value = true
            biometricPromptActive = true
            BiometricGateCoordinator(this@MainActivity).authenticate(
                fallbackOverride ?: settings.deviceCredentialFallback
            ) { success ->
                biometricPromptActive = false
                biometricUnlockedThisForeground = success
                workspaceLocked.value = !success
            }
        }
    }

    override fun onPause() {
        Log.d(TAG, "MainActivity onPause")
        super.onPause()
    }

    override fun onStop() {
        Log.d(TAG, "MainActivity onStop")
        if (!isChangingConfigurations) {
            backgroundAtElapsedRealtime = SystemClock.elapsedRealtime()
        }
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_UNLOCKED, biometricUnlockedThisForeground)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        Log.d(TAG, "MainActivity onDestroy")
        super.onDestroy()
    }

    companion object {
        private const val TAG = "StrataTraceLifecycle"
        private const val KEY_UNLOCKED = "stratatrace.biometric.unlocked"
    }
}
