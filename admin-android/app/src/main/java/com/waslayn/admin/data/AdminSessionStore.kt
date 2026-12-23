package com.waslayn.admin.data

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdminSessionStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("waslayn_admin_session", Context.MODE_PRIVATE)

    fun token(): String? = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotEmpty() }
    fun isLoggedIn(): Boolean = token() != null

    fun save(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_TOKEN = "admin_token"
    }
}
