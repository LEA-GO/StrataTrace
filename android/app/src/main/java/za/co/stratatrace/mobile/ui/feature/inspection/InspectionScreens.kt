package za.co.stratatrace.mobile.ui.feature.inspection

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.first
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import za.co.stratatrace.mobile.core.di.AppContainer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import za.co.stratatrace.mobile.R
import za.co.stratatrace.mobile.domain.analysis.RiskClassifier
import za.co.stratatrace.mobile.domain.model.AnalysisResult
import za.co.stratatrace.mobile.domain.model.CaseSummary
import za.co.stratatrace.mobile.domain.model.SubmittedReview
import za.co.stratatrace.mobile.domain.validation.InspectionValidator
import za.co.stratatrace.mobile.ui.components.*
import za.co.stratatrace.mobile.ui.theme.*
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun NewMonitoringCaseScreen(
    isSubmitting: Boolean,
    submissionError: String?,
    onDismissSubmissionError: () -> Unit,
    structure: za.co.stratatrace.mobile.domain.model.StructureDetail?,
    onCreate: (String, String, String, String, String) -> Unit
) {
    var selectedElementId by rememberSaveable(structure?.structureId) { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var severity by rememberSaveable { mutableStateOf("") }

    var titleError by remember {
        mutableStateOf<String?>(null)
    }

    var categoryError by remember {
        mutableStateOf<String?>(null)
    }

    var severityError by remember {
        mutableStateOf<String?>(null)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Carbon)
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = 18.dp,
                vertical = 18.dp
            )
    ) {
        ScreenTitle(
            stringResource(R.string.new_monitoring_case),
            stringResource(R.string.new_case_subtitle)
        )

        Spacer(
            Modifier.height(20.dp)
        )

        submissionError?.let { error ->
            ErrorState(
                title = stringResource(
                    R.string.case_creation_failed
                ),
                message = error,
                secondaryActionLabel = stringResource(
                    R.string.ui_dismiss
                ),
                onSecondaryAction = onDismissSubmissionError
            )

            Spacer(
                Modifier.height(12.dp)
            )
        }

        StField(
            stringResource(R.string.structure_label),
            structure?.name ?: "No structure selected"
        )

        Spacer(
            Modifier.height(10.dp)
        )

        Text(stringResource(R.string.element_label), color = SecondaryText)
        Spacer(Modifier.height(8.dp))
        if (structure?.elements.isNullOrEmpty()) {
            Text(stringResource(R.string.no_structure_elements), color = WatchAmber)
        } else {
            structure!!.elements.forEach { element ->
                val selected = selectedElementId == element.elementId
                StCard(modifier = Modifier.padding(bottom = 8.dp),
                    borderColor = if (selected) SignalOrange else BorderCarbon,
                    onClick = { selectedElementId = element.elementId }) {
                    Text(element.label, color = WarmIvory)
                    Text("${element.type} • ${element.subtitle}", color = SecondaryText,
                        style = MaterialTheme.typography.bodySmall)
                    if (selected) Text("Selected", color = SignalOrange)
                }
            }
        }

        Spacer(
            Modifier.height(10.dp)
        )

        StField(
            stringResource(R.string.case_title),
            title,
            supporting = stringResource(
                R.string.case_title_supporting
            ),
            error = titleError,
            onValueChange = {
                title = it

                if (titleError != null) {
                    titleError =
                        InspectionValidator
                            .validateCaseTitle(it)
                }
            }
        )

        Spacer(
            Modifier.height(10.dp)
        )

        StField(
            stringResource(R.string.defect_category),
            category,
            supporting = stringResource(
                R.string.defect_category_supporting
            ),
            error = categoryError,
            onValueChange = {
                category = it

                if (categoryError != null) {
                    categoryError =
                        InspectionValidator
                            .validateDefectCategory(it)
                }
            }
        )

        Spacer(
            Modifier.height(20.dp)
        )

        Text(
            stringResource(
                R.string.severity_at_intake
            ),
            style =
                MaterialTheme.typography.bodySmall,
            color = SecondaryText
        )

        Spacer(
            Modifier.height(8.dp)
        )

        Row(
            horizontalArrangement =
                Arrangement.spacedBy(8.dp)
        ) {
            SeverityChoice(
                stringResource(R.string.low),
                severity == "Low",
                NormalGreen
            ) {
                severity = "Low"
                severityError = null
            }

            SeverityChoice(
                stringResource(R.string.moderate),
                severity == "Moderate",
                WatchAmber
            ) {
                severity = "Moderate"
                severityError = null
            }

            SeverityChoice(
                stringResource(R.string.high),
                severity == "High",
                SignalOrange
            ) {
                severity = "High"
                severityError = null
            }
        }

        severityError?.let { error ->
            Spacer(
                Modifier.height(6.dp)
            )

            Text(
                text = error,
                style =
                    MaterialTheme.typography.bodySmall,
                color =
                    MaterialTheme.colorScheme.error
            )
        }

        Spacer(
            Modifier.height(18.dp)
        )

        StCard(
            borderColor = FieldOlive
        ) {
            SectionLabel(
                stringResource(
                    R.string.location_context
                )
            )

            Spacer(
                Modifier.height(6.dp)
            )

            Text(
                stringResource(
                    R.string.location_context_body
                ),
                style =
                    MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )

            Spacer(
                Modifier.height(10.dp)
            )

            Row(
                horizontalArrangement =
                    Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(
                    stringResource(
                        R.string.longitudinal_defect
                    ),
                    color = FieldOlive
                )

                StatusPill(
                    stringResource(
                        R.string.requires_review
                    ),
                    color = SignalOrange
                )
            }
        }

        Spacer(
            Modifier.height(28.dp)
        )

        PrimaryButton(
            if (isSubmitting) {
                stringResource(
                    R.string.creating_case
                )
            } else {
                stringResource(
                    R.string.create_case
                )
            },
            onClick = {
                titleError =
                    InspectionValidator
                        .validateCaseTitle(title)

                categoryError =
                    InspectionValidator
                        .validateDefectCategory(
                            category
                        )

                severityError =
                    InspectionValidator
                        .validateSeverity(severity)

                if (
                    titleError == null &&
                    categoryError == null &&
                    severityError == null &&
                    structure != null &&
                    selectedElementId.isNotBlank() &&
                    structure.elements.any { it.elementId == selectedElementId }
                ) {
                    onCreate(
                        structure!!.structureId,
                        selectedElementId,
                        title.trim(),
                        category
                            .trim()
                            .uppercase(),
                        severity.uppercase()
                    )
                }
            },
            modifier =
                Modifier.fillMaxWidth(),
            enabled = !isSubmitting && structure != null && structure.elements.isNotEmpty() && selectedElementId.isNotBlank(),
            loading = isSubmitting
        )

        Spacer(
            Modifier.height(18.dp)
        )
    }
}

