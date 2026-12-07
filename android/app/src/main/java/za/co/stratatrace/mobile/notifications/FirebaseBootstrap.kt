package za.co.stratatrace.mobile.notifications

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import za.co.stratatrace.mobile.BuildConfig

data class FirebaseRuntimeConfig(
    val applicationId: String,
    val apiKey: String,
    val projectId: String,
    val senderId: String
) {
    fun isComplete(): Boolean =
        applicationId.isNotBlank() &&
            apiKey.isNotBlank() &&
            projectId.isNotBlank() &&
            senderId.isNotBlank()
}

object FirebaseBootstrap {
    private const val TAG = "StrataTracePush"

    fun initialize(context: Context): Boolean {
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            return true
        }

        // Prefer generated resources from app/google-services.json (variant-aware).
        if (FirebaseApp.initializeApp(context) != null) {
            return true
        }

        val config = FirebaseRuntimeConfig(
            applicationId = BuildConfig.FIREBASE_APPLICATION_ID,
            apiKey = BuildConfig.FIREBASE_API_KEY,
            projectId = BuildConfig.FIREBASE_PROJECT_ID,
            senderId = BuildConfig.FIREBASE_SENDER_ID
        )

        if (!config.isComplete()) {
            Log.w(
                TAG,
                "Firebase messaging is not configured for this build"
            )
            return false
        }

        val options =
            FirebaseOptions.Builder()
                .setApplicationId(config.applicationId)
                .setApiKey(config.apiKey)
                .setProjectId(config.projectId)
                .setGcmSenderId(config.senderId)
                .build()

        return FirebaseApp.initializeApp(
            context,
            options
        ) != null
    }
}
