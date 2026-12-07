package za.co.stratatrace.mobile.ui.feature.operations

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.content.Intent
import android.content.Context
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import za.co.stratatrace.mobile.domain.model.StructureSummary
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import za.co.stratatrace.mobile.domain.model.CaseSummary
import za.co.stratatrace.mobile.domain.model.AnalysisResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import za.co.stratatrace.mobile.domain.model.UserSettings
import za.co.stratatrace.mobile.ui.components.*
import za.co.stratatrace.mobile.ui.theme.*
import androidx.compose.ui.res.stringResource
import za.co.stratatrace.mobile.R

@Composable
fun OfflineQueueScreen(
    onConflict: () -> Unit,
    pendingOperations: List<za.co.stratatrace.mobile.data.offline.PendingOperation>,
    unresolvedCount: Int,
    onSyncNow: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(18.dp)) {
        ScreenTitle(stringResource(R.string.offline_queue), stringResource(R.string.offline_queue_subtitle))
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(pendingOperations.size.toString(), stringResource(R.string.pending_lower), Modifier.weight(1f), MineralSand)
            MetricCard(unresolvedCount.toString(), stringResource(R.string.conflict_lower), Modifier.weight(1f), SignalOrange)
        }
        Spacer(Modifier.height(20.dp))
        SectionLabel(stringResource(R.string.pending_operations))
        Spacer(Modifier.height(10.dp))
        if (pendingOperations.isEmpty()) Text(stringResource(R.string.no_pending_operations), color = SecondaryText)
        pendingOperations.forEach { operation ->
            QueueItem(
                "Operation #${operation.id} • ${operation.type.replace('_', ' ')}",
                "Case ${operation.targetId} • Attempts: ${operation.attempts}" +
                    (operation.lastError?.let { " • $it" } ?: ""),
                if (operation.lastError == null) "PENDING" else "RETRYING",
                if (operation.lastError == null) WatchAmber else SignalOrange
            )
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(stringResource(R.string.sync_now), onSyncNow, Modifier.fillMaxWidth())
        if (unresolvedCount > 0) {
            Spacer(Modifier.height(12.dp))
            SecondaryButton(stringResource(R.string.resolve_manually), onConflict, Modifier.fillMaxWidth(), BorderCarbon)
        }
    }
}

