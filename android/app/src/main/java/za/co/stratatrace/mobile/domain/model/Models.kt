package za.co.stratatrace.mobile.domain.model

data class UserProfile(
    val userId: String,
    val displayName: String,
    val email: String,
    val role: String,
    val organisationName: String
)

data class PortfolioSummary(
    val assignedCount: Int = 0,
    val highRiskCount: Int = 0,
    val syncPendingCount: Int = 0,
    val urgentCases: List<CaseSummary> = emptyList()
)

data class CaseSummary(
    val caseId: String,
    val caseCode: String,
    val title: String,
    val structureName: String,
    val riskTier: String,
    val subtitle: String
)

data class MonitoringCaseDetail(
    val summary: CaseSummary,
    val version: Long
)

data class SubmittedReview(
    val reviewId: String,
    val caseId: String,
    val decision: String,
    val caseStatus: String,
    val caseVersion: Long,
    val reviewedAt: String
)

data class StructureSummary(
    val structureId: String,
    val assetCode: String,
    val name: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val openCases: Int,
    val riskTier: String
)

data class StructureDetail(
    val structureId: String,
    val assetCode: String,
    val name: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val lastInspection: String,
    val openCases: Int,
    val elements: List<ElementSummary>,
    val cases: List<CaseSummary>
)

data class ElementSummary(
    val elementId: String,
    val label: String,
    val type: String,
    val subtitle: String,
    val highlighted: Boolean = false
)

data class AnalysisResult(
    val caseId: String = "",
    val currentWidthMm: Double = 0.0,
    val growthRateMmPerDay: Double = 0.0,
    val riskTier: String = "LOW",
    val contributingRules: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val points: List<TrendPoint> = emptyList()
)

data class TrendPoint(
    val label: String,
    val widthMm: Double
)

enum class AnalysisStatus {
    IDLE,
    LOADING,
    READY,
    INSUFFICIENT_DATA,
    ERROR
}

data class AnalysisUiState(
    val caseId: String = "",
    val status: AnalysisStatus = AnalysisStatus.IDLE,
    val result: AnalysisResult? = null,
    val errorMessage: String? = null
) {
    companion object {
        fun loading(
            caseId: String,
            fallback: AnalysisResult? = null
        ) =
            AnalysisUiState(
                caseId = caseId,
                status = AnalysisStatus.LOADING,
                result = fallback?.takeIf { it.caseId == caseId }
            )

        fun loaded(result: AnalysisResult): AnalysisUiState {
            val hasInsufficientDataWarning =
                result.warnings.any {
                    it == "INSUFFICIENT_DATA" ||
                            it == "INSUFFICIENT_TREND_DATA"
                }

            return AnalysisUiState(
                caseId = result.caseId,
                status =
                    if (hasInsufficientDataWarning || result.points.size < 2) {
                        AnalysisStatus.INSUFFICIENT_DATA
                    } else {
                        AnalysisStatus.READY
                    },
                result = result
            )
        }

        fun error(
            caseId: String,
            message: String,
            fallback: AnalysisResult? = null
        ) =
            AnalysisUiState(
                caseId = caseId,
                status = AnalysisStatus.ERROR,
                result = fallback?.takeIf { it.caseId == caseId },
                errorMessage = message
            )
    }
}

data class UserSettings(
    val biometricsEnabled: Boolean = false,
    val deviceCredentialFallback: Boolean = true,
    val protectScreenshots: Boolean = false,
    val language: String = "en",
    val uploadQuality: String = "Balanced",
    val syncBehaviour: String = "Upload on Wi-Fi and mobile data",
    val criticalRiskNotifications: Boolean = true,
    val reviewNotifications: Boolean = true,
    val syncNotifications: Boolean = true
)

data class CurrentWeather(
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val relativeHumidity: Int,
    val windSpeedKmh: Double,
    val weatherCode: Int,
    val observedAt: String
)