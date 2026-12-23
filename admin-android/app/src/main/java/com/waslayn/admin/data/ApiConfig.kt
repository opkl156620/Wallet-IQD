package com.waslayn.admin.data

import java.net.URI

/**
 * Validates BuildConfig.API_BASE_URL before any network use.
 *
 * Fail-safe: a missing, malformed, or non-HTTPS base URL throws
 * [IllegalStateException], which AdminApiClient.call converts into a
 * user-visible "backend unavailable" error. HTTP is allowed only for
 * local emulator/development hosts. The returned base always ends with "/"
 * so Retrofit accepts it.
 */
object ApiConfig {
    fun normalize(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            throw IllegalStateException("API_BASE_URL is not configured — backend unavailable")
        }
        val uri = runCatching { URI(trimmed) }.getOrNull()
            ?: throw IllegalStateException("API_BASE_URL is not a valid URL — backend unavailable")
        if ((uri.scheme != "https" && uri.scheme != "http") || uri.host.isNullOrBlank()) {
            throw IllegalStateException("API_BASE_URL must be an absolute http(s) URL — backend unavailable")
        }
        val isLocalHost = uri.host == "localhost" || uri.host == "10.0.2.2" || uri.host == "127.0.0.1"
        if (uri.scheme == "http" && !isLocalHost) {
            throw IllegalStateException("API_BASE_URL must use https (workers.dev) — backend unavailable")
        }
        return "$trimmed/"
    }
}
