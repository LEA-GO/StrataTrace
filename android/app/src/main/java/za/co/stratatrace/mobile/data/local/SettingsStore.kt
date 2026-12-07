package za.co.stratatrace.mobile.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import za.co.stratatrace.mobile.domain.model.UserSettings

private val Context.dataStore by preferencesDataStore(name = "stratatrace_settings")

class SettingsStore(private val context: Context) {

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            biometricsEnabled = prefs[KEY_BIOMETRICS] ?: false,
            deviceCredentialFallback = prefs[KEY_DEVICE_FALLBACK] ?: true,
            protectScreenshots = prefs[KEY_PROTECT_SCREENSHOTS] ?: false,
            language = normalizeLanguage(prefs[KEY_LANGUAGE]),
            uploadQuality = prefs[KEY_UPLOAD_QUALITY] ?: "Balanced",
            syncBehaviour = prefs[KEY_SYNC] ?: "Upload on Wi-Fi and mobile data",
            criticalRiskNotifications = prefs[KEY_CRITICAL] ?: true,
            reviewNotifications = prefs[KEY_REVIEWS] ?: true,
            syncNotifications = prefs[KEY_SYNC_ALERTS] ?: true
        )
    }

    suspend fun save(value: UserSettings) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BIOMETRICS] = value.biometricsEnabled
            prefs[KEY_DEVICE_FALLBACK] = value.deviceCredentialFallback
            prefs[KEY_PROTECT_SCREENSHOTS] = value.protectScreenshots
            prefs[KEY_LANGUAGE] = value.language
            prefs[KEY_UPLOAD_QUALITY] = value.uploadQuality
            prefs[KEY_SYNC] = value.syncBehaviour
            prefs[KEY_CRITICAL] = value.criticalRiskNotifications
            prefs[KEY_REVIEWS] = value.reviewNotifications
            prefs[KEY_SYNC_ALERTS] = value.syncNotifications
        }
    }

    private companion object {
        fun normalizeLanguage(value: String?): String = when (value) {
            "zu", "isiZulu" -> "zu"
            "af", "Afrikaans" -> "af"
            else -> "en"
        }

        val KEY_BIOMETRICS = booleanPreferencesKey("biometrics")
        val KEY_DEVICE_FALLBACK = booleanPreferencesKey("device_fallback")
        val KEY_PROTECT_SCREENSHOTS = booleanPreferencesKey("protect_screenshots")
        val KEY_LANGUAGE = stringPreferencesKey("language")
        val KEY_UPLOAD_QUALITY = stringPreferencesKey("upload_quality")
        val KEY_SYNC = stringPreferencesKey("sync_behaviour")
        val KEY_CRITICAL = booleanPreferencesKey("notification_critical")
        val KEY_REVIEWS = booleanPreferencesKey("notification_reviews")
        val KEY_SYNC_ALERTS = booleanPreferencesKey("notification_sync")
    }
}
