package com.ven.app.data.api

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.ven.app.BuildConfig
import com.ven.app.R
import com.ven.app.core.config.AppConfig
import com.ven.app.core.localization.AppStrings
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    private var currentBaseUrl: String = AppConfig.baseUrl
    private var tokenProvider: (() -> String?)? = null
    private var onUnauthorizedCallback: (() -> Unit)? = null
    @Volatile
    private var lastUnauthorizedTriggerMs: Long = 0L

    private val gson: Gson by lazy { Gson() }

    /**
     * Logging level BODY hanya pada build debug. Interceptor ini mencetak
     * header (termasuk Authorization) dan seluruh body request/respons yang
     * memuat kata sandi, OTP, dan token — tidak boleh menyala di release.
     */
    private val loggingInterceptor: HttpLoggingInterceptor by lazy {
        HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
    }

    private val authInterceptor = Interceptor { chain ->
        val originalRequest = chain.request()
        val lang = AppStrings.locale().language.lowercase()
        val acceptLanguage = if (lang == "in" || lang == "id") "id" else "en"

        val requestBuilder = originalRequest.newBuilder()
            .header("Accept", "application/json")
            .header("Accept-Language", acceptLanguage)

        // Content-Type sengaja tidak di-set di sini: OkHttp sudah menurunkannya
        // dari body (application/json untuk @Body, multipart/form-data + boundary
        // untuk unggahan). Memaksanya menjadi application/json membuat endpoint
        // unggah banner/foto/karya gagal mem-parsing multipart.

        val token = tokenProvider?.invoke()
        if (!token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }

        val response = chain.proceed(requestBuilder.build())

        // Jika server mengembalikan 401 saat membawa Bearer token (mis. token dicabut
        // karena akun login di perangkat lain), picu auto-logout global secara debounced.
        if (response.code == 401 && !token.isNullOrBlank()) {
            val path = originalRequest.url.encodedPath.lowercase()
            val isAuthEndpoint = path.endsWith("/masuk") ||
                path.endsWith("/daftar") ||
                path.endsWith("/keluar") ||
                path.endsWith("/auth/refresh") ||
                path.contains("/lupa-kata-sandi") ||
                path.contains("/reset-kata-sandi")
            if (!isAuthEndpoint) {
                val now = System.currentTimeMillis()
                if (now - lastUnauthorizedTriggerMs > 2_000L) {
                    lastUnauthorizedTriggerMs = now
                    onUnauthorizedCallback?.invoke()
                }
            }
        }

        response
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(loggingInterceptor)
                }
            }
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private var retrofit: Retrofit = buildRetrofit(currentBaseUrl)

    private fun buildRetrofit(baseUrl: String): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    fun init(
        tokenCallback: (() -> String?)? = null,
        onUnauthorized: (() -> Unit)? = null,
    ) {
        tokenProvider = tokenCallback
        onUnauthorizedCallback = onUnauthorized
    }

    fun setBaseUrl(newBaseUrl: String) {
        val formattedUrl = if (newBaseUrl.endsWith("/")) newBaseUrl else "$newBaseUrl/"
        if (!BuildConfig.DEBUG && !formattedUrl.startsWith("https://", ignoreCase = true)) {
            throw IllegalArgumentException("Base URL wajib HTTPS pada build release: $formattedUrl")
        }
        currentBaseUrl = formattedUrl
        retrofit = buildRetrofit(formattedUrl)
    }

    fun getBaseUrl(): String = currentBaseUrl

    fun <T> createService(serviceClass: Class<T>): T {
        return retrofit.create(serviceClass)
    }

    fun parseError(errorBody: String?, httpCode: Int? = null): String {
        val isEn = AppStrings.locale().language.lowercase().startsWith("en")
        val serverFallback = AppStrings.get(R.string.api_error_server).ifBlank {
            if (isEn) "Server error. Please try again later." else "Terjadi kesalahan pada server. Silakan coba lagi."
        }
        val requestFallback = AppStrings.get(R.string.api_error_request).ifBlank {
            if (isEn) "Request could not be processed." else "Permintaan tidak dapat diproses."
        }

        if (!errorBody.isNullOrBlank()) {
            val trimmed = errorBody.trim()
            if (trimmed.startsWith("{")) {
                try {
                    val json = gson.fromJson(trimmed, JsonObject::class.java)
                    val parsed = when {
                        json.has("errors") && json.get("errors").isJsonObject -> json.getAsJsonObject("errors")
                            ?.entrySet()
                            ?.firstOrNull()
                            ?.value
                            ?.takeIf { it.isJsonArray }
                            ?.asJsonArray
                            ?.firstOrNull()
                            ?.asString
                        json.has("message") && !json.get("message").isJsonNull -> json.get("message").asString
                        json.has("error") && !json.get("error").isJsonNull -> json.get("error").asString
                        else -> null
                    }
                    if (!parsed.isNullOrBlank()) return parsed
                } catch (_: Exception) {
                    // Lanjut ke pesan spesifik berdasarkan kode HTTP di bawah
                }
            }
        }

        return when (httpCode) {
            401 -> if (isEn) "Invalid credentials or session expired. Please sign in again."
            else "Kredensial tidak valid atau sesi telah berakhir. Silakan masuk kembali."
            403 -> if (isEn) "Access denied for this account."
            else "Akses ditolak untuk akun ini."
            404 -> if (isEn) "Requested service or data was not found (404)."
            else "Layanan atau data tidak ditemukan (404)."
            422 -> requestFallback
            429 -> if (isEn) "Too many attempts. Please wait a moment and try again."
            else "Terlalu banyak percobaan. Tunggu sebentar lalu coba lagi."
            502, 503, 504, 530 -> if (isEn) "Server is currently unreachable (HTTP $httpCode). Please try again shortly."
            else "Server sedang tidak dapat dijangkau (HTTP $httpCode). Coba lagi beberapa saat lagi."
            in 500..599 -> if (isEn) "Internal server error (HTTP $httpCode). Please try again later."
            else "Terjadi gangguan pada server (HTTP $httpCode). Silakan coba lagi nanti."
            else -> if (errorBody.isNullOrBlank()) {
                serverFallback
            } else {
                AppStrings.get(R.string.api_error_response).ifBlank {
                    if (isEn) "Unexpected server response. Please try again." else "Respons server tidak sesuai. Silakan coba lagi."
                }
            }
        }
    }

    fun formatNetworkError(e: Throwable): String {
        val isEn = AppStrings.locale().language.lowercase().startsWith("en")
        return when (e) {
            is java.net.SocketTimeoutException -> if (isEn) {
                "Connection timed out. Please check your internet and try again."
            } else {
                "Koneksi ke server melebihi batas waktu. Periksa internet Anda lalu coba lagi."
            }
            is java.net.UnknownHostException, is java.net.ConnectException -> if (isEn) {
                "Unable to reach server. Please check your internet connection."
            } else {
                "Tidak dapat terhubung ke server. Periksa koneksi internet Anda."
            }
            else -> e.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isEn) {
                "Connection error. Please try again."
            } else {
                "Terjadi gangguan koneksi. Silakan coba lagi."
            }
        }
    }
}
