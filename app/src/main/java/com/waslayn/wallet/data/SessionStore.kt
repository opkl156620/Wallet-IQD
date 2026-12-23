package com.waslayn.wallet.data

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Local session tokens only. Passwords / PINs are never persisted. */
@Singleton
class SessionStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("waslayn_session", Context.MODE_PRIVATE)

    fun accessToken(): String? = prefs.getString(KEY_ACCESS, null)?.takeIf { it.isNotEmpty() }
    fun refreshToken(): String? = prefs.getString(KEY_REFRESH, null)?.takeIf { it.isNotEmpty() }
    fun userId(): String? = prefs.getString(KEY_USER, null)?.takeIf { it.isNotEmpty() }

    fun isLoggedIn(): Boolean = accessToken() != null && refreshToken() != null

    fun save(accessToken: String, refreshToken: String, userId: String?) {
        prefs.edit()
            .putString(KEY_ACCESS, accessToken)
            .putString(KEY_REFRESH, refreshToken)
            .putString(KEY_USER, userId)
            .apply()
    }

    fun saveTokens(accessToken: String, refreshToken: String) {
        prefs.edit()
            .putString(KEY_ACCESS, accessToken)
            .putString(KEY_REFRESH, refreshToken)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_ACCESS = "access_token"
        private const val KEY_REFRESH = "refresh_token"
        private const val KEY_USER = "user_id"
    }
}
