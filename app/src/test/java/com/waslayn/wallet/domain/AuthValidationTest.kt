package com.waslayn.wallet.domain

import com.waslayn.wallet.viewmodel.AuthViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {

    @Test
    fun `test emails must end with example invalid`() {
        assertTrue(AuthViewModel.isTestEmail("demo@example.invalid"))
        assertTrue(AuthViewModel.isTestEmail("TEST@Example.INVALID"))
        assertFalse(AuthViewModel.isTestEmail("demo@gmail.com"))
        assertFalse(AuthViewModel.isTestEmail("@example.invalid"))
        assertFalse(AuthViewModel.isTestEmail("demo@example.invalidx"))
        assertFalse(AuthViewModel.isTestEmail(""))
    }
}
