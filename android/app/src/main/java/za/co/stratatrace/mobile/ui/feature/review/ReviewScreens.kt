package za.co.stratatrace.mobile.ui.feature.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import za.co.stratatrace.mobile.domain.analysis.TrendSeries
import za.co.stratatrace.mobile.domain.model.AnalysisResult
import za.co.stratatrace.mobile.domain.model.AnalysisStatus
import za.co.stratatrace.mobile.domain.model.AnalysisUiState
import za.co.stratatrace.mobile.domain.model.SubmittedReview
import za.co.stratatrace.mobile.domain.validation.EngineerReviewCommentsError
import za.co.stratatrace.mobile.domain.validation.EngineerReviewDecision
import za.co.stratatrace.mobile.domain.validation.EngineerReviewValidator
import za.co.stratatrace.mobile.ui.components.*
import za.co.stratatrace.mobile.ui.theme.*
import androidx.compose.ui.res.stringResource
import za.co.stratatrace.mobile.R
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryAndTrendScreen(
    caseCode: String,
    analysisState: AnalysisUiState,
    onRetry: () -> Unit,
    onAddObservation: () -> Unit,
    onTrend: () -> Unit,
    onEngineerReview: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        ScreenTitle(
            stringResource(R.string.history_trend),
            "$caseCode • Progression and risk"
        )
        Spacer(Modifier.height(18.dp))

        when (analysisState.status) {
            AnalysisStatus.IDLE,
            AnalysisStatus.LOADING -> {
                analysisState.result?.let {
                    AnalysisMetricsCard(it)
                    Spacer(Modifier.height(12.dp))
                }
                LoadingState(
                    title = stringResource(R.string.ui_loading_title),
                    message = stringResource(R.string.analysis_loading_message)
                )
            }

            AnalysisStatus.ERROR -> {
                analysisState.result?.let {
                    AnalysisMetricsCard(it)
                    Spacer(Modifier.height(12.dp))
                }

                ErrorState(
                    title = stringResource(R.string.ui_error_title),
                    message =
                        analysisState.errorMessage
                            ?: stringResource(R.string.analysis_error_message),
                    actionLabel = stringResource(R.string.ui_retry),
                    onAction = onRetry
                )
            }

            AnalysisStatus.INSUFFICIENT_DATA -> {
                analysisState.result?.let { AnalysisMetricsCard(it) }
                Spacer(Modifier.height(12.dp))
                EmptyState(
                    title = stringResource(R.string.analysis_empty_title),
                    message = stringResource(R.string.analysis_empty_message),
                    actionLabel = stringResource(R.string.add_observation),
                    onAction = onAddObservation
                )
            }

            AnalysisStatus.READY -> {
                val analysis = requireNotNull(analysisState.result)

                Text(
                    stringResource(R.string.trend_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText
                )
                Spacer(Modifier.height(8.dp))
                TrendCard(analysis, onTrend)

                Spacer(Modifier.height(22.dp))
                SectionLabel(stringResource(R.string.observation_chronology))
                Spacer(Modifier.height(10.dp))
                AnalysisChronology(analysis)

                if (analysis.riskTier.equals("HIGH", ignoreCase = true)) {
                    Spacer(Modifier.height(18.dp))
                    PrimaryButton(
                        stringResource(R.string.open_engineer_review),
                        onEngineerReview,
                        Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun AnalysisMetricsCard(analysis: AnalysisResult) {
    StCard {
        KeyValueRow(
            stringResource(R.string.current_width),
            "%.2f mm".format(analysis.currentWidthMm)
        )
        Spacer(Modifier.height(8.dp))
        KeyValueRow(
            stringResource(R.string.growth_rate),
            "%.3f mm/day".format(analysis.growthRateMmPerDay)
        )
        Spacer(Modifier.height(8.dp))
        KeyValueRow(
            stringResource(R.string.current_risk_tier),
            if (analysis.points.isEmpty()) "NOT ASSESSED" else analysis.riskTier,
            if (analysis.points.isEmpty()) SecondaryText else riskColor(analysis.riskTier)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (analysis.points.isEmpty()) "Capture a verified observation before evaluating risk."
            else riskStatusMessage(analysis.riskTier),
            style = MaterialTheme.typography.bodySmall,
            color = WarmIvory
        )
    }
}

@Composable
private fun TrendCard(analysis: AnalysisResult, onClick: () -> Unit) {
    StCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.width_mm), style = MaterialTheme.typography.bodySmall, color = SecondaryText)
            Text("${analysis.currentWidthMm} mm current width", style = MaterialTheme.typography.labelMedium, color = WarmIvory)
        }
        Spacer(Modifier.height(10.dp))
        TrendGraph(
            analysis = analysis,
            graphHeight = 150.dp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Growth rate: %.3f mm/day • Risk tier: %s".format(
                analysis.growthRateMmPerDay,
                analysis.riskTier
            ),
            style = MaterialTheme.typography.bodySmall,
            color = SecondaryText
        )
    }
}

@Composable
private fun AnalysisChronology(analysis: AnalysisResult) {
    analysis.points
        .asReversed()
        .forEachIndexed { reverseIndex, point ->
            val version = analysis.points.size - reverseIndex
            val isLatest = reverseIndex == 0

            ChronologyCard(
                title = "${point.label} • Observation v$version",
                subtitle = "%.2f mm recorded".format(point.widthMm),
                status = if (isLatest) analysis.riskTier else "Recorded",
                color = if (isLatest) riskColor(analysis.riskTier) else SteelBlue
            )

            if (reverseIndex < analysis.points.lastIndex) {
                Spacer(Modifier.height(10.dp))
            }
        }
}

@Composable
private fun TrendGraph(
    analysis: AnalysisResult,
    graphHeight: androidx.compose.ui.unit.Dp
) {
    val series =
        remember(analysis.points) {
            TrendSeries.from(analysis.points)
        }

    if (!series.hasReadableTrend) {
        EmptyState(
            title = stringResource(R.string.analysis_empty_title),
            message = stringResource(R.string.analysis_empty_message)
        )
        return
    }

    val minimum = requireNotNull(series.minimumWidthMm)
    val maximum = requireNotNull(series.maximumWidthMm)
    val graphDescription =
        stringResource(
            R.string.analysis_graph_description,
            series.points.size,
            minimum,
            maximum
        )

    Column(
        modifier =
            Modifier.semantics(mergeDescendants = true) {
                contentDescription = graphDescription
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(graphHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.width(62.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "%.2f mm".format(maximum),
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryText
                )
                Text(
                    "%.2f mm".format(minimum),
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryText
                )
            }

            TrendCanvas(
                series = series,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 62.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                series.points.first().label,
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryText
            )
            Text(
                series.points.last().label,
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryText
            )
        }
    }
}

@Composable
private fun TrendCanvas(
    series: TrendSeries,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        if (series.points.isEmpty()) return@Canvas

        val horizontalPadding = 8f
        val plotWidth = (size.width - horizontalPadding * 2).coerceAtLeast(0f)
        val top = size.height * .12f
        val bottom = size.height * .88f
        val plotHeight = bottom - top

        listOf(top, size.height / 2f, bottom).forEach { y ->
            drawLine(
                color = SecondaryText.copy(alpha = .18f),
                start = Offset(horizontalPadding, y),
                end = Offset(size.width - horizontalPadding, y),
                strokeWidth = 1f
            )
        }

        val path = Path()
        series.points.forEachIndexed { index, point ->
            val x = horizontalPadding + point.xFraction * plotWidth
            val y = bottom - point.yFraction * plotHeight
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawCircle(SignalOrange, 6f, Offset(x, y))
        }

        if (series.points.size >= 2) {
            drawPath(
                path,
                SignalOrange,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f)
            )
        }
    }
}

