package com.waslayn.wallet.data

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apiClient: ApiClient,
    private val sessionStore: SessionStore,
) {
    private val api get() = apiClient.api

    suspend fun signUp(email: String, password: String, fullName: String): Result<AuthResponse> =
        apiClient.call { api.signUp(mapOf("email" to email, "password" to password, "full_name" to fullName)) }

    suspend fun signIn(email: String, password: String): Result<AuthResponse> =
        apiClient.call { api.signIn(mapOf("email" to email, "password" to password)) }

    fun saveSession(response: AuthResponse) {
        val session = response.session ?: return
        sessionStore.save(session.access_token, session.refresh_token, response.user_id.ifBlank { session.user?.id })
    }

    suspend fun signOut() {
        runCatching { apiClient.call { api.signOut() } }
        sessionStore.clear()
    }

    suspend fun changePassword(password: String): Result<OkResponse> =
        apiClient.call { api.changePassword(mapOf("password" to password)) }

    suspend fun me(): Result<MeResponse> = apiClient.call { api.me() }

    suspend fun updateProfile(fullName: String): Result<OkResponse> =
        apiClient.call { api.updateProfile(mapOf("full_name" to fullName)) }

    suspend fun kycStatus(): Result<KycStatusResponse> = apiClient.call { api.kycStatus() }

    suspend fun uploadKyc(kind: String, uri: Uri): Result<Map<String, String>> {
        val part = filePart(uri, "file")
        val kindPart = kind.toRequestBody("text/plain".toMediaTypeOrNull())
        return apiClient.call { api.kycUpload(kindPart, part) }
    }

    suspend fun submitKyc(): Result<Map<String, String>> = apiClient.call { api.kycSubmit() }

    suspend fun activationStatus(): Result<ActivationStatusResponse> =
        apiClient.call { api.activationStatus() }

    suspend fun setPin(pin: String): Result<OkResponse> =
        apiClient.call { api.setPin(mapOf("pin" to pin)) }

    suspend fun completeActivation(deviceId: String, biometricEnabled: Boolean): Result<OkResponse> =
        apiClient.call {
            api.completeActivation(
                mapOf("device_id" to deviceId, "biometric_enabled" to biometricEnabled),
            )
        }

    suspend fun walletSummary(): Result<WalletSummaryResponse> =
        apiClient.call { api.walletSummary() }

    suspend fun receiveInfo(): Result<ReceiveInfoResponse> =
        apiClient.call { api.receiveInfo() }

    suspend fun resolveRecipient(walletNumber: String): Result<RecipientResolveResponse> =
        apiClient.call { api.resolveRecipient(walletNumber) }

    suspend fun createIntent(recipientDigits: String, amount: Long): Result<IntentResponse> =
        apiClient.call {
            api.createIntent(mapOf("recipient" to recipientDigits, "amount" to amount))
        }

    suspend fun confirmTransfer(intentId: String, pin: String): Result<ConfirmResponse> =
        apiClient.call {
            api.confirmTransfer(
                mapOf(
                    "intent_id" to intentId,
                    "pin" to pin,
                    "idempotency_key" to "android:$intentId:${UUID.randomUUID()}",
                ),
            )
        }

    suspend fun history(limit: Int = 30): Result<HistoryResponse> =
        apiClient.call { api.history(limit) }

    suspend fun depositChannels(): Result<ChannelsResponse> =
        apiClient.call { api.depositChannels() }

    suspend fun createDeposit(channelId: String, amount: Long, reference: String?): Result<Map<String, Any>> =
        apiClient.call {
            api.createDeposit(
                mapOf(
                    "channel_id" to channelId,
                    "amount" to amount,
                    "reference" to (reference ?: ""),
                ),
            )
        }

    suspend fun uploadDepositProof(depositId: String, uri: Uri): Result<Map<String, String>> =
        apiClient.call { api.depositProof(depositId, filePart(uri, "file")) }

    suspend fun myDeposits(): Result<DepositsResponse> = apiClient.call { api.myDeposits() }

    suspend fun withdrawalChannels(): Result<ChannelsResponse> =
        apiClient.call { api.withdrawalChannels() }

    suspend fun createWithdrawal(
        channelId: String, destination: String, amount: Long, pin: String,
    ): Result<Map<String, Any>> =
        apiClient.call {
            api.createWithdrawal(
                mapOf(
                    "channel_id" to channelId,
                    "destination" to destination,
                    "amount" to amount,
                    "pin" to pin,
                    "idempotency_key" to "android:withdrawal:${UUID.randomUUID()}",
                ),
            )
        }

    suspend fun cancelWithdrawal(id: String): Result<Map<String, String>> =
        apiClient.call { api.cancelWithdrawal(id) }

    suspend fun myWithdrawals(): Result<WithdrawalsResponse> =
        apiClient.call { api.myWithdrawals() }

    suspend fun catalog(): Result<CatalogResponse> = apiClient.call { api.catalog() }

    suspend fun createOffer(productId: String, quantity: Int): Result<OfferResponse> =
        apiClient.call { api.createOffer(mapOf("product_id" to productId, "quantity" to quantity)) }

    suspend fun payOrder(offerId: String, pin: String): Result<OrderResponse> =
        apiClient.call {
            api.payOrder(
                mapOf(
                    "offer_id" to offerId,
                    "pin" to pin,
                    "idempotency_key" to "android:order:${UUID.randomUUID()}",
                ),
            )
        }

    suspend fun notifications(): Result<NotificationsResponse> =
        apiClient.call { api.notifications() }

    suspend fun markNotificationRead(id: String): Result<OkResponse> =
        apiClient.call { api.markNotificationRead(id) }

    suspend fun createTicket(title: String, category: String, message: String): Result<Map<String, String>> =
        apiClient.call {
            api.createTicket(mapOf("title" to title, "category" to category, "message" to message))
        }

    suspend fun myTickets(): Result<TicketsResponse> = apiClient.call { api.myTickets() }

    suspend fun ticketMessages(id: String): Result<MessagesResponse> =
        apiClient.call { api.ticketMessages(id) }

    suspend fun sendTicketMessage(id: String, message: String): Result<OkResponse> =
        apiClient.call { api.sendTicketMessage(id, mapOf("message" to message)) }

    private fun filePart(uri: Uri, name: String): MultipartBody.Part {
        val resolver = context.contentResolver
        val file = resolver.openInputStream(uri) ?: throw IllegalStateException("Cannot open file")
        val bytes = file.use { it.readBytes() }
        val mime = resolver.getType(uri) ?: "image/jpeg"
        val body = bytes.asRequestBody(mime.toMediaTypeOrNull())
        return MultipartBody.Part.createFormData(name, "upload", body)
    }
}
