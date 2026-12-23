package com.waslayn.wallet.data

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    // ---- Auth ----
    @POST("auth/sign-up")
    suspend fun signUp(@Body body: Map<String, String>): Response<AuthResponse>

    @POST("auth/sign-in")
    suspend fun signIn(@Body body: Map<String, String>): Response<AuthResponse>

    @POST("auth/refresh")
    suspend fun refresh(@Body body: Map<String, String>): Response<RefreshResponse>

    @POST("auth/sign-out")
    suspend fun signOut(): Response<OkResponse>

    @POST("auth/change-password")
    suspend fun changePassword(@Body body: Map<String, String>): Response<OkResponse>

    // ---- Profile / KYC ----
    @GET("profile/me")
    suspend fun me(): Response<MeResponse>

    @PATCH("profile/me")
    suspend fun updateProfile(@Body body: Map<String, String>): Response<OkResponse>

    @GET("profile/kyc/status")
    suspend fun kycStatus(): Response<KycStatusResponse>

    @Multipart
    @POST("profile/kyc/upload")
    suspend fun kycUpload(
        @Part("kind") kind: RequestBody,
        @Part file: MultipartBody.Part,
    ): Response<Map<String, String>>

    @POST("profile/kyc/submit")
    suspend fun kycSubmit(): Response<Map<String, String>>

    // ---- Activation ----
    @GET("activation/status")
    suspend fun activationStatus(): Response<ActivationStatusResponse>

    @POST("activation/pin")
    suspend fun setPin(@Body body: Map<String, String>): Response<OkResponse>

    @POST("activation/complete")
    suspend fun completeActivation(@Body body: Map<String, Any>): Response<OkResponse>

    // ---- Wallet ----
    @GET("wallet/summary")
    suspend fun walletSummary(): Response<WalletSummaryResponse>

    @GET("wallet/receive-info")
    suspend fun receiveInfo(): Response<ReceiveInfoResponse>

    // ---- Transfers ----
    @GET("transfers/resolve/{walletNumber}")
    suspend fun resolveRecipient(@Path("walletNumber") walletNumber: String): Response<RecipientResolveResponse>

    @POST("transfers/intent")
    suspend fun createIntent(@Body body: Map<String, Any>): Response<IntentResponse>

    @POST("transfers/confirm")
    suspend fun confirmTransfer(@Body body: Map<String, String>): Response<ConfirmResponse>

    @GET("transfers/{operationId}")
    suspend fun operation(@Path("operationId") operationId: String): Response<Map<String, Any>>

    // ---- Deposits ----
    @GET("deposits/channels")
    suspend fun depositChannels(): Response<ChannelsResponse>

    @POST("deposits")
    suspend fun createDeposit(@Body body: Map<String, Any>): Response<Map<String, Any>>

    @Multipart
    @POST("deposits/{id}/proof")
    suspend fun depositProof(
        @Path("id") id: String,
        @Part file: MultipartBody.Part,
    ): Response<Map<String, String>>

    @GET("deposits/mine")
    suspend fun myDeposits(): Response<DepositsResponse>

    // ---- Withdrawals ----
    @GET("withdrawals/channels")
    suspend fun withdrawalChannels(): Response<ChannelsResponse>

    @POST("withdrawals")
    suspend fun createWithdrawal(@Body body: Map<String, Any>): Response<Map<String, Any>>

    @POST("withdrawals/{id}/cancel")
    suspend fun cancelWithdrawal(@Path("id") id: String): Response<Map<String, String>>

    @GET("withdrawals/mine")
    suspend fun myWithdrawals(): Response<WithdrawalsResponse>

    // ---- Store ----
    @GET("store/catalog")
    suspend fun catalog(): Response<CatalogResponse>

    @POST("store/offers")
    suspend fun createOffer(@Body body: Map<String, Any>): Response<OfferResponse>

    @POST("store/orders")
    suspend fun payOrder(@Body body: Map<String, Any>): Response<OrderResponse>

    @GET("store/orders/mine")
    suspend fun myOrders(): Response<Map<String, Any>>

    // ---- Misc ----
    @GET("api/history")
    suspend fun history(@Query("limit") limit: Int = 30): Response<HistoryResponse>

    @GET("api/notifications")
    suspend fun notifications(): Response<NotificationsResponse>

    @POST("api/notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: String): Response<OkResponse>

    @POST("api/support/tickets")
    suspend fun createTicket(@Body body: Map<String, String>): Response<Map<String, String>>

    @GET("api/support/tickets")
    suspend fun myTickets(): Response<TicketsResponse>

    @GET("api/support/tickets/{id}/messages")
    suspend fun ticketMessages(@Path("id") id: String): Response<MessagesResponse>

    @POST("api/support/tickets/{id}/messages")
    suspend fun sendTicketMessage(@Path("id") id: String, @Body body: Map<String, String>): Response<OkResponse>
}

data class RefreshResponse(val session: SessionDto? = null)
