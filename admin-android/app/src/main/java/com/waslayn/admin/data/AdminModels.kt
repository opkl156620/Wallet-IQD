package com.waslayn.admin.data

data class AdminLoginResponse(
    val access_token: String = "",
    val expires_in: Long = 0,
    val mfa_enrolled: Boolean = false,
    val user: AdminUserDto? = null,
)

data class AdminUserDto(
    val id: String = "",
    val email: String = "",
    val role: String = "",
)

data class MeResponse(
    val user: AdminUserDto? = null,
    val mfa_enrolled: Boolean = false,
)

data class EnrollResponse(
    val secret: String = "",
    val otpauth_uri: String = "",
)

data class DashboardResponse(
    val financial_enabled: Boolean = false,
    val wallets: WalletsSummaryDto? = null,
    val queues: QueuesDto? = null,
    val completed_operations: Int = 0,
    val ledger_balanced: Boolean = false,
    val ledger_debits: Long = 0,
    val ledger_credits: Long = 0,
)

data class WalletsSummaryDto(
    val count: Int = 0,
    val total_available: Long = 0,
    val total_reserved: Long = 0,
)

data class QueuesDto(
    val pending_kyc: Int = 0,
    val pending_deposits: Int = 0,
    val pending_withdrawals: Int = 0,
)

data class KycRequestDto(
    val id: String = "",
    val user_id: String = "",
    val status: String = "",
    val submitted_at: String? = null,
    val created_at: String = "",
    val profiles: ProfileMiniDto? = null,
)

data class ProfileMiniDto(val email: String = "", val full_name: String = "")

data class DepositDto(
    val id: String = "",
    val user_id: String = "",
    val amount: Long = 0,
    val status: String = "",
    val reference: String? = null,
    val created_at: String = "",
    val profiles: ProfileMiniDto? = null,
)

data class WithdrawalDto(
    val id: String = "",
    val user_id: String = "",
    val amount: Long = 0,
    val fee: Long = 0,
    val destination: String = "",
    val status: String = "",
    val created_at: String = "",
    val profiles: ProfileMiniDto? = null,
)

data class UserDto(
    val id: String = "",
    val email: String = "",
    val full_name: String = "",
    val role: String = "",
    val status: String = "",
    val wallet_number: String? = null,
    val is_activated: Boolean = false,
    val created_at: String = "",
)

data class ProductDto(
    val id: String = "",
    val title_ar: String = "",
    val title_en: String = "",
    val type: String = "code",
    val price: Long = 0,
    val is_active: Boolean = true,
    val max_per_order: Int? = null,
)

data class FeeDto(
    val id: String = "",
    val service: String = "",
    val kind: String = "",
    val fixed_amount: Long? = null,
    val percent: Double? = null,
    val is_active: Boolean = true,
)

data class ChannelDto(
    val id: String = "",
    val code: String = "",
    val name_ar: String = "",
    val name_en: String = "",
    val kind: String = "",
    val is_enabled: Boolean = false,
)

data class TicketDto(
    val id: String = "",
    val user_id: String = "",
    val title: String = "",
    val category: String = "",
    val status: String = "",
    val created_at: String = "",
    val updated_at: String = "",
)

data class AuditDto(
    val id: String = "",
    val actor_id: String? = null,
    val action: String = "",
    val target_type: String? = null,
    val target_id: String? = null,
    val created_at: String = "",
)

data class OkResponse(val ok: Boolean = false)
