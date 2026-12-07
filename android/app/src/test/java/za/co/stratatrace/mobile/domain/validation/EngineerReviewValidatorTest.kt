package za.co.stratatrace.mobile.domain.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineerReviewValidatorTest {
    @Test
    fun validDecisionAndComments_pass() {
        val result = EngineerReviewValidator.validate(
            decision = EngineerReviewDecision.MONITOR,
            comments = "Continue weekly monitoring and review crack growth."
        )

        assertTrue(result.isValid)
        assertFalse(result.decisionRequired)
        assertNull(result.commentsError)
    }

    @Test
    fun missingDecision_fails() {
        val result = EngineerReviewValidator.validate(
            decision = null,
            comments = "Continue weekly monitoring."
        )

        assertFalse(result.isValid)
        assertTrue(result.decisionRequired)
        assertNull(result.commentsError)
    }

    @Test
    fun blankComments_failAsRequired() {
        val result = EngineerReviewValidator.validate(
            decision = EngineerReviewDecision.RETURN,
            comments = "   "
        )

        assertFalse(result.isValid)
        assertEquals(
            EngineerReviewCommentsError.REQUIRED,
            result.commentsError
        )
    }

    @Test
    fun shortComments_failAfterWhitespaceIsTrimmed() {
        val result = EngineerReviewValidator.validate(
            decision = EngineerReviewDecision.ESCALATE,
            comments = "  short  "
        )

        assertFalse(result.isValid)
        assertEquals(
            EngineerReviewCommentsError.TOO_SHORT,
            result.commentsError
        )
    }

    @Test
    fun commentsOverMaximumLength_fail() {
        val result = EngineerReviewValidator.validate(
            decision = EngineerReviewDecision.MONITOR,
            comments = "A".repeat(
                EngineerReviewValidator.MAXIMUM_COMMENTS_LENGTH + 1
            )
        )

        assertFalse(result.isValid)
        assertEquals(
            EngineerReviewCommentsError.TOO_LONG,
            result.commentsError
        )
    }

    @Test
    fun minimumAndMaximumCommentLengths_pass() {
        val minimum = EngineerReviewValidator.validate(
            decision = EngineerReviewDecision.MONITOR,
            comments = "A".repeat(
                EngineerReviewValidator.MINIMUM_COMMENTS_LENGTH
            )
        )
        val maximum = EngineerReviewValidator.validate(
            decision = EngineerReviewDecision.MONITOR,
            comments = "A".repeat(
                EngineerReviewValidator.MAXIMUM_COMMENTS_LENGTH
            )
        )

        assertTrue(minimum.isValid)
        assertTrue(maximum.isValid)
    }
}