@Composable
private fun SeverityChoice(
    text: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        border =
            BorderStroke(
                1.dp,
                if (selected) {
                    color
                } else {
                    BorderCarbon
                }
            ),
        colors =
            ButtonDefaults.outlinedButtonColors(
                containerColor =
                    if (selected) {
                        color.copy(alpha = .12f)
                    } else {
                        Color.Transparent
                    },
                contentColor =
                    if (selected) {
                        color
                    } else {
                        SecondaryText
                    }
            ),
        shape =
            RoundedCornerShape(50)
    ) {
        Text(
            "●  $text",
            style =
                MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
fun MonitoringCaseScreen(
    caseSummary: CaseSummary?,
    caseVersion: Long?,
    analysis: AnalysisResult,
    submittedReview: SubmittedReview?,
    onAddObservation: () -> Unit,
    onHistory: () -> Unit,
    onEvidence: () -> Unit
) {
    val riskTier =
        caseSummary
            ?.riskTier
            ?: analysis.riskTier

    val latestReview =
        submittedReview?.takeIf {
            it.caseId == caseSummary?.caseId
        }

    val isReviewRequired =
        if (latestReview != null) {
            latestReview
                .caseStatus
                .replace("_", "")
                .equals(
                    "REVIEWREQUIRED",
                    ignoreCase = true
                )
        } else {
            riskTier.equals(
                "HIGH",
                ignoreCase = true
            ) ||
                    riskTier.equals(
                        "CRITICAL",
                        ignoreCase = true
                    )
        }

    val hasObservations =
        (caseVersion ?: 1L) > 1L ||
                analysis.points.isNotEmpty()

    val riskColor =
        if (isReviewRequired) {
            SignalOrange
        } else {
            NormalGreen
        }

    Column(
        Modifier
            .fillMaxSize()
            .background(Carbon)
            .verticalScroll(
                rememberScrollState()
            )
            .padding(
                horizontal = 18.dp,
                vertical = 18.dp
            )
    ) {
        ScreenTitle(
            stringResource(
                R.string.monitoring_case
            ),
            caseSummary?.caseCode
                ?: stringResource(
                    R.string.monitoring_case
                )
        )

        Spacer(
            Modifier.height(18.dp)
        )

        StCard(
            borderColor = riskColor
        ) {
            Text(
                caseSummary?.title
                    ?: stringResource(
                        R.string.monitoring_case
                    ),
                style =
                    MaterialTheme.typography
                        .titleLarge,
                color = WarmIvory
            )

            Spacer(
                Modifier.height(6.dp)
            )

            Text(
                riskTier,
                style =
                    MaterialTheme.typography
                        .labelLarge,
                color = riskColor
            )

            Text(
                caseSummary
                    ?.structureName
                    .orEmpty(),
                style =
                    MaterialTheme.typography
                        .bodySmall,
                color = SecondaryText
            )

            Text(
                if (hasObservations) {
                    stringResource(
                        R.string
                            .latest_observation_today
                    )
                } else {
                    stringResource(
                        R.string
                            .no_observations_captured
                    )
                },
                style =
                    MaterialTheme.typography
                        .bodySmall,
                color = SecondaryText
            )
        }

        Spacer(
            Modifier.height(12.dp)
        )

        Row(
            horizontalArrangement =
                Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                "${analysis.currentWidthMm} mm",
                stringResource(
                    R.string.current_width
                ),
                Modifier.weight(1f),
                SignalOrange
            )

            MetricCard(
                "%.3f".format(
                    analysis.growthRateMmPerDay
                ),
                "mm/day",
                Modifier.weight(1f),
                WatchAmber
            )

            MetricCard(
                "v${caseVersion ?: 1L}",
                stringResource(
                    R.string.observation
                ),
                Modifier.weight(1f)
            )
        }

        Spacer(
            Modifier.height(12.dp)
        )

        StCard(
            borderColor =
                latestReview
                    ?.let {
                        submittedReviewColor(
                            it.decision
                        )
                    }
                    ?: FieldOlive
        ) {
            SectionLabel(
                stringResource(
                    R.string.current_action
                )
            )

            Spacer(
                Modifier.height(4.dp)
            )

            Text(
                if (latestReview != null) {
                    submittedCaseStatusLabel(
                        latestReview.caseStatus
                    )
                } else if (
                    isReviewRequired
                ) {
                    stringResource(
                        R.string
                            .engineer_review_required
                    )
                } else {
                    stringResource(
                        R.string.monitoring_active
                    )
                },
                color = WarmIvory,
                style =
                    MaterialTheme.typography
                        .titleMedium
            )

            Text(
                if (latestReview != null) {
                    stringResource(
                        R.string
                            .latest_engineer_decision,
                        submittedDecisionLabel(
                            latestReview.decision
                        )
                    )
                } else if (
                    isReviewRequired
                ) {
                    stringResource(
                        R.string
                            .high_risk_review_reason
                    )
                } else {
                    stringResource(
                        R.string
                            .capture_first_observation
                    )
                },
                color = SecondaryText,
                style =
                    MaterialTheme.typography
                        .bodySmall
            )
        }

        Spacer(
            Modifier.height(12.dp)
        )

        StCard(
            onClick = onEvidence
        ) {
            SectionLabel(
                stringResource(
                    R.string.case_activity
                )
            )

            Spacer(
                Modifier.height(5.dp)
            )

            Text(
                if (latestReview != null) {
                    stringResource(
                        R.string
                            .review_version_recorded,
                        latestReview.caseVersion
                    )
                } else if (
                    hasObservations
                ) {
                    stringResource(
                        R.string
                            .observation_version_captured,
                        caseVersion ?: 1L
                    )
                } else {
                    stringResource(
                        R.string
                            .case_created_ready_for_observation
                    )
                },
                color = WarmIvory,
                style =
                    MaterialTheme.typography
                        .bodyMedium
            )

            Text(
                caseSummary
                    ?.subtitle
                    .orEmpty(),
                color = SecondaryText,
                style =
                    MaterialTheme.typography
                        .bodySmall
            )

            // Make it clear this card opens the evidence gallery.
            Spacer(
                Modifier.height(8.dp)
            )

            Text(
                stringResource(
                    R.string.view_uploaded_evidence
                ) + " ›",
                color = SignalOrange,
                style =
                    MaterialTheme.typography
                        .labelLarge
            )
        }

        Spacer(
            Modifier.height(20.dp)
        )

        Row(
            horizontalArrangement =
                Arrangement.spacedBy(10.dp)
        ) {
            PrimaryButton(
                stringResource(
                    R.string.add_observation
                ),
                onAddObservation,
                Modifier.weight(1f)
            )

            SecondaryButton(
                stringResource(
                    R.string.view_history
                ),
                onHistory,
                Modifier.weight(1f)
            )
        }

        Spacer(
            Modifier.height(18.dp)
        )
    }
}

@Composable
private fun submittedDecisionLabel(
    decision: String
) =
    when (
        decision.uppercase(
            Locale.ROOT
        )
    ) {
        "RETURN" ->
            stringResource(
                R.string.return_outcome
            )

        "MONITOR" ->
            stringResource(
                R.string.monitor_outcome
            )

        "ESCALATE" ->
            stringResource(
                R.string.escalate_outcome
            )

        else -> decision
    }

@Composable
private fun submittedCaseStatusLabel(
    status: String
) =
    when (
        status
            .replace("_", "")
            .uppercase(Locale.ROOT)
    ) {
        "MONITORING" ->
            stringResource(
                R.string.monitoring_status
            )

        "REVIEWREQUIRED" ->
            stringResource(
                R.string.review_required_status
            )

        "ESCALATED" ->
            stringResource(
                R.string.escalated_status
            )

        "CLOSED" ->
            stringResource(
                R.string.closed_status
            )

        else ->
            status.replace(
                "_",
                " "
            )
    }

private fun submittedReviewColor(
    decision: String
) =
    when (
        decision.uppercase(
            Locale.ROOT
        )
    ) {
        "ESCALATE" ->
            SignalOrange

        "MONITOR" ->
            FieldOlive

        "RETURN" ->
            SteelBlue

        else ->
            SteelBlue
    }

@Composable
fun ObservationCaptureScreen(
    caseCode: String,
    caseVersion: Long,
    analysis: AnalysisResult,
    isSaving: Boolean,
    saveError: String?,
    onRetrySave: () -> Unit,
    onDismissSaveError: () -> Unit,
    onAddEvidence: () -> Unit,
    onSave: (
        String,
        String,
        String,
        Double,
        Double,
        String
    ) -> Unit
) {
    val context =
        LocalContext.current

    var observedAt by remember {
        mutableStateOf(
            ZonedDateTime.now()
        )
    }

    var defectSelection by remember {
        mutableStateOf(
            "DIAGONAL_CRACK"
        )
    }

    var orientationSelection by remember {
        mutableStateOf(
            "NORTH_EAST_SOUTH_WEST"
        )
    }

    var width by rememberSaveable {
        mutableStateOf("")
    }

    var length by rememberSaveable {
        mutableStateOf("")
    }

    var notes by rememberSaveable {
        mutableStateOf("")
    }

    var observedAtError by remember {
        mutableStateOf<String?>(null)
    }

    var widthError by remember {
        mutableStateOf<String?>(null)
    }

    var lengthError by remember {
        mutableStateOf<String?>(null)
    }

    var notesError by remember {
        mutableStateOf<String?>(null)
    }

    val defectOptions =
        listOf(
            ObservationOption(
                "DIAGONAL_CRACK",
                "Crack",
                stringResource(
                    R.string
                        .defect_diagonal_crack
                )
            ),
            ObservationOption(
                "VERTICAL_CRACK",
                "Crack",
                stringResource(
                    R.string
                        .defect_vertical_crack
                )
            ),
            ObservationOption(
                "HORIZONTAL_CRACK",
                "Crack",
                stringResource(
                    R.string
                        .defect_horizontal_crack
                )
            ),
            ObservationOption(
                "SPALLING",
                "Spalling",
                stringResource(
                    R.string.defect_spalling
                )
            ),
            ObservationOption(
                "CORROSION",
                "CorrosionStaining",
                stringResource(
                    R.string.defect_corrosion
                )
            ),
            ObservationOption(
                "OTHER",
                "Other",
                stringResource(
                    R.string.defect_other
                )
            )
        )

    val orientationOptions =
        listOf(
            ObservationOption(
                "VERTICAL",
                "Vertical",
                stringResource(
                    R.string.orientation_vertical
                )
            ),
            ObservationOption(
                "HORIZONTAL",
                "Horizontal",
                stringResource(
                    R.string.orientation_horizontal
                )
            ),
            ObservationOption(
                "DIAGONAL",
                "Diagonal",
                stringResource(
                    R.string.orientation_diagonal
                )
            ),
            ObservationOption(
                "NORTH_EAST_SOUTH_WEST",
                "NorthEastSouthWest",
                stringResource(
                    R.string.orientation_ne_sw
                )
            ),
            ObservationOption(
                "NORTH_WEST_SOUTH_EAST",
                "NorthWestSouthEast",
                stringResource(
                    R.string.orientation_nw_se
                )
            )
        )

    val selectedDefect =
        defectOptions.first {
            it.id == defectSelection
        }

    // this gets the selected orientation
    val selectedOrientation =
        orientationOptions.first {
            it.id ==
                    orientationSelection
        }

    // this gets the current app language
    val locale =
        LocalLocale.current.platformLocale

    // this formats the observation date
    val dateTimeFormatter =
        remember(locale) {
            DateTimeFormatter.ofPattern(
                "dd MMM yyyy, HH:mm",
                locale
            )
        }

    val risk =
        RiskClassifier.classify(
            width
                .toDoubleOrNull()
                ?.let {
                    analysis
                        .growthRateMmPerDay
                }
                ?: analysis
                    .growthRateMmPerDay,
            width.toDoubleOrNull()
                ?: 0.0
        )

    Column(
        Modifier
            .fillMaxSize()
            .background(Carbon)
            .verticalScroll(
                rememberScrollState()
            )
            .padding(
                horizontal = 18.dp,
                vertical = 18.dp
            )
    ) {
        ScreenTitle(
            stringResource(
                R.string.observation_capture
            ),
            "$caseCode • ${
                stringResource(
                    R.string.observation
                )
            } v$caseVersion"
        )

        Spacer(
            Modifier.height(18.dp)
        )

        saveError?.let { error ->
            ErrorState(
                title =
                    stringResource(
                        R.string
                            .observation_save_failed
                    ),
                message = error,
                actionLabel =
                    stringResource(
                        R.string.ui_retry
                    ),
                onAction = onRetrySave,
                secondaryActionLabel =
                    stringResource(
                        R.string.ui_dismiss
                    ),
                onSecondaryAction =
                    onDismissSaveError
            )

            Spacer(
                Modifier.height(12.dp)
            )
        }

        StCard(
            borderColor =
                if (
                    observedAtError == null
                ) {
                    FieldOlive
                } else {
                    MaterialTheme
                        .colorScheme
                        .error
                },
            onClick = {
                val current =
                    observedAt

                DatePickerDialog(
                    context,
                    {
                            _,
                            year,
                            month,
                            dayOfMonth ->

                        TimePickerDialog(
                            context,
                            {
                                    _,
                                    hourOfDay,
                                    minute ->

                                observedAt =
                                    current
                                        .withYear(
                                            year
                                        )
                                        .withMonth(
                                            month + 1
                                        )
                                        .withDayOfMonth(
                                            dayOfMonth
                                        )
                                        .withHour(
                                            hourOfDay
                                        )
                                        .withMinute(
                                            minute
                                        )
                                        .withSecond(0)
                                        .withNano(0)

                                observedAtError =
                                    null

                                onDismissSaveError()
                            },
                            current.hour,
                            current.minute,
                            true
                        ).show()
                    },
                    current.year,
                    current.monthValue - 1,
                    current.dayOfMonth
                ).show()
            }
        ) {
            Text(
                stringResource(
                    R.string.observed_at
                ),
                style =
                    MaterialTheme
                        .typography
                        .labelMedium,
                color = SecondaryText
            )

            Spacer(
                Modifier.height(7.dp)
            )

            Text(
                observedAt.format(
                    dateTimeFormatter
                ),
                style =
                    MaterialTheme
                        .typography
                        .bodyMedium,
                color = WarmIvory
            )

            Spacer(
                Modifier.height(4.dp)
            )

            Text(
                stringResource(
                    R.string
                        .tap_to_change_date_time
                ),
                style =
                    MaterialTheme
                        .typography
                        .bodySmall,
                color = SecondaryText
            )
        }

        observedAtError?.let { error ->
            Spacer(
                Modifier.height(6.dp)
            )

            Text(
                text = error,
                style =
                    MaterialTheme
                        .typography
                        .bodySmall,
                color =
                    MaterialTheme
                        .colorScheme
                        .error
            )
        }

        Spacer(
            Modifier.height(10.dp)
        )

        ObservationSelectField(
            label =
                stringResource(
                    R.string.defect_type
                ),
            selected =
                selectedDefect,
            options =
                defectOptions,
            onSelected = { option ->
                defectSelection =
                    option.id

                onDismissSaveError()

                when (option.id) {
                    "VERTICAL_CRACK" ->
                        orientationSelection =
                            "VERTICAL"

                    "HORIZONTAL_CRACK" ->
                        orientationSelection =
                            "HORIZONTAL"
                }
            }
        )

        Spacer(
            Modifier.height(10.dp)
        )

        ObservationSelectField(
            label =
                stringResource(
                    R.string.orientation
                ),
            selected =
                selectedOrientation,
            options =
                orientationOptions,
            onSelected = {
                orientationSelection =
                    it.id

                onDismissSaveError()
            }
        )

        Spacer(
            Modifier.height(10.dp)
        )

        StField(
            stringResource(
                R.string.width_mm
            ),
            width,
            error = widthError,
            onValueChange = {
                width = it

                if (widthError != null) {
                    widthError =
                        InspectionValidator
                            .validateWidth(it)
                }

                onDismissSaveError()
            }
        )

        Spacer(
            Modifier.height(10.dp)
        )

        StField(
            stringResource(
                R.string.length_mm
            ),
            length,
            error = lengthError,
            onValueChange = {
                length = it

                if (lengthError != null) {
                    lengthError =
                        InspectionValidator
                            .validateLength(it)
                }

                onDismissSaveError()
            }
        )

        Spacer(
            Modifier.height(10.dp)
        )

        StField(
            label =
                stringResource(
                    R.string.notes
                ),
            value = notes,
            supporting =
                stringResource(
                    R.string
                        .observation_notes_supporting
                ),
            error = notesError,
            onValueChange = {
                notes = it

                if (notesError != null) {
                    notesError =
                        InspectionValidator
                            .validateObservationNotes(
                                it
                            )
                }

                onDismissSaveError()
            }
        )

        Spacer(
            Modifier.height(18.dp)
        )

        Text(
            stringResource(
                R.string.preliminary_analysis
            ),
            style =
                MaterialTheme.typography.bodySmall,
            color = SecondaryText
        )

        Spacer(
            Modifier.height(8.dp)
        )

        StCard(
            borderColor = SignalOrange
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        stringResource(
                            R.string.growth_estimate
                        ),
                        style =
                            MaterialTheme
                                .typography
                                .bodySmall,
                        color = SecondaryText
                    )

                    Text(
                        "%.3f mm/day".format(
                            analysis
                                .growthRateMmPerDay
                        ),
                        style =
                            MaterialTheme
                                .typography
                                .titleMedium,
                        color = WarmIvory
                    )
                }

                Column(
                    horizontalAlignment =
                        Alignment.End
                ) {
                    Text(
                        stringResource(
                            R.string.suggested_risk
                        ),
                        style =
                            MaterialTheme
                                .typography
                                .bodySmall,
                        color = SecondaryText
                    )

                    Text(
                        risk.tier,
                        style =
                            MaterialTheme
                                .typography
                                .titleMedium,
                        color = SignalOrange
                    )
                }
            }
        }

        Spacer(
            Modifier.height(18.dp)
        )

        Row(
            horizontalArrangement =
                Arrangement.spacedBy(10.dp)
        ) {
            SecondaryButton(
                stringResource(
                    R.string.add_evidence
                ),
                onAddEvidence,
                Modifier.weight(1f),
                BorderCarbon
            )

            PrimaryButton(
                if (isSaving) {
                    stringResource(
                        R.string.saving_observation
                    )
                } else {
                    stringResource(
                        R.string.save_observation
                    )
                },
                onClick = {
                    observedAtError =
                        InspectionValidator
                            .validateObservedAt(
                                observedAt
                                    .toOffsetDateTime()
                            )

                    widthError =
                        InspectionValidator
                            .validateWidth(width)

                    lengthError =
                        InspectionValidator
                            .validateLength(length)

                    notesError =
                        InspectionValidator
                            .validateObservationNotes(
                                notes
                            )

                    if (
                        observedAtError == null &&
                        widthError == null &&
                        lengthError == null &&
                        notesError == null
                    ) {
                        onSave(
                            observedAt
                                .toOffsetDateTime()
                                .toString(),
                            selectedDefect
                                .apiValue,
                            selectedOrientation
                                .apiValue,
                            width.toDouble(),
                            length.toDouble(),
                            notes.trim()
                        )
                    }
                },
                modifier =
                    Modifier.weight(1f),
                enabled = !isSaving,
                loading = isSaving
            )
        }

        Spacer(
            Modifier.height(18.dp)
        )
    }
}

