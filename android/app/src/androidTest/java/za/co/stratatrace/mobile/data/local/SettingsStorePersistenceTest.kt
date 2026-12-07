package za.co.stratatrace.mobile.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsStorePersistenceTest {

    @Test
    fun savedSettings_surviveStoreRecreation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val firstStore = SettingsStore(context)
        val original = firstStore.settings.first()

        val expected = original.copy(
            language = "zu",
            uploadQuality = "High",
            syncBehaviour = "Upload on Wi-Fi only",
            biometricsEnabled = true,
            deviceCredentialFallback = false,
            protectScreenshots = true,
            criticalRiskNotifications = false,
            reviewNotifications = false,
            syncNotifications = false
        )

        try {
            firstStore.save(expected)

            // A fresh SettingsStore represents the settings layer being recreated
            // after leaving the screen or relaunching the app.
            val reopenedStore = SettingsStore(context)
            val restored = reopenedStore.settings.first()

            assertEquals(expected.language, restored.language)
            assertEquals(expected.uploadQuality, restored.uploadQuality)
            assertEquals(expected.syncBehaviour, restored.syncBehaviour)
            assertEquals(expected.biometricsEnabled, restored.biometricsEnabled)
            assertEquals(
                expected.deviceCredentialFallback,
                restored.deviceCredentialFallback
            )
            assertEquals(expected.protectScreenshots, restored.protectScreenshots)
            assertEquals(
                expected.criticalRiskNotifications,
                restored.criticalRiskNotifications
            )
            assertEquals(expected.reviewNotifications, restored.reviewNotifications)
            assertEquals(expected.syncNotifications, restored.syncNotifications)
        } finally {
            // Leave the emulator in the same settings state it had before the test.
            firstStore.save(original)
        }
    }
}
