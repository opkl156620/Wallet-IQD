package com.waslayn.wallet.domain

data class DemoRecipient(
    val walletDigits: String,
    val nameAr: String,
    val nameEn: String,
    val shortNameAr: String,
    val shortNameEn: String,
) {
    fun displayName(language: String): String = if (language == "ar") nameAr else nameEn
    fun shortName(language: String): String = if (language == "ar") shortNameAr else shortNameEn
    val walletNumber: String
        get() = TransferEngine.formatWalletNumber(walletDigits)
}

val DEMO_RECIPIENTS: List<DemoRecipient> = listOf(
    DemoRecipient(
        walletDigits = "784512039917",
        nameAr = "مريم أحمد",
        nameEn = "Mariam Ahmed",
        shortNameAr = "مريم أ.",
        shortNameEn = "Mariam A.",
    ),
    DemoRecipient(
        walletDigits = "011023047788",
        nameAr = "أحمد علي",
        nameEn = "Ahmed Ali",
        shortNameAr = "أحمد ع.",
        shortNameEn = "Ahmed A.",
    ),
)

fun knownRecipientDigits(): Set<String> = DEMO_RECIPIENTS.map { it.walletDigits }.toSet()

fun findRecipient(digits: String): DemoRecipient? =
    DEMO_RECIPIENTS.firstOrNull { it.walletDigits == digits }

enum class TransferIntentStatus { CREATED, EXECUTING, COMPLETED, FAILED }

data class TransferIntent(
    val id: String,
    val recipientDigits: String,
    val amount: Long,
    val fee: Long,
    val createdAtMillis: Long,
    val idempotencyKey: String,
    val reference: String,
    val status: TransferIntentStatus = TransferIntentStatus.CREATED,
)

data class SimTransaction(
    val id: String,
    val recipientDigits: String,
    val amount: Long,
    val fee: Long,
    val reference: String,
    val createdAtMillis: Long,
)

data class TransferResult(
    val success: Boolean,
    val reference: String?,
    val recipientDigits: String,
    val amount: Long,
    val fee: Long,
    val reason: TransferEngine.ValidationReason?,
    val createdAtMillis: Long,
    val idempotencyKey: String = "",
)

data class SimState(
    val available: Long = TransferEngine.INITIAL_AVAILABLE,
    val reserved: Long = TransferEngine.INITIAL_RESERVED,
    val transactions: List<SimTransaction> = emptyList(),
    val pendingIntent: TransferIntent? = null,
    val lastResult: TransferResult? = null,
) {
    val total: Long get() = available + reserved
}
