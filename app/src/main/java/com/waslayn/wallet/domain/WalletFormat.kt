package com.waslayn.wallet.domain

/**
 * Pure, Android-free formatting and validation helpers.
 * All money values are whole Iraqi dinars (integer). Wallet numbers are
 * 12 digits, shown as WLT-XXXX-XXXX-XXXX; leading zeros are preserved.
 */
object WalletFormat {

    const val INTENT_TTL_MS: Long = 120_000L

    /** Keeps only ASCII digits; leading zeros are preserved. */
    fun digitsOnly(raw: String): String = raw.filter { it in '0'..'9' }

    /** Formats up to 12 digits as WLT-XXXX-XXXX-XXXX (partial groups allowed). */
    fun formatWalletNumber(raw: String): String {
        val digits = digitsOnly(raw).take(12)
        if (digits.isEmpty()) return ""
        return "WLT-" + digits.chunked(4).joinToString("-")
    }

    fun isValidWalletFormat(digits: String): Boolean =
        digits.length == 12 && digits.all { it in '0'..'9' }

    /** Parses amount digits only. Returns null for empty / overflow. */
    fun parseAmount(digits: String): Long? {
        if (digits.isEmpty()) return null
        if (digits.length > 15) return null
        return digits.toLongOrNull()
    }

    /** Locale-independent thousands grouping, e.g. 1234567 -> "1,234,567". */
    fun formatIqd(amount: Long): String {
        val negative = amount < 0
        var digits = kotlin.math.abs(amount).toString()
        var grouped = ""
        while (digits.length > 3) {
            grouped = "," + digits.substring(digits.length - 3) + grouped
            digits = digits.substring(0, digits.length - 3)
        }
        grouped = digits + grouped
        return if (negative) "-$grouped" else grouped
    }

    fun isIntentValid(createdAtMillis: Long, nowMillis: Long): Boolean =
        nowMillis - createdAtMillis < INTENT_TTL_MS

    fun remainingMillis(createdAtMillis: Long, nowMillis: Long): Long =
        (createdAtMillis + INTENT_TTL_MS - nowMillis).coerceAtLeast(0L)

    /** Locale-independent email check (mirrors the server-side rule). */
    fun isValidEmail(email: String): Boolean {
        val e = email.trim()
        if (e.isEmpty() || e.length > 254) return false
        val at = e.lastIndexOf('@')
        if (at <= 0 || at == e.length - 1) return false
        val domain = e.substring(at + 1)
        return domain.contains('.') && !domain.startsWith('.') && !domain.endsWith('.')
    }

    fun isValidPin(pin: String): Boolean = pin.length == 6 && pin.all { it in '0'..'9' }
}
