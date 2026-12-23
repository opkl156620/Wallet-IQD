package com.waslayn.wallet.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletFormatTest {

    @Test
    fun `formatIqd groups thousands`() {
        assertEquals("100,000", WalletFormat.formatIqd(100_000))
        assertEquals("1,234,567", WalletFormat.formatIqd(1_234_567))
        assertEquals("0", WalletFormat.formatIqd(0))
    }

    @Test
    fun `wallet format is three groups of four digits`() {
        assertEquals("WLT-0110-2304-7788", WalletFormat.formatWalletNumber("011023047788"))
        assertTrue(WalletFormat.isValidWalletFormat("011023047788"))
        assertFalse(WalletFormat.isValidWalletFormat("01102304778"))
        assertFalse(WalletFormat.isValidWalletFormat("0110230477881"))
    }

    @Test
    fun `intent expires at 120 seconds`() {
        val created = 1_000_000L
        assertTrue(WalletFormat.isIntentValid(created, created + 119_999))
        assertFalse(WalletFormat.isIntentValid(created, created + 120_000))
    }

    @Test
    fun `email validation`() {
        assertTrue(WalletFormat.isValidEmail("user@example.com"))
        assertFalse(WalletFormat.isValidEmail("not-an-email"))
        assertFalse(WalletFormat.isValidEmail("a@b"))
    }
}