private data class ObservationOption(
    val id: String,
    val apiValue: String,
    val label: String
)

@Composable
private fun ObservationSelectField(
    label: String,
    selected: ObservationOption,
    options: List<ObservationOption>,
    onSelected: (ObservationOption) -> Unit
) {
    var expanded by remember {
        mutableStateOf(false)
    }

    Box(
        Modifier.fillMaxWidth()
    ) {
        StCard(
            borderColor = FieldOlive,
            onClick = {
                expanded = true
            }
        ) {
            Text(
                label,
                style =
                    MaterialTheme.typography
                        .labelMedium,
                color = SecondaryText
            )

            Spacer(
                Modifier.height(7.dp)
            )

            Row(
                modifier =
                    Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.SpaceBetween,
                verticalAlignment =
                    Alignment.CenterVertically
            ) {
                Text(
                    selected.label,
                    style =
                        MaterialTheme.typography
                            .bodyMedium,
                    color = WarmIvory
                )

                Text(
                    "▾",
                    style =
                        MaterialTheme.typography
                            .titleMedium,
                    color = SignalOrange
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
            },
            modifier =
                Modifier.background(
                    SurfaceCarbon
                )
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option.label,
                            color = WarmIvory
                        )
                    },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

private data class PreparedEvidenceImage(val bytes: ByteArray, val mimeType: String, val extension: String)

/** Applies the user's image-quality setting and never uploads more than 10 MiB.
 * Decoding is sampled to avoid OOM on large phone photographs. */
private fun prepareEvidenceImage(
    context: android.content.Context, uri: Uri, originalMimeType: String, uploadQuality: String
): PreparedEvidenceImage {
    val maxEdge = when (uploadQuality) { "Low" -> 1280; "High" -> 2560; else -> 1920 }
    val jpegQuality = when (uploadQuality) { "Low" -> 68; "High" -> 90; else -> 80 }
    val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
        ByteArrayOutputStream().use { output ->
            val buffer = ByteArray(8192)
            var count: Int
            while (stream.read(buffer).also { count = it } != -1) {
                output.write(buffer, 0, count)
                require(output.size() <= 40 * 1024 * 1024) { "Photo is too large to process. Choose a smaller image." }
            }
            output.toByteArray()
        }
    } ?: error("The selected photo couldn't be opened")
    require(raw.isNotEmpty()) { "The selected photo is empty." }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "This file isn't a supported image." }
    var sample = 1
    while (bounds.outWidth / sample > maxEdge * 2 || bounds.outHeight / sample > maxEdge * 2) sample *= 2
    val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size,
        BitmapFactory.Options().apply { inSampleSize = sample })
        ?: error("The image couldn't be decoded")
    val scale = minOf(1f, maxEdge.toFloat() / maxOf(decoded.width, decoded.height))
    val image = if (scale < 1f) Bitmap.createScaledBitmap(decoded,
        maxOf(1, (decoded.width * scale).toInt()), maxOf(1, (decoded.height * scale).toInt()), true)
        else decoded
    val output = ByteArrayOutputStream()
    try {
        image.compress(Bitmap.CompressFormat.JPEG, jpegQuality, output)
        if (output.size() > 10 * 1024 * 1024) {
            output.reset()
            image.compress(Bitmap.CompressFormat.JPEG, 64, output)
        }
        require(output.size() in 1..(10 * 1024 * 1024)) { "Photo exceeds the 10 MB upload limit." }
        return PreparedEvidenceImage(output.toByteArray(), "image/jpeg", "jpg")
    } finally {
        if (image !== decoded) image.recycle()
        decoded.recycle()
        output.close()
    }
}

