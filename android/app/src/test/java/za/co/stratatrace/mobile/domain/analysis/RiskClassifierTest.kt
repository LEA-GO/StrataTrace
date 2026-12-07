package za.co.stratatrace.mobile.domain.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskClassifierTest {

    @Test
    fun highGrowth_isHighRisk() {
        val result = RiskClassifier.classify(0.018, 2.6)
        assertEquals("HIGH", result.tier)
        assertTrue(result.reasons.any { it.contains("Growth rate") })
        assertEquals(listOf("ENGINEER_REVIEW_REQUIRED"), result.warnings)
    }

    @Test
    fun wideCrack_isHighRisk() {
        val result = RiskClassifier.classify(0.0, 3.4)
        assertEquals("HIGH", result.tier)
        assertTrue(result.reasons.any { it.contains("width") })
    }

    @Test
    fun moderateGrowth_isModerateRisk() {
        val result = RiskClassifier.classify(0.005, 1.0)
        assertEquals("MODERATE", result.tier)
        assertTrue(result.reasons.any { it.contains("monitoring threshold") })
        assertTrue(result.warnings.isEmpty())
    }

    @Test
    fun moderateWidth_isModerateRisk() {
        val result = RiskClassifier.classify(0.0, 1.5)
        assertEquals("MODERATE", result.tier)
    }

    @Test
    fun smallStableCrack_isLowRisk() {
        val result = RiskClassifier.classify(0.001, 0.8)
        assertEquals("LOW", result.tier)
        assertTrue(result.reasons.any { it.contains("below") })
        assertTrue(result.warnings.isEmpty())
    }

    @Test
    fun exactHighThreshold_isHighRisk() {
        assertEquals("HIGH", RiskClassifier.classify(0.015, 0.5).tier)
        assertEquals("HIGH", RiskClassifier.classify(0.0, 3.0).tier)
    }

    @Test
    fun nonFiniteValues_areHandledAsNeutralMeasurements() {
        val result =
            RiskClassifier.classify(
                Double.NaN,
                Double.POSITIVE_INFINITY
            )

        assertEquals("LOW", result.tier)
        assertTrue(result.reasons.any { it.contains("below") })
    }

    @Test
    fun valuesImmediatelyBelowModerateThresholds_remainLowRisk() {
        val result = RiskClassifier.classify(0.0049, 1.499)

        assertEquals(RISK_TIER_LOW, result.tier)
        assertEquals(
            listOf("Measurements remain below the configured monitoring thresholds."),
            result.reasons
        )
        assertTrue(result.warnings.isEmpty())
    }

    @Test
    fun unroundedGrowthImmediatelyBelowHighThreshold_remainsModerateRisk() {
        val result = RiskClassifier.classify(0.0149, 1.0)

        assertEquals(RISK_TIER_MODERATE, result.tier)
        assertFalse(result.warnings.contains(WARNING_ENGINEER_REVIEW_REQUIRED))
    }

    @Test
    fun highGrowthAndWidth_reportRulesInStableOrder() {
        val result = RiskClassifier.classify(0.020, 3.2)

        assertEquals(RISK_TIER_HIGH, result.tier)
        assertEquals(
            listOf(
                "Growth rate exceeded the configured review threshold.",
                "Current crack width exceeded the configured width threshold."
            ),
            result.reasons
        )
        assertEquals(
            listOf(WARNING_ENGINEER_REVIEW_REQUIRED),
            result.warnings
        )
    }

    @Test
    fun decreasingGrowth_withHighWidth_isHighBecauseOfWidthOnly() {
        val result = RiskClassifier.classify(-0.25, 3.0)

        assertEquals(RISK_TIER_HIGH, result.tier)
        assertEquals(
            listOf("Current crack width exceeded the configured width threshold."),
            result.reasons
        )
    }
}
