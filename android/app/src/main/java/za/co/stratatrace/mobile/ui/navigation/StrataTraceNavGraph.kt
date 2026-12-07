package za.co.stratatrace.mobile.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import za.co.stratatrace.mobile.ui.theme.SurfaceCarbon
import za.co.stratatrace.mobile.ui.theme.SecondaryText
import za.co.stratatrace.mobile.ui.theme.WarmIvory
import za.co.stratatrace.mobile.ui.theme.SignalOrange
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.composable
import za.co.stratatrace.mobile.R
import za.co.stratatrace.mobile.core.di.AppContainer
import za.co.stratatrace.mobile.ui.AppViewModel
import za.co.stratatrace.mobile.ui.components.ErrorState
import za.co.stratatrace.mobile.ui.components.LoadingState
import za.co.stratatrace.mobile.ui.components.LocalScreenBackAction
import za.co.stratatrace.mobile.ui.components.StrataTraceBottomBar
import za.co.stratatrace.mobile.ui.feature.auth.*
import za.co.stratatrace.mobile.ui.feature.inspection.*
import za.co.stratatrace.mobile.ui.feature.operations.*
import za.co.stratatrace.mobile.ui.feature.portfolio.*
import za.co.stratatrace.mobile.ui.feature.review.*
import za.co.stratatrace.mobile.ui.theme.Carbon

