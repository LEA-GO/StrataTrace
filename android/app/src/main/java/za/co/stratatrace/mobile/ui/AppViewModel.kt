package za.co.stratatrace.mobile.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import za.co.stratatrace.mobile.data.remote.dto.CreateObservationRequest
import za.co.stratatrace.mobile.data.repository.ApiRoundTripException
import za.co.stratatrace.mobile.data.repository.StrataTraceRepository
import za.co.stratatrace.mobile.domain.model.*
import java.io.IOException
import java.util.UUID
import org.json.JSONObject
import retrofit2.HttpException

data class AppUiState(
    val loading: Boolean = false,
    val authenticationRequired: Boolean = false,
    val errorMessage: String? = null,
    val user: UserProfile? = null,

    val portfolio: PortfolioSummary = PortfolioSummary(),
    val structures: List<StructureSummary> = emptyList(),

    val structureDetail: StructureDetail? = null,
    val weather: CurrentWeather? = null,
    val weatherLoading: Boolean = false,
    val weatherError: String? = null,
    val activeCase: CaseSummary? = null,
    val analysisState: AnalysisUiState = AnalysisUiState(),
    val settings: UserSettings = UserSettings(),
    val settingsLoaded: Boolean = false,

    val caseCreationInProgress: Boolean = false,
    val caseCreationError: String? = null,

    val observationSaveInProgress: Boolean = false,
    val observationSaveError: String? = null,

    val submittedReview: SubmittedReview? = null,

    val activeCaseId: String = "",
    val lastObservationId: String = "",
    // Case the last saved observation belongs to, so evidence is never attached across cases.
    val lastObservationCaseId: String = "",

    val caseVersions: Map<String, Long> = emptyMap(),

    val snackbar: String? = null
) {
    val analysis: AnalysisResult
        get() =
            analysisState.result
                ?: AnalysisResult(caseId = activeCaseId)
}

