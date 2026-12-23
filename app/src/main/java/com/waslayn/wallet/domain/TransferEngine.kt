package com.waslayn.wallet.domain

/**
 * Pure, Android-free money rules for the Phase 1 simulation.
 * All values are whole Iraqi dinars. Reserved funds are never spendable.
 * Fee is zero in Phase 1 but is always carried explicitly so validation
 * uses available vs (amount + fee), never the total.
 */
object TransferEngine {

    const val INTENT_TTL_MS: Long = 120_000L
    const val DEMO_WALLET_NUMBER = "WLT-2026-0001-0042"
    const val DEMO_WALLET_DIGITS = "202600010042"
    const val INITIAL_AVAILABLE: Long = 100_000L
    const val INITIAL_RESERVED: Long = 20_000L
    const val DEMO_FEE: Long = 0L

    /** Keeps only ASCII digits; leading zeros are preserved for wallet ids. */
    fun digitsOnly(raw: String): String = raw.filter { it in '0'..'9' }

    /** Formats up to 16 digits as WLT-XXXX-XXXX-XXXX (partial groups allowed while typing). */
    fun formatWalletNumber(raw: String): String {
        val digits = digitsOnly(raw).take(16)
        if (digits.isEmpty()) return ""
        val groups = digits.chunked(4).joinToString("-")
        return "WLT-$groups"
    }

    fun isValidWalletFormat(digits: String): Boolean =
        digits.length == 16 && digits.all { it in '0'..'9' }

    /** Parses amount digits only. Returns null for empty / non-integer / overflow. */
    fun parseAmount(digits: String): Long? {
        if (digits.isEmpty()) return null
        if (digits.length > 15) return null // safely below Long.MAX_VALUE
        return digits.toLongOrNull()
    }

    /** Locale-independent thousands grouping, e.g. 1234567 -> "1,234,567". */
    fun formatIqd(amount: Long): String {
        val negative = amount < 0
        var digits = kotlin.math.abs(amount).toString()
        val sb = StringBuilder()
        while (digits.length > 3) {
            sb.insert(0, ",")
            sb.insert(0, digits.substring(digits.length - 3))
            digits = digits.substring(0, digits.length - 3)
        }
        sb.insert(0, digits)
        return if (negative) "-$sb" else sb.toString()
    }

    sealed interface Validation {
        data object Ok : Validation
        data class Invalid(val reason: ValidationReason) : Validation
    }

    enum class ValidationReason {
        Empty,
        Zero,
        NonInteger,
        Overflow,
        ExceedsAvailable,
        SelfTransfer,
        UnknownRecipient,
        InvalidNumber,
        NumberTooLong,
        Expired,
    }

    /**
     * Validates a transfer against the demo directory and the available balance.
     * @param fee explicit fee (0 in Phase 1); availability is checked against amount + fee.
     */
    fun validate(
        recipientDigits: String,
        amountDigits: String,
        available: Long,
        fee: Long = DEMO_FEE,
        knownRecipients: Set<String>,
    ): Validation {
        if (recipientDigits.isEmpty()) return Validation.Invalid(ValidationReason.Empty)
        if (recipientDigits.length > 16) return Validation.Invalid(ValidationReason.NumberTooLong)
        if (!isValidWalletFormat(recipientDigits)) {
            return Validation.Invalid(ValidationReason.InvalidNumber)
        }
        if (recipientDigits == DEMO_WALLET_DIGITS) {
            return Validation.Invalid(ValidationReason.SelfTransfer)
        }
        if (recipientDigits !in knownRecipients) {
            return Validation.Invalid(ValidationReason.UnknownRecipient)
        }
        if (amountDigits.isEmpty()) return Validation.Invalid(ValidationReason.Empty)
        if (amountDigits.length > 15) return Validation.Invalid(ValidationReason.Overflow)
        val amount = amountDigits.toLongOrNull()
            ?: return Validation.Invalid(ValidationReason.NonInteger)
        if (amount <= 0L) return Validation.Invalid(ValidationReason.Zero)
        if (amount + fee > available) return Validation.Invalid(ValidationReason.ExceedsAvailable)
        return Validation.Ok
    }

    fun isIntentValid(createdAtMillis: Long, nowMillis: Long): Boolean =
        nowMillis - createdAtMillis < INTENT_TTL_MS

    fun remainingMillis(createdAtMillis: Long, nowMillis: Long): Long =
        (createdAtMillis + INTENT_TTL_MS - nowMillis).coerceAtLeast(0L)

    /** Idempotency key: one intent = one execution, however many taps / restarts. */
    fun idempotencyKey(recipientDigits: String, amount: Long, intentId: String): String =
        "demo:$recipientDigits:$amount:$intentId"
}
