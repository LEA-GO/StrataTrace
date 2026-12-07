package za.co.stratatrace.mobile.ui.feature.auth

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import androidx.compose.runtime.saveable.rememberSaveable
import za.co.stratatrace.mobile.BuildConfig
import za.co.stratatrace.mobile.R
import za.co.stratatrace.mobile.ui.components.*
import za.co.stratatrace.mobile.ui.theme.*
import androidx.compose.ui.res.stringResource


@Composable
fun SplashScreen(
    onContinue: () -> Unit
) {
    LaunchedEffect(Unit) {
        delay(1100)
        onContinue()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Carbon)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(
                    R.drawable.stratatrace_logo
                ),
                contentDescription = "StrataTrace app icon",
                modifier = Modifier
                    .size(170.dp)
                    .clip(
                        RoundedCornerShape(44.dp)
                    ),
                contentScale = ContentScale.Fit
            )

            Spacer(
                Modifier.height(28.dp)
            )

            Text(
                text = "StrataTrace",
                style =
                    MaterialTheme.typography.headlineLarge,
                color = WarmIvory
            )

            Spacer(
                Modifier.height(8.dp)
            )

            Text(
                text =
                    stringResource(R.string.splash_tagline),
                style =
                    MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )

            Spacer(
                Modifier.height(44.dp)
            )

            LinearProgressIndicator(
                modifier =
                    Modifier.width(110.dp),
                color = SignalOrange,
                trackColor = SurfaceCarbonAlt
            )

            Spacer(
                Modifier.height(12.dp)
            )

            Text(
                text =
                    stringResource(R.string.preparing_secure_workspace),
                style =
                    MaterialTheme.typography.labelMedium,
                color = SecondaryText
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    onSecureSignIn: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Carbon)
            .verticalScroll(
                rememberScrollState()
            )
            .padding(
                horizontal = 24.dp,
                vertical = 28.dp
            )
    ) {
        Image(
            painter = painterResource(
                R.drawable.stratatrace_logo
            ),
            contentDescription = null,
            modifier = Modifier
                .size(116.dp)
                .align(
                    Alignment.CenterHorizontally
                )
        )

        Spacer(
            Modifier.height(30.dp)
        )

        Text(
            text = stringResource(R.string.welcome_to_stratatrace),
            style =
                MaterialTheme.typography.headlineMedium,
            color = WarmIvory
        )

        Text(
            text =
                stringResource(R.string.field_intelligence_subtitle),
            style =
                MaterialTheme.typography.bodySmall,
            color = SecondaryText
        )

        Spacer(
            Modifier.height(20.dp)
        )

        StCard(
            borderColor = FieldOlive
        ) {
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(
                        FieldOlive.copy(
                            alpha = .12f
                        )
                    )
                    .align(
                        Alignment.CenterHorizontally
                    ),
                contentAlignment =
                    Alignment.Center
            ) {
                Icon(
                    imageVector =
                        Icons.Outlined.LockReset,
                    contentDescription = null,
                    tint = SignalOrange,
                    modifier =
                        Modifier.size(36.dp)
                )
            }
        }

        Spacer(
            Modifier.height(22.dp)
        )

        Text(
            text =
                stringResource(R.string.inspect_monitor_review),
            style =
                MaterialTheme.typography.titleLarge,
            color = WarmIvory
        )

        Spacer(
            Modifier.height(8.dp)
        )

        Text(
            text =
                stringResource(R.string.welcome_body),
            style =
                MaterialTheme.typography.bodyMedium,
            color = SecondaryText
        )

        Spacer(
            Modifier.height(22.dp)
        )

        FeatureLine(
            title = stringResource(R.string.capture_in_field),
            body =
                stringResource(R.string.capture_in_field_body),
            color = SignalOrange
        )

        FeatureLine(
            title = stringResource(R.string.work_resiliently),
            body =
                stringResource(R.string.work_resiliently_body),
            color = SteelBlue
        )

        FeatureLine(
            title = stringResource(R.string.engineer_review),
            body =
                stringResource(R.string.engineer_review_body),
            color = FieldOlive
        )

        Spacer(
            Modifier.height(28.dp)
        )

        PrimaryButton(
            text =
                stringResource(R.string.continue_secure_signin),
            onClick = onSecureSignIn,
            modifier =
                Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FeatureLine(
    title: String,
    body: String,
    color: Color
) {
    Row(
        modifier =
            Modifier.padding(
                vertical = 8.dp
            ),
        verticalAlignment =
            Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )

        Spacer(
            Modifier.width(12.dp)
        )

        Column {
            Text(
                text = title,
                style =
                    MaterialTheme.typography.labelLarge,
                color = WarmIvory
            )

            Spacer(
                Modifier.height(3.dp)
            )

            Text(
                text = body,
                style =
                    MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )
        }
    }
}