private fun openEvidenceCamera(
    context: android.content.Context,
    onReady: (Uri) -> Unit,
    onError: (String) -> Unit
) {
    try {
        val directory = File(context.cacheDir, "evidence_photos").apply { mkdirs() }
        val file = File.createTempFile("stratatrace_", ".jpg", directory)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        onReady(uri)
    } catch (ex: Exception) {
        onError("Unable to open the camera. Check permissions and try again.")
    }
}

@Composable
fun EvidenceCaptureScreen(
    onUsePhotos: () -> Unit,
    observationId: String,
    container: AppContainer
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val uriSaver = androidx.compose.runtime.saveable.Saver<androidx.compose.runtime.MutableState<Uri?>, String>(
        save = { it.value?.toString() },
        restore = { mutableStateOf(Uri.parse(it)) }
    )
    var selectedUri by androidx.compose.runtime.saveable.rememberSaveable(saver = uriSaver) { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by androidx.compose.runtime.saveable.rememberSaveable(saver = uriSaver) { mutableStateOf<Uri?>(null) }

    // Selecting evidence is always available. Upload requires an existing server observation.
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { selectedUri = uri; message = null }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) { selectedUri = pendingCameraUri; message = null }
        else message = "Photo capture cancelled. No evidence was uploaded."
    }
    // The photo intent is launched only after Android has granted CAMERA access.
    // Keep the selected evidence intact if the user denies the permission.
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            message = null
            // Permission callback opens the same camera capture path.
            openEvidenceCamera(context, onReady = { uri -> pendingCameraUri = uri; camera.launch(uri) }, onError = { message = it })
        } else {
            message = "Camera permission is disabled. Allow camera access in Settings to take a photo, or choose an existing image."
        }
    }
    fun launchCamera() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            cameraPermission.launch(Manifest.permission.CAMERA)
            return
        }
        openEvidenceCamera(context, onReady = { uri -> pendingCameraUri = uri; camera.launch(uri) }, onError = { message = it })
    }

    fun upload() {
        val uri = selectedUri ?: return
        if (observationId.isBlank()) {
            message = "Photo selected. Save an observation online first, then return here to upload it."
            return
        }
        if (busy) return
        scope.launch {
            busy = true
            message = null
            try {
                val type = context.contentResolver.getType(uri) ?: "image/jpeg"
                require(type in setOf("image/jpeg", "image/png", "image/webp")) {
                    "Please choose a JPEG, PNG or WebP photo."
                }
                val quality = container.settingsStore.settings.first().uploadQuality
                val prepared = withContext(Dispatchers.IO) {
                    prepareEvidenceImage(context, uri, type, quality)
                }
                val part = MultipartBody.Part.createFormData(
                    "file", "stratatrace_evidence.${prepared.extension}",
                    prepared.bytes.toRequestBody(prepared.mimeType.toMediaTypeOrNull())
                )
                val id = observationId.toRequestBody("text/plain".toMediaTypeOrNull())
                val saved = container.api.uploadEvidence(part, id)
                message = "Photo uploaded and saved: ${saved.fileName}"
                selectedUri = null
            } catch (ex: retrofit2.HttpException) {
                message = when (ex.code()) {
                    401 -> "Your session needs to be refreshed before uploading."
                    404 -> "This observation was not found on the server. Sync it first."
                    413 -> "Photo too large. Please choose an image under 10 MB."
                    else -> "Upload failed (HTTP ${ex.code()}). Your photo is still selected; try again."
                }
            } catch (ex: Exception) {
                message = "Upload not completed: ${ex.localizedMessage ?: "check your connection"}. Your photo remains selected."
            } finally { busy = false }
        }
    }
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(18.dp)) {
        ScreenTitle(stringResource(R.string.evidence_capture), "Photographic evidence for structural monitoring")
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.fresh_site_photo), color = SecondaryText)
        Spacer(Modifier.height(18.dp))
        StCard(modifier = Modifier.fillMaxWidth().height(220.dp)) {
            Box(Modifier.fillMaxSize().clickable(enabled = !busy) { launchCamera() }, contentAlignment = Alignment.Center) {
                val bitmap = remember(selectedUri) {
                    selectedUri?.let { uri ->
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap()
                            }
                        }.getOrNull()
                    }
                }
                if (bitmap != null) {
                    Image(bitmap, contentDescription = "Selected evidence photo preview", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = SignalOrange, modifier = Modifier.size(64.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.take_photo), color = WarmIvory)
                        Text(stringResource(R.string.open_camera), color = SecondaryText)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(stringResource(R.string.take_photo), { if (!busy) launchCamera() }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        SecondaryButton(stringResource(R.string.select_device_photo), { if (!busy) gallery.launch("image/*") }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        if (selectedUri != null) {
            Text(stringResource(R.string.photo_ready), color = WarmIvory)
            Spacer(Modifier.height(8.dp))
            PrimaryButton(stringResource(R.string.upload_selected_photo), { upload() }, Modifier.fillMaxWidth())
        }
        if (observationId.isBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.observation_save_first), color = WatchAmber)
        }
        if (busy) { Spacer(Modifier.height(12.dp)); CircularProgressIndicator() }
        message?.let { Spacer(Modifier.height(12.dp)); Text(it, color = WarmIvory) }
        Spacer(Modifier.height(16.dp))
        SecondaryButton(stringResource(R.string.view_uploaded_evidence), onUsePhotos, Modifier.fillMaxWidth())
    }
}