@Composable
private fun ChronologyCard(title: String, subtitle: String, status: String, color: androidx.compose.ui.graphics.Color) {
    StCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
            Text(status, style = MaterialTheme.typography.labelMedium, color = color)
        }
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SecondaryText)
    }
}

@Composable
fun TrendAnalysisScreen(
    caseCode: String,
    analysisState: AnalysisUiState,
    onRetry: () -> Unit,
    onAddObservation: () -> Unit,
    onEngineerReview: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp)) {
        ScreenTitle(
            stringResource(R.string.trend_analysis),
            "$caseCode • Crack width progression"
        )
        Spacer(Modifier.height(16.dp))

        when (analysisState.status) {
            AnalysisStatus.IDLE,
            AnalysisStatus.LOADING -> {
                analysisState.result?.let {
                    AnalysisMetricsCard(it)
                    Spacer(Modifier.height(12.dp))
                }
                LoadingState(
                    title = stringResource(R.string.ui_loading_title),
                    message = stringResource(R.string.analysis_loading_message)
                )
            }

            AnalysisStatus.ERROR -> {
                analysisState.result?.let {
                    AnalysisMetricsCard(it)
                    Spacer(Modifier.height(12.dp))
                }

                ErrorState(
                    title = stringResource(R.string.ui_error_title),
                    message =
                        analysisState.errorMessage
                            ?: stringResource(R.string.analysis_error_message),
                    actionLabel = stringResource(R.string.ui_retry),
                    onAction = onRetry
                )
            }

            AnalysisStatus.INSUFFICIENT_DATA -> {
                analysisState.result?.let { AnalysisMetricsCard(it) }
                Spacer(Modifier.height(12.dp))
                EmptyState(
                    title = stringResource(R.string.analysis_empty_title),
                    message = stringResource(R.string.analysis_empty_message),
                    actionLabel = stringResource(R.string.add_observation),
                    onAction = onAddObservation
                )
            }

            AnalysisStatus.READY -> {
                val analysis = requireNotNull(analysisState.result)

                RiskSummaryCard(analysis)
                Spacer(Modifier.height(12.dp))
                StCard {
                    TrendGraph(
                        analysis = analysis,
                        graphHeight = 260.dp
                    )
                }
                Spacer(Modifier.height(12.dp))
                RiskEvidenceCard(analysis)

                if (analysis.riskTier.equals("HIGH", ignoreCase = true)) {
                    Spacer(Modifier.height(18.dp))
                    PrimaryButton(stringResource(R.string.review_case), onEngineerReview, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun RiskSummaryCard(analysis: AnalysisResult) {
    val tierColor = riskColor(analysis.riskTier)

    StCard(borderColor = tierColor) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel(stringResource(R.string.current_risk_tier))
            StatusPill(
                text = analysis.riskTier,
                color = tierColor
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            riskStatusMessage(analysis.riskTier),
            color = WarmIvory,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = BorderCarbon)
        Spacer(Modifier.height(12.dp))
        KeyValueRow(
            stringResource(R.string.current_width),
            "%.2f mm".format(analysis.currentWidthMm)
        )
        Spacer(Modifier.height(8.dp))
        KeyValueRow(
            stringResource(R.string.growth_rate),
            "%.3f mm/day".format(analysis.growthRateMmPerDay)
        )
    }
}

@Composable
private fun RiskEvidenceCard(analysis: AnalysisResult) {
    val distinctWarnings = analysis.warnings.distinct()
    val hasWarnings = distinctWarnings.isNotEmpty()

    StCard(borderColor = if (hasWarnings) SignalOrange else FieldOlive) {
        SectionLabel(stringResource(R.string.contributing_rules))
        Spacer(Modifier.height(8.dp))

        if (analysis.contributingRules.isEmpty()) {
            Text(
                stringResource(R.string.no_contributing_rules),
                color = SecondaryText,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            analysis.contributingRules.forEachIndexed { index, rule ->
                Text(
                    stringResource(R.string.contributing_rule_number, index + 1),
                    color = FieldOlive,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    rule,
                    color = WarmIvory,
                    style = MaterialTheme.typography.bodySmall
                )

                if (index < analysis.contributingRules.lastIndex) {
                    Spacer(Modifier.height(9.dp))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = BorderCarbon)
        Spacer(Modifier.height(14.dp))
        SectionLabel(stringResource(R.string.warnings_and_actions))
        Spacer(Modifier.height(8.dp))

        if (!hasWarnings) {
            Text(
                stringResource(R.string.no_active_warnings),
                color = NormalGreen,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            distinctWarnings.forEachIndexed { index, warning ->
                Text(
                    stringResource(R.string.warning_status),
                    color = SignalOrange,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    warningMessage(warning),
                    color = WarmIvory,
                    style = MaterialTheme.typography.bodySmall
                )

                if (index < distinctWarnings.lastIndex) {
                    Spacer(Modifier.height(9.dp))
                }
            }
        }
    }
}

@Composable
private fun riskStatusMessage(riskTier: String) =
    when (riskTier.uppercase()) {
        "HIGH" -> stringResource(R.string.risk_status_high)
        "MODERATE" -> stringResource(R.string.risk_status_moderate)
        else -> stringResource(R.string.risk_status_low)
    }

@Composable
private fun warningMessage(warning: String) =
    when (warning.uppercase()) {
        "ENGINEER_REVIEW_REQUIRED" ->
            stringResource(R.string.warning_engineer_review_required)

        "INSUFFICIENT_TREND_DATA" ->
            stringResource(R.string.warning_insufficient_trend_data)

        "INSUFFICIENT_DATA" ->
            stringResource(R.string.warning_insufficient_data)

        else ->
            warning
                .replace('_', ' ')
                .lowercase()
                .replaceFirstChar { it.uppercase() }
    }

private fun riskColor(riskTier: String) =
    when (riskTier.uppercase()) {
        "HIGH" -> SignalOrange
        "MODERATE" -> FieldOlive
        else -> NormalGreen
    }

@Composable
fun EngineerReviewScreen(
    analysis: AnalysisResult,
    caseCode: String,
    onSubmit: (String, String?) -> Unit
) {
    var decision by remember { mutableStateOf<EngineerReviewDecision?>(null) }
    var comments by remember { mutableStateOf("") }
    var decisionRequired by remember { mutableStateOf(false) }
    var commentsError by remember {
        mutableStateOf<EngineerReviewCommentsError?>(null)
    }

    Column(Modifier.fillMaxSize().background(Carbon).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp)) {
        ScreenTitle(stringResource(R.string.engineer_review_title), stringResource(R.string.udf3_professional_decision))
        Spacer(Modifier.height(16.dp))
        StCard {
            SectionLabel(stringResource(R.string.case_review_packet))
            Spacer(Modifier.height(8.dp))
            KeyValueRow(stringResource(R.string.case_label), caseCode.ifBlank { "Current case" })
            Spacer(Modifier.height(8.dp))
            KeyValueRow(stringResource(R.string.suggested_risk), analysis.riskTier, SignalOrange)
            Spacer(Modifier.height(8.dp))
            KeyValueRow(stringResource(R.string.latest_evidence), "See case evidence gallery")
        }

        Spacer(Modifier.height(18.dp))
        Text(
            stringResource(R.string.available_outcomes),
            color = SecondaryText,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DecisionButton(
                value = EngineerReviewDecision.RETURN,
                label = stringResource(R.string.return_outcome),
                selected = decision,
                modifier = Modifier.weight(1f)
            ) {
                decision = EngineerReviewDecision.RETURN
                decisionRequired = false
            }
            DecisionButton(
                value = EngineerReviewDecision.MONITOR,
                label = stringResource(R.string.monitor_outcome),
                selected = decision,
                modifier = Modifier.weight(1f)
            ) {
                decision = EngineerReviewDecision.MONITOR
                decisionRequired = false
            }
            DecisionButton(
                value = EngineerReviewDecision.ESCALATE,
                label = stringResource(R.string.escalate_outcome),
                selected = decision,
                modifier = Modifier.weight(1f)
            ) {
                decision = EngineerReviewDecision.ESCALATE
                decisionRequired = false
            }
        }

        if (decisionRequired) {
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.validation_engineer_decision_required),
                color = SignalOrange,
                style = MaterialTheme.typography.bodySmall
            )
        }

        decision?.let {
            Spacer(Modifier.height(10.dp))
            KeyValueRow(
                stringResource(R.string.selected_outcome),
                reviewDecisionLabel(it),
                decisionColor(it)
            )
        }

        Spacer(Modifier.height(14.dp))
        StField(
            stringResource(R.string.engineer_comments),
            comments,
            supporting = stringResource(R.string.engineer_comments_supporting),
            error = commentsError?.let { engineerCommentsErrorMessage(it) },
            onValueChange = {
                comments = it
                commentsError = null
            }
        )
        Spacer(Modifier.height(18.dp))
        PrimaryButton(
            stringResource(R.string.submit_engineer_decision),
            onClick = {
                val validation =
                    EngineerReviewValidator.validate(
                        decision = decision,
                        comments = comments
                    )

                decisionRequired = validation.decisionRequired
                commentsError = validation.commentsError

                if (validation.isValid) {
                    onSubmit(
                        requireNotNull(decision).name,
                        comments.trim()
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun DecisionButton(
    value: EngineerReviewDecision,
    label: String,
    selected: EngineerReviewDecision?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val color = decisionColor(value)
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        border = BorderStroke(1.dp, if (value == selected) color else BorderCarbon),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (value == selected) color else SecondaryText
        )
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun reviewDecisionLabel(decision: EngineerReviewDecision) =
    when (decision) {
        EngineerReviewDecision.RETURN -> stringResource(R.string.return_outcome)
        EngineerReviewDecision.MONITOR -> stringResource(R.string.monitor_outcome)
        EngineerReviewDecision.ESCALATE -> stringResource(R.string.escalate_outcome)
    }

@Composable
private fun engineerCommentsErrorMessage(error: EngineerReviewCommentsError) =
    when (error) {
        EngineerReviewCommentsError.REQUIRED ->
            stringResource(R.string.validation_engineer_comments_required)
        EngineerReviewCommentsError.TOO_SHORT ->
            stringResource(R.string.validation_engineer_reason_detail)
        EngineerReviewCommentsError.TOO_LONG ->
            stringResource(R.string.validation_engineer_comments_too_long)
    }

private fun decisionColor(decision: EngineerReviewDecision) =
    when (decision) {
        EngineerReviewDecision.ESCALATE -> SignalOrange
        EngineerReviewDecision.MONITOR -> FieldOlive
        EngineerReviewDecision.RETURN -> SteelBlue
    }

@Composable
fun EngineerDecisionScreen(
    caseCode: String,
    submittedReview: SubmittedReview?,
    onDone: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Carbon)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        ScreenTitle(
            stringResource(R.string.engineer_decision),
            "$caseCode • ${stringResource(R.string.professional_review)}"
        )
        Spacer(Modifier.height(16.dp))

        if (submittedReview == null) {
            EmptyState(
                title = stringResource(R.string.no_submitted_review),
                message = stringResource(R.string.no_submitted_review_body),
                actionLabel = stringResource(R.string.back_to_monitoring_case),
                onAction = onDone
            )
            return@Column
        }

        SuccessState(
            title = stringResource(R.string.review_completed),
            message = stringResource(R.string.review_submission_confirmed_body)
        )

        Spacer(Modifier.height(12.dp))
        StCard(borderColor = submittedReviewColor(submittedReview.decision)) {
            SectionLabel(stringResource(R.string.review_packet))
            Spacer(Modifier.height(10.dp))
            KeyValueRow(stringResource(R.string.case_label), caseCode)
            Spacer(Modifier.height(8.dp))
            KeyValueRow(
                stringResource(R.string.decision),
                submittedDecisionLabel(submittedReview.decision),
                submittedReviewColor(submittedReview.decision)
            )
            Spacer(Modifier.height(8.dp))
            KeyValueRow(
                stringResource(R.string.case_status),
                submittedCaseStatusLabel(submittedReview.caseStatus),
                submittedReviewColor(submittedReview.decision)
            )
            Spacer(Modifier.height(8.dp))
            KeyValueRow(
                stringResource(R.string.case_version),
                "v${submittedReview.caseVersion}"
            )
        }

        Spacer(Modifier.height(12.dp))
        StCard {
            KeyValueRow(
                stringResource(R.string.review_reference),
                submittedReview.reviewId.take(8).uppercase(Locale.ROOT)
            )
            Spacer(Modifier.height(8.dp))
            KeyValueRow(
                stringResource(R.string.submitted_at),
                formatReviewTimestamp(submittedReview.reviewedAt)
            )
        }

        Spacer(Modifier.height(18.dp))
        PrimaryButton(
            stringResource(R.string.back_to_monitoring_case),
            onDone,
            Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun submittedDecisionLabel(decision: String) =
    when (decision.uppercase(Locale.ROOT)) {
        "RETURN" -> stringResource(R.string.return_outcome)
        "MONITOR" -> stringResource(R.string.monitor_outcome)
        "ESCALATE" -> stringResource(R.string.escalate_outcome)
        else -> decision
    }

@Composable
private fun submittedCaseStatusLabel(status: String) =
    when (status.replace("_", "").uppercase(Locale.ROOT)) {
        "MONITORING" -> stringResource(R.string.monitoring_status)
        "REVIEWREQUIRED" -> stringResource(R.string.review_required_status)
        "ESCALATED" -> stringResource(R.string.escalated_status)
        "CLOSED" -> stringResource(R.string.closed_status)
        else -> status.replace("_", " ")
    }

private fun submittedReviewColor(decision: String) =
    when (decision.uppercase(Locale.ROOT)) {
        "ESCALATE" -> SignalOrange
        "MONITOR" -> FieldOlive
        "RETURN" -> SteelBlue
        else -> SteelBlue
    }

private fun formatReviewTimestamp(value: String): String =
    runCatching {
        OffsetDateTime.parse(value)
            .atZoneSameInstant(ZoneId.systemDefault())
            .format(
                DateTimeFormatter.ofPattern(
                    "dd MMM yyyy • HH:mm",
                    Locale.getDefault()
                )
            )
    }.getOrDefault(value)