@Composable
private fun AuthHeader(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(SignalOrange.copy(alpha = .16f)),
                contentAlignment = Alignment.Center) {
                Text("S", style = MaterialTheme.typography.titleLarge, color = SignalOrange)
            }
            Spacer(Modifier.width(10.dp))
            Text("STRATATRACE", color = WarmIvory, style = MaterialTheme.typography.labelLarge,
                letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified)
        }
        Spacer(Modifier.height(50.dp))
        Text(title, color = WarmIvory, style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(7.dp))
        Text(subtitle, color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AuthInput(
    label: String,
    text: String,
    onChange: (String) -> Unit,
    password: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showPassword by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = if (password) androidx.compose.ui.text.input.KeyboardType.Password
                           else androidx.compose.ui.text.input.KeyboardType.Email
        ),
        visualTransformation = if (password && !showPassword)
            androidx.compose.ui.text.input.PasswordVisualTransformation()
            else androidx.compose.ui.text.input.VisualTransformation.None,
        trailingIcon = if (password) {{
            TextButton(onClick = { showPassword = !showPassword }) {
                Text(if (showPassword) "Hide" else "Show", color = SecondaryText)
            }
        }} else null,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = WarmIvory,
            unfocusedTextColor = WarmIvory,
            focusedBorderColor = SignalOrange,
            unfocusedBorderColor = BorderCarbon,
            focusedLabelColor = SignalOrange,
            unfocusedLabelColor = SecondaryText,
            cursorColor = SignalOrange,
            focusedContainerColor = SurfaceCarbon,
            unfocusedContainerColor = SurfaceCarbon
        )
    )
}

@Composable
fun LoginScreen(
    onRecoverAccess: () -> Unit,
    onCreateAccount: () -> Unit,
    onEmailAuthenticated: (String) -> Unit,
    busy: Boolean = false
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var waiting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val firebase = remember { com.google.firebase.auth.FirebaseAuth.getInstance() }

    Column(Modifier.fillMaxSize().background(Carbon)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 28.dp)) {
        AuthHeader("Welcome back.", "Access your engineering workspace securely.")
        Spacer(Modifier.height(38.dp))
        AuthInput("Organisation email", email, { email = it.trim(); error = null })
        Spacer(Modifier.height(12.dp))
        AuthInput("Password", password, { password = it; error = null }, password = true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onRecoverAccess) { Text(stringResource(R.string.forgot_password), color = SignalOrange) }
        }
        if (error != null) {
            Text(error!!, color = HighRed, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(stringResource(R.string.sign_in), onClick = {
            if (email.isBlank() || password.isBlank()) {
                error = "Enter your email and password."
            } else {
                waiting = true
                scope.launch {
                    try {
                        val result = firebase.signInWithEmailAndPassword(email.trim(), password).await()
                        val user = result.user ?: throw IllegalStateException("No account returned by Firebase")
                        user.reload().await()
                        if (!user.isEmailVerified) {
                            val verificationSent = runCatching { user.sendEmailVerification().await() }.isSuccess
                            firebase.signOut()
                            error = if (verificationSent)
                                "Verify your email to sign in. We've sent another verification link."
                            else "Verify your email before signing in. You can request a new verification email later."
                        } else {
                            val idToken = user.getIdToken(true).await().token
                                ?: throw IllegalStateException("Could not obtain your secure sign-in token")
                            onEmailAuthenticated(idToken)
                        }
                    } catch (failure: Exception) {
                        error = firebaseAuthMessage(failure, "Sign-in couldn't be completed.")
                    } finally { waiting = false }
                }
            }
        }, modifier = Modifier.fillMaxWidth(), enabled = !waiting && !busy,
            loading = waiting || busy)
        Spacer(Modifier.height(24.dp))
        Text("OR CONTINUE WITH", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            color = SecondaryText, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(14.dp))
        SecondaryButton(stringResource(R.string.continue_google), onClick = { launchSso(context, "google") },
            modifier = Modifier.fillMaxWidth(), accent = BorderCarbon)
        Spacer(Modifier.height(30.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.new_to_stratatrace), color = SecondaryText,
                style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onCreateAccount) { Text(stringResource(R.string.create_account), color = SignalOrange) }
        }
        Spacer(Modifier.height(40.dp))
        Text("Secure by design  •  Protected engineering records", color = SecondaryText,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center)
    }
}

