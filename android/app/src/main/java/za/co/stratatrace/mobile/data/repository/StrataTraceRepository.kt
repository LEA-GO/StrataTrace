package za.co.stratatrace.mobile.data.repository

import kotlinx.coroutines.flow.first

import android.util.Log
import android.content.Context
import com.google.gson.Gson
import java.io.IOException
import za.co.stratatrace.mobile.data.offline.OfflineOperationStore
import za.co.stratatrace.mobile.data.offline.SyncWorker
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import retrofit2.HttpException
import za.co.stratatrace.mobile.data.local.SessionStore
import za.co.stratatrace.mobile.data.local.SettingsStore
import za.co.stratatrace.mobile.data.remote.StrataTraceApi
import za.co.stratatrace.mobile.data.remote.dto.*
import za.co.stratatrace.mobile.domain.model.*
import za.co.stratatrace.mobile.data.remote.weather.WeatherApi

class ApiRoundTripException(
    val statusCode: Int,
    override val message: String,
    cause: Throwable
) : Exception(message, cause)

class StrataTraceRepository(
    private val api: StrataTraceApi,
    private val weatherApi: WeatherApi,
    private val sessionStore: SessionStore,
    private val settingsStore: SettingsStore,
    private val offlineStore: OfflineOperationStore,
    private val appContext: Context
) {

    private val profilePrefs = appContext.getSharedPreferences("stratatrace_profile", Context.MODE_PRIVATE)

    fun cachedProfile(): UserProfile? = profilePrefs.getString("profile", null)?.let { stored ->
        runCatching { Gson().fromJson(stored, UserProfile::class.java) }.getOrNull()
    }

    private fun saveProfile(profile: UserProfile): UserProfile {
        profilePrefs.edit().putString("profile", Gson().toJson(profile)).apply()
        return profile
    }

    val settings: Flow<UserSettings> = settingsStore.settings

    // -------------------------------------------------------------------------
    // DEVELOPMENT AUTHENTICATION
    // -------------------------------------------------------------------------

    suspend fun developmentLogin(): UserProfile {
        Log.d(API_TAG, "POST development login started")

        val response = api.developmentLogin()
        sessionStore.saveToken(response.accessToken)

        Log.i(API_TAG, "Development authentication completed")
        return saveProfile(response.user.toDomain())
    }

    // -------------------------------------------------------------------------
    // SSO AUTHENTICATION
    // -------------------------------------------------------------------------

    suspend fun exchangeAuthCode(code: String): UserProfile {
        Log.d(API_TAG, "POST SSO exchange started")

        // This sends the login code to the API without logging it.
        val response = api.exchangeAuthCode(
            AuthExchangeRequest(code)
        )

        sessionStore.saveToken(response.accessToken)
        Log.i(API_TAG, "SSO exchange completed")

        return saveProfile(response.user.toDomain())
    }

    suspend fun exchangeFirebaseToken(firebaseIdToken: String): UserProfile {
        require(firebaseIdToken.isNotBlank()) { "Firebase sign-in token is missing." }
        val response = api.exchangeFirebaseToken(za.co.stratatrace.mobile.data.remote.FirebaseExchangeRequest(firebaseIdToken))
        sessionStore.saveToken(response.accessToken)
        return saveProfile(response.user.toDomain())
    }

    fun hasSession(): Boolean {
        val jwt = sessionStore.currentToken() ?: return false
        return runCatching {
            val encoded = jwt.split('.')[1]
            val raw = android.util.Base64.decode(encoded, android.util.Base64.URL_SAFE or
                android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP)
            val exp = JSONObject(String(raw, Charsets.UTF_8)).optLong("exp", 0)
            exp > System.currentTimeMillis() / 1000 + 60
        }.getOrDefault(false)
    }

    fun signOut() {
        sessionStore.clear()
        com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
        profilePrefs.edit().clear().apply()
        Log.i(SESSION_TAG, "User session cleared")
    }

    // -------------------------------------------------------------------------
    // PORTFOLIO
    // -------------------------------------------------------------------------

    suspend fun loadPortfolio(): PortfolioSummary {
        Log.d(API_TAG, "GET portfolio started")
        val portfolio = api.getPortfolio().toDomain()
        Log.i(
            API_TAG,
            "Portfolio loaded: assigned=${portfolio.assignedCount}, urgent=${portfolio.urgentCases.size}"
        )
        return portfolio
    }

    // -------------------------------------------------------------------------
    // STRUCTURES
    // -------------------------------------------------------------------------

    suspend fun createStructure(name: String, code: String, type: String,
        latitude: Double, longitude: Double, address: String): StructureSummary =
        api.createStructure(CreateStructureRequest(name, code, type, latitude, longitude, address)).toDomain()

    suspend fun loadStructures(): List<StructureSummary> {
        Log.d(API_TAG, "GET structures started")
        val structures = api.getStructures().map { it.toDomain() }
        Log.i(API_TAG, "Structures loaded: count=${structures.size}")
        return structures
    }

    suspend fun loadStructure(id: String): StructureDetail {
        Log.d(API_TAG, "GET structure detail started: id=$id")
        val structure = api.getStructure(id).toDomain()
        Log.i(API_TAG, "Structure detail loaded: id=$id")
        return structure
    }

    // -------------------------------------------------------------------------
    // MONITORING CASES
    // -------------------------------------------------------------------------

    suspend fun createCase(
        structureId: String,
        elementId: String,
        title: String,
        category: String,
        severity: String
    ): CreateCaseResponse {

        require(title.isNotBlank()) {
            "Case title is required."
        }

        Log.d(
            API_TAG,
            "POST monitoring case started: structure=$structureId, element=$elementId"
        )

        val response =
            try {
                api.createCase(
                    CreateCaseRequest(
                        structureId = structureId,
                        elementId = elementId,
                        title = title.trim(),
                        defectCategory = category,
                        severity = severity
                    )
                )
            } catch (error: HttpException) {
                throw error.toApiRoundTripException(
                    defaultMessage =
                        "The monitoring case could not be created."
                )
            }

        Log.i(
            API_TAG,
            "Monitoring case created: caseId=${response.caseId}, version=${response.version}"
        )
        return response
    }

    suspend fun loadMonitoringCase(
        caseId: String
    ): MonitoringCaseDetail {
        Log.d(API_TAG, "GET monitoring case started: caseId=$caseId")
        val monitoringCase = api.getMonitoringCase(caseId).toDomain()
        Log.i(
            API_TAG,
            "Monitoring case loaded: caseId=$caseId, version=${monitoringCase.version}"
        )
        return monitoringCase
    }

    private fun HttpException.toApiRoundTripException(
        defaultMessage: String
    ): ApiRoundTripException {
        val body =
            response()
                ?.errorBody()
                ?.string()

        val payload =
            runCatching {
                JSONObject(body.orEmpty())
            }.getOrNull()

        val detail =
            payload
                ?.optString("detail")
                ?.takeIf { it.isNotBlank() }

        val code =
            payload
                ?.optString("code")
                ?.takeIf { it.isNotBlank() }

        val title =
            payload
                ?.optString("title")
                ?.takeIf { it.isNotBlank() }

        val message =
            detail
                ?: when (code) {
                    "ELEMENT_STRUCTURE_MISMATCH" ->
                        "The selected element does not belong to this structure. Refresh the structure and try again."
                    else -> null
                }
                ?: title
                ?: defaultMessage

        return ApiRoundTripException(
            statusCode = code(),
            message = message,
            cause = this
        )
    }

    // -------------------------------------------------------------------------
    // OBSERVATIONS
    // -------------------------------------------------------------------------

    suspend fun createObservation(
        caseId: String,
        request: CreateObservationRequest
    ): CreateObservationResponse {

        require((request.widthMm ?: 0.0) >= 0.0) {
            "Width cannot be negative."
        }

        // This only logs the version and not the user evidence.
        Log.d(
            SYNC_TAG,
            "POST observation started: caseId=$caseId, baseVersion=${request.baseVersion}"
        )

        val response =
            try {
                api.createObservation(
                    caseId,
                    request
                )
            } catch (error: IOException) {
                offlineStore.enqueue(OfflineOperationStore.TYPE_OBSERVATION, caseId, Gson().toJson(request),
                    cachedProfile()?.userId ?: throw IllegalStateException("Please sign in again before saving offline."))
                val syncPreference = settingsStore.settings.first().syncBehaviour
                SyncWorker.schedule(appContext, syncPreference)
                Log.i(SYNC_TAG, "Observation queued for offline synchronization: caseId=$caseId")
                return CreateObservationResponse("offline-${request.operationId}", request.baseVersion, 0.0, "PENDING", listOf("Queued offline; will sync when connected."))
            } catch (error: HttpException) {
                if (error.code() == 409) {
                    throw error
                }

                throw error.toApiRoundTripException(
                    defaultMessage =
                        "The observation could not be saved."
                )
            }

        Log.i(
            SYNC_TAG,
            "Observation saved: caseId=$caseId, caseVersion=${response.caseVersion}, risk=${response.riskTier}"
        )
        return response
    }

    // -------------------------------------------------------------------------
    // ANALYSIS
    // -------------------------------------------------------------------------

    suspend fun loadAnalysis(
        caseId: String
    ): AnalysisResult {
        Log.d(API_TAG, "GET analysis started: caseId=$caseId")
        val analysis = api.getAnalysis(caseId).toDomain()
        Log.i(API_TAG, "Analysis loaded: caseId=$caseId, risk=${analysis.riskTier}")
        return analysis
    }

    // -------------------------------------------------------------------------
    // ENGINEER REVIEW
    // -------------------------------------------------------------------------

    suspend fun submitReview(
        caseId: String,
        decision: String,
        comments: String?,
        dueAt: String?
    ): SubmittedReview {
        // This does not put review comments in Logcat.
        Log.d(
            API_TAG,
            "POST review started: caseId=$caseId, decision=$decision"
        )

        val response = try {
            val httpResponse = api.createReview(
                ReviewRequest(
                    caseId = caseId,
                    decision = decision.trim(),
                    comments = comments?.trim(),
                    dueAt = dueAt
                )
            )

            if (!httpResponse.isSuccessful) {
                throw HttpException(httpResponse)
            }

            httpResponse.body()
                ?: throw ApiRoundTripException(
                    statusCode = httpResponse.code(),
                    message = "The review API returned an empty response.",
                    cause = IllegalStateException("Review response body was empty.")
                )
        } catch (error: HttpException) {
            throw error.toApiRoundTripException(
                defaultMessage = "The engineer review could not be submitted."
            )
        }

        if (response.caseId != caseId) {
            throw ApiRoundTripException(
                statusCode = 200,
                message = "The review response did not match the monitoring case.",
                cause = IllegalStateException("Review response case ID did not match the request.")
            )
        }

        if (!response.decision.equals(decision.trim(), ignoreCase = true)) {
            throw ApiRoundTripException(
                statusCode = 200,
                message = "The review response did not confirm the submitted decision.",
                cause = IllegalStateException("Review response decision did not match the request.")
            )
        }

        Log.i(
            API_TAG,
            "Review submitted: caseId=$caseId, decision=${response.decision}, caseVersion=${response.caseVersion}"
        )
        return response.toDomain()
    }

    suspend fun registerPushToken(token: String) {
        require(token.isNotBlank()) { "Push token cannot be blank." }
        api.registerPushToken(PushTokenRequest(token.trim()))
        Log.i(API_TAG, "Push notification device registration completed")
    }

    fun pendingOfflineOperations(): Int = offlineStore.count(cachedProfile()?.userId.orEmpty())

    // -------------------------------------------------------------------------
    // SETTINGS
    // -------------------------------------------------------------------------

    suspend fun saveSettings(
        settings: UserSettings
    ) {
        settingsStore.save(settings)
        Log.i(
            SETTINGS_TAG,
            "Settings persisted: language=${settings.language}, uploadQuality=${settings.uploadQuality}, sync=${settings.syncBehaviour}"
        )
    }

    // -------------------------------------------------------------------------
    // DTO → DOMAIN MAPPERS
    // -------------------------------------------------------------------------

    private fun UserDto.toDomain() =
        UserProfile(
            userId = userId,
            displayName = displayName,
            email = email,
            role = role,
            organisationName = organisationName
        )

    private fun ReviewResponse.toDomain() =
        SubmittedReview(
            reviewId = reviewId,
            caseId = caseId,
            decision = decision,
            caseStatus = caseStatus,
            caseVersion = caseVersion,
            reviewedAt = reviewedAt
        )

    private fun CaseDto.toDomain() =
        CaseSummary(
            caseId = caseId,
            caseCode = caseCode,
            title = title,
            structureName = structureName,
            riskTier = riskTier,
            subtitle = subtitle
        )

    private fun MonitoringCaseDetailDto.toDomain() =
        MonitoringCaseDetail(
            summary =
                CaseSummary(
                    caseId = caseId,
                    caseCode = caseCode,
                    title = title,
                    structureName = structureName,
                    riskTier = riskTier,
                    subtitle = subtitle
                ),
            version = version
        )

    private fun PortfolioDto.toDomain() =
        PortfolioSummary(
            assignedCount = assignedCount,
            highRiskCount = highRiskCount,
            syncPendingCount = syncPendingCount,
            urgentCases = urgentCases.map {
                it.toDomain()
            }
        )

    private fun StructureDto.toDomain() =
        StructureSummary(
            structureId = structureId,
            assetCode = assetCode,
            name = name,
            type = type,
            latitude = latitude,
            longitude = longitude,
            openCases = openCases,
            riskTier = riskTier
        )

    private fun ElementDto.toDomain() =
        ElementSummary(
            elementId = elementId,
            label = label,
            type = type,
            subtitle = subtitle,
            highlighted = highlighted
        )

    private fun StructureDetailDto.toDomain() =
        StructureDetail(
            structureId = structureId,
            assetCode = assetCode,
            name = name,
            type = type,
            latitude = latitude,
            longitude = longitude,
            lastInspection = lastInspection,
            openCases = openCases,
            elements = elements.map {
                it.toDomain()
            },
            cases = cases.map {
                it.toDomain()
            }
        )

    private fun AnalysisDto.toDomain() =
        AnalysisResult(
            caseId = caseId,
            currentWidthMm = currentWidthMm,
            growthRateMmPerDay = growthRateMmPerDay,
            riskTier = riskTier,
            contributingRules = contributingRules,
            warnings = warnings,
            points = points.map {
                TrendPoint(
                    label = it.label,
                    widthMm = it.widthMm
                )
            }
        )

    private companion object {
        const val API_TAG = "StrataTraceApi"
        const val SYNC_TAG = "StrataTraceSync"
        const val SESSION_TAG = "StrataTraceSession"
        const val SETTINGS_TAG = "StrataTraceSettings"
    }

    //Weather

    suspend fun getCurrentWeather(
        latitude: Double,
        longitude: Double
    ): CurrentWeather {

        val response =
            weatherApi.getCurrentWeather(
                latitude = latitude,
                longitude = longitude
            )

        val current = response.current
            ?: throw IllegalStateException(
                "Weather service returned no current conditions."
            )

        return CurrentWeather(
            temperatureC = current.temperatureC,
            apparentTemperatureC =
                current.apparentTemperatureC,
            relativeHumidity =
                current.relativeHumidity,
            windSpeedKmh =
                current.windSpeedKmh,
            weatherCode =
                current.weatherCode,
            observedAt =
                current.time
        )
    }
}