@Composable
private fun QueueItem(title: String, subtitle: String, status: String, color: Color) {
    StCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = WarmIvory, style = MaterialTheme.typography.titleMedium)
            Text(status, color = color, style = MaterialTheme.typography.labelMedium)
        }
        Text(subtitle, color = SecondaryText, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun ConflictResolutionScreen(
    unresolved: List<za.co.stratatrace.mobile.data.offline.PendingOperation>,
    onDone: () -> Unit,
    onRetry: (Long) -> Unit,
    onOpenCase: (String) -> Unit
) {
    var confirmId by remember { mutableStateOf<Long?>(null) }
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(18.dp)) {
        ScreenTitle(stringResource(R.string.resolve_sync_issues), "Your unsent field observations remain on this device")
        Spacer(Modifier.height(16.dp))
        StCard(borderColor = WatchAmber) {
            Text("${unresolved.size} observation(s) need attention", color = WarmIvory,
                style = MaterialTheme.typography.titleMedium)
            Text("A conflicting or rejected observation cannot be safely sent automatically. Inspect the latest case before choosing to retry. Nothing is discarded without your action.",
                color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(16.dp))
        unresolved.forEach { op ->
            StCard(modifier = Modifier.padding(bottom = 12.dp)) {
                Text("Observation #${op.id}", color = WarmIvory, style = MaterialTheme.typography.titleMedium)
                Text("Case: ${op.targetId}", color = SecondaryText, style = MaterialTheme.typography.bodySmall)
                Text("Attempts: ${op.attempts} · ${op.lastError ?: stringResource(R.string.requires_review)}",
                    color = WatchAmber, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                SecondaryButton(stringResource(R.string.review_latest_case), { onOpenCase(op.targetId) }, Modifier.fillMaxWidth(), BorderCarbon)
                Spacer(Modifier.height(8.dp))
                PrimaryButton(stringResource(R.string.retry_after_review), { confirmId = op.id }, Modifier.fillMaxWidth())
            }
        }
        if (unresolved.isEmpty()) {
            Text(stringResource(R.string.no_unresolved_operations), color = SecondaryText)
        }
        Spacer(Modifier.height(10.dp))
        SecondaryButton(stringResource(R.string.back_to_sync), onDone, Modifier.fillMaxWidth(), BorderCarbon)
    }
    confirmId?.let { id ->
        AlertDialog(onDismissRequest = { confirmId = null },
            title = { Text(stringResource(R.string.retry_observation)) },
            text = { Text("Only retry after reviewing the latest monitoring case. If its version has changed again, the operation will remain flagged for review.") },
            confirmButton = { TextButton(onClick = { onRetry(id); confirmId = null }) { Text(stringResource(R.string.retry)) } },
            dismissButton = { TextButton(onClick = { confirmId = null }) { Text(stringResource(R.string.cancel)) } })
    }
}

/** Real operational events, not demo placeholders or unconditional redirects. */
@Composable
fun NotificationsScreen(
    onOpenCase: (String) -> Unit,
    container: za.co.stratatrace.mobile.core.di.AppContainer
) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<za.co.stratatrace.mobile.data.remote.dto.OperationalEventDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    fun reload() {
        if (loading && items.isNotEmpty()) return
        scope.launch {
            loading = true
            try {
                items = container.api.getOperationalEvents()
                error = null
            } catch (ex: retrofit2.HttpException) {
                error = when (ex.code()) {
                    401 -> "Your session has expired. Sign in again, then refresh activity."
                    403 -> "Your account doesn't have permission to see this activity."
                    404 -> "The activity endpoint is unavailable. Check that the current API is deployed."
                    in 500..599 -> "The StrataTrace server couldn't load activity (HTTP ${ex.code()}). Try again shortly."
                    else -> "Activity couldn't be loaded (HTTP ${ex.code()})."
                }
                android.util.Log.w("StrataTraceApi", "Activity refresh HTTP ${ex.code()}")
            } catch (ex: java.io.IOException) {
                error = "Can't reach the StrataTrace server. Check your internet connection and retry; the free server may be waking up."
                android.util.Log.w("StrataTraceApi", "Activity refresh network failure", ex)
            } catch (ex: Exception) {
                error = "Activity couldn't be loaded. Please try again."
                android.util.Log.e("StrataTraceApi", "Unexpected activity refresh failure", ex)
            } finally { loading = false }
        }
    }
    LaunchedEffect(Unit) { reload() }
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(18.dp)) {
        ScreenTitle(stringResource(R.string.activity_label), "Engineering events, inspections and reviews")
        Spacer(Modifier.height(18.dp))
        SecondaryButton(if (loading) "Refreshing…" else "Refresh activity", { reload() }, Modifier.fillMaxWidth(), BorderCarbon)
        if (loading) {
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = SignalOrange)
        }
        error?.let {
            Spacer(Modifier.height(14.dp))
            StCard(borderColor = HighRed) {
                Text(stringResource(R.string.activity_unavailable), color = WarmIvory, style = MaterialTheme.typography.titleMedium)
                Text(it, color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (!loading && error == null && items.isEmpty()) {
            Spacer(Modifier.height(14.dp))
            StCard {
                Text(stringResource(R.string.activity_none), color = WarmIvory, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.activity_none_desc),
                    color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (items.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("RECENT EVENTS  ·  ${items.size}", color = MineralSand, style = MaterialTheme.typography.labelMedium)
        }
        items.forEach { event ->
            val caseId = extractEventCaseId(event.payloadJson)
            val title = event.category.replace('_', ' ').lowercase()
                .replaceFirstChar { it.uppercase() }
            val message = describeEvent(event.category, event.payloadJson)
            Spacer(Modifier.height(10.dp))
            NotificationCard(title, message,
                event.createdAt.substringBefore('T').ifBlank { "Recorded" },
                if (event.category == "CRITICAL_RISK") HighRed else SteelBlue,
                if (caseId != null) ({ onOpenCase(caseId) }) else null)
        }
        Spacer(Modifier.height(20.dp))
    }
}

private fun extractEventCaseId(payloadJson: String): String? = runCatching {
    val json = org.json.JSONObject(payloadJson)
    listOf("CaseId", "caseId").firstNotNullOfOrNull { key ->
        json.optString(key).takeIf { it.isNotBlank() && it != "null" }
    }?.takeIf { runCatching { java.util.UUID.fromString(it) }.isSuccess }
}.getOrNull()

private fun describeEvent(category: String, payloadJson: String): String = runCatching {
    val json = org.json.JSONObject(payloadJson)
    val code = json.optString("CaseCode", json.optString("caseCode", ""))
    val risk = json.optString("RiskTier", json.optString("riskTier", ""))
    val case = code.ifBlank { "Monitoring case" }
    when (category) {
        "CASE_CREATED" -> "$case created"
        "OBSERVATION_SAVED" -> "A new observation was saved for $case"
        "CRITICAL_RISK" -> "$case requires urgent attention${if (risk.isNotBlank()) " · $risk risk" else ""}"
        "REVIEW_SAVED", "ENGINEER_REVIEW" -> "Engineer review updated for $case"
        else -> "Engineering activity recorded${if (code.isNotBlank()) " · $code" else ""}"
    }
}.getOrElse { "Engineering activity recorded" }

@Composable
private fun NotificationCard(
    title: String,
    body: String,
    status: String,
    color: Color,
    onClick: (() -> Unit)? = null
) {
    StCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("●  $title", color = WarmIvory, style = MaterialTheme.typography.titleMedium)
            Text(status, color = color, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(6.dp))
        Text(body, color = SecondaryText, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun SettingsScreen(
    current: UserSettings,
    onSave: (UserSettings) -> Unit,
    onSignOut: () -> Unit = {}
) {
    var biometrics by remember(current) { mutableStateOf(current.biometricsEnabled) }
    var fallback by remember(current) { mutableStateOf(current.deviceCredentialFallback) }
    var screenshots by remember(current) { mutableStateOf(current.protectScreenshots) }
    var language by remember(current) {
        mutableStateOf(current.language)
    }
    var uploadQuality by remember(current) {
        mutableStateOf(current.uploadQuality)
    }
    var syncBehaviour by remember(current) {
        mutableStateOf(current.syncBehaviour)
    }
    var critical by remember(current) { mutableStateOf(current.criticalRiskNotifications) }
    var reviews by remember(current) { mutableStateOf(current.reviewNotifications) }
    var sync by remember(current) { mutableStateOf(current.syncNotifications) }
Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp)) {
        ScreenTitle(
            stringResource(R.string.settings_title),
            stringResource(R.string.settings_subtitle)
        )

        Spacer(Modifier.height(18.dp))

        Text(
            stringResource(R.string.session_security),
            color = SecondaryText,
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(8.dp))

        StCard {
            SettingSwitch(
                stringResource(R.string.enable_biometrics),
                biometrics
            ) { biometrics = it }

            SettingSwitch(
                stringResource(R.string.device_credential_fallback),
                fallback
            ) { fallback = it }

            SettingSwitch(
                stringResource(R.string.protect_screenshots),
                screenshots
            ) { screenshots = it }
        }

        Spacer(Modifier.height(18.dp))

        Text(
            stringResource(R.string.language),
            color = SecondaryText,
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(8.dp))

        SettingDropdown(
            label = stringResource(R.string.preferred_language),
            value = language,
            options = listOf(
                SettingOption(
                    value = "en",
                    label = stringResource(R.string.language_english)
                ),
                SettingOption(
                    value = "zu",
                    label = stringResource(R.string.language_zulu)
                ),
                SettingOption(
                    value = "af",
                    label = stringResource(R.string.language_afrikaans)
                )
            ),
            onSelected = {
                language = it
            }
        )

        Spacer(Modifier.height(18.dp))

        Text(
            stringResource(R.string.image_upload_quality),
            color = SecondaryText,
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(8.dp))

        SettingDropdown(
            label = stringResource(R.string.upload_quality),
            value = uploadQuality,
            options = listOf(
                SettingOption(
                    value = "Low",
                    label = stringResource(R.string.upload_quality_low)
                ),
                SettingOption(
                    value = "Balanced",
                    label = stringResource(R.string.upload_quality_balanced)
                ),
                SettingOption(
                    value = "High",
                    label = stringResource(R.string.upload_quality_high)
                )
            ),
            onSelected = {
                uploadQuality = it
            }
        )

        Spacer(Modifier.height(18.dp))

        Text(
            stringResource(R.string.sync_behaviour),
            color = SecondaryText,
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(8.dp))

        SettingDropdown(
            label = stringResource(R.string.sync_behaviour),
            value = syncBehaviour,
            options = listOf(
                SettingOption(
                    value = "Upload on Wi-Fi only",
                    label = stringResource(R.string.sync_wifi_only)
                ),
                SettingOption(
                    value = "Upload on Wi-Fi and mobile data",
                    label = stringResource(R.string.sync_wifi_mobile)
                ),
                SettingOption(
                    value = "Manual sync",
                    label = stringResource(R.string.sync_manual)
                )
            ),
            onSelected = {
                syncBehaviour = it
            }
        )

        Spacer(Modifier.height(18.dp))

        Text(
            stringResource(R.string.notification_preferences),
            color = SecondaryText,
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(8.dp))

        StCard {
            SettingSwitch(
                stringResource(R.string.critical_risks),
                critical
            ) { critical = it }

            SettingSwitch(
                stringResource(R.string.engineer_reviews),
                reviews
            ) { reviews = it }

            SettingSwitch(
                stringResource(R.string.sync_alerts),
                sync
            ) { sync = it }
        }

        Spacer(Modifier.height(18.dp))

        StCard(borderColor = FieldOlive) {

            Text(
                stringResource(R.string.about_build),
                color = SecondaryText,
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                stringResource(R.string.build_version),
                color = WarmIvory,
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                stringResource(R.string.offline_architecture),
                color = SecondaryText,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(Modifier.height(22.dp))
        PrimaryButton(
            stringResource(R.string.save_settings),
            onClick = {
                onSave(
                    current.copy(
                        biometricsEnabled = biometrics,
                        deviceCredentialFallback = fallback,
                        protectScreenshots = screenshots,
                        language = language,
                        uploadQuality = uploadQuality,
                        syncBehaviour = syncBehaviour,
                        criticalRiskNotifications = critical,
                        reviewNotifications = reviews,
                        syncNotifications = sync

                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(18.dp))
        SecondaryButton(stringResource(R.string.sign_out_securely), onClick = onSignOut,
            modifier = Modifier.fillMaxWidth(), accent = HighRed)
        Spacer(Modifier.height(18.dp))
    }
}

data class SettingOption(
    val value: String,
    val label: String
)

@Composable
fun SettingDropdown(
    label: String,
    value: String,
    options: List<SettingOption>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.value == value }?.label ?: value

    Box(modifier = Modifier.fillMaxWidth()) {
        SecondaryButton(
            text = "$label: $selectedLabel",
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
            accent = FieldOlive
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(SurfaceCarbon)
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label, color = WarmIvory) },
                    onClick = {
                        onSelected(option.value)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun SettingSwitch(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), color = WarmIvory, style = MaterialTheme.typography.bodySmall)
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = WarmIvory,
                checkedTrackColor = FieldOlive,
                uncheckedThumbColor = WarmIvory,
                uncheckedTrackColor = BorderCarbon
            )
        )
    }
}

/**
 * Resolves QR content only against the signed-in user's loaded structures.
 * Does not guess a match or navigate to a different asset on failure.
 * Supports plain asset codes, UUIDs and URLs with assetCode/structureId/code.
 */
internal fun matchScannedStructure(raw: String, structures: List<StructureSummary>): StructureSummary? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val candidates = mutableSetOf(trimmed)
    runCatching {
        val uri = Uri.parse(trimmed)
        listOf("assetCode", "asset", "code", "structureId", "structure", "id").forEach { key ->
            uri.getQueryParameter(key)?.trim()?.takeIf { it.isNotEmpty() }?.let(candidates::add)
        }
        uri.lastPathSegment?.trim()?.takeIf { it.isNotEmpty() }?.let(candidates::add)
    }
    return structures.singleOrNull { structure ->
        candidates.any { it.equals(structure.assetCode, ignoreCase = true) ||
            it.equals(structure.structureId, ignoreCase = true) }
    }
}

@Composable
fun QrScannerScreen(
    structures: List<StructureSummary>,
    onResolve: (String) -> Unit
) {
    val context = LocalContext.current
    var assetCode by rememberSaveable { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val notFound = stringResource(R.string.qr_asset_not_found)
    val scanFailure = stringResource(R.string.qr_scan_failed)
    val nothingLoaded = stringResource(R.string.qr_no_structures)

    fun resolve(code: String) {
        assetCode = code.trim()
        val structure = matchScannedStructure(assetCode, structures)
        if (structure == null) {
            error = if (structures.isEmpty()) nothingLoaded else notFound
        } else {
            error = null
            onResolve(structure.structureId)
        }
    }

    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(18.dp)) {
        ScreenTitle(stringResource(R.string.qr_scanner), stringResource(R.string.qr_scanner_subtitle))
        Spacer(Modifier.height(18.dp))
        StCard {
            Box(
                Modifier.fillMaxWidth().height(190.dp).border(1.dp, BorderCarbon, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.QrCodeScanner, null, tint = MineralSand, modifier = Modifier.size(112.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.qr_camera_instructions), color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(14.dp))
            PrimaryButton(stringResource(R.string.qr_open_camera), onClick = {
                if (scanning) return@PrimaryButton
                scanning = true
                error = null
                val scanner = GmsBarcodeScanning.getClient(
                    context,
                    GmsBarcodeScannerOptions.Builder()
                        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                        .enableAutoZoom()
                        .build()
                )
                scanner.startScan()
                    .addOnSuccessListener { barcode ->
                        scanning = false
                        barcode.rawValue?.let(::resolve) ?: run { error = scanFailure }
                    }
                    .addOnCanceledListener { scanning = false }
                    .addOnFailureListener { exception ->
                        scanning = false
                        error = "${scanFailure}: ${exception.localizedMessage ?: ""}"
                    }
            }, modifier = Modifier.fillMaxWidth(), enabled = !scanning, loading = scanning)
        }
        Spacer(Modifier.height(18.dp))
        StField(
            stringResource(R.string.manual_asset_code),
            assetCode,
            error = error,
            onValueChange = { assetCode = it; error = null }
        )
        Spacer(Modifier.height(14.dp))
        PrimaryButton(stringResource(R.string.resolve_structure), onClick = { resolve(assetCode) },
            modifier = Modifier.fillMaxWidth(), enabled = assetCode.isNotBlank())
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.qr_manual_hint), color = SecondaryText, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun CriticalAlertScreen(
    caseSummary: CaseSummary?,
    analysis: AnalysisResult,
    onOpenCase: () -> Unit,
    onTrend: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(18.dp)) {
        ScreenTitle(stringResource(R.string.critical_alert), stringResource(R.string.risk_escalation))
        Spacer(Modifier.height(18.dp))
        if (caseSummary == null) {
            EmptyState("No case selected", "Open a monitoring case to view its latest risk information.")
            return@Column
        }
        StCard(borderColor = if (analysis.riskTier == "HIGH") SignalOrange else BorderCarbon) {
            Text("${caseSummary.caseCode} • ${caseSummary.title}", color = WarmIvory, style = MaterialTheme.typography.titleLarge)
            Text("Current assessment: ${analysis.riskTier}", color = SecondaryText)
        }
        Spacer(Modifier.height(12.dp))
        StCard {
            SectionLabel(stringResource(R.string.why_alert_fired))
            if (analysis.contributingRules.isEmpty()) Text("No contributing rules available yet.", color = SecondaryText)
            analysis.contributingRules.forEach { Text("• $it", color = SecondaryText) }
            KeyValueRow(stringResource(R.string.current_width), "%.2f mm".format(analysis.currentWidthMm))
            KeyValueRow(stringResource(R.string.growth_rate), "%.3f mm/day".format(analysis.growthRateMmPerDay))
        }
        Spacer(Modifier.height(12.dp))
        StCard {
            SectionLabel(stringResource(R.string.affected_asset))
            Text(caseSummary.structureName, color = WarmIvory)
        }
        Spacer(Modifier.height(18.dp))
        PrimaryButton(stringResource(R.string.open_monitoring_case), onOpenCase, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        SecondaryButton(stringResource(R.string.view_trend), onTrend, Modifier.fillMaxWidth())
    }
}

@Composable
fun ReportPreviewScreen(caseSummary: CaseSummary?, analysis: AnalysisResult, onExport: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(18.dp)) {
        ScreenTitle(stringResource(R.string.report_preview), "Monitoring case report")
        Spacer(Modifier.height(16.dp))
        StCard {
            Text("Case: ${caseSummary?.caseCode ?: "No case selected"}", color = WarmIvory)
            Text("Structure: ${caseSummary?.structureName ?: "Unknown"}", color = SecondaryText)
            Text("Risk tier: ${analysis.riskTier}", color = SignalOrange)
            Text("Latest width: ${"%.2f".format(analysis.currentWidthMm)} mm", color = WarmIvory)
            Text("Growth rate: ${"%.3f".format(analysis.growthRateMmPerDay)} mm/day", color = WarmIvory)
        }
        Spacer(Modifier.height(18.dp))
        PrimaryButton("Export actual PDF", onExport, Modifier.fillMaxWidth())
    }
}

@Composable
fun ExportReportScreen(caseSummary: CaseSummary?, analysis: AnalysisResult, onPreview: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }
    var exportedUri by remember { mutableStateOf<Uri?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            try {
                val pdf = createMonitoringPdf(caseSummary, analysis)
                context.contentResolver.openOutputStream(uri)?.use { pdf.writeTo(it) }
                    ?: error("Could not open selected destination")
                pdf.close()
                exportedUri = uri
                message = "PDF saved successfully."
            } catch (ex: Exception) { message = ex.message ?: "Unable to export PDF." }
        }
    }
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(18.dp)) {
        ScreenTitle(stringResource(R.string.export_report), caseSummary?.caseCode ?: "Current case")
        Spacer(Modifier.height(18.dp))
        Text("The PDF will contain the selected case and its current risk analysis.", color = SecondaryText)
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Save PDF", { if (caseSummary != null) launcher.launch("${caseSummary.caseCode}-report.pdf") else message = "Open a case before exporting." }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        SecondaryButton("Share saved PDF", {
            val uri = exportedUri
            if (uri == null) message = "Save the PDF first."
            else {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share StrataTrace report"))
            }
        }, Modifier.fillMaxWidth())
        if (message.isNotBlank()) { Spacer(Modifier.height(12.dp)); Text(message, color = WarmIvory) }
        Spacer(Modifier.height(14.dp))
        SecondaryButton(stringResource(R.string.back_report_preview), onPreview, Modifier.fillMaxWidth())
    }
}

