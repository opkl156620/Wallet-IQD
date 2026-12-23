package com.waslayn.admin.data

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdminRepository @Inject constructor(
    private val client: AdminApiClient,
    private val sessionStore: AdminSessionStore,
) {
    private val api get() = client.api

    suspend fun login(email: String, password: String, totpCode: String?): Result<AdminLoginResponse> =
        client.call {
            api.login(
                buildMap {
                    put("email", email)
                    put("password", password)
                    if (!totpCode.isNullOrBlank()) put("totp_code", totpCode)
                },
            )
        }

    fun saveToken(token: String) = sessionStore.save(token)
    fun clearToken() = sessionStore.clear()

    suspend fun enroll(): Result<EnrollResponse> = client.call { api.enroll() }
    suspend fun enrollConfirm(code: String): Result<OkResponse> =
        client.call { api.enrollConfirm(mapOf("code" to code)) }
    suspend fun me(): Result<MeResponse> = client.call { api.me() }
    suspend fun logout(): Result<OkResponse> = client.call { api.logout() }

    suspend fun dashboard(): Result<DashboardResponse> = client.call { api.dashboard() }
    suspend fun reconciliation(): Result<ReconciliationResponse> = client.call { api.reconciliation() }

    suspend fun kycQueue(): Result<KycQueueResponse> = client.call { api.kycQueue() }
    suspend fun kycApprove(id: String): Result<OkResponse> = client.call { api.kycApprove(id) }
    suspend fun kycReject(id: String, reason: String): Result<OkResponse> =
        client.call { api.kycReject(id, mapOf("reason" to reason)) }
    suspend fun kycCorrection(id: String, reason: String): Result<OkResponse> =
        client.call { api.kycCorrection(id, mapOf("reason" to reason)) }

    suspend fun depositsQueue(): Result<DepositsQueueResponse> = client.call { api.depositsQueue() }
    suspend fun depositApprove(id: String): Result<OkResponse> = client.call { api.depositApprove(id) }
    suspend fun depositReject(id: String, reason: String): Result<OkResponse> =
        client.call { api.depositReject(id, mapOf("reason" to reason)) }

    suspend fun withdrawalsQueue(): Result<WithdrawalsQueueResponse> = client.call { api.withdrawalsQueue() }
    suspend fun startPayout(id: String): Result<OkResponse> = client.call { api.startPayout(id) }
    suspend fun settle(id: String, outcome: String): Result<OkResponse> =
        client.call { api.settle(id, mapOf("outcome" to outcome)) }

    suspend fun users(): Result<UsersResponse> = client.call { api.users() }
    suspend fun updateUser(id: String, patch: Map<String, Any>): Result<OkResponse> =
        client.call { api.updateUser(id, patch) }
    suspend fun verifyUserEmail(id: String): Result<OkResponse> = client.call { api.verifyUserEmail(id) }

    suspend fun products(): Result<ProductsResponse> = client.call { api.products() }
    suspend fun createProduct(body: Map<String, Any>): Result<Map<String, Any>> = client.call { api.createProduct(body) }
    suspend fun updateProduct(id: String, patch: Map<String, Any>): Result<OkResponse> =
        client.call { api.updateProduct(id, patch) }

    suspend fun channels(): Result<ChannelsResponse> = client.call { api.channels() }
    suspend fun updateChannel(id: String, patch: Map<String, Any>): Result<OkResponse> =
        client.call { api.updateChannel(id, patch) }

    suspend fun fees(): Result<FeesResponse> = client.call { api.fees() }
    suspend fun createFee(body: Map<String, Any>): Result<Map<String, Any>> = client.call { api.createFee(body) }

    suspend fun tickets(): Result<TicketsResponse> = client.call { api.tickets() }
    suspend fun replyTicket(id: String, message: String): Result<OkResponse> =
        client.call { api.replyTicket(id, mapOf("message" to message)) }

    suspend fun audit(): Result<AuditResponse> = client.call { api.audit() }
}
