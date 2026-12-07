package za.co.stratatrace.mobile.domain.analysis

data class RiskResult(
    val tier: String,
    val reasons: List<String>,
    val warnings: List<String>
)

const val RISK_TIER_LOW = "LOW"
const val RISK_TIER_MODERATE = "MODERATE"
const val RISK_TIER_HIGH = "HIGH"
const val WARNING_ENGINEER_REVIEW_REQUIRED = "ENGINEER_REVIEW_REQUIRED"

object RiskClassifier {
    fun classify(growthRateMmPerDay: Double, currentWidthMm: Double): RiskResult {
        val growthRate =
            growthRateMmPerDay.takeIf { it.isFinite() }
                ?: 0.0

        val width =
            currentWidthMm.takeIf { it.isFinite() && it >= 0.0 }
                ?: 0.0

        val reasons = mutableListOf<String>()

        if (growthRate >= HIGH_GROWTH_THRESHOLD) {
            reasons += "Growth rate exceeded the configured review threshold."
        } else if (growthRate >= MODERATE_GROWTH_THRESHOLD) {
            reasons += "Growth rate reached the configured monitoring threshold."
        }

        if (width >= HIGH_WIDTH_THRESHOLD) {
            reasons += "Current crack width exceeded the configured width threshold."
        } else if (width >= MODERATE_WIDTH_THRESHOLD) {
            reasons += "Current crack width reached the configured monitoring threshold."
        }

        val tier = when {
            growthRate >= HIGH_GROWTH_THRESHOLD || width >= HIGH_WIDTH_THRESHOLD -> RISK_TIER_HIGH
            growthRate >= MODERATE_GROWTH_THRESHOLD || width >= MODERATE_WIDTH_THRESHOLD -> RISK_TIER_MODERATE
            else -> RISK_TIER_LOW
        }

        if (reasons.isEmpty()) {
            reasons += "Measurements remain below the configured monitoring thresholds."
        }

        val warnings =
            if (tier == RISK_TIER_HIGH) {
                listOf(WARNING_ENGINEER_REVIEW_REQUIRED)
            } else {
                emptyList()
            }

        return RiskResult(
            tier = tier,
            reasons = reasons,
            warnings = warnings
        )
    }

    private const val MODERATE_GROWTH_THRESHOLD = 0.005
    private const val HIGH_GROWTH_THRESHOLD = 0.015
    private const val MODERATE_WIDTH_THRESHOLD = 1.5
    private const val HIGH_WIDTH_THRESHOLD = 3.0
}
