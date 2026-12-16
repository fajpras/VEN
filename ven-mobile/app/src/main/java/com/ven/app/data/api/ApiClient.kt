package com.ven.app.data.api

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.ven.app.BuildConfig
import com.ven.app.R
import com.ven.app.core.config.AppConfig
import com.ven.app.core.localization.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

data class MaintenanceState(
    val active: Boolean = false,
    val message: String = "",
    val startsAt: String = "",
    val endsAt: String = "",
)

data class AppUpdateState(
    val updateAvailable: Boolean = false,
    val forceUpdate: Boolean = false,
    val latestVersionCode: Int = BuildConfig.VERSION_CODE,
    val latestVersionName: String = BuildConfig.VERSION_NAME,
    val minVersionCode: Int = 1,
    val updateUrl: String = "",
    val message: String = "",
)

object ApiClient {

    private var currentBaseUrl: String = AppConfig.baseUrl
    private var tokenProvider: (() -> String?)? = null
    private var onUnauthorizedCallback: (() -> Unit)? = null
    @Volatile
    private var lastUnauthorizedTriggerMs: Long = 0L

    private val _maintenanceState = MutableStateFlow(MaintenanceState())
    val maintenanceState: StateFlow<MaintenanceState> = _maintenanceState.asStateFlow()

    private val _appUpdateState = MutableStateFlow(AppUpdateState())
    val appUpdateState: StateFlow<AppUpdateState> = _appUpdateState.asStateFlow()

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

