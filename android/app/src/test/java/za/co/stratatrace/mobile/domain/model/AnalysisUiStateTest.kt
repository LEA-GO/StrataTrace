package za.co.stratatrace.mobile.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class AnalysisUiStateTest {

    @Test
    fun loading_doesNotExposePreviousCaseData() {
        val state = AnalysisUiState.loading("case-2")

        assertEquals("case-2", state.caseId)
        assertEquals(AnalysisStatus.LOADING, state.status)
        assertNull(state.result)
    }

    @Test
    fun loading_preservesSameCaseFallback() {
        val fallback =
            AnalysisResult(
                caseId = "case-2",
                currentWidthMm = 2.8,
                riskTier = "MODERATE"
            )

        val state =
            AnalysisUiState.loading(
                caseId = "case-2",
                fallback = fallback
            )

        assertEquals(AnalysisStatus.LOADING, state.status)
        assertSame(fallback, state.result)
    }

    @Test
    fun loading_rejectsFallbackFromAnotherCase() {
        val fallback = AnalysisResult(caseId = "case-1")

        val state =
            AnalysisUiState.loading(
                caseId = "case-2",
                fallback = fallback
            )

        assertNull(state.result)
    }

    @Test
    fun loaded_withTwoPoints_isReady() {
        val result =
            AnalysisResult(
                caseId = "case-1",
                points =
                    listOf(
                        TrendPoint("01 Aug 2026", 1.0),
                        TrendPoint("11 Aug 2026", 1.2)
                    )
            )

        val state = AnalysisUiState.loaded(result)

        assertEquals(AnalysisStatus.READY, state.status)
        assertSame(result, state.result)
    }

    @Test
    fun loaded_withOnePoint_isInsufficientForTrend() {
        val result =
            AnalysisResult(
                caseId = "case-1",
                warnings = listOf("INSUFFICIENT_TREND_DATA"),
                points = listOf(TrendPoint("11 Aug 2026", 1.2))
            )

        val state = AnalysisUiState.loaded(result)

        assertEquals(AnalysisStatus.INSUFFICIENT_DATA, state.status)
        assertSame(result, state.result)
    }

    @Test
    fun loaded_withoutPoints_isInsufficientForTrend() {
        val result = AnalysisResult(caseId = "case-1")

        val state = AnalysisUiState.loaded(result)

        assertEquals(AnalysisStatus.INSUFFICIENT_DATA, state.status)
    }

    @Test
    fun error_preservesOptionalFallbackForSummaryScreens() {
        val fallback =
            AnalysisResult(
                caseId = "case-1",
                currentWidthMm = 2.4,
                riskTier = "MODERATE"
            )

        val state =
            AnalysisUiState.error(
                caseId = "case-1",
                message = "Analysis unavailable.",
                fallback = fallback
            )

        assertEquals(AnalysisStatus.ERROR, state.status)
        assertEquals("Analysis unavailable.", state.errorMessage)
        assertSame(fallback, state.result)
    }

    @Test
    fun error_rejectsFallbackFromAnotherCase() {
        val fallback = AnalysisResult(caseId = "case-1")

        val state =
            AnalysisUiState.error(
                caseId = "case-2",
                message = "Analysis unavailable.",
                fallback = fallback
            )

        assertEquals(AnalysisStatus.ERROR, state.status)
        assertNull(state.result)
    }

    @Test
    fun loaded_withInsufficientWarningAndTwoPoints_remainsInsufficient() {
        val result =
            AnalysisResult(
                caseId = "case-1",
                warnings = listOf("INSUFFICIENT_DATA"),
                points =
                    listOf(
                        TrendPoint("01 Aug 2026", 1.0),
                        TrendPoint("11 Aug 2026", 1.2)
                    )
            )

        val state = AnalysisUiState.loaded(result)

        assertEquals(AnalysisStatus.INSUFFICIENT_DATA, state.status)
    }

    @Test
    fun loaded_readyState_preservesRiskRulesWarningsAndPoints() {
        val result =
            AnalysisResult(
                caseId = "case-1",
                currentWidthMm = 3.4,
                growthRateMmPerDay = 0.018,
                riskTier = "HIGH",
                contributingRules = listOf("Growth rule", "Width rule"),
                warnings = listOf("ENGINEER_REVIEW_REQUIRED"),
                points =
                    listOf(
                        TrendPoint("01 Aug 2026", 3.0),
                        TrendPoint("11 Aug 2026", 3.4)
                    )
            )

        val state = AnalysisUiState.loaded(result)

        assertEquals(AnalysisStatus.READY, state.status)
        assertSame(result, state.result)
        assertEquals("HIGH", state.result?.riskTier)
        assertEquals(2, state.result?.contributingRules?.size)
        assertEquals(
            listOf("ENGINEER_REVIEW_REQUIRED"),
            state.result?.warnings
        )
        assertEquals(2, state.result?.points?.size)
    }
}
