package com.waslayn.wallet.data

import com.google.gson.GsonBuilder
import com.waslayn.wallet.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

class ApiException(val status: Int, message: String) : Exception(message)

@Singleton
class ApiClient @Inject constructor(
    @ApplicationContext private val context: android.content.Context,
    private val sessionStore: SessionStore,
) {
    private val gson = GsonBuilder().serializeNulls().create()
    private val plainClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val authInterceptor = Interceptor { chain ->
        val request = chain.request()
        val token = sessionStore.accessToken()
        val authed = if (!token.isNullOrBlank() && !request.url.encodedPath.contains("/auth/")) {
            request.newBuilder().header("Authorization", "Bearer $token").build()
        } else request
        val response = chain.proceed(authed)
        if (response.code == 401 && !request.url.encodedPath.contains("/auth/")) {
            response.close()
            val refreshed = tryRefresh()
            if (refreshed) {
                val retry = request.newBuilder()
                    .header("Authorization", "Bearer ${sessionStore.accessToken()}")
                    .build()
                return@Interceptor chain.proceed(retry)
            }
            sessionStore.clear()
        }
        response
    }

    val api: ApiService by lazy {
        require(BuildConfig.API_BASE_URL.isNotBlank()) {
            "API_BASE_URL is not configured — backend unavailable"
        }
        val base = if (BuildConfig.API_BASE_URL.endsWith("/")) {
            BuildConfig.API_BASE_URL
        } else {
            BuildConfig.API_BASE_URL + "/"
        }
        Retrofit.Builder()
            .baseUrl(base)
            .client(OkHttpClient.Builder()
                .addInterceptor(authInterceptor)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build())
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ApiService::class.java)
    }

    private fun tryRefresh(): Boolean {
        val refresh = sessionStore.refreshToken() ?: return false
        return try {
            val body = gson.toJson(mapOf("refresh_token" to refresh))
                .toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(BuildConfig.API_BASE_URL.trimEnd('/') + "/auth/refresh")
                .post(body)
                .build()
            plainClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return false
                val parsed = gson.fromJson(response.body?.string(), RefreshResponse::class.java)
                val session = parsed?.session ?: return false
                if (session.access_token.isBlank()) return false
                sessionStore.saveTokens(session.access_token, session.refresh_token.ifBlank { refresh })
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun <T> call(block: suspend () -> retrofit2.Response<T>): Result<T> {
        return try {
            val response = block()
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) Result.success(body)
                else Result.failure(ApiException(response.code(), "Empty response"))
            } else {
                val message = response.errorBody()?.string()
                    ?.let { runCatching { gson.fromJson(it, ApiErrorBody::class.java) }.getOrNull()?.error?.message }
                    ?: "Request failed (${response.code()})"
                Result.failure(ApiException(response.code(), message))
            }
        } catch (e: IllegalStateException) {
            Result.failure(ApiException(0, e.message ?: "Backend not configured"))
        } catch (e: Exception) {
            Result.failure(ApiException(0, e.message ?: "Network error"))
        }
    }
}

data class ApiErrorBody(val error: ApiErrorDetail? = null)
data class ApiErrorDetail(val code: String = "", val message: String = "")