/** Printable field-monitoring report. Multi-page output preserves long engineer notes. */
private fun createMonitoringPdf(caseSummary: CaseSummary?, analysis: AnalysisResult): PdfDocument {
    val pdf = PdfDocument()
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(26, 31, 30) }
    val orange = android.graphics.Color.rgb(186, 82, 38)
    val paperWidth = 595
    val paperHeight = 842
    val left = 44f
    val right = 548f
    var pageNumber = 0
    var page: PdfDocument.Page? = null
    var y = 0f
    fun newPage() {
        page?.let(pdf::finishPage)
        pageNumber += 1
        page = pdf.startPage(PdfDocument.PageInfo.Builder(paperWidth, paperHeight, pageNumber).create())
        val canvas = page!!.canvas
        canvas.drawColor(android.graphics.Color.WHITE)
        ink.color = orange; ink.textSize = 22f; ink.isFakeBoldText = true
        canvas.drawText("STRATATRACE", left, 65f, ink)
        ink.color = android.graphics.Color.DKGRAY; ink.textSize = 9.5f; ink.isFakeBoldText = false
        canvas.drawText("FIELD MONITORING  /  REPORT", left, 86f, ink)
        canvas.drawLine(left, 99f, right, 99f, ink)
        canvas.drawText("Page $pageNumber", right - 42f, 815f, ink)
        y = 125f
    }
    fun writeLine(text: String, size: Float = 12f, bold: Boolean = false, color: Int = android.graphics.Color.DKGRAY) {
        ink.textSize = size
        ink.isFakeBoldText = bold
        ink.color = color
        val words = text.split(' ')
        val lines = mutableListOf<String>()
        var line = ""
        for (word in words) {
            val trial = if (line.isBlank()) word else "$line $word"
            if (ink.measureText(trial) > right - left && line.isNotBlank()) {
                lines.add(line); line = word
            } else line = trial
        }
        if (line.isNotEmpty()) lines.add(line)
        if (lines.isEmpty()) lines.add("—")
        for (segment in lines) {
            if (y > 760f) newPage()
            ink.textSize = size; ink.isFakeBoldText = bold; ink.color = color
            page!!.canvas.drawText(segment.take(200), left, y, ink)
            y += if (size > 14) 25f else 18f
        }
    }
    fun heading(title: String) {
        y += 14f
        if (y > 742f) newPage()
        writeLine(title, 15f, true, orange)
        y += 5f
    }
    newPage()
    writeLine("Structural monitoring report", 19f, true)
    y += 12f
    heading("Case identification")
    writeLine("Case reference: ${caseSummary?.caseCode ?: "Not selected"}")
    writeLine("Title: ${caseSummary?.title ?: "Not provided"}")
    writeLine("Structure: ${caseSummary?.structureName ?: "Not provided"}")
    writeLine("Date generated (UTC): ${java.time.Instant.now()}")
    heading("Observed condition and risk")
    writeLine("Risk category: ${analysis.riskTier}", 13f, true)
    writeLine("Latest recorded width: ${"%.2f".format(java.util.Locale.US, analysis.currentWidthMm)} mm")
    writeLine("Estimated growth rate: ${"%.3f".format(java.util.Locale.US, analysis.growthRateMmPerDay)} mm per day")
    heading("Risk assessment criteria")
    if (analysis.contributingRules.isEmpty()) writeLine("No contributing rules were returned for this case.")
    analysis.contributingRules.forEach { writeLine("• $it") }
    heading("Warnings and required attention")
    if (analysis.warnings.isEmpty()) writeLine("No warnings were returned for this case.")
    analysis.warnings.forEach { writeLine("• $it") }
    heading("Professional interpretation")
    writeLine("This report reproduces the current case data and algorithmic risk classification. A qualified engineer must independently assess structural safety and determine any interventions.")
    page?.let(pdf::finishPage)
    return pdf
}
