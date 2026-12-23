package com.waslayn.wallet.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferEngineTest {

    private val known = knownRecipientDigits()

    @Test
    fun `wallet numbers keep leading zeros and grouping`() {
        assertEquals("WLT-0110-2304-7788", TransferEngine.formatWalletNumber("011023047788"))
        assertEquals("WLT-7845-12", TransferEngine.formatWalletNumber("784512"))
        assertEquals("WLT-2026-0001-0042", TransferEngine.formatWalletNumber("202600010042"))
        assertTrue(TransferEngine.isValidWalletFormat("011023047788"))
        assertFalse(TransferEngine.isValidWalletFormat("01102304778"))
    }

    @Test
    fun `wallet format is three groups of four digits`() {
        assertTrue(TransferEngine.isValidWalletFormat("784512039917"))
        assertFalse(TransferEngine.isValidWalletFormat("78451203991755"))
        assertEquals(
            TransferEngine.ValidationReason.NumberTooLong,
            reasonOf(
                TransferEngine.validate(
                    "78451203991755", "1000", 100_000, knownRecipients = known,
                ),
            ),
        )
    }

    @Test
    fun `thousands separators are locale independent`() {
        assertEquals("100,000", TransferEngine.formatIqd(100_000))
        assertEquals("25,000", TransferEngine.formatIqd(25_000))
        assertEquals("1,234,567", TransferEngine.formatIqd(1_234_567))
        assertEquals("0", TransferEngine.formatIqd(0))
    }

    @Test
    fun `demo example 25000 from 100000 available is valid`() {
        val result = TransferEngine.validate(
            recipientDigits = "784512039917",
            amountDigits = "25000",
            available = 100_000,
            knownRecipients = known,
        )
        assertEquals(TransferEngine.Validation.Ok, result)
    }

    @Test
    fun `110000 exceeds available even though total is 120000`() {
        val result = TransferEngine.validate(
            recipientDigits = "784512039917",
            amountDigits = "110000",
            available = 100_000,
            knownRecipients = known,
        )
        assertTrue(result is TransferEngine.Validation.Invalid)
        assertEquals(
            TransferEngine.ValidationReason.ExceedsAvailable,
            (result as TransferEngine.Validation.Invalid).reason,
        )
    }

    @Test
    fun `reserved funds are never spendable`() {
        // available 100k + reserved 20k: 101k must fail, 100k must pass.
        assertTrue(
            TransferEngine.validate("784512039917", "101000", 100_000, knownRecipients = known)
                is TransferEngine.Validation.Invalid,
        )
        assertEquals(
            TransferEngine.Validation.Ok,
            TransferEngine.validate("784512039917", "100000", 100_000, knownRecipients = known),
        )
    }

    @Test
    fun `fee is added to the availability check`() {
        assertTrue(
            TransferEngine.validate(
                "784512039917", "99901", 100_000, fee = 100, knownRecipients = known,
            ) is TransferEngine.Validation.Invalid,
        )
        assertEquals(
            TransferEngine.Validation.Ok,
            TransferEngine.validate(
                "784512039917", "99900", 100_000, fee = 100, knownRecipients = known,
            ),
        )
    }

    @Test
    fun `zero empty overflow self and unknown are rejected`() {
        assertEquals(
            TransferEngine.ValidationReason.Zero,
            reasonOf(TransferEngine.validate("784512039917", "0", 100_000, knownRecipients = known)),
        )
        assertEquals(
            TransferEngine.ValidationReason.Empty,
            reasonOf(TransferEngine.validate("784512039917", "", 100_000, knownRecipients = known)),
        )
        assertEquals(
            TransferEngine.ValidationReason.Overflow,
            reasonOf(
                TransferEngine.validate(
                    "784512039917", "9999999999999999", 100_000, knownRecipients = known,
                ),
            ),
        )
        assertEquals(
            TransferEngine.ValidationReason.SelfTransfer,
            reasonOf(
                TransferEngine.validate(
                    TransferEngine.DEMO_WALLET_DIGITS, "1000", 100_000, knownRecipients = known,
                ),
            ),
        )
        assertEquals(
            TransferEngine.ValidationReason.UnknownRecipient,
            reasonOf(TransferEngine.validate("999988887777", "1000", 100_000, knownRecipients = known)),
        )
        assertEquals(
            TransferEngine.ValidationReason.InvalidNumber,
            reasonOf(TransferEngine.validate("1234", "1000", 100_000, knownRecipients = known)),
        )
    }

    @Test
    fun `amount parsing rejects overflow`() {
        assertEquals(25_000L, TransferEngine.parseAmount("25000"))
        assertNull(TransferEngine.parseAmount(""))
        assertNull(TransferEngine.parseAmount("1234567890123456"))
        assertNull(TransferEngine.parseAmount("12a"))
    }

    @Test
    fun `intent expires at exactly 120 seconds`() {
        assertTrue(TransferEngine.isIntentValid(0L, 119_999L))
        assertFalse(TransferEngine.isIntentValid(0L, 120_000L))
        assertEquals(1L, TransferEngine.remainingMillis(0L, 119_999L))
        assertEquals(0L, TransferEngine.remainingMillis(0L, 120_001L))
    }

    @Test
    fun `idempotency key is stable for the same intent`() {
        val a = TransferEngine.idempotencyKey("784512039917", 25_000L, "intent-1")
        val b = TransferEngine.idempotencyKey("784512039917", 25_000L, "intent-1")
        val c = TransferEngine.idempotencyKey("784512039917", 25_000L, "intent-2")
        assertEquals(a, b)
        assertTrue(a != c)
    }

    private fun reasonOf(result: TransferEngine.Validation): TransferEngine.ValidationReason {
        return (result as TransferEngine.Validation.Invalid).reason
    }
}