@Composable
fun EvidenceGalleryScreen(
    onObservation: () -> Unit,
    caseId: String,
    container: AppContainer
) {
    var photos by remember(caseId) { mutableStateOf<List<za.co.stratatrace.mobile.data.remote.dto.MediaEvidenceDto>>(emptyList()) }
    var selectedPhotoId by remember(caseId) { mutableStateOf<String?>(null) }
    var preview by remember(caseId) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var previewLoading by remember(caseId) { mutableStateOf(false) }
    var previewError by remember(caseId) { mutableStateOf<String?>(null) }
    var loading by remember(caseId) { mutableStateOf(true) }
    var error by remember(caseId) { mutableStateOf<String?>(null) }
    LaunchedEffect(caseId) {
        if (caseId.isBlank()) { loading = false; return@LaunchedEffect }
        try { photos = container.api.getCaseEvidence(caseId); error = null }
        catch (ex: Exception) { error = "Couldn't load evidence. Connect and reopen to retry." }
        finally { loading = false }
    }
    LaunchedEffect(selectedPhotoId) {
        val id = selectedPhotoId ?: return@LaunchedEffect
        previewLoading = true
        previewError = null
        preview = null
        try {
            val bytes = withContext(Dispatchers.IO) { container.api.getEvidenceContent(id).use { it.bytes() } }
            val bitmap = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
            preview = bitmap?.asImageBitmap() ?: throw IllegalStateException("Unsupported image")
        } catch (ex: Exception) {
            previewError = "Photo couldn't be opened. Check your connection and try again."
        } finally { previewLoading = false }
    }
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(18.dp)) {
        ScreenTitle(stringResource(R.string.evidence_gallery), "Evidence attached to this case")
        Spacer(Modifier.height(16.dp))
        if (loading) CircularProgressIndicator()
        error?.let { Text(it, color = SignalOrange) }
        if (!loading && photos.isEmpty() && error == null) Text(stringResource(R.string.no_uploaded_evidence), color = SecondaryText)
        photos.forEach { photo ->
            val isSelected = photo.mediaId == selectedPhotoId
            StCard(modifier = Modifier.fillMaxWidth()) {
                // Show the opened photo inside its own card so it is clear which evidence it belongs to.
                if (isSelected) {
                    if (previewLoading) CircularProgressIndicator()
                    previewError?.let { Text(it, color = SignalOrange) }
                    preview?.let { image ->
                        Image(image, contentDescription = "Inspection evidence ${photo.mediaId.take(8)}", modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp), contentScale = ContentScale.Fit)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text("Evidence ${photo.mediaId.take(8)}", color = WarmIvory)
                Text("${photo.contentType} • ${photo.uploadState}", color = SecondaryText)
                Text("SHA-256: ${photo.sha256.take(20)}…", color = SecondaryText)
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    if (isSelected) "Hide photo" else "View photo",
                    { selectedPhotoId = if (isSelected) null else photo.mediaId },
                    Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(18.dp))
        SecondaryButton(stringResource(R.string.open_observation_detail), onObservation, Modifier.fillMaxWidth())
    }
}

@Composable
fun ObservationDetailScreen(
    onEvidence: () -> Unit,
    caseCode: String,
    analysis: AnalysisResult
) {
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(18.dp)) {
        ScreenTitle(stringResource(R.string.observation_detail), "$caseCode • Latest case analysis")
        Spacer(Modifier.height(18.dp))
        StCard {
            Text("Current risk: ${analysis.riskTier}", color = SignalOrange)
            Text("Recorded width: ${"%.2f".format(Locale.US, analysis.currentWidthMm)} mm", color = WarmIvory)
            Text("Growth rate: ${"%.3f".format(Locale.US, analysis.growthRateMmPerDay)} mm/day", color = WarmIvory)
        }
        Spacer(Modifier.height(12.dp))
        SectionLabel("Contributing analysis rules")
        if (analysis.contributingRules.isEmpty()) Text("No analysis rules returned yet.", color = SecondaryText)
        analysis.contributingRules.forEach { Text("• $it", color = SecondaryText) }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("View evidence", onEvidence, Modifier.fillMaxWidth())
    }
}
