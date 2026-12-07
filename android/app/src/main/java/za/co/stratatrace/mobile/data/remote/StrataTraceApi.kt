package za.co.stratatrace.mobile.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.Response
import za.co.stratatrace.mobile.data.remote.dto.*

data class FirebaseExchangeRequest(val idToken: String)

interface StrataTraceApi {

    @POST("api/v1/auth/firebase/exchange")
    suspend fun exchangeFirebaseToken(@Body request: FirebaseExchangeRequest): AuthExchangeResponse

    @GET("api/v1/operational-events")
    suspend fun getOperationalEvents(): List<OperationalEventDto>

    @Multipart
    @POST("api/v1/evidence")
    suspend fun uploadEvidence(
        @Part file: MultipartBody.Part,
        @Part("observationId") observationId: RequestBody
    ): EvidenceUploadDto

    @GET("api/v1/monitoring-cases/{id}/evidence")
    suspend fun getCaseEvidence(@Path("id") id: String): List<MediaEvidenceDto>

    @GET("api/v1/evidence/{id}/content")
    suspend fun getEvidenceContent(@Path("id") id: String): okhttp3.ResponseBody

    @POST("api/v1/auth/sso/dev-login")
    suspend fun developmentLogin(): AuthExchangeResponse

    @POST("api/v1/auth/sso/exchange")
    suspend fun exchangeAuthCode(
        @Body request: AuthExchangeRequest
    ): AuthExchangeResponse

    @GET("api/v1/portfolio")
    suspend fun getPortfolio(): PortfolioDto

    @POST("api/v1/structures")
    suspend fun createStructure(@Body request: CreateStructureRequest): StructureDto

    @GET("api/v1/structures")
    suspend fun getStructures(): List<StructureDto>

    @GET("api/v1/structures/{id}")
    suspend fun getStructure(
        @Path("id") id: String
    ): StructureDetailDto

    @POST("api/v1/monitoring-cases")
    suspend fun createCase(
        @Body request: CreateCaseRequest
    ): CreateCaseResponse

    @GET("api/v1/monitoring-cases/{id}")
    suspend fun getMonitoringCase(
        @Path("id") id: String
    ): MonitoringCaseDetailDto

    @POST("api/v1/monitoring-cases/{id}/observations")
    suspend fun createObservation(
        @Path("id") id: String,
        @Body request: CreateObservationRequest
    ): CreateObservationResponse

    @GET("api/v1/monitoring-cases/{id}/analysis")
    suspend fun getAnalysis(
        @Path("id") id: String
    ): AnalysisDto

    @POST("api/v1/reviews")
    suspend fun createReview(
        @Body request: ReviewRequest
    ): Response<ReviewResponse>
    @POST("api/v1/devices/push-token")
    suspend fun registerPushToken(@Body request: PushTokenRequest): PushTokenResponse

}
