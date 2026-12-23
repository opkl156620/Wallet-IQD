package com.waslayn.admin.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface AdminApiService {
    @POST("admin/auth/login")
    suspend fun login(@Body body: Map<String, String>): Response<AdminLoginResponse>

    @POST("admin/auth/enroll")
    suspend fun enroll(): Response<EnrollResponse>

    @POST("admin/auth/enroll/confirm")
    suspend fun enrollConfirm(@Body body: Map<String, String>): Response<OkResponse>

    @POST("admin/auth/logout")
    suspend fun logout(): Response<OkResponse>

    @GET("admin/auth/me")
    suspend fun me(): Response<MeResponse>

    @GET("admin/dashboard")
    suspend fun dashboard(): Response<DashboardResponse>

    @GET("admin/kyc/queue")
    suspend fun kycQueue(): Response<KycQueueResponse>

    @POST("admin/kyc/{id}/approve")
    suspend fun kycApprove(@Path("id") id: String): Response<OkResponse>

    @POST("admin/kyc/{id}/reject")
    suspend fun kycReject(@Path("id") id: String, @Body body: Map<String, String>): Response<OkResponse>

    @POST("admin/kyc/{id}/request-correction")
    suspend fun kycCorrection(@Path("id") id: String, @Body body: Map<String, String>): Response<OkResponse>

    @GET("admin/deposits/queue")
    suspend fun depositsQueue(): Response<DepositsQueueResponse>

    @POST("admin/deposits/{id}/approve")
    suspend fun depositApprove(@Path("id") id: String): Response<OkResponse>

    @POST("admin/deposits/{id}/reject")
    suspend fun depositReject(@Path("id") id: String, @Body body: Map<String, String>): Response<OkResponse>

    @GET("admin/withdrawals/queue")
    suspend fun withdrawalsQueue(): Response<WithdrawalsQueueResponse>

    @POST("admin/withdrawals/{id}/start-payout")
    suspend fun startPayout(@Path("id") id: String): Response<OkResponse>

    @POST("admin/withdrawals/{id}/settle")
    suspend fun settle(@Path("id") id: String, @Body body: Map<String, String>): Response<OkResponse>

    @GET("admin/users")
    suspend fun users(): Response<UsersResponse>

    @PATCH("admin/users/{id}")
    suspend fun updateUser(@Path("id") id: String, @Body body: Map<String, Any>): Response<OkResponse>

    @POST("admin/users/{id}/verify-email")
    suspend fun verifyUserEmail(@Path("id") id: String): Response<OkResponse>

    @GET("admin/products")
    suspend fun products(): Response<ProductsResponse>

    @POST("admin/products")
    suspend fun createProduct(@Body body: Map<String, Any>): Response<Map<String, Any>>

    @PATCH("admin/products/{id}")
    suspend fun updateProduct(@Path("id") id: String, @Body body: Map<String, Any>): Response<OkResponse>

    @GET("admin/channels")
    suspend fun channels(): Response<ChannelsResponse>

    @PATCH("admin/channels/{id}")
    suspend fun updateChannel(@Path("id") id: String, @Body body: Map<String, Any>): Response<OkResponse>

    @GET("admin/fees")
    suspend fun fees(): Response<FeesResponse>

    @POST("admin/fees")
    suspend fun createFee(@Body body: Map<String, Any>): Response<Map<String, Any>>

    @GET("admin/support/tickets")
    suspend fun tickets(): Response<TicketsResponse>

    @POST("admin/support/tickets/{id}/reply")
    suspend fun replyTicket(@Path("id") id: String, @Body body: Map<String, String>): Response<OkResponse>

    @GET("admin/audit")
    suspend fun audit(): Response<AuditResponse>

    @GET("admin/reports/reconciliation")
    suspend fun reconciliation(): Response<ReconciliationResponse>
}

data class KycQueueResponse(val requests: List<KycRequestDto> = emptyList())
data class DepositsQueueResponse(val deposits: List<DepositDto> = emptyList())
data class WithdrawalsQueueResponse(val withdrawals: List<WithdrawalDto> = emptyList())
data class UsersResponse(val users: List<UserDto> = emptyList())
data class ProductsResponse(val products: List<ProductDto> = emptyList())
data class ChannelsResponse(val channels: List<ChannelDto> = emptyList())
data class FeesResponse(val fees: List<FeeDto> = emptyList())
data class TicketsResponse(val tickets: List<TicketDto> = emptyList())
data class AuditResponse(val audit: List<AuditDto> = emptyList())
data class ReconciliationResponse(
    val wallets_count: Int = 0,
    val wallet_total: Long = 0,
    val ledger_entries: Int = 0,
    val ledger_debits: Long = 0,
    val ledger_credits: Long = 0,
    val ledger_balanced: Boolean = false,
)
