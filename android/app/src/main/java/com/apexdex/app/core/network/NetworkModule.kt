package com.apexdex.app.core.network

import android.os.Build
import com.apexdex.app.core.datastore.SessionAndPreferencesManager
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {
    private const val EMULATOR_GATEWAY_ORIGIN = "http://10.0.2.2:8080"
    private const val DEVICE_GATEWAY_ORIGIN = "http://localhost:8080"

    private fun isEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty()
        val model = Build.MODEL.orEmpty()
        val hardware = Build.HARDWARE.orEmpty()
        val product = Build.PRODUCT.orEmpty()
        return fingerprint.contains("generic", ignoreCase = true) ||
            fingerprint.contains("emulator", ignoreCase = true) ||
            model.contains("Emulator", ignoreCase = true) ||
            model.contains("Android SDK built for x86", ignoreCase = true) ||
            hardware.contains("ranchu", ignoreCase = true) ||
            hardware.contains("goldfish", ignoreCase = true) ||
            product.contains("sdk_gphone", ignoreCase = true)
    }

    val GATEWAY_ORIGIN: String
        get() = if (isEmulator()) EMULATOR_GATEWAY_ORIGIN else DEVICE_GATEWAY_ORIGIN

    val API_BASE_URL: String
        get() = "$GATEWAY_ORIGIN/api/"

    val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    fun resolveMediaUrl(rawPath: String?): String? {
        if (rawPath.isNullOrBlank()) return null
        val origin = GATEWAY_ORIGIN
        return when {
            rawPath.startsWith(EMULATOR_GATEWAY_ORIGIN) ->
                rawPath.replaceFirst(EMULATOR_GATEWAY_ORIGIN, origin)
            rawPath.startsWith(DEVICE_GATEWAY_ORIGIN) ->
                rawPath.replaceFirst(DEVICE_GATEWAY_ORIGIN, origin)
            rawPath.startsWith("http://127.0.0.1:8080") ->
                rawPath.replaceFirst("http://127.0.0.1:8080", origin)
            rawPath.startsWith("http://") || rawPath.startsWith("https://") -> rawPath
            rawPath.startsWith("/") -> "$origin$rawPath"
            else -> "$origin/$rawPath"
        }
    }

    fun createApiService(sessionManager: SessionAndPreferencesManager): ApexDexApiService {
        val authInterceptor = Interceptor { chain ->
            val token = runBlocking { sessionManager.getAccessToken() }
            val original = chain.request()
            val request = if (!token.isNullOrBlank() && original.header("Authorization") == null) {
                original.newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            } else {
                original
            }
            chain.proceed(request)
        }

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        // Short timeouts aligned with Gateway graceful degradation policy,
        // with extended read/write window exclusively for Gemini vision (/contents/identify).
        val aiTimeoutInterceptor = Interceptor { chain ->
            val request = chain.request()
            if (request.url.encodedPath.endsWith("/contents/identify")) {
                chain
                    .withReadTimeout(20, TimeUnit.SECONDS)
                    .withWriteTimeout(15, TimeUnit.SECONDS)
                    .proceed(request)
            } else {
                chain.proceed(request)
            }
        }

        val client = OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(aiTimeoutInterceptor)
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ApexDexApiService::class.java)
    }
}
