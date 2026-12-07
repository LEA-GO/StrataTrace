package za.co.stratatrace.mobile.ui

import androidx.compose.ui.res.stringResource
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import za.co.stratatrace.mobile.R
import za.co.stratatrace.mobile.core.di.AppContainer
import za.co.stratatrace.mobile.ui.navigation.Routes
import za.co.stratatrace.mobile.ui.navigation.StrataTraceNavGraph
import za.co.stratatrace.mobile.ui.theme.StrataTraceTheme

@Composable
fun StrataTraceRoot(
    container: AppContainer,
    initialAuthCallback: Uri?,
    workspaceLocked: Boolean = false,
    requestUnlock: () -> Unit = {}
) {
    StrataTraceTheme {

        val navController = rememberNavController()

        val viewModel: AppViewModel = viewModel(
            factory = AppViewModelFactory(
                container.repository
            )
        )

        val state by viewModel.state.collectAsState()

        val context = LocalContext.current

        // this changes the language used by the app
        LaunchedEffect(state.settings.language, state.settingsLoaded) {
            // Wait for persisted preferences: the default UI state is not the saved locale.
            if (!state.settingsLoaded) return@LaunchedEffect
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(
                    state.settings.language
                )
            )
        }

        // this handles a login callback when the app opens
        LaunchedEffect(initialAuthCallback) {

            if (initialAuthCallback != null) {

                viewModel.handleAuthUri(
                    initialAuthCallback
                ) {
                    navController.navigate(
                        Routes.PORTFOLIO
                    ) {
                        popUpTo(Routes.LOGIN) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            }
        }

        // this listens for login callbacks while the app is open
        LaunchedEffect(Unit) {

            container.authCallbackBus.collect { uri ->

                viewModel.handleAuthUri(uri) {
                    navController.navigate(
                        Routes.PORTFOLIO
                    ) {
                        popUpTo(Routes.LOGIN) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            }
        }

        LaunchedEffect(state.authenticationRequired) {
            if (state.authenticationRequired) {
                navController.navigate(Routes.LOGIN) {
                    popUpTo(Routes.PORTFOLIO) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }

        val snackbarHostState = remember {
            SnackbarHostState()
        }

        // Only actual success events may show a snackbar. Screen errors are
        // handled by the error card in the navigation graph, never this host.
        // Consume the event immediately to prevent a stale "Settings saved"
        // message from resurfacing when an error is dismissed.
        val snackbarScope = androidx.compose.runtime.rememberCoroutineScope()
        LaunchedEffect(state.snackbar) {
            val event = state.snackbar ?: return@LaunchedEffect
            viewModel.consumeSnackbar()
            snackbarScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(localizeKnownUiMessage(context, event))
            }
        }
        LaunchedEffect(state.errorMessage) {
            if (state.errorMessage != null) {
                snackbarHostState.currentSnackbarData?.dismiss()
            }
        }

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {

                SnackbarHost(
                    hostState = snackbarHostState
                )
            }
        ) { innerPadding ->

            // this applies the scaffold spacing to the app content
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {

                StrataTraceNavGraph(
                    navController = navController,
                    viewModel = viewModel,
                    container = container
                )
                if (workspaceLocked) {
                    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF101312)), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text(stringResource(R.string.locked_title), color = Color.White)
                            Button(onClick = requestUnlock) { Text(stringResource(R.string.unlock_securely)) }
                        }
                    }
                }
            }
        }
    }
}

// this changes known messages into the selected app language
private fun localizeKnownUiMessage(
    context: android.content.Context,
    message: String
): String {

    return when (message) {

        "Signed in securely." ->
            context.getString(
                R.string.msg_signed_in
            )

        "Development session started." ->
            context.getString(
                R.string.msg_dev_session
            )

        "Hosted API is not reachable. Storyboard data is retained for UI review." ->
            context.getString(
                R.string.msg_api_unreachable
            )

        "Observation saved." ->
            context.getString(
                R.string.msg_observation_saved
            )

        "Engineer decision recorded and audited." ->
            context.getString(
                R.string.msg_engineer_decision
            )

        "Settings saved." ->
            context.getString(
                R.string.msg_settings_saved
            )

        "Signed out." ->
            context.getString(
                R.string.msg_signed_out
            )

        "The operation could not be completed." ->
            context.getString(
                R.string.msg_operation_failed
            )

        else -> message
    }
}