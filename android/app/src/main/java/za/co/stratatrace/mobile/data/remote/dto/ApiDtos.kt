package za.co.stratatrace.mobile.data.remote.dto

data class AuthExchangeRequest(val code: String)

data class AuthExchangeResponse(
    val accessToken: String,
    val expiresAtUtc: String,
    val user: UserDto
)

data class UserDto(
    val userId: String,
    val displayName: String,
    val email: String,
    val role: String,
    val organisationName: String
)

data class PortfolioDto(
    val assignedCount: Int,
    val highRiskCount: Int,
    val syncPendingCount: Int,
    val urgentCases: List<CaseDto>
)

data class CaseDto(
    val caseId: String,
    val caseCode: String,
    val title: String,
    val structureName: String,
    val riskTier: String,
    val subtitle: String
)

data class CreateStructureRequest(
    val name: String, val assetCode: String, val type: String,
    val latitude: Double, val longitude: Double, val address: String
)

data class StructureDto(
    val structureId: String,
    val assetCode: String,
    val name: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val openCases: Int,
    val riskTier: String
)

data class StructureDetailDto(
    val structureId: String,
    val assetCode: String,
    val name: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val lastInspection: String,
    val openCases: Int,
    val elements: List<ElementDto>,
    val cases: List<CaseDto>
)

data class ElementDto(
    val elementId: String,
    val label: String,
    val type: String,
    val subtitle: String,
    val highlighted: Boolean
)

data class CreateCaseRequest(
    val structureId: String,
    val elementId: String,
    val title: String,
    val defectCategory: String,
    val severity: String
)

data class CreateCaseResponse(
    val caseId: String,
    val caseCode: String,
    val version: Long
)

data class MonitoringCaseDetailDto(
    val caseId: String,
    val caseCode: String,
    val title: String,
    val structureName: String,
    val riskTier: String,
    val subtitle: String,
    val version: Long
)

data class CreateObservationRequest(
    val operationId: String,
    val baseVersion: Long,
    val observedAt: String,
    val defectType: String,
    val orientation: String?,
    val widthMm: Double?,
    val lengthMm: Double?,
    val notes: String?
)

data class CreateObservationResponse(
    val observationId: String,
    val caseVersion: Long,
    val growthRateMmPerDay: Double,
    val riskTier: String,
    val warnings: List<String>
)

data class AnalysisDto(
    val caseId: String,
    val currentWidthMm: Double,
    val growthRateMmPerDay: Double,
    val riskTier: String,
    val contributingRules: List<String>,
    val warnings: List<String>,
    val points: List<TrendPointDto>
)

data class TrendPointDto(val label: String, val widthMm: Double)

data class ReviewRequest(
    val caseId: String,
    val decision: String,
    val comments: String?,
    val dueAt: String?
)

data class ReviewResponse(
    val reviewId: String,
    val caseId: String,
    val decision: String,
    val caseStatus: String,
    val caseVersion: Long,
    val reviewedAt: String
)


data class PushTokenRequest(val token: String, val platform: String = "android")

data class PushTokenResponse(val registered: Boolean)


data class OperationalEventDto(val id: String, val category: String, val payloadJson: String, val createdAt: String)
data class EvidenceUploadDto(val mediaId: String, val observationId: String, val fileName: String, val sha256: String)
data class MediaEvidenceDto(val mediaId: String, val observationId: String, val contentType: String, val sha256: String, val uploadState: String)
