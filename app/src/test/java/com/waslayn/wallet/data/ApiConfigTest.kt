package com.waslayn.wallet.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ApiConfigTest {
    @Test fun normalizesHttpsWithAndWithoutTrailingSlash() {
        assertEquals("https://waslayn-api.example.workers.dev/", ApiConfig.normalize("https://waslayn-api.example.workers.dev"))
        assertEquals("https://waslayn-api.example.workers.dev/", ApiConfig.normalize("https://waslayn-api.example.workers.dev/"))
        assertEquals("https://waslayn-api.example.workers.dev/", ApiConfig.normalize("  https://waslayn-api.example.workers.dev  "))
    }

    @Test fun rejectsEmptyOrMalformed() {
        assertThrows(IllegalStateException::class.java) { ApiConfig.normalize("") }
        assertThrows(IllegalStateException::class.java) { ApiConfig.normalize("   ") }
        assertThrows(IllegalStateException::class.java) { ApiConfig.normalize("not-a-url") }
        assertThrows(IllegalStateException::class.java) { ApiConfig.normalize("ftp://example.com/") }
    }

    @Test fun rejectsPlainHttpExceptLocalHosts() {
        assertThrows(IllegalStateException::class.java) { ApiConfig.normalize("http://waslayn-api.example.workers.dev") }
        assertEquals("http://10.0.2.2:8788/", ApiConfig.normalize("http://10.0.2.2:8788"))
        assertEquals("http://localhost:8788/", ApiConfig.normalize("http://localhost:8788"))
    }
}