@Composable
fun SignUpScreen(onBack: () -> Unit) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val firebase = remember { com.google.firebase.auth.FirebaseAuth.getInstance() }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var waiting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 28.dp)) {
        AuthHeader("Create account.", "A secure workspace for structural intelligence.")
        Spacer(Modifier.height(30.dp))
        if (!success) {
            AuthInput("Full name", name, { name = it })
            Spacer(Modifier.height(12.dp))
            AuthInput("Work email", email, { email = it.trim() })
            Spacer(Modifier.height(12.dp))
            AuthInput("Create password (8+ characters)", password, { password = it }, true)
            Spacer(Modifier.height(12.dp))
            AuthInput("Confirm password", confirm, { confirm = it }, true)
            Spacer(Modifier.height(10.dp))
            Text("By creating an account you agree to protect your organisation's engineering data.",
                style = MaterialTheme.typography.bodySmall, color = SecondaryText)
            Spacer(Modifier.height(18.dp))
            PrimaryButton(stringResource(R.string.create_account), onClick = {
                when {
                    name.trim().length < 2 -> message = "Enter your full name."
                    !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> message = "Enter a valid email address."
                    password.length < 8 -> message = "Use at least 8 password characters."
                    password != confirm -> message = "Passwords do not match."
                    else -> {
                        waiting = true; message = null
                        scope.launch {
                            try {
                                val result = firebase.createUserWithEmailAndPassword(email.trim(), password).await()
                                val user = result.user ?: error("Account was not created")
                                // Profile or mail transport failure must not be reported
                                // as failed registration; the account already exists.
                                runCatching {
                                    user.updateProfile(com.google.firebase.auth.UserProfileChangeRequest.Builder()
                                        .setDisplayName(name.trim()).build()).await()
                                }
                                val mailSent = runCatching { user.sendEmailVerification().await() }.isSuccess
                                firebase.signOut()
                                success = true
                                message = if (mailSent)
                                    "Account created. Check your inbox and verify your email before signing in."
                                else "Account created, but verification email could not be sent. Try signing in to request another link."
                            } catch (failure: Exception) {
                                message = firebaseAuthMessage(failure, "Account creation couldn't be completed.")
                            } finally { waiting = false }
                        }
                    }
                }
            }, modifier = Modifier.fillMaxWidth(), enabled = !waiting, loading = waiting)
        }
        if (message != null) {
            Spacer(Modifier.height(16.dp))
            StCard(borderColor = if (success) FieldOlive else HighRed) {
                Text(message!!, color = if (success) NormalGreen else HighRed,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(26.dp))
        SecondaryButton(if (success) "Continue to sign in" else "Already registered? Sign in",
            onClick = onBack, modifier = Modifier.fillMaxWidth(), accent = BorderCarbon)
    }
}

private fun launchSso(context: Context, provider: String) {
    val redirect = Uri.encode("stratatrace://auth/callback")
    val uri = Uri.parse("${BuildConfig.API_BASE_URL}api/v1/auth/sso/start/$provider?redirectUri=$redirect")
    CustomTabsIntent.Builder().setShowTitle(false).build().launchUrl(context, uri)
}

@Composable
fun RecoverAccessScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val firebase = remember { com.google.firebase.auth.FirebaseAuth.getInstance() }
    var email by rememberSaveable { mutableStateOf("") }
    var waiting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 28.dp)) {
        AuthHeader("Recover access.", "Reset your password securely using your email.")
        Spacer(Modifier.height(32.dp))
        AuthInput("Organisation email", email, { email = it.trim() })
        Spacer(Modifier.height(18.dp))
        PrimaryButton(stringResource(R.string.send_recovery_email), onClick = {
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                message = "Enter a valid email address."
            } else {
                waiting = true
                scope.launch {
                    try {
                        firebase.sendPasswordResetEmail(email).await()
                        message = "If this email belongs to an eligible account, recovery instructions have been sent."
                    } catch (failure: Exception) {
                        message = "Recovery couldn't be requested. Check your connection and try again."
                    } finally { waiting = false }
                }
            }
        }, modifier = Modifier.fillMaxWidth(), enabled = !waiting, loading = waiting)
        message?.let {
            Spacer(Modifier.height(14.dp))
            Text(it, color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(28.dp))
        SecondaryButton(stringResource(R.string.recover_google_account), onClick = {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                Uri.parse("https://accounts.google.com/signin/recovery")))
        }, modifier = Modifier.fillMaxWidth(), accent = BorderCarbon)
        Spacer(Modifier.height(20.dp))
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.back_to_signin), color = SignalOrange)
        }
    }
}

