package za.co.stratatrace.mobile.ui

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import za.co.stratatrace.mobile.data.repository.ApiRoundTripException
import za.co.stratatrace.mobile.data.repository.StrataTraceRepository
import za.co.stratatrace.mobile.domain.model.SubmittedReview
import za.co.stratatrace.mobile.domain.model.UserSettings

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelReviewTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: StrataTraceRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)

        repository = mockk()
        every { repository.settings } returns
            MutableStateFlow(UserSettings())
        every { repository.hasSession() } returns false
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun successfulReview_populatesConfirmationStateAndInvokesCallback() =
        runTest {
            val submittedReview = SubmittedReview(
                reviewId = "37fa2c7f-9c19-481d-8c92-605892064f1c",
                caseId = "50000000-0000-0000-0000-000000000204",
                decision = "MONITOR",
                caseStatus = "MONITORING",
                caseVersion = 6,
                reviewedAt = "2026-09-18T16:52:00+02:00"
            )
            coEvery {
                repository.submitReview(
                    caseId = submittedReview.caseId,
                    decision = "MONITOR",
                    comments = "Continue weekly monitoring.",
                    dueAt = null
                )
            } returns submittedReview

            val viewModel = AppViewModel(repository)
            var callbackResult: SubmittedReview? = null

            viewModel.submitReview(
                caseId = submittedReview.caseId,
                decision = "MONITOR",
                comments = "Continue weekly monitoring."
            ) { callbackResult = it }

            advanceUntilIdle()

            assertEquals(submittedReview, viewModel.state.value.submittedReview)
            assertEquals(submittedReview, callbackResult)
            assertEquals(
                6L,
                viewModel.state.value.caseVersions[submittedReview.caseId]
            )
            assertEquals(
                "Engineer decision recorded and audited.",
                viewModel.state.value.snackbar
            )
            assertFalse(viewModel.state.value.loading)
            assertNull(viewModel.state.value.errorMessage)
        }

    @Test
    fun apiFailure_exposesMessageWithoutConfirmationOrNavigation() = runTest {
        val caseId = "50000000-0000-0000-0000-000000000204"
        coEvery {
            repository.submitReview(
                caseId = caseId,
                decision = "MONITOR",
                comments = "Continue weekly monitoring.",
                dueAt = null
            )
        } throws ApiRoundTripException(
            statusCode = 503,
            message = "The engineer review could not be submitted.",
            cause = IllegalStateException("Test API failure")
        )

        val viewModel = AppViewModel(repository)
        var callbackInvoked = false

        viewModel.submitReview(
            caseId = caseId,
            decision = "MONITOR",
            comments = "Continue weekly monitoring."
        ) { callbackInvoked = true }

        advanceUntilIdle()

        assertFalse(callbackInvoked)
        assertNull(viewModel.state.value.submittedReview)
        assertEquals(
            "The engineer review could not be submitted.",
            viewModel.state.value.errorMessage
        )
        assertFalse(viewModel.state.value.loading)
        assertTrue(viewModel.state.value.caseVersions.isEmpty())
    }
}
