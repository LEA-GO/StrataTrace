package za.co.stratatrace.mobile.data.offline

import android.content.Context
import android.util.Log
import androidx.work.*
import com.google.gson.Gson
import retrofit2.HttpException
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import za.co.stratatrace.mobile.StrataTraceApplication
import za.co.stratatrace.mobile.data.remote.dto.CreateObservationRequest

// This runs when the internet is back and sends saved actions to the API.
class SyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val container = (applicationContext as StrataTraceApplication).container
        val store = container.offlineStore
        val gson = Gson()
        if (!inputData.getBoolean("force", false) &&
            container.settingsStore.settings.first().syncBehaviour == "Manual sync") {
            Log.i(TAG, "Manual sync setting active; queued records retained")
            return@withContext Result.success()
        }
        if (container.sessionStore.currentToken().isNullOrBlank()) {
            Log.i(TAG, "Offline sync deferred until authentication")
            return@withContext Result.success()
        }
        var retryNeeded = false
        val currentUser = container.repository.cachedProfile()?.userId.orEmpty()
        if (currentUser.isBlank()) return@withContext Result.success()
        for (op in store.pending(currentUser)) {
            try {
                when (op.type) {
                    OfflineOperationStore.TYPE_OBSERVATION -> {
                        val request = gson.fromJson(op.payloadJson, CreateObservationRequest::class.java)
                        // A 409 means the source case has changed; require explicit user
                        // review rather than silently overwriting an engineer's decision.
                        container.api.createObservation(op.targetId, request)
                    }
                    else -> error("Unsupported queued operation ${op.type}")
                }
                store.remove(op.id)
                Log.i(TAG, "Synchronized offline operation id=${op.id}")
            } catch (e: HttpException) {
                // A client-side conflict or validation error cannot be fixed by re-sending.
                if (e.code() in 400..499) {
                    store.markTerminal(op.id, "HTTP ${e.code()}: requires user review")
                    Log.w(TAG, "Offline operation ${op.id} requires review (HTTP ${e.code()})")
                } else {
                    store.markFailed(op.id, "HTTP ${e.code()}")
                    retryNeeded = true
                }
            } catch (e: IOException) {
                store.markFailed(op.id, e.javaClass.simpleName)
                retryNeeded = true
                Log.w(TAG, "Network unavailable for queued operation id=${op.id}")
            } catch (e: Exception) {
                // Preserve unexpected failures for investigation without endless retries.
                store.markTerminal(op.id, e.javaClass.simpleName)
                Log.e(TAG, "Offline operation ${op.id} requires investigation", e)
            }
        }
        if (retryNeeded) Result.retry() else Result.success()
    }

    companion object {
        private const val TAG = "StrataTraceSync"
        private const val UNIQUE_WORK = "stratatrace-offline-sync"
        fun schedule(context: Context, syncBehaviour: String = "Upload on Wi-Fi and mobile data", force: Boolean = false) {
            if (syncBehaviour == "Manual sync" && !force) return
            val network = if (syncBehaviour == "Upload on Wi-Fi only" && !force)
                NetworkType.UNMETERED else NetworkType.CONNECTED
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setInputData(workDataOf("force" to force))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, java.time.Duration.ofSeconds(15))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK, if (force) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request
            )
        }
    }
}
