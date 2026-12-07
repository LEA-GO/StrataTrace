package za.co.stratatrace.mobile.domain.validation

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.OffsetDateTime

class InspectionValidatorTest {
    @Test
    fun validMeasurements_pass() {
        assertNull(InspectionValidator.validateWidth("3.4"))
        assertNull(InspectionValidator.validateLength("420"))
    }

    @Test
    fun negativeWidth_fails() {
        assertNotNull(InspectionValidator.validateWidth("-1"))
    }

    @Test
    fun nonNumericWidth_fails() {
        assertNotNull(InspectionValidator.validateWidth("three"))
    }

    @Test
    fun excessiveWidth_fails() {
        assertNotNull(InspectionValidator.validateWidth("1000.1"))
    }

    @Test
    fun blankWidth_fails() {
        assertNotNull(InspectionValidator.validateWidth("  "))
    }

    @Test
    fun nonNumericLength_fails() {
        assertNotNull(InspectionValidator.validateLength("four hundred"))
    }

    @Test
    fun excessiveLength_fails() {
        assertNotNull(InspectionValidator.validateLength("100000.1"))
    }

    @Test
    fun blankObservationNotes_fail() {
        assertNotNull(InspectionValidator.validateObservationNotes(""))
    }

    @Test
    fun shortObservationNotes_fail() {
        assertNotNull(InspectionValidator.validateObservationNotes("Too short"))
    }

    @Test
    fun meaningfulObservationNotes_pass() {
        assertNull(
            InspectionValidator.validateObservationNotes(
                "Crack extends beyond the previous inspection marker."
            )
        )
    }

    @Test
    fun futureObservationTime_fails() {
        val now = OffsetDateTime.parse("2026-09-18T15:00:00+02:00")

        assertNotNull(
            InspectionValidator.validateObservedAt(
                observedAt = now.plusMinutes(6),
                now = now
            )
        )
    }

    @Test
    fun observationWithinClockTolerance_passes() {
        val now = OffsetDateTime.parse("2026-09-18T15:00:00+02:00")

        assertNull(
            InspectionValidator.validateObservedAt(
                observedAt = now.plusMinutes(5),
                now = now
            )
        )
    }

    @Test
    fun emptyCaseTitle_fails() {
        assertNotNull(InspectionValidator.validateCaseTitle(""))
    }

    @Test
    fun shortCaseTitle_fails() {
        assertNotNull(InspectionValidator.validateCaseTitle("Crk"))
    }

    @Test
    fun descriptiveCaseTitle_passes() {
        assertNull(InspectionValidator.validateCaseTitle("Diagonal crack at expansion joint"))
    }

    @Test
    fun whitespacePadding_doesNotMakeShortCaseTitleValid() {
        assertNotNull(InspectionValidator.validateCaseTitle("  Crk  "))
    }

    @Test
    fun caseTitleOverMaximumLength_fails() {
        assertNotNull(InspectionValidator.validateCaseTitle("C".repeat(181)))
    }

    @Test
    fun supportedDefectCategory_passesRegardlessOfCase() {
        assertNull(InspectionValidator.validateDefectCategory("cracking"))
    }

    @Test
    fun unsupportedDefectCategory_fails() {
        assertNotNull(InspectionValidator.validateDefectCategory("Cosmetic"))
    }

    @Test
    fun blankSeverity_fails() {
        assertNotNull(InspectionValidator.validateSeverity("  "))
    }

    @Test
    fun supportedSeverity_passesRegardlessOfCase() {
        assertNull(InspectionValidator.validateSeverity("high"))
    }

    @Test
    fun unsupportedSeverity_fails() {
        assertNotNull(InspectionValidator.validateSeverity("Urgent"))
    }

    @Test
    fun blankRequiredField_fails() {
        assertNotNull(InspectionValidator.validateRequired("", "Structure name"))
    }

    @Test
    fun populatedRequiredField_passes() {
        assertNull(InspectionValidator.validateRequired("West River Bridge", "Structure name"))
    }

    @Test
    fun malformedAssetCode_fails() {
        assertNotNull(InspectionValidator.validateAssetCode("WEST-29"))
    }

    @Test
    fun validAssetCode_passes() {
        assertNull(InspectionValidator.validateAssetCode("STR-0029"))
    }

    @Test
    fun shortEngineerReason_fails() {
        assertNotNull(InspectionValidator.validateEngineerReason("Bad"))
    }

    @Test
    fun meaningfulEngineerReason_passes() {
        assertNull(
            InspectionValidator.validateEngineerReason(
                "Growth rate exceeded the review threshold."
            )
        )
    }
}
