package com.waslayn.admin.data

import com.google.gson.GsonBuilder
import com.waslayn.admin.BuildConfig
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

class AdminApiException(val status: Int, message: String) : Exception(message)

@Singleton
class AdminApiClient @Inject constructor(
    private val sessionStore: AdminSessionStore,
) {
    private val gson = GsonBuilder().serializeNulls().create()

    val api: AdminApiService by lazy {
        require(BuildConfig.API_BASE_URL.isNotBlank()) {
            "API_BASE_URL is not configured"
        }
        val base = if (BuildConfig.API_BASE_URL.endsWith("/")) BuildConfig.API_BASE_URL else BuildConfig.API_BASE_URL + "/"
        Retrofit.Builder()
            .baseUrl(base)
            .client(
                OkHttpClient.Builder()
                    .addInterceptor { chain ->
                        val token = sessionStore.token()
                        val request = if (!token.isNullOrBlank()) {
                            chain.request().newBuilder().header("Authorization", "Bearer $token").build()
                        } else chain.request()
                        chain.proceed(request)
                    }
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .build(),
            )
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(AdminApiService::class.java)
    }

    suspend fun <T> call(block: suspend () -> retrofit2.Response<T>): Result<T> {
        return try {
            val response = block()
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) Result.success(body)
                else Result.failure(AdminApiException(response.code(), "Empty response"))
            } else {
                val message = response.errorBody()?.string()
                    ?.let { runCatching { gson.fromJson(it, ApiErrorBody::class.java) }.getOrNull()?.error?.message }
                    ?: "Request failed (${response.code()})"
                Result.failure(AdminApiException(response.code(), message))
            }
        } catch (e: IllegalStateException) {
            Result.failure(AdminApiException(0, e.message ?: "Backend not configured"))
        } catch (e: Exception) {
            Result.failure(AdminApiException(0, e.message ?: "Network error"))
        }
    }
}

data class ApiErrorBody(val error: ApiErrorDetail? = null)
data class ApiErrorDetail(val code: String = "", val message: String = "")
