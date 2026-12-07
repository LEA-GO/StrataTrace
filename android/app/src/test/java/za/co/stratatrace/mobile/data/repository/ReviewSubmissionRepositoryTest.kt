package za.co.stratatrace.mobile.data.repository

import android.content.Context
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import za.co.stratatrace.mobile.data.local.SessionStore
import za.co.stratatrace.mobile.data.local.SettingsStore
import za.co.stratatrace.mobile.data.offline.OfflineOperationStore
import za.co.stratatrace.mobile.data.remote.StrataTraceApi
import za.co.stratatrace.mobile.data.remote.dto.ReviewResponse
import za.co.stratatrace.mobile.data.remote.weather.WeatherApi
import za.co.stratatrace.mobile.domain.model.UserSettings

class ReviewSubmissionRepositoryTest {

    private lateinit var api: StrataTraceApi
    private lateinit var repository: StrataTraceRepository

    @Before
    fun setUp() {

        // This creates the mock API used by the tests.
        api = mockk()

        // These are the other parts the repository connects to.
        val sessionStore = mockk<SessionStore>(relaxed = true)
        val settingsStore = mockk<SettingsStore>()
        val weatherApi = mockk<WeatherApi>()
        val offlineStore = mockk<OfflineOperationStore>(relaxed = true)
        val appContext = mockk<Context>(relaxed = true)

        // This gives the repository test settings.
        every { settingsStore.settings } returns
                MutableStateFlow(UserSettings())

        // This creates the repository with all the parts it needs.
        repository = StrataTraceRepository(
            api = api,
            weatherApi = weatherApi,
            sessionStore = sessionStore,
            settingsStore = settingsStore,
            offlineStore = offlineStore,
            appContext = appContext
        )
    }

    @Test
    fun successfulResponse_mapsConfirmedReviewAndTrimsRequest() = runTest {

        val caseId =
            "50000000-0000-0000-0000-000000000204"

        // This returns a successful review from the mock API.
        coEvery {
            api.createReview(any())
        } returns Response.success(
            ReviewResponse(
                reviewId =
                    "37fa2c7f-9c19-481d-8c92-605892064f1c",
                caseId = caseId,
                decision = "MONITOR",
                caseStatus = "MONITORING",
                caseVersion = 6,
                reviewedAt =
                    "2026-09-18T16:52:00+02:00"
            )
        )

        val result =
            repository.submitReview(
                caseId = caseId,
                decision = "  MONITOR  ",
                comments =
                    "  Continue weekly monitoring.  ",
                dueAt = null
            )

        assertEquals(caseId, result.caseId)
        assertEquals("MONITOR", result.decision)
        assertEquals("MONITORING", result.caseStatus)
        assertEquals(6L, result.caseVersion)

        // This checks that spaces were removed before sending.
        coVerify(exactly = 1) {
            api.createReview(
                match { request ->
                    request.caseId == caseId &&
                            request.decision == "MONITOR" &&
                            request.comments ==
                            "Continue weekly monitoring."
                }
            )
        }
    }

    @Test
    fun apiProblemDetail_isExposedAsRoundTripError() = runTest {

        val problemJson =
            """
            {
                "title":"Validation failed",
                "detail":"Unsupported engineer review decision."
            }
            """.trimIndent()

        // This returns a validation error from the API.
        coEvery {
            api.createReview(any())
        } returns Response.error(
            422,
            problemJson.toResponseBody(
                "application/problem+json".toMediaType()
            )
        )

        val error =
            expectApiRoundTripException {
                repository.submitReview(
                    caseId =
                        "50000000-0000-0000-0000-000000000204",
                    decision =
                        "ACCEPT_WITHOUT_REVIEW",
                    comments =
                        "Unsupported decision test.",
                    dueAt = null
                )
            }

        assertEquals(422, error.statusCode)

        assertEquals(
            "Unsupported engineer review decision.",
            error.message
        )
    }

    @Test
    fun unsuccessfulResponseWithoutProblemBody_usesReviewFallbackMessage() =
        runTest {

            // This checks the fallback message when the API has no JSON error.
            coEvery {
                api.createReview(any())
            } returns Response.error(
                503,
                "Service unavailable".toResponseBody(
                    "text/plain".toMediaType()
                )
            )

            val error =
                expectApiRoundTripException {
                    repository.submitReview(
                        caseId =
                            "50000000-0000-0000-0000-000000000204",
                        decision = "MONITOR",
                        comments =
                            "Continue weekly monitoring.",
                        dueAt = null
                    )
                }

            assertEquals(503, error.statusCode)

            assertEquals(
                "The engineer review could not be submitted.",
                error.message
            )
        }

    @Test
    fun emptySuccessResponse_isRejected() = runTest {

        // This checks that an empty API response is not accepted.
        coEvery {
            api.createReview(any())
        } returns Response.success<ReviewResponse>(null)

        val error =
            expectApiRoundTripException {
                repository.submitReview(
                    caseId =
                        "50000000-0000-0000-0000-000000000204",
                    decision = "MONITOR",
                    comments =
                        "Continue weekly monitoring.",
                    dueAt = null
                )
            }

        assertEquals(200, error.statusCode)

        assertEquals(
            "The review API returned an empty response.",
            error.message
        )
    }

    @Test
    fun responseForAnotherCase_isRejected() = runTest {

        // This returns a different case ID to make sure it is rejected.
        coEvery {
            api.createReview(any())
        } returns Response.success(
            ReviewResponse(
                reviewId =
                    "37fa2c7f-9c19-481d-8c92-605892064f1c",
                caseId =
                    "50000000-0000-0000-0000-000000000999",
                decision = "MONITOR",
                caseStatus = "MONITORING",
                caseVersion = 6,
                reviewedAt =
                    "2026-09-18T16:52:00+02:00"
            )
        )

        val error =
            expectApiRoundTripException {
                repository.submitReview(
                    caseId =
                        "50000000-0000-0000-0000-000000000204",
                    decision = "MONITOR",
                    comments =
                        "Continue weekly monitoring.",
                    dueAt = null
                )
            }

        assertEquals(200, error.statusCode)

        assertTrue(
            error.message.contains("did not match")
        )
    }

    private suspend fun expectApiRoundTripException(
        action: suspend () -> Unit
    ): ApiRoundTripException {

        try {
            action()

            fail(
                "Expected ApiRoundTripException."
            )
        } catch (error: ApiRoundTripException) {
            return error
        }

        error("Unreachable")
    }
}