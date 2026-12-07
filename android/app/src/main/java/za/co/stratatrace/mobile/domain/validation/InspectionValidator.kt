package za.co.stratatrace.mobile.domain.validation

import java.time.OffsetDateTime

object InspectionValidator {
    private val supportedDefectCategories = setOf(
        "CRACKING",
        "SPALLING",
        "CORROSION",
        "MOISTURE",
        "DISPLACEMENT",
        "OTHER"
    )

    private val supportedSeverities = setOf(
        "LOW",
        "MODERATE",
        "HIGH",
        "CRITICAL"
    )

    fun validateCaseTitle(value: String): String? =
        when {
            value.isBlank() -> "Case title is required."
            value.trim().length < 5 -> "Use a descriptive case title of at least 5 characters."
            value.trim().length > 180 -> "Case title must be 180 characters or fewer."
            else -> null
        }

    fun validateDefectCategory(value: String): String? =
        when {
            value.isBlank() -> "Defect category is required."
            value.trim().uppercase() !in supportedDefectCategories ->
                "Choose Cracking, Spalling, Corrosion, Moisture, Displacement or Other."
            else -> null
        }

    fun validateSeverity(value: String): String? =
        when {
            value.isBlank() -> "Severity is required."
            value.trim().uppercase() !in supportedSeverities ->
                "Choose Low, Moderate, High or Critical."
            else -> null
        }

    fun validateWidth(value: String): String? {
        if (value.isBlank()) return "Width is required."
        val parsed = value.toDoubleOrNull() ?: return "Width must be numeric."
        return if (parsed < 0.0 || parsed > 1000.0) {
            "Width must be between 0 and 1000 mm."
        } else null
    }

    fun validateLength(value: String): String? {
        if (value.isBlank()) return "Length is required."
        val parsed = value.toDoubleOrNull() ?: return "Length must be numeric."
        return if (parsed < 0.0 || parsed > 100000.0) {
            "Length must be between 0 and 100000 mm."
        } else null
    }

    fun validateObservationNotes(value: String): String? =
        when {
            value.isBlank() -> "Observation notes are required."
            value.trim().length < 10 -> "Provide observation notes of at least 10 characters."
            value.trim().length > 1000 -> "Observation notes must be 1000 characters or fewer."
            else -> null
        }

    fun validateObservedAt(
        observedAt: OffsetDateTime,
        now: OffsetDateTime = OffsetDateTime.now()
    ): String? =
        if (observedAt.isAfter(now.plusMinutes(5))) {
            "Observation time cannot be in the future."
        } else {
            null
        }

    fun validateRequired(
        value: String,
        fieldName: String
    ): String? =
        if (value.isBlank()) {
            "$fieldName is required."
        } else {
            null
        }

    fun validateAssetCode(value: String): String? {
        if (value.isBlank()) return "Asset code is required."

        val normalised = value.trim().uppercase()
        return if (!Regex("^STR-[A-Z0-9]{4,}$").matches(normalised)) {
            "Use an asset code such as STR-0029."
        } else {
            null
        }
    }

    fun validateEngineerReason(value: String): String? =
        when {
            value.isBlank() -> "Engineer comments are required."
            value.trim().length < 10 -> "Provide a clear reason for the engineering decision."
            else -> null
        }
}