@Composable
fun BiometricSetupScreen(
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Carbon)
            .padding(24.dp)
    ) {
        ScreenTitle(
            title =
                stringResource(R.string.biometric_setup),
            subtitle =
                stringResource(R.string.secure_quick_reentry)
        )

        Spacer(
            Modifier.height(32.dp)
        )

        Box(
            modifier = Modifier
                .size(118.dp)
                .clip(CircleShape)
                .border(
                    width = 1.dp,
                    color = FieldOlive,
                    shape = CircleShape
                )
                .align(
                    Alignment.CenterHorizontally
                ),
            contentAlignment =
                Alignment.Center
        ) {
            Icon(
                imageVector =
                    Icons.Outlined.Fingerprint,
                contentDescription = null,
                tint = SignalOrange,
                modifier =
                    Modifier.size(58.dp)
            )
        }

        Spacer(
            Modifier.height(26.dp)
        )

        Text(
            text =
                stringResource(R.string.use_biometrics_quick),
            style =
                MaterialTheme.typography.titleLarge,
            color = WarmIvory,
            modifier =
                Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        Spacer(
            Modifier.height(8.dp)
        )

        Text(
            text =
                stringResource(R.string.secure_session_required),
            style =
                MaterialTheme.typography.bodySmall,
            color = SecondaryText,
            modifier =
                Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        Spacer(
            Modifier.height(28.dp)
        )

        StCard(
            borderColor = FieldOlive
        ) {
            SectionLabel(
                stringResource(R.string.security_rules)
            )

            Text(
                text =
                    stringResource(R.string.security_rule_device),
                style =
                    MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )

            Text(
                text =
                    stringResource(R.string.security_rule_sensitive),
                style =
                    MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )

            Text(
                text =
                    stringResource(R.string.security_rule_identity),
                style =
                    MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )
        }

        Spacer(
            Modifier.weight(1f)
        )

        PrimaryButton(
            text =
                stringResource(R.string.enable_biometrics),
            onClick = onDone,
            modifier =
                Modifier.fillMaxWidth(),
            enabled = false
        )

        Spacer(
            Modifier.height(10.dp)
        )

        SecondaryButton(
            text = stringResource(R.string.not_now),
            onClick = onDone,
            modifier =
                Modifier.fillMaxWidth()
        )
    }
}


/** Maps actionable Firebase authentication failures without exposing secrets. */
private fun firebaseAuthMessage(failure: Exception, fallback: String): String {
    return when (failure) {
        is com.google.firebase.auth.FirebaseAuthUserCollisionException ->
            "An account with this email already exists. Sign in or use password recovery."
        is com.google.firebase.auth.FirebaseAuthWeakPasswordException ->
            "Choose a stronger password with at least eight characters."
        is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException ->
            "The email or password is invalid. Check your details and try again."
        is com.google.firebase.FirebaseNetworkException ->
            "Could not reach Firebase. Check internet access and try again."
        is com.google.firebase.FirebaseTooManyRequestsException ->
            "Too many attempts. Wait a few minutes and try again."
        is com.google.firebase.auth.FirebaseAuthException -> when (failure.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Email/password sign-in is not enabled in this Firebase project. Enable it under Firebase Authentication providers."
            "ERROR_USER_DISABLED" -> "This account has been disabled. Contact your organisation administrator."
            "ERROR_INVALID_API_KEY", "ERROR_APP_NOT_AUTHORIZED" ->
                "The app's Firebase configuration is not authorized for authentication."
            else -> "$fallback Please try again or use another sign-in method."
        }
        else -> "$fallback Check your connection and try again."
    }
}