@Composable
fun StrataTraceNavGraph(
    navController: NavHostController,
    viewModel: AppViewModel,
    container: AppContainer
) {
    val state by viewModel.state.collectAsState()
    var structureRiskFilter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("All") }
    var structureCaseFilter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("All") }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ) {

        // ---------------------------------------------------------------------
        // AUTHENTICATION FLOW
        // ---------------------------------------------------------------------

        composable(Routes.SPLASH) {
            SplashScreen {
                fun go(route: String) {
                    navController.navigate(route) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                if (container.repository.hasSession()) {
                    viewModel.refreshPart2Data()
                    go(Routes.PORTFOLIO)
                } else {
                    viewModel.restoreFirebaseSession(
                        onSignedIn = { go(Routes.PORTFOLIO) },
                        onFailed = { go(Routes.LOGIN) }
                    )
                }
            }
        }

        composable(Routes.WELCOME) {
            WelcomeScreen {
                navController.navigate(Routes.LOGIN)
            }
        }

        composable(Routes.LOGIN) {
            LoginScreen(
                onRecoverAccess = { navController.navigate(Routes.RECOVER) },
                onCreateAccount = { navController.navigate(Routes.SIGN_UP) },
                onEmailAuthenticated = { token ->
                    viewModel.finishFirebaseSignIn(token) {
                        navController.navigate(Routes.PORTFOLIO) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                busy = state.loading
            )
        }

        composable(Routes.SIGN_UP) {
            SignUpScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.RECOVER) {
            RecoverAccessScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.BIOMETRIC_SETUP) {
            BiometricSetupScreen(
                onDone = {
                    navController.navigate(
                        Routes.PORTFOLIO
                    ) {
                        popUpTo(
                            Routes.LOGIN
                        ) {
                            inclusive = true
                        }
                    }
                }
            )
        }

        // ---------------------------------------------------------------------
        // PORTFOLIO
        // ---------------------------------------------------------------------

        composable(Routes.PORTFOLIO) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.PORTFOLIO
            ) {
                PortfolioScreen(
                    summary = state.portfolio,

                    onCase = { caseId ->
                        viewModel.loadAnalysis(
                            caseId
                        )

                        navController.navigate(
                            Routes.MONITORING_CASE
                        )
                    },

                    onStructures = {
                        navController.navigate(
                            Routes.STRUCTURES
                        )
                    },

                    onNotifications = {
                        navController.navigate(
                            Routes.NOTIFICATIONS
                        )
                    },

                    onSettings = {
                        navController.navigate(
                            Routes.SETTINGS
                        )
                    }
                )
            }
        }

        composable(Routes.INSPECT_HOME) {
            AuthenticatedFrame(navController = navController, selectedRoute = Routes.INSPECT_HOME) {
                InspectHomeScreen(
                    hasSelectedCase = state.activeCaseId.isNotBlank(),
                    onResumeCase = { navController.navigate(Routes.MONITORING_CASE) },
                    onFindStructure = { navController.navigate(Routes.STRUCTURES) },
                    onScanQr = { navController.navigate(Routes.QR_SCANNER) }
                )
            }
        }

        // ---------------------------------------------------------------------
        // STRUCTURES
        // ---------------------------------------------------------------------

        composable(Routes.STRUCTURES) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.STRUCTURES
            ) {
                StructuresScreen(
                    structures = state.structures,

                    onStructure = { id ->
                        viewModel.loadStructure(id)

                        navController.navigate(
                            Routes.STRUCTURE_DETAIL
                        )
                    },

                    onQr = {
                        navController.navigate(
                            Routes.QR_SCANNER
                        )
                    },

                    onFilters = {
                        navController.navigate(
                            Routes.SEARCH_FILTERS
                        )
                    },

                    onMap = {
                        navController.navigate(
                            Routes.STRUCTURE_MAP
                        )
                    },

                    onAddStructure = {
                        navController.navigate(Routes.ADD_STRUCTURE)
                    },
                    riskFilter = structureRiskFilter,
                    caseFilter = structureCaseFilter,
                    onClearFilters = {
                        structureRiskFilter = "All"
                        structureCaseFilter = "All"
                    }
                )
            }
        }

        composable(Routes.STRUCTURE_DETAIL) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.STRUCTURES
            ) {
                StructureDetailScreen(
                    detail = state.structureDetail,

                    onNewCase = {
                        navController.navigate(
                            Routes.NEW_CASE
                        )
                    },

                    onGenerateReport = {
                        navController.navigate(
                            Routes.REPORT_PREVIEW
                        )
                    },

                    onCase = { caseId ->
                        viewModel.loadAnalysis(
                            caseId
                        )

                        navController.navigate(
                            Routes.MONITORING_CASE
                        )
                    }
                )
            }
        }

        composable(Routes.ADD_STRUCTURE) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.STRUCTURES
            ) {
                AddStructureScreen(
                    onCreate = { name, code, type, latitude, longitude, address ->
                        viewModel.createStructure(name, code, type, latitude, longitude, address) {
                            navController.popBackStack()
                        }
                    }
                )
            }
        }

        composable(Routes.SEARCH_FILTERS) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.STRUCTURES
            ) {
                SearchFiltersScreen(
                    initialRisk = structureRiskFilter,
                    initialCaseState = structureCaseFilter,
                    onApply = { risk, cases ->
                        structureRiskFilter = risk
                        structureCaseFilter = cases
                        navController.popBackStack()
                    }
                )
            }
        }

        composable(Routes.STRUCTURE_MAP) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.STRUCTURES
            ) {
                StructureMapScreen(
                    structures = state.structures,
                    weather = state.weather,
                    weatherLoading = state.weatherLoading,
                    weatherError = state.weatherError,
                    onRefreshWeather = {
                        viewModel.refreshWeather()
                    },

                    onSelectStructure = { structure ->
                        viewModel.loadWeather(
                            latitude = structure.latitude,
                            longitude = structure.longitude
                        )
                    },

                    onCurrentLocationWeather = { lat, lon ->
                        viewModel.loadWeather(latitude = lat, longitude = lon)
                    },

                    onStructure = { structureId ->
                        viewModel.loadStructure(structureId)

                        navController.navigate(
                            Routes.STRUCTURE_DETAIL
                        )
                    }
                )
            }
        }

        // ---------------------------------------------------------------------
        // MONITORING CASE
        // ---------------------------------------------------------------------

        composable(Routes.NEW_CASE) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.MONITORING_CASE
            ) {
                NewMonitoringCaseScreen(
                    structure = state.structureDetail,
                    isSubmitting =
                        state.caseCreationInProgress,

                    submissionError =
                        state.caseCreationError,

                    onDismissSubmissionError =
                        viewModel::dismissCaseCreationError,

                    onCreate = {
                        structureId,
                        elementId,
                        title,
                        category,
                        severity ->

                    viewModel.createMonitoringCase(
                        structureId = structureId,
                        elementId = elementId,
                        title = title,
                        category = category,
                        severity = severity
                    ) {
                        navController.navigate(
                            Routes.MONITORING_CASE
                        ) {
                            popUpTo(
                                Routes.NEW_CASE
                            ) {
                                inclusive = true
                            }
                        }
                    }
                }
                )
            }
        }

        composable(Routes.MONITORING_CASE) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.MONITORING_CASE
            ) {
                MonitoringCaseScreen(
                    caseSummary = state.activeCase,

                    caseVersion =
                        state.caseVersions[
                            state.activeCaseId
                        ],

                    analysis = state.analysis,

                    submittedReview =
                        state.submittedReview
                            ?.takeIf {
                                it.caseId == state.activeCaseId
                            },

                    onAddObservation = {
                        viewModel.dismissObservationSaveError()

                        navController.navigate(
                            Routes.OBSERVATION_CAPTURE
                        )
                    },

                    onHistory = {
                        viewModel.loadAnalysis(
                            caseId = state.activeCaseId,
                            showGlobalLoading = false
                        )

                        navController.navigate(
                            Routes.HISTORY
                        )
                    },

                    onEvidence = {
                        navController.navigate(
                            Routes.EVIDENCE_GALLERY
                        )
                    }
                )
            }
        }

        // ---------------------------------------------------------------------
        // OBSERVATIONS
        // ---------------------------------------------------------------------

        composable(Routes.OBSERVATION_CAPTURE) {
            var showEvidencePrompt by androidx.compose.runtime.remember { mutableStateOf(false) }

            fun openHistoryAfterSave() {
                navController.navigate(Routes.HISTORY) {
                    popUpTo(Routes.OBSERVATION_CAPTURE) { inclusive = true }
                }
            }

            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.MONITORING_CASE
            ) {
                ObservationCaptureScreen(
                    caseCode =
                        state.activeCase
                            ?.caseCode
                            ?: stringResource(R.string.monitoring_case),

                    caseVersion =
                        state.caseVersions[
                            state.activeCaseId
                        ]
                            ?: 1L,

                    analysis = state.analysis,

                    isSaving =
                        state.observationSaveInProgress,

                    saveError =
                        state.observationSaveError,

                    onRetrySave =
                        viewModel::retryLastOperation,

                    onDismissSaveError =
                        viewModel::dismissObservationSaveError,

                    onAddEvidence = {
                        navController.navigate(
                            Routes.EVIDENCE_CAPTURE
                        )
                    },

                    onSave = {
                            observedAt,
                            defectType,
                            orientation,
                            width,
                            length,
                            notes ->

                        viewModel.saveObservation(
                            caseId =
                                state.activeCaseId,

                            observedAt =
                                observedAt,

                            defectType =
                                defectType,

                            orientation =
                                orientation,

                            widthMm =
                                width,

                            lengthMm =
                                length,

                            notes =
                                notes
                        ) {
                            // Saved online: offer to attach evidence to this exact observation.
                            // Queued offline: there is no server observation yet, so go to the trend.
                            // Read the ViewModel directly: the collected Compose state may not have updated yet.
                            val saved = viewModel.state.value
                            if (saved.lastObservationId.isNotBlank() &&
                                saved.lastObservationCaseId == saved.activeCaseId
                            ) {
                                showEvidencePrompt = true
                            } else {
                                openHistoryAfterSave()
                            }
                        }
                    }
                )
            }

            if (showEvidencePrompt) {
                AlertDialog(
                    onDismissRequest = {
                        showEvidencePrompt = false
                        openHistoryAfterSave()
                    },
                    title = {
                        Text(stringResource(R.string.observation_saved_title),
                            style = MaterialTheme.typography.titleLarge, color = WarmIvory)
                    },
                    text = {
                        Text(stringResource(R.string.observation_saved_add_evidence),
                            color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showEvidencePrompt = false
                            navController.navigate(Routes.EVIDENCE_CAPTURE) {
                                popUpTo(Routes.OBSERVATION_CAPTURE) { inclusive = true }
                            }
                        }) {
                            Text(stringResource(R.string.add_evidence), color = SignalOrange)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            showEvidencePrompt = false
                            openHistoryAfterSave()
                        }) {
                            Text(stringResource(R.string.view_history), color = WarmIvory)
                        }
                    },
                    containerColor = SurfaceCarbon
                )
            }
        }

        composable(Routes.EVIDENCE_CAPTURE) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.MONITORING_CASE
            ) {
                EvidenceCaptureScreen(
                    // Only use the last saved observation when it belongs to the open case.
                    observationId =
                        state.lastObservationId.takeIf {
                            state.lastObservationCaseId == state.activeCaseId
                        } ?: "",
                    container = container,
                    onUsePhotos = {
                        navController.navigate(
                            Routes.EVIDENCE_GALLERY
                        )
                    }
                )
            }
        }

        composable(Routes.EVIDENCE_GALLERY) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.MONITORING_CASE
            ) {
                EvidenceGalleryScreen(
                    caseId = state.activeCaseId,
                    container = container,
                    onObservation = {
                        navController.navigate(
                            Routes.OBSERVATION_DETAIL
                        )
                    }
                )
            }
        }

        composable(Routes.OBSERVATION_DETAIL) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.MONITORING_CASE
            ) {
                ObservationDetailScreen(
                    caseCode = state.activeCase?.caseCode ?: "Current case",
                    analysis = state.analysis,
                    onEvidence = {
                        navController.navigate(
                            Routes.EVIDENCE_GALLERY
                        )
                    }
                )
            }
        }

        // ---------------------------------------------------------------------
        // HISTORY / ANALYSIS
        // ---------------------------------------------------------------------

        composable(Routes.HISTORY) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.MONITORING_CASE
            ) {
                HistoryAndTrendScreen(
                    caseCode =
                        state.activeCase
                            ?.caseCode
                            ?: stringResource(R.string.monitoring_case),

                    analysisState = state.analysisState,

                    onRetry = {
                        viewModel.loadAnalysis(
                            caseId = state.activeCaseId,
                            showGlobalLoading = false
                        )
                    },

                    onAddObservation = {
                        navController.navigate(
                            Routes.OBSERVATION_CAPTURE
                        )
                    },

                    onTrend = {
                        navController.navigate(
                            Routes.TREND_ANALYSIS
                        )
                    },

                    onEngineerReview = {
                        navController.navigate(
                            Routes.ENGINEER_REVIEW
                        )
                    }
                )
            }
        }

        composable(Routes.TREND_ANALYSIS) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.MONITORING_CASE
            ) {
                TrendAnalysisScreen(
                    caseCode =
                        state.activeCase
                            ?.caseCode
                            ?: stringResource(R.string.monitoring_case),

                    analysisState = state.analysisState,

                    onRetry = {
                        viewModel.loadAnalysis(
                            caseId = state.activeCaseId,
                            showGlobalLoading = false
                        )
                    },

                    onAddObservation = {
                        navController.navigate(
                            Routes.OBSERVATION_CAPTURE
                        )
                    },

                    onEngineerReview = {
                        navController.navigate(
                            Routes.ENGINEER_REVIEW
                        )
                    }
                )
            }
        }

        // ---------------------------------------------------------------------
        // ENGINEER REVIEW
        // ---------------------------------------------------------------------

        composable(Routes.ENGINEER_REVIEW) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.MONITORING_CASE
            ) {
                EngineerReviewScreen(
                    analysis = state.analysis,
                    caseCode = state.activeCase?.caseCode ?: "",

                    onSubmit = {
                            decision,
                            comments ->

                        viewModel.submitReview(
                            caseId =
                                state.activeCaseId,

                            decision =
                                decision,

                            comments =
                                comments
                        ) { _ ->
                            navController.navigate(
                                Routes.ENGINEER_DECISION
                            )
                        }
                    }
                )
            }
        }

        composable(Routes.ENGINEER_DECISION) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.MONITORING_CASE
            ) {
                EngineerDecisionScreen(
                    caseCode =
                        state.activeCase
                            ?.caseCode
                            ?: stringResource(R.string.monitoring_case),

                    submittedReview =
                        state.submittedReview
                            ?.takeIf {
                                it.caseId == state.activeCaseId
                            },

                    onDone = {
                        if (!navController.popBackStack(
                                Routes.MONITORING_CASE,
                                false
                            )
                        ) {
                            navController.navigate(
                                Routes.MONITORING_CASE
                            )
                        }
                    }
                )
            }
        }

        // ---------------------------------------------------------------------
        // OFFLINE / CONFLICTS
        // ---------------------------------------------------------------------

        composable(Routes.OFFLINE_QUEUE) {
            AuthenticatedFrame(navController = navController, selectedRoute = Routes.OFFLINE_QUEUE) {
                var queueRefresh by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    while (true) {
                        kotlinx.coroutines.delay(4_000)
                        queueRefresh++
                    }
                }
                val account = state.user?.userId ?: container.repository.cachedProfile()?.userId.orEmpty()
                val queued = androidx.compose.runtime.remember(queueRefresh, account) { container.offlineStore.pending(account) }
                val failed = androidx.compose.runtime.remember(queueRefresh, account) { container.offlineStore.unresolved(account) }
                OfflineQueueScreen(
                    pendingOperations = queued,
                    unresolvedCount = failed,
                    onSyncNow = {
                        za.co.stratatrace.mobile.data.offline.SyncWorker.schedule(
                            container.appContext, state.settings.syncBehaviour, force = true
                        )
                        queueRefresh++
                    },
                    onConflict = { navController.navigate(Routes.CONFLICT_RESOLUTION) }
                )
            }
        }
        composable(Routes.CONFLICT_RESOLUTION) {
            AuthenticatedFrame(navController = navController, selectedRoute = Routes.OFFLINE_QUEUE) {
                val account = state.user?.userId ?: container.repository.cachedProfile()?.userId.orEmpty()
                var revision by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
                val unresolved = androidx.compose.runtime.remember(account, revision) {
                    container.offlineStore.unresolvedOperations(account)
                }
                ConflictResolutionScreen(
                    unresolved = unresolved,
                    onDone = { navController.popBackStack() },
                    onRetry = { id ->
                        container.offlineStore.requeue(id, account)
                        za.co.stratatrace.mobile.data.offline.SyncWorker.schedule(
                            container.appContext, state.settings.syncBehaviour, force = true)
                        revision++
                    },
                    onOpenCase = { caseId ->
                        viewModel.loadAnalysis(caseId)
                        navController.navigate(Routes.MONITORING_CASE)
                    }
                )
            }
        }

        // ---------------------------------------------------------------------
        // ALERTS
        // ---------------------------------------------------------------------

        composable(Routes.CRITICAL_ALERT) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.PORTFOLIO
            ) {
                CriticalAlertScreen(
                    caseSummary = state.activeCase,
                    analysis = state.analysis,
                    onOpenCase = {
                        navController.navigate(
                            Routes.MONITORING_CASE
                        )
                    },

                    onTrend = {
                        navController.navigate(
                            Routes.TREND_ANALYSIS
                        )
                    }
                )
            }
        }

        // ---------------------------------------------------------------------
        // NOTIFICATIONS
        // ---------------------------------------------------------------------

        composable(Routes.NOTIFICATIONS) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.PORTFOLIO
            ) {
                NotificationsScreen(
                    container = container,
                    onOpenCase = { caseId ->
                        viewModel.loadAnalysis(caseId)
                        navController.navigate(Routes.MONITORING_CASE)
                    }
                )
            }
        }

        // ---------------------------------------------------------------------
        // SETTINGS
        // ---------------------------------------------------------------------

        composable(Routes.SETTINGS) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.SETTINGS
            ) {
                SettingsScreen(
                    current = state.settings,
                    onSave = viewModel::saveSettings,
                    onSignOut = {
                        viewModel.signOut()
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.PORTFOLIO) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
        }

        // ---------------------------------------------------------------------
        // QR
        // ---------------------------------------------------------------------

        composable(Routes.QR_SCANNER) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.STRUCTURES
            ) {
                QrScannerScreen(
                    structures = state.structures,
                    onResolve = { structureId ->
                        viewModel.loadStructure(structureId)
                        navController.navigate(Routes.STRUCTURE_DETAIL) {
                            popUpTo(Routes.QR_SCANNER) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
        }

        // ---------------------------------------------------------------------
        // REPORTS
        // ---------------------------------------------------------------------

        composable(Routes.REPORT_PREVIEW) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.STRUCTURES
            ) {
                ReportPreviewScreen(
                    caseSummary = state.activeCase,
                    analysis = state.analysis,
                    onExport = {
                        navController.navigate(
                            Routes.EXPORT_REPORT
                        )
                    }
                )
            }
        }

        composable(Routes.EXPORT_REPORT) {
            AuthenticatedFrame(
                navController = navController,
                selectedRoute = Routes.STRUCTURES
            ) {
                ExportReportScreen(
                    caseSummary = state.activeCase,
                    analysis = state.analysis,
                    onPreview = {
                        navController.popBackStack()
                    }
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // GLOBAL LOADING OVERLAY
    // -------------------------------------------------------------------------

    if (state.loading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Carbon.copy(
                        alpha = .35f
                    )
                ),
            contentAlignment =
                Alignment.Center
        ) {
            LoadingState(
                title = stringResource(R.string.ui_loading_title),
                message = stringResource(R.string.ui_loading_message),
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = 420.dp)
            )
        }
    }

    if (!state.loading) {
        state.errorMessage?.let { message ->
            // The error is a single dismissible modal, not a second snackbar.
            // Presenting it in an AlertDialog also prevents it from drawing
            // over form labels and buttons without a modal backdrop.
            AlertDialog(
                onDismissRequest = viewModel::dismissError,
                title = {
                    Text(stringResource(R.string.ui_error_title),
                        style = MaterialTheme.typography.titleLarge, color = WarmIvory)
                },
                text = { Text(message, color = SecondaryText,
                    style = MaterialTheme.typography.bodyMedium) },
                confirmButton = {
                    if (viewModel.canRetryLastOperation()) {
                        TextButton(onClick = viewModel::retryLastOperation) {
                            Text(stringResource(R.string.ui_retry), color = SignalOrange)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissError) {
                        Text(stringResource(R.string.ui_dismiss), color = WarmIvory)
                    }
                },
                containerColor = SurfaceCarbon
            )
        }
    }
}

@Composable
private fun AuthenticatedFrame(
    navController: NavHostController,
    selectedRoute: String,
    content: @Composable () -> Unit
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Portfolio is the authenticated home. Every other destination can return
    // to the actual previous screen when one exists. This gives the visible
    // Figma-style back affordance without hard-coding parent routes in every
    // feature composable.
    val canGoBack =
        currentRoute != Routes.PORTFOLIO &&
            navController.previousBackStackEntry != null

    val backAction: (() -> Unit)? =
        if (canGoBack) {
            { navController.popBackStack() }
        } else {
            null
        }

    BackHandler(enabled = canGoBack) {
        navController.popBackStack()
    }

    CompositionLocalProvider(
        LocalScreenBackAction provides backAction
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Carbon)
        ) {
            // Reserve space for the floating navigation bar so important
            // controls are never hidden behind it.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 76.dp)
            ) {
                content()
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
            ) {
                StrataTraceBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { route ->
                        navigateToRoot(
                            navController = navController,
                            route = route
                        )
                    }
                )
            }
        }
    }
}

private fun navigateToRoot(
    navController: NavHostController,
    route: String
) {
    navController.navigate(route) {
        // Keep one stable authenticated root stack instead of accumulating a
        // new screen every time a bottom-nav item is tapped. This makes both
        // the visible Back button and Android system Back predictable.
        popUpTo(Routes.PORTFOLIO) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = false
    }
}