    /**
     * Menyisipkan header Accept, Accept-Language, serta Bearer token ke setiap request,
     * dan memicu callback auto-logout ter-debounce saat menerima respons 401 di luar endpoint autentikasi.
     */
    private val authInterceptor = Interceptor { chain ->
        val originalRequest = chain.request()
        val lang = AppStrings.locale().language.lowercase()
        val acceptLanguage = if (lang == "in" || lang == "id") "id" else "en"

        val requestBuilder = originalRequest.newBuilder()
            .header("Accept", "application/json")
            .header("Accept-Language", acceptLanguage)
            .header("X-App-Version-Code", BuildConfig.VERSION_CODE.toString())
            .header("X-App-Version-Name", BuildConfig.VERSION_NAME)

        // Content-Type sengaja tidak di-set di sini: OkHttp sudah menurunkannya
        // dari body (application/json untuk @Body, multipart/form-data + boundary
        // untuk unggahan). Memaksanya menjadi application/json membuat endpoint
        // unggah banner/foto/karya gagal mem-parsing multipart.

        val token = tokenProvider?.invoke()
        if (!token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }

        val response = chain.proceed(requestBuilder.build())

        // Jika server mengembalikan 503 Maintenance Mode, aktifkan layar maintenance global.
        if (response.code == 503) {
            runCatching {
                val peek = response.peekBody(4096).string()
                val json = gson.fromJson(peek, JsonObject::class.java)
                val isMaint = json?.get("maintenance")?.asBoolean == true ||
                    json?.get("code")?.asString == "MAINTENANCE_MODE"
                if (isMaint) {
                    val msg = json?.get("message")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    val startsAt = json?.get("starts_at")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    val endsAt = json?.get("ends_at")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    _maintenanceState.value = MaintenanceState(
                        active = true,
                        message = msg,
                        startsAt = startsAt,
                        endsAt = endsAt,
                    )
                }
            }
        }

        // Jika server mengembalikan 426 Upgrade Required, aktifkan layar wajib update global.
        if (response.code == 426) {
            runCatching {
                val peek = response.peekBody(4096).string()
                val json = gson.fromJson(peek, JsonObject::class.java)
                val isUpdateRequired = json?.get("update_required")?.asBoolean == true ||
                    json?.get("code")?.asString == "UPDATE_REQUIRED"
                if (isUpdateRequired) {
                    _appUpdateState.value = AppUpdateState(
                        updateAvailable = true,
                        forceUpdate = true,
                        latestVersionCode = json?.get("latest_version_code")?.takeIf { !it.isJsonNull }?.asInt
                            ?: BuildConfig.VERSION_CODE,
                        latestVersionName = json?.get("latest_version_name")?.takeIf { !it.isJsonNull }?.asString?.trim()
                            .orEmpty(),
                        minVersionCode = json?.get("min_version_code")?.takeIf { !it.isJsonNull }?.asInt ?: 1,
                        updateUrl = json?.get("update_url")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty(),
                        message = json?.get("message")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty(),
                    )
                }
            }
        }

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

    /**
     * Menginisialisasi penyedia token sesi dan callback yang dipanggil saat sesi tidak lagi sah (HTTP 401).
     */
    fun init(
        tokenCallback: (() -> String?)? = null,
        onUnauthorized: (() -> Unit)? = null,
    ) {
        tokenProvider = tokenCallback
        onUnauthorizedCallback = onUnauthorized
    }

    /**
     * Mengubah base URL API dan membangun ulang instance Retrofit; wajib memakai skema HTTPS pada build release.
     */
    fun setBaseUrl(newBaseUrl: String) {
        val formattedUrl = if (newBaseUrl.endsWith("/")) newBaseUrl else "$newBaseUrl/"
        if (!BuildConfig.DEBUG && !formattedUrl.startsWith("https://", ignoreCase = true)) {
            throw IllegalArgumentException("Base URL wajib HTTPS pada build release: $formattedUrl")
        }
        currentBaseUrl = formattedUrl
        retrofit = buildRetrofit(formattedUrl)
    }

    /**
     * Memeriksa status maintenance dan versi aplikasi terbaru (Soft/Force Update)
     * dari endpoint publik `GET /api/app-status`.
     */
    suspend fun checkAppStatus(): MaintenanceState = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("${currentBaseUrl}app-status")
                .get()
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching _maintenanceState.value
                val body = response.body?.string().orEmpty()
                val json = gson.fromJson(body, JsonObject::class.java)
                val active = json?.get("maintenance")?.asBoolean == true
                val message = json?.get("message")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                val startsAt = json?.get("starts_at")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                val endsAt = json?.get("ends_at")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                val next = MaintenanceState(
                    active = active,
                    message = if (active) message else "",
                    startsAt = if (active) startsAt else "",
                    endsAt = if (active) endsAt else "",
                )
                _maintenanceState.value = next

                val versionObj = json?.get("app_version")?.takeIf { it.isJsonObject }?.asJsonObject
                if (versionObj != null) {
                    val latestCode = versionObj.get("latest_version_code")?.takeIf { !it.isJsonNull }?.asInt
                        ?: BuildConfig.VERSION_CODE
                    val minCode = versionObj.get("min_version_code")?.takeIf { !it.isJsonNull }?.asInt ?: 1
                    val force = versionObj.get("force_update")?.takeIf { !it.isJsonNull }?.asBoolean
                        ?: (BuildConfig.VERSION_CODE < minCode)
                    val available = versionObj.get("update_available")?.takeIf { !it.isJsonNull }?.asBoolean
                        ?: (force || BuildConfig.VERSION_CODE < latestCode)

                    _appUpdateState.value = AppUpdateState(
                        updateAvailable = available,
                        forceUpdate = force,
                        latestVersionCode = latestCode,
                        latestVersionName = versionObj.get("latest_version_name")?.takeIf { !it.isJsonNull }?.asString?.trim()
                            .orEmpty(),
                        minVersionCode = minCode,
                        updateUrl = versionObj.get("update_url")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty(),
                        message = versionObj.get("update_message")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty(),
                    )
                }

                next
            }
        }.getOrElse { _maintenanceState.value }
    }

    fun getBaseUrl(): String = currentBaseUrl

    /**
     * Membuat implementasi service Retrofit untuk antarmuka API yang diberikan.
     */
    fun <T> createService(serviceClass: Class<T>): T {
        return retrofit.create(serviceClass)
    }

    private fun localized(resId: Int, enFallback: String, idFallback: String): String {
        val fromRes = AppStrings.get(resId)
        if (fromRes.isNotBlank()) return fromRes
        val isEn = AppStrings.locale().language.lowercase().startsWith("en")
        return if (isEn) enFallback else idFallback
    }

    /**
     * Memetakan respons error JSON / HTTP dari backend Laravel menjadi [ApiValidationException]
     * dengan pesan spesifik per kolom (`fieldErrors`) dan fallback terlokalisasi (EN / ID).
     */
    fun parseApiException(errorBody: String?, httpCode: Int? = null): ApiValidationException {
        val fieldErrors = linkedMapOf<String, String>()
        var rawMessage: String? = null

        if (!errorBody.isNullOrBlank()) {
            val trimmed = errorBody.trim()
            if (trimmed.startsWith("{")) {
                try {
                    val json = gson.fromJson(trimmed, JsonObject::class.java)
                    if (json.has("errors") && json.get("errors").isJsonObject) {
                        val errorsObj = json.getAsJsonObject("errors")
                        for ((field, elem) in errorsObj.entrySet()) {
                            val firstMsg = when {
                                elem.isJsonArray && elem.asJsonArray.size() > 0 ->
                                    elem.asJsonArray[0]?.takeIf { !it.isJsonNull }?.asString
                                elem.isJsonPrimitive -> elem.asString
                                else -> null
                            }?.trim()
                            if (!firstMsg.isNullOrBlank()) {
                                fieldErrors[field] = normalizeKnownErrorMessage(firstMsg, field, httpCode)
                            }
                        }
                    }
                    rawMessage = when {
                        json.has("message") && !json.get("message").isJsonNull -> json.get("message").asString
                        json.has("error") && !json.get("error").isJsonNull -> json.get("error").asString
                        else -> null
                    }?.trim()
                } catch (_: Exception) {
                    // Lanjut ke fallback berbasis kode HTTP
                }
            }
        }

        // Jika server mengirim pesan umum seperti 409 "email atau username sudah digunakan" tanpa objek errors,
        // tetap petakan ke field spesifik agar form memberi keterangan jelas di bawah kolom terkait.
        if (fieldErrors.isEmpty() && !rawMessage.isNullOrBlank()) {
            inferFieldErrorsFromMessage(rawMessage, httpCode, fieldErrors)
        }

        val resolvedMessage = when {
            fieldErrors.isNotEmpty() -> fieldErrors.values.first()
            !rawMessage.isNullOrBlank() -> normalizeKnownErrorMessage(rawMessage, null, httpCode)
            else -> fallbackForHttpCode(httpCode, errorBody)
        }

        return ApiValidationException(
            message = resolvedMessage,
            httpCode = httpCode,
            fieldErrors = fieldErrors,
        )
    }

    /**
     * Memetakan pesan error umum (seperti duplikasi email/username, OTP, atau kata sandi lama)
     * ke nama kolom terkait ketika objek `errors` tidak dikirim oleh server.
     */
    private fun inferFieldErrorsFromMessage(
        rawMessage: String,
        httpCode: Int?,
        target: MutableMap<String, String>,
    ) {
        val lower = rawMessage.lowercase()
        val isDuplicate = httpCode == 409 ||
            lower.contains("sudah terdaftar") ||
            lower.contains("sudah digunakan") ||
            lower.contains("already registered") ||
            lower.contains("already been taken") ||
            lower.contains("already taken") ||
            lower.contains("duplicate")

        if (isDuplicate) {
            if (lower.contains("email")) {
                target["email"] = localized(
                    R.string.error_email_already_registered,
                    "This email is already registered. Please use another email or sign in.",
                    "Email ini sudah terdaftar. Gunakan email lain atau masuk ke akun Anda.",
                )
            }
            if (lower.contains("username") || lower.contains("nama_panggilan") || lower.contains("nama panggilan")) {
                target["nama_panggilan"] = localized(
                    R.string.error_username_already_taken,
                    "This username is already taken. Please choose another username.",
                    "Username ini sudah digunakan. Silakan pilih username lain.",
                )
            }
        }
        if (lower.contains("otp") || lower.contains("kode verifikasi") || lower.contains("verification code")) {
            target["otp"] = normalizeKnownErrorMessage(rawMessage, "otp", httpCode)
        }
        if ((lower.contains("kata sandi lama") || lower.contains("current password") || lower.contains("kata sandi saat ini")) &&
            (lower.contains("salah") || lower.contains("tidak sesuai") || lower.contains("incorrect") || lower.contains("invalid"))
        ) {
            target["kata_sandi_lama"] = localized(
                R.string.error_current_password_wrong,
                "Current password is incorrect.",
                "Kata sandi saat ini tidak sesuai.",
            )
        }
    }

    /**
     * Menormalkan pesan error dari backend menjadi pesan terlokalisasi yang ramah pengguna
     * berdasarkan kode HTTP dan nama kolom.
     */
    private fun normalizeKnownErrorMessage(raw: String, field: String?, httpCode: Int?): String {
        val lower = raw.lowercase()
        val isDuplicate = httpCode == 409 ||
            lower.contains("sudah terdaftar") ||
            lower.contains("sudah digunakan") ||
            lower.contains("already registered") ||
            lower.contains("already been taken") ||
            lower.contains("already taken")

        return when {
            isDuplicate && lower.contains("google") ->
                localized(
                    R.string.error_google_already_registered,
                    "This Google account is already registered. Please sign in.",
                    "Akun Google ini sudah terdaftar. Silakan masuk.",
                )
            (httpCode == 404 || lower.contains("google")) &&
                (lower.contains("belum terdaftar") || lower.contains("not registered")) ->
                localized(
                    R.string.error_google_not_registered,
                    "This Google account is not registered yet. Please register first.",
                    "Akun Google ini belum terdaftar. Silakan daftar terlebih dahulu.",
                )
            (field == "email" || (field == null && lower.contains("email"))) &&
                (lower.contains("tidak terdaftar") || lower.contains("not registered")) ->
                localized(
                    R.string.error_email_not_registered,
                    "This email is not registered.",
                    "Email ini tidak terdaftar.",
                )
            isDuplicate && (field == "email" || field == "email_baru" || (field == null && lower.contains("email") && !lower.contains("username") && !lower.contains("nama_panggilan"))) ->
                localized(
                    R.string.error_email_already_registered,
                    "This email is already registered. Please use another email or sign in.",
                    "Email ini sudah terdaftar. Gunakan email lain atau masuk ke akun Anda.",
                )
            isDuplicate && (field == "nama_panggilan" || field == "username" || (field == null && (lower.contains("username") || lower.contains("nama_panggilan")))) ->
                localized(
                    R.string.error_username_already_taken,
                    "This username is already taken. Please choose another username.",
                    "Username ini sudah digunakan. Silakan pilih username lain.",
                )
            (field == "kata_sandi_saat_ini" || field == "kata_sandi_lama" || field == "current_password") &&
                (lower.contains("salah") || lower.contains("tidak sesuai") || lower.contains("incorrect") || lower.contains("invalid")) ->
                localized(
                    R.string.error_current_password_wrong,
                    "Current password is incorrect.",
                    "Kata sandi saat ini tidak sesuai.",
                )
            (field == "otp" || field == "kode_otp") &&
                (lower.contains("kadaluarsa") || lower.contains("kedaluwarsa") || lower.contains("expired") ||
                    lower.contains("tidak valid") || lower.contains("invalid") || lower.contains("salah")) ->
                localized(
                    R.string.error_otp_invalid,
                    "Verification code is invalid or has expired. Please request a new code.",
                    "Kode verifikasi tidak valid atau sudah kedaluwarsa. Silakan minta kode baru.",
                )
            lower.contains("kata kasar") || lower.contains("profanity") || lower.contains("inappropriate") ->
                localized(
                    R.string.error_profanity_detected,
                    "Input contains inappropriate words. Please revise your text.",
                    "Teks mengandung kata yang tidak pantas. Silakan ubah teks Anda.",
                )
            httpCode == 413 || lower.contains("payload too large") ->
                localized(
                    R.string.error_http_413,
                    "File size is too large. Please choose a smaller file (max 50 MB).",
                    "Ukuran berkas terlalu besar. Pilih berkas yang lebih kecil (maks. 50 MB).",
                )
            httpCode == 429 && lower.contains("too many attempts") ->
                localized(
                    R.string.error_http_429,
                    "Too many attempts. Please wait a moment before trying again.",
                    "Terlalu banyak percobaan. Tunggu sebentar lalu coba lagi.",
                )
            else -> raw
        }
    }

    /**
     * Menghasilkan pesan kesalahan fallback terlokalisasi sesuai kode status HTTP
     * saat body error tidak memberikan detail spesifik.
     */
    private fun fallbackForHttpCode(httpCode: Int?, errorBody: String?): String = when (httpCode) {
        400 -> localized(
            R.string.error_http_400,
            "Invalid request data. Please review your input and try again.",
            "Data permintaan tidak valid. Periksa kembali isian Anda.",
        )
        401 -> localized(
            R.string.error_http_401,
            "Invalid credentials or your session has expired. Please sign in again.",
            "Kredensial tidak valid atau sesi Anda telah berakhir. Silakan masuk kembali.",
        )
        403 -> localized(
            R.string.error_http_403,
            "You do not have permission to perform this action.",
            "Anda tidak memiliki izin untuk melakukan tindakan ini.",
        )
        404 -> localized(
            R.string.error_http_404,
            "The requested data or service could not be found.",
            "Data atau layanan yang diminta tidak ditemukan.",
        )
        409 -> localized(
            R.string.error_http_409,
            "This data is already registered or conflicts with an existing record.",
            "Data ini sudah terdaftar atau bentrok dengan data yang sudah ada.",
        )
        413 -> localized(
            R.string.error_http_413,
            "File size is too large. Please choose a smaller file (max 50 MB).",
            "Ukuran berkas terlalu besar. Pilih berkas yang lebih kecil (maks. 50 MB).",
        )
        422 -> localized(
            R.string.error_http_422,
            "Some fields are invalid. Please check the highlighted inputs.",
            "Beberapa kolom belum sesuai. Periksa kolom yang ditandai merah.",
        )
        429 -> localized(
            R.string.error_http_429,
            "Too many attempts. Please wait a moment before trying again.",
            "Terlalu banyak percobaan. Tunggu sebentar lalu coba lagi.",
        )
        in 500..599 -> localized(
            R.string.error_http_5xx,
            "Server is temporarily unavailable. Please try again shortly.",
            "Server sedang tidak dapat dijangkau sementara. Coba lagi beberapa saat lagi.",
        )
        else -> if (errorBody.isNullOrBlank()) {
            localized(
                R.string.api_error_server,
                "Server error. Please try again later.",
                "Terjadi kesalahan pada server. Silakan coba lagi.",
            )
        } else {
            localized(
                R.string.api_error_response,
                "Unexpected server response. Please try again.",
                "Respons server tidak sesuai. Silakan coba lagi.",
            )
        }
    }

    /**
     * Mengekstrak satu pesan kesalahan ringkas dari respons error API dengan fallback berbasis kode HTTP.
     */
    fun parseError(errorBody: String?, httpCode: Int? = null): String {
        return parseApiException(errorBody, httpCode).message ?: fallbackForHttpCode(httpCode, errorBody)
    }

    /**
     * Mengubah pengecualian jaringan atau validasi menjadi pesan kesalahan terlokalisasi
     * yang dapat ditampilkan ke pengguna.
     */
    fun formatNetworkError(e: Throwable): String {
        return when (e) {
            is ApiValidationException -> e.message ?: localized(
                R.string.error_http_422,
                "Some fields are invalid. Please check the highlighted inputs.",
                "Beberapa kolom belum sesuai. Periksa kolom yang ditandai merah.",
            )
            is java.net.SocketTimeoutException -> localized(
                R.string.error_network_timeout,
                "Connection timed out. Please check your internet and try again.",
                "Koneksi ke server melebihi batas waktu. Periksa internet Anda lalu coba lagi.",
            )
            is java.net.UnknownHostException, is java.net.ConnectException -> localized(
                R.string.error_network_offline,
                "Unable to reach the server. Please check your internet connection.",
                "Tidak dapat terhubung ke server. Periksa koneksi internet Anda.",
            )
            is javax.net.ssl.SSLException -> localized(
                R.string.error_network_ssl,
                "Secure connection failed. Please check your device date and network.",
                "Koneksi aman gagal. Periksa tanggal perangkat dan jaringan Anda.",
            )
            else -> localized(
                R.string.error_network_generic,
                "A network error occurred. Please check your connection and try again.",
                "Terjadi gangguan jaringan. Periksa koneksi Anda lalu coba lagi.",
            )
        }
    }
}

/**
 * Exception terstruktur untuk respons error API agar UI form dapat menampilkan
 * pesan kesalahan spesifik pada masing-masing kolom (`fieldErrors`).
 */
class ApiValidationException(
    message: String,
    val httpCode: Int? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
) : Exception(message) {
    fun fieldError(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> fieldErrors[key]?.takeIf { it.isNotBlank() } }
}
