package za.co.stratatrace.mobile.domain.validation

enum class EngineerReviewDecision {
    RETURN,
    MONITOR,
    ESCALATE
}

enum class EngineerReviewCommentsError {
    REQUIRED,
    TOO_SHORT,
    TOO_LONG
}

data class EngineerReviewValidationResult(
    val decisionRequired: Boolean,
    val commentsError: EngineerReviewCommentsError?
) {
    val isValid: Boolean
        get() = !decisionRequired && commentsError == null
}

object EngineerReviewValidator {
    const val MINIMUM_COMMENTS_LENGTH = 10
    const val MAXIMUM_COMMENTS_LENGTH = 1000

    fun validate(
        decision: EngineerReviewDecision?,
        comments: String
    ): EngineerReviewValidationResult {
        val trimmedComments = comments.trim()
        val commentsError =
            when {
                trimmedComments.isEmpty() -> EngineerReviewCommentsError.REQUIRED
                trimmedComments.length < MINIMUM_COMMENTS_LENGTH ->
                    EngineerReviewCommentsError.TOO_SHORT
                trimmedComments.length > MAXIMUM_COMMENTS_LENGTH ->
                    EngineerReviewCommentsError.TOO_LONG
                else -> null
            }

        return EngineerReviewValidationResult(
            decisionRequired = decision == null,
            commentsError = commentsError
        )
    }
}
