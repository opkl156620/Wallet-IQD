package com.waslayn.wallet.data

/** JSON DTOs matching the Cloudflare Workers API. Gson, all fields nullable-safe. */

data class SessionDto(
    val access_token: String = "",
    val refresh_token: String = "",
    val expires_in: Long = 0,
    val token_type: String = "",
    val user: UserDto? = null,
)

data class UserDto(
    val id: String = "",
    val email: String = "",
    val aud: String = "",
)

data class AuthResponse(
    val user_id: String = "",
    val session: SessionDto? = null,
    val email_confirmation_required: Boolean = false,
)

data class ProfileDto(
    val id: String = "",
    val email: String = "",
    val full_name: String = "",
    val role: String = "customer",
    val status: String = "pending_kyc",
    val wallet_number: String? = null,
    val is_activated: Boolean = false,
)

data class WalletDto(
    val wallet_number: String = "",
    val available: Long = 0,
    val reserved: Long = 0,
    val total: Long = 0,
    val currency: String = "IQD",
    val profile_status: String = "pending_kyc",
)

data class MeResponse(
    val profile: ProfileDto? = null,
    val wallet: WalletDto? = null,
)

data class WalletSummaryResponse(val wallet: WalletDto? = null)

data class ReceiveInfoResponse(
    val wallet_number: String = "",
    val qr_payload: String = "",
)

data class RecipientResolveResponse(
    val found: Boolean = false,
    val wallet_number: String = "",
    val display_name: String = "",
    val short_name: String = "",
)

data class IntentResponse(
    val intent_id: String = "",
    val recipient_number: String = "",
    val amount: Long = 0,
    val fee: Long = 0,
    val total: Long = 0,
    val expected_available_after: Long = 0,
    val expires_at: String = "",
)

data class ConfirmResponse(
    val operation_id: String = "",
    val reference: String = "",
    val status: String = "",
    val duplicate: Boolean = false,
)

data class OperationDto(
    val id: String = "",
    val kind: String = "",
    val status: String = "",
    val amount: Long = 0,
    val fee: Long = 0,
    val reference: String = "",
    val created_at: String = "",
    val completed_at: String? = null,
)

data class HistoryResponse(val operations: List<OperationDto> = emptyList())

data class KycStatusResponse(val kyc: KycDto? = null)

data class KycDto(
    val id: String = "",
    val status: String = "pending",
    val submitted_at: String? = null,
    val reviewed_at: String? = null,
    val rejection_reason: String? = null,
    val created_at: String = "",
)

data class ActivationStatusResponse(
    val status: String = "",
    val has_wallet: Boolean = false,
    val is_activated: Boolean = false,
    val needs_activation: Boolean = false,
)

data class ChannelDto(
    val id: String = "",
    val code: String = "",
    val name_ar: String = "",
    val name_en: String = "",
    val kind: String = "",
    val is_enabled: Boolean = false,
    val instructions: String? = null,
)

data class ChannelsResponse(val channels: List<ChannelDto> = emptyList())

data class DepositDto(
    val id: String = "",
    val amount: Long = 0,
    val status: String = "",
    val reference: String? = null,
    val created_at: String = "",
    val reviewed_at: String? = null,
)

data class DepositsResponse(val deposits: List<DepositDto> = emptyList())

data class WithdrawalDto(
    val id: String = "",
    val amount: Long = 0,
    val fee: Long = 0,
    val status: String = "",
    val destination: String = "",
    val created_at: String = "",
)

data class WithdrawalsResponse(val withdrawals: List<WithdrawalDto> = emptyList())

data class ProductDto(
    val id: String = "",
    val title_ar: String = "",
    val title_en: String = "",
    val type: String = "code",
    val price: Long = 0,
    val currency: String = "IQD",
    val category: String? = null,
    val description_ar: String? = null,
    val description_en: String? = null,
    val is_active: Boolean = true,
)

data class CatalogResponse(val products: List<ProductDto> = emptyList())

data class OfferResponse(
    val offer_id: String = "",
    val total: Long = 0,
    val expires_at: String = "",
)

data class OrderResponse(
    val order_id: String = "",
    val operation_id: String = "",
    val status: String = "",
    val delivered: List<DeliveredCodeDto> = emptyList(),
)

data class DeliveredCodeDto(val code_id: String = "", val code: String = "")

data class NotificationDto(
    val id: String = "",
    val title_ar: String = "",
    val title_en: String = "",
    val body_ar: String = "",
    val body_en: String = "",
    val type: String = "general",
    val is_read: Boolean = false,
    val created_at: String = "",
)

data class NotificationsResponse(val notifications: List<NotificationDto> = emptyList())

data class TicketDto(
    val id: String = "",
    val title: String = "",
    val category: String = "",
    val status: String = "",
    val created_at: String = "",
    val updated_at: String = "",
)

data class TicketsResponse(val tickets: List<TicketDto> = emptyList())

data class TicketMessageDto(
    val id: String = "",
    val sender_id: String = "",
    val body: String = "",
    val created_at: String = "",
)

data class MessagesResponse(val messages: List<TicketMessageDto> = emptyList())

data class OkResponse(val ok: Boolean = false)