class AppViewModel(
    private val repository: StrataTraceRepository
) : ViewModel() {

    private val _state =
        MutableStateFlow(AppUiState(user = if (repository.hasSession()) repository.cachedProfile() else null))

    val state: StateFlow<AppUiState> =
        _state.asStateFlow()

    private var lastRetryAction: (() -> Unit)? = null
    private var lastRetryOperation: String? = null

    init {
        Log.i(TAG, "ViewModel initialized; existingSession=${repository.hasSession()}")

        viewModelScope.launch {
            repository.settings.collect { settings ->
                _state.update {
                    it.copy(
                        settings = settings,
                        settingsLoaded = true
                    )
                }
            }
        }

        // Do not call protected endpoints while the splash/welcome flow is still
        // active. A token restored from a previous install/session may have
        // expired on the hosted API. Protected data is refreshed only after a
        // successful authentication exchange or an explicit authenticated action.
        if (repository.hasSession()) {
            Log.d(TAG, "Stored session detected; waiting for authenticated re-entry")
        } else {
            Log.d(TAG, "No existing session; awaiting sign-in")
        }
    }

    // -------------------------------------------------------------------------
    // UI STATE
    // -------------------------------------------------------------------------

    fun consumeSnackbar() {
        _state.update {
            it.copy(
                snackbar = null
            )
        }
    }

    fun dismissError() {
        _state.update {
            it.copy(
                errorMessage = null
            )
        }
    }

    fun dismissCaseCreationError() {
        _state.update {
            it.copy(
                caseCreationError = null
            )
        }
    }

    fun dismissObservationSaveError() {
        _state.update {
            it.copy(
                observationSaveError = null
            )
        }
    }

    fun canRetryLastOperation(): Boolean = lastRetryAction != null

    fun retryLastOperation() {
        val retry = lastRetryAction
        if (retry == null) {
            Log.d(API_TAG, "Retry requested with no recoverable operation")
            return
        }

        Log.i(
            API_TAG,
            "Retrying operation=${lastRetryOperation ?: "unknown"}"
        )

        _state.update {
            it.copy(
                errorMessage = null
            )
        }

        retry()
    }

    // Store only an executable retry closure and a non-sensitive operation label.
    // Request bodies, auth codes and user-entered notes are not written to Logcat.
    private fun rememberRetry(
        operation: String,
        action: () -> Unit
    ) {
        lastRetryOperation = operation
        lastRetryAction = action
    }

    // -------------------------------------------------------------------------
    // AUTHENTICATION CALLBACK
    // -------------------------------------------------------------------------

    fun handleAuthUri(
        uri: Uri?,
        onSignedIn: () -> Unit = {}
    ) {
        val code =
            uri
                ?.takeIf {
                    it.scheme == "stratatrace" &&
                            it.host == "auth"
                }
                ?.getQueryParameter("code")

        if (code.isNullOrBlank()) {
            Log.w(
                TAG,
                "Ignored auth callback without a valid authorization code"
            )
            if (!repository.hasSession()) {
                _state.update { it.copy(errorMessage = "The sign-in response was invalid. Please try signing in again.") }
            }
            return
        }

        Log.i(TAG, "Valid auth callback received")
        exchangeAuthCode(code, onSignedIn)
    }

    // -------------------------------------------------------------------------
    // STANDARD SSO
    // -------------------------------------------------------------------------

    private fun exchangeAuthCode(
        code: String,
        onSignedIn: () -> Unit
    ) {
        rememberRetry("auth.exchange") {
            exchangeAuthCode(code, onSignedIn)
        }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = true,
                    errorMessage = null
                )
            }

            try {
                // The repository saves the returned JWT before this call returns.
                val user = repository.exchangeAuthCode(code)

                _state.update {
                    it.copy(
                        loading = false,
                        user = user,
                        snackbar = "Signed in securely."
                    )
                }

                // Navigation is deliberately delayed until the exchange has
                // completed and SessionStore contains the access token.
                onSignedIn()
                registerCurrentPushToken()
                refreshPart2Data()
            } catch (error: Throwable) {
                Log.w(TAG, "SSO exchange failed", error)
                if (!repository.hasSession()) repository.signOut()
                _state.update {
                    it.copy(
                        loading = false,
                        user = if (repository.hasSession()) it.user else null,
                        errorMessage = friendlyApiError(
                            error,
                            defaultMessage = "Secure sign-in could not be completed. Please try again."
                        )
                    )
                }
            }
        }
    }

    fun finishFirebaseSignIn(firebaseToken: String, onSignedIn: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, errorMessage = null) }
            try {
                val profile = repository.exchangeFirebaseToken(firebaseToken)
                _state.update { it.copy(loading = false, user = profile, snackbar = "Signed in securely.") }
                onSignedIn()
                registerCurrentPushToken()
                refreshPart2Data()
            } catch (error: Throwable) {
                lastRetryAction = null
                lastRetryOperation = null
                _state.update {
                    it.copy(loading = false, errorMessage = friendlyApiError(error,
                        "Account sign-in failed. Please try again."))
                }
            }
        }
    }

    fun restoreFirebaseSession(onSignedIn: () -> Unit, onFailed: () -> Unit) {
        val firebaseUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        if (firebaseUser == null || !firebaseUser.isEmailVerified) {
            onFailed(); return
        }
        firebaseUser.getIdToken(true)
            .addOnSuccessListener { result ->
                val token = result.token
                if (token.isNullOrBlank()) onFailed()
                else viewModelScope.launch {
                    try {
                        val profile = repository.exchangeFirebaseToken(token)
                        _state.update { it.copy(user = profile, authenticationRequired = false) }
                        onSignedIn()
                        refreshPart2Data()
                    } catch (error: Throwable) {
                        Log.w(TAG, "Session restoration failed", error)
                        onFailed()
                    }
                }
            }
            .addOnFailureListener { onFailed() }
    }

    private fun registerCurrentPushToken() {
        com.google.firebase.messaging.FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                viewModelScope.launch {
                    runCatching { repository.registerPushToken(token) }
                        .onFailure { Log.w(TAG, "Push token registration deferred", it) }
                }
            }
    }

    // -------------------------------------------------------------------------
    // DEVELOPMENT LOGIN
    //
    // Used only by the debug-only local development sign-in control.
    //
    // This calls:
    //
    // POST /api/v1/auth/sso/dev-login
    //
    // The returned JWT is saved by StrataTraceRepository into SessionStore.
    // After successful authentication the UI can navigate to the Portfolio.
    // -------------------------------------------------------------------------

    fun developmentLogin(
        onSignedIn: () -> Unit
    ) {
        rememberRetry("auth.developmentLogin") {
            developmentLogin(onSignedIn)
        }

        viewModelScope.launch {
            execute("auth.developmentLogin") {
                val user =
                    repository.developmentLogin()

                _state.update {
                    it.copy(
                        user = user,
                        snackbar =
                            "Development session started."
                    )
                }

                Log.i(
                    TAG,
                    "Development login successful"
                )

                onSignedIn()

                refreshPart2Data()
            }
        }
    }

    // -------------------------------------------------------------------------
    // DATA REFRESH
    // -------------------------------------------------------------------------

    fun refreshPart2Data() {
        rememberRetry("portfolio.refresh") {
            refreshPart2Data()
        }

        viewModelScope.launch {
            Log.d(API_TAG, "Operation started: portfolio.refresh")

            _state.update {
                it.copy(
                    loading = true,
                    errorMessage = null
                )
            }

            runCatching {
                val portfolio =
                    repository.loadPortfolio()

                val structures =
                    repository.loadStructures()

                portfolio to structures
            }
                .onSuccess {
                        (portfolio, structures) ->

                    _state.update {
                        it.copy(
                            loading = false,
                            portfolio = portfolio,
                            structures = structures,
                            authenticationRequired = false
                        )
                    }

                    Log.i(
                        API_TAG,
                        "Operation succeeded: portfolio.refresh; structures=${structures.size}, urgentCases=${portfolio.urgentCases.size}"
                    )
                }
                .onFailure { error ->

                    Log.w(
                        API_TAG,
                        "Operation failed: portfolio.refresh; retaining local fallback data",
                        error
                    )

                    val unauthorized =
                        error is HttpException && error.code() == 401

                    if (unauthorized) {
                        // A persisted JWT can become invalid or expire between
                        // launches. Remove it instead of retrying protected calls
                        // forever with the same rejected credential.
                        repository.signOut()
                    }

                    _state.update {
                        it.copy(
                            loading = false,
                            authenticationRequired = unauthorized,
                            user = if (unauthorized) null else it.user,
                            errorMessage = friendlyApiError(
                                error,
                                defaultMessage = "Your workspace could not be refreshed. Check your connection and try again."
                            )
                        )
                    }
                }
        }
    }

    private fun friendlyApiError(
        error: Throwable,
        defaultMessage: String
    ): String = when (error) {
        is HttpException -> when (error.code()) {
            401 -> "Your session is missing or has expired. Please sign in again."
            403 -> "Your account does not have permission to perform this action."
            404 -> "The requested hosted API resource is not available."
            405 -> "The installed app and the deployed StrataTrace API are incompatible. The latest backend must be deployed to Render before this operation will work."
            in 500..599 -> "The hosted service returned a server error. Please try again shortly."
            else -> defaultMessage
        }
        is IOException -> "The hosted API could not be reached. Check your connection and try again."
        else -> defaultMessage
    }

    // -------------------------------------------------------------------------
    // STRUCTURES
    // -------------------------------------------------------------------------

    fun createStructure(name: String, code: String, type: String,
        latitude: Double, longitude: Double, address: String, onCreated: () -> Unit) {
        rememberRetry("structures.create") {
            createStructure(name, code, type, latitude, longitude, address, onCreated)
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, errorMessage = null) }
            try {
                val created = repository.createStructure(name, code, type, latitude, longitude, address)
                // A second GET is best-effort: never claim creation failed after
                // the server has already committed the new asset.
                val refreshed = runCatching { repository.loadStructures() }
                    .onFailure { Log.w(API_TAG, "Structure created; list refresh deferred", it) }
                    .getOrNull()
                _state.update { current ->
                    current.copy(
                        loading = false,
                        structures = refreshed ?: (current.structures.filterNot {
                            it.structureId == created.structureId
                        } + created),
                        snackbar = if (refreshed == null)
                            "Structure registered. List refresh will retry when you reopen Structures."
                        else "Structure registered"
                    )
                }
                lastRetryAction = null
                lastRetryOperation = null
                onCreated()
            } catch (error: Throwable) {
                _state.update { it.copy(loading = false,
                    errorMessage = friendlyApiError(error,
                        "Could not register the structure. Check the details and try again.")) }
            }
        }
    }


    fun loadStructure(
        id: String
    ) {
        rememberRetry("structures.loadDetail") {
            loadStructure(id)
        }

        viewModelScope.launch {
            execute("structures.loadDetail") {
                val detail =
                    repository.loadStructure(id)

                _state.update {
                    val activeCase =
                        detail
                            .cases
                            .firstOrNull()

                    it.copy(
                        structureDetail =
                            detail,

                        activeCase =
                            activeCase,

                        activeCaseId =
                            activeCase
                                ?.caseId
                                ?: it.activeCaseId
                    )
                }
            }
        }
    }

    private var lastWeatherCoordinates: Pair<Double, Double>? = null
    private var weatherRequestVersion: Int = 0

    fun loadWeather(
        latitude: Double,
        longitude: Double
    ) {
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
        _state.update { it.copy(weatherError = "Invalid GPS coordinates for weather.") }
        return
    }
    lastWeatherCoordinates = latitude to longitude
    val requestVersion = ++weatherRequestVersion
    viewModelScope.launch {
        Log.d(
            API_TAG,
            "Operation started: weather.current"
        )

        _state.update {
            it.copy(
                weatherLoading = true,
                weatherError = null
            )
        }

        runCatching {
            repository.getCurrentWeather(
                latitude = latitude,
                longitude = longitude
            )
        }
            .onSuccess { weather ->
                if (requestVersion != weatherRequestVersion) return@onSuccess
                _state.update {
                    it.copy(
                        weather = weather,
                        weatherLoading = false,
                        weatherError = null
                    )
                }

                Log.i(
                    API_TAG,
                    "Operation succeeded: weather.current"
                )
            }
            .onFailure { error ->
                if (requestVersion != weatherRequestVersion) return@onFailure
                Log.w(
                    API_TAG,
                    "Operation failed: weather.current",
                    error
                )

                _state.update {
                    it.copy(
                        weather = null,
                        weatherLoading = false,
                        weatherError = when (error) {
                            is IOException -> "Weather unavailable. Check your internet connection and retry."
                            is HttpException -> "Weather provider returned HTTP ${error.code()}. Try again shortly."
                            else -> "Weather unavailable. Check internet access and retry."
                        }
                    )
                }
            }
    }
}

    fun refreshWeather() {
        // Refresh the last selected site/device coordinate, not an unrelated first asset.
        val selected = lastWeatherCoordinates
        if (selected != null) {
            loadWeather(selected.first, selected.second)
            return
        }
        val detail = _state.value.structureDetail
        if (detail != null) {
            loadWeather(detail.latitude, detail.longitude)
            return
        }
        val first = _state.value.structures.firstOrNull {
            it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0
        }
        if (first != null) {
            loadWeather(first.latitude, first.longitude)
        } else {
            _state.update { it.copy(
                weatherError = "Choose a structure or tap Use my location to get weather."
            ) }
        }
    }

    // -------------------------------------------------------------------------
    // MONITORING CASES
    // -------------------------------------------------------------------------

    fun createMonitoringCase(
        structureId: String,
        elementId: String,
        title: String,
        category: String,
        severity: String,
        onCreated: () -> Unit
    ) {
        if (_state.value.caseCreationInProgress) {
            return
        }

        rememberRetry("monitoringCase.create") {
            createMonitoringCase(
                structureId = structureId,
                elementId = elementId,
                title = title,
                category = category,
                severity = severity,
                onCreated = onCreated
            )
        }

        viewModelScope.launch {
            Log.d(API_TAG, "Operation started: monitoringCase.create")

            _state.update {
                it.copy(
                    caseCreationInProgress = true,
                    caseCreationError = null
                )
            }

            val response =
                runCatching {
                    repository.createCase(
                        structureId,
                        elementId,
                        title,
                        category,
                        severity
                    )
                }
                    .onFailure { error ->
                        Log.e(
                            API_TAG,
                            "Operation failed: monitoringCase.create",
                            error
                        )

                        _state.update {
                            it.copy(
                                caseCreationInProgress = false,
                                caseCreationError =
                                    handleOperationError(error)
                            )
                        }
                    }
                    .getOrNull()
                    ?: return@launch

            // The POST succeeded, so a retry must never create a duplicate.
            // Clear it before attempting the non-mutating refresh calls.
            lastRetryAction = null
            lastRetryOperation = null

            val refreshedData =
                runCatching {
                    val detail =
                        repository.loadStructure(structureId)

                    val structures =
                        repository.loadStructures()

                    val portfolio =
                        repository.loadPortfolio()

                    Triple(detail, structures, portfolio)
                }

            val refreshedDetail =
                refreshedData
                    .getOrNull()
                    ?.first

            val fallbackCase =
                CaseSummary(
                    caseId = response.caseId,
                    caseCode = response.caseCode,
                    title = title.trim(),
                    structureName =
                        _state.value
                            .structureDetail
                            ?.name
                            ?: "Selected structure",
                    riskTier = severity.uppercase(),
                    subtitle = "Monitoring case created"
                )

            val createdCase =
                refreshedDetail
                    ?.cases
                    ?.firstOrNull {
                        it.caseId == response.caseId
                    }
                    ?: fallbackCase

            _state.update { current ->
                val refreshed = refreshedData.getOrNull()

                current.copy(
                    caseCreationInProgress = false,
                    caseCreationError = null,
                    activeCaseId = response.caseId,
                    activeCase = createdCase,
                    caseVersions =
                        current.caseVersions +
                                (response.caseId to response.version),
                    structureDetail =
                        refreshed?.first
                            ?: current.structureDetail,
                    structures =
                        refreshed?.second
                            ?: current.structures,
                    portfolio =
                        refreshed?.third
                            ?: current.portfolio,
                    analysisState =
                        AnalysisUiState.loaded(
                            AnalysisResult(
                                caseId = response.caseId,
                                riskTier = createdCase.riskTier,
                                contributingRules =
                                    listOf("No measurements are available."),
                                warnings = listOf("INSUFFICIENT_DATA")
                            )
                        ),
                    snackbar =
                        if (refreshedData.isSuccess) {
                            "Monitoring case ${response.caseCode} created and loaded."
                        } else {
                            "Monitoring case ${response.caseCode} was created, but refreshed data is temporarily unavailable."
                        }
                )
            }

            refreshedData.exceptionOrNull()?.let { error ->
                Log.w(
                    API_TAG,
                    "Monitoring case persisted but refresh failed: caseId=${response.caseId}",
                    error
                )
            }

            Log.i(
                API_TAG,
                "Operation succeeded: monitoringCase.create; caseId=${response.caseId}"
            )

            onCreated()
        }
    }

    // -------------------------------------------------------------------------
    // OBSERVATIONS
    // -------------------------------------------------------------------------

    fun saveObservation(
        caseId: String,
        observedAt: String,
        defectType: String,
        orientation: String,
        widthMm: Double,
        lengthMm: Double,
        notes: String?,
        onSaved: () -> Unit
    ) {
        saveObservation(
            operationId = UUID.randomUUID().toString(),
            caseId = caseId,
            observedAt = observedAt,
            defectType = defectType,
            orientation = orientation,
            widthMm = widthMm,
            lengthMm = lengthMm,
            notes = notes,
            onSaved = onSaved
        )
    }

    private fun saveObservation(
        operationId: String,
        caseId: String,
        observedAt: String,
        defectType: String,
        orientation: String,
        widthMm: Double,
        lengthMm: Double,
        notes: String?,
        onSaved: () -> Unit
    ) {
        if (_state.value.observationSaveInProgress) {
            return
        }

        rememberRetry("observation.create") {
            saveObservation(
                operationId = operationId,
                caseId = caseId,
                observedAt = observedAt,
                defectType = defectType,
                orientation = orientation,
                widthMm = widthMm,
                lengthMm = lengthMm,
                notes = notes,
                onSaved = onSaved
            )
        }

        _state.update {
            it.copy(
                observationSaveInProgress = true,
                observationSaveError = null
            )
        }

        viewModelScope.launch {
            Log.d(
                SYNC_TAG,
                "Operation started: observation.create; caseId=$caseId"
            )

            val baseVersion =
                _state.value.caseVersions[caseId]

            if (baseVersion == null) {
                _state.update {
                    it.copy(
                        observationSaveInProgress = false,
                        observationSaveError =
                            "Case version is unavailable. Reopen the monitoring case and try again."
                    )
                }
                return@launch
            }

            val response =
                runCatching {
                    repository.createObservation(
                        caseId = caseId,

                        request =
                            CreateObservationRequest(
                                operationId = operationId,

                                baseVersion = baseVersion,

                                observedAt =
                                    observedAt,

                                defectType =
                                    defectType,

                                orientation =
                                    orientation,

                                widthMm =
                                    widthMm,

                                lengthMm =
                                    lengthMm,

                                notes =
                                    notes
                            )
                    )
                }
                    .onFailure { error ->
                        Log.e(
                            SYNC_TAG,
                            "Operation failed: observation.create; caseId=$caseId",
                            error
                        )

                        _state.update {
                            it.copy(
                                observationSaveInProgress = false,
                                observationSaveError =
                                    handleOperationError(error)
                            )
                        }
                    }
                    .getOrNull()
                    ?: return@launch

            lastRetryAction = null
            lastRetryOperation = null

            val isQueuedOffline = response.observationId.startsWith("offline-")
            val refreshedData =
                if (isQueuedOffline) Result.failure<Pair<MonitoringCaseDetail, AnalysisResult>>(IOException("Queued offline"))
                else runCatching {
                    val caseDetail =
                        repository.loadMonitoringCase(caseId)

                    val analysis =
                        repository.loadAnalysis(caseId)

                    caseDetail to analysis
                }

            _state.update { current ->
                val refreshed = refreshedData.getOrNull()

                current.copy(
                    observationSaveInProgress = false,
                    observationSaveError = null,
                    lastObservationId = if (isQueuedOffline) "" else response.observationId,
                    lastObservationCaseId = if (isQueuedOffline) "" else caseId,
                    activeCase =
                        refreshed
                            ?.first
                            ?.summary
                            ?: current.activeCase
                                ?.copy(
                                    riskTier = response.riskTier
                                ),
                    caseVersions =
                        current.caseVersions +
                                (
                                    caseId to
                                            (
                                                refreshed
                                                    ?.first
                                                    ?.version
                                                    ?: response.caseVersion
                                            )
                                ),
                    analysisState =
                        if (isQueuedOffline) AnalysisUiState.loaded(
                            (current.analysis.takeIf { it.caseId == caseId } ?: AnalysisResult(caseId = caseId))
                                .copy(currentWidthMm = widthMm, riskTier = "PENDING")
                        ) else refreshed
                            ?.second
                            ?.let { AnalysisUiState.loaded(it) }
                            ?: AnalysisUiState.error(
                                caseId = caseId,
                                message =
                                    "The observation was saved, but the latest analysis could not be refreshed.",
                                fallback =
                                    current.analysis
                                        .takeIf { it.caseId == caseId }
                                        ?.copy(
                                            currentWidthMm = widthMm,
                                            growthRateMmPerDay =
                                                response.growthRateMmPerDay,
                                            riskTier = response.riskTier,
                                            warnings = response.warnings
                                        )
                                        ?: AnalysisResult(
                                            caseId = caseId,
                                            currentWidthMm = widthMm,
                                            growthRateMmPerDay =
                                                response.growthRateMmPerDay,
                                            riskTier = response.riskTier,
                                            warnings = response.warnings
                                        )
                            ),

                    snackbar =
                        if (isQueuedOffline) {
                            "Saved offline. It will sync when you're back online."
                        } else if (refreshedData.isSuccess) {
                            "Observation saved and case analysis refreshed."
                        } else {
                            "Observation saved, but the latest case analysis is temporarily unavailable."
                        }
                )
            }

            refreshedData.exceptionOrNull()?.let { error ->
                Log.w(
                    SYNC_TAG,
                    "Observation persisted but refresh failed: caseId=$caseId",
                    error
                )
            }

            Log.i(
                SYNC_TAG,
                "Operation succeeded: observation.create; caseId=$caseId, version=${response.caseVersion}"
            )

            onSaved()
        }
    }

    // -------------------------------------------------------------------------
    // ANALYSIS
    // -------------------------------------------------------------------------

    fun loadAnalysis(
        caseId: String,
        showGlobalLoading: Boolean = true
    ) {
        rememberRetry("analysis.load") {
            loadAnalysis(
                caseId = caseId,
                showGlobalLoading = showGlobalLoading
            )
        }

        val fallbackAnalysis =
            _state.value.analysisState.result
                ?.takeIf { it.caseId == caseId }

        _state.update { current ->
            val selectedCase =
                current.structureDetail
                    ?.cases
                    ?.firstOrNull { it.caseId == caseId }
                    ?: current.portfolio
                        .urgentCases
                        .firstOrNull { it.caseId == caseId }
                    ?: current.activeCase
                        ?.takeIf { it.caseId == caseId }

            current.copy(
                activeCaseId = caseId,
                activeCase = selectedCase,
                analysisState =
                    AnalysisUiState.loading(
                        caseId = caseId,
                        fallback = fallbackAnalysis
                    ),
                loading =
                    if (showGlobalLoading) true
                    else current.loading,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            Log.d(API_TAG, "Operation started: analysis.load; caseId=$caseId")

            runCatching {
                val caseDetail =
                    repository.loadMonitoringCase(caseId)

                val analysis =
                    repository.loadAnalysis(caseId)

                caseDetail to analysis
            }
                .onSuccess { (caseDetail, analysis) ->
                    _state.update {
                        it.copy(
                            loading = false,
                            activeCase = caseDetail.summary,
                            caseVersions =
                                it.caseVersions +
                                        (caseId to caseDetail.version),
                            analysisState =
                                AnalysisUiState.loaded(analysis)
                        )
                    }

                    Log.i(
                        API_TAG,
                        "Operation succeeded: analysis.load; caseId=$caseId, status=${_state.value.analysisState.status}"
                    )
                }
                .onFailure { error ->
                    val message = handleOperationError(error)

                    _state.update {
                        it.copy(
                            loading = false,
                            analysisState =
                                AnalysisUiState.error(
                                    caseId = caseId,
                                    message = message,
                                    fallback = fallbackAnalysis
                                )
                        )
                    }

                    Log.e(
                        API_TAG,
                        "Operation failed: analysis.load; caseId=$caseId",
                        error
                    )
                }
        }
    }

    // -------------------------------------------------------------------------
    // ENGINEER REVIEW
    // -------------------------------------------------------------------------

    fun submitReview(
        caseId: String,
        decision: String,
        comments: String?,
        onSubmitted: (SubmittedReview) -> Unit
    ) {
        rememberRetry("review.submit") {
            submitReview(
                caseId = caseId,
                decision = decision,
                comments = comments,
                onSubmitted = onSubmitted
            )
        }

        _state.update {
            it.copy(
                submittedReview = null
            )
        }

        viewModelScope.launch {
            execute("review.submit") {

                val response = repository.submitReview(
                    caseId = caseId,
                    decision = decision,
                    comments = comments,
                    dueAt = null
                )

                _state.update { current ->
                    current.copy(
                        submittedReview = response,
                        caseVersions =
                            current.caseVersions +
                                    (caseId to response.caseVersion),
                        snackbar =
                            "Engineer decision recorded and audited."
                    )
                }

                onSubmitted(response)
            }
        }
    }

    // -------------------------------------------------------------------------
    // SETTINGS
    // -------------------------------------------------------------------------

    fun saveSettings(
        settings: UserSettings
    ) {
        rememberRetry("settings.save") {
            saveSettings(settings)
        }

        viewModelScope.launch {
            execute("settings.save") {

                repository.saveSettings(
                    settings
                )

                Log.i(
                    SETTINGS_TAG,
                    "Settings save completed"
                )

                _state.update {
                    it.copy(
                        snackbar =
                            "Settings saved."
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // SIGN OUT
    // -------------------------------------------------------------------------

    fun signOut() {
        Log.i(TAG, "Sign-out requested")
        repository.signOut()
        lastRetryAction = null
        lastRetryOperation = null

        _state.value =
            AppUiState(
                snackbar =
                    "Signed out."
            )
    }

    // -------------------------------------------------------------------------
    // COMMON OPERATION HANDLER
    // -------------------------------------------------------------------------

    private suspend fun execute(
        operation: String,
        block: suspend () -> Unit
    ) {
        Log.d(API_TAG, "Operation started: $operation")

        _state.update {
            it.copy(
                loading = true,
                errorMessage = null
            )
        }

        runCatching {
            block()
        }
            .onFailure { error ->

                Log.e(
                    API_TAG,
                    "Operation failed: $operation",
                    error
                )

                val message =
                    handleOperationError(error)

                _state.update {
                    it.copy(
                        loading = false,
                        errorMessage = message
                    )
                }
            }
            .onSuccess {
                Log.i(API_TAG, "Operation succeeded: $operation")

                _state.update {
                    it.copy(
                        loading = false
                    )
                }
            }
    }

    private fun handleOperationError(
        error: Throwable
    ): String {

        if (error is ApiRoundTripException) {
            return error.message
        }

        if (error is IOException) {
            return "Could not reach the StrataTrace API. Check the connection and try again."
        }

        if (error is HttpException && error.code() == 409) {

            // Optimistic-concurrency contract: the API returns SYNC_CONFLICT
            // with resourceId/serverVersion. Updating the cached base version
            // allows the user's explicit retry to submit against current state.
            val errorBody =
                error.response()
                    ?.errorBody()
                    ?.string()

            val payload =
                runCatching {
                    JSONObject(errorBody.orEmpty())
                }.getOrNull()

            if (payload?.optString("code") == "SYNC_CONFLICT") {

                val resourceId =
                    payload.optString("resourceId")

                val serverVersion =
                    payload.optLong(
                        "serverVersion",
                        -1L
                    )

                if (
                    resourceId.isNotBlank() &&
                    serverVersion >= 0
                ) {
                    _state.update {
                        it.copy(
                            caseVersions =
                                it.caseVersions +
                                        (resourceId to serverVersion)
                        )
                    }
                }

                Log.w(
                    SYNC_TAG,
                    "Observation sync conflict: caseId=$resourceId, serverVersion=$serverVersion"
                )

                return "This monitoring case changed since it was opened. " +
                        "The latest case version has been loaded. " +
                        "Review the case and try saving the observation again."
            }
        }

        return error.message
            ?: "The operation could not be completed."
    }

    private companion object {
        const val TAG = "StrataTraceViewModel"
        const val API_TAG = "StrataTraceApi"
        const val SYNC_TAG = "StrataTraceSync"
        const val SETTINGS_TAG = "StrataTraceSettings"
    }
}
