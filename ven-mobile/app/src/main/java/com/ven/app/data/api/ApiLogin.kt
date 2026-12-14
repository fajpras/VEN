package com.ven.app.data.api

import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import com.ven.app.data.api.models.ApiResponse
import com.ven.app.data.api.models.AuthData
import com.ven.app.data.api.models.GoogleAuthRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

data class AccountSuspensionInfo(
    val reason: String,
    val untilText: String? = null,
    val isPermanent: Boolean = false,
)

class AccountSuspendedException(
    val info: AccountSuspensionInfo,
    override val message: String,
) : Exception(message)

// KirimOtpRequest dipakai bersama dengan ApiRegister

data class LoginRequest(
    @SerializedName("identitas")
    val identitas: String,

    @SerializedName("kata_sandi")
    val kataSandi: String
)

data class ResetKataSandiRequest(
    @SerializedName("email")
    val email: String,

    @SerializedName("otp")
    val otp: String,

    @SerializedName("kata_sandi")
    val kataSandi: String
)

data class VerifikasiOtpLupaKataSandiRequest(
    @SerializedName("email")
    val email: String,

    @SerializedName("otp")
    val otp: String,
)

data class ForgotOtpData(
    @SerializedName("cooldown_detik")
    val cooldownDetik: Int = 60,

    @SerializedName("berlaku_menit")
    val berlakuMenit: Int = 10,
)

data class ForgotOtpResult(
    val message: String,
    val cooldownDetik: Int = 60,
    val berlakuMenit: Int = 10,
)

data class VerifyForgotOtpData(
    @SerializedName("sisa_berlaku_detik")
    val sisaBerlakuDetik: Int = 600,
)

class OtpCooldownException(
    val sisaDetik: Int,
    override val message: String,
) : Exception(message)

interface ApiLoginService {

    @POST("auth/masuk")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<ApiResponse<AuthData>>

    @POST("auth/google/masuk")
    suspend fun loginGoogle(
        @Body request: GoogleAuthRequest
    ): Response<ApiResponse<AuthData>>

    @POST("auth/keluar")
    suspend fun logout(): Response<ApiResponse<Any>>

    @POST("auth/refresh")
    suspend fun refresh(): Response<ApiResponse<AuthData>>

    @POST("auth/lupa-kata-sandi")
    suspend fun lupaKataSandi(
        @Body request: KirimOtpRequest
    ): Response<ApiResponse<ForgotOtpData>>

    @POST("auth/lupa-kata-sandi/kirim-ulang")
    suspend fun kirimUlangOtpLupaKataSandi(
        @Body request: KirimOtpRequest
    ): Response<ApiResponse<ForgotOtpData>>

    @POST("auth/lupa-kata-sandi/verifikasi-otp")
    suspend fun verifikasiOtpLupaKataSandi(
        @Body request: VerifikasiOtpLupaKataSandiRequest
    ): Response<ApiResponse<VerifyForgotOtpData>>

    @POST("auth/reset-kata-sandi")
    suspend fun resetKataSandi(
        @Body request: ResetKataSandiRequest
    ): Response<ApiResponse<Any>>
}

object ApiLogin {

    private val service: ApiLoginService by lazy {
        ApiClient.createService(ApiLoginService::class.java)
    }

    /**
     * Melakukan login menggunakan identitas (email/username) dan kata sandi,
     * serta memetakan respons 403 menjadi [AccountSuspendedException] bila akun sedang disanksi.
     */
    suspend fun login(identitas: String, kataSandi: String): Result<AuthData> {
        return try {
            val request = LoginRequest(
                identitas = identitas.trim(),
                kataSandi = kataSandi
            )
            val response = service.login(request)
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                val rawBody = response.errorBody()?.string()
                val apiEx = ApiClient.parseApiException(rawBody, response.code())
                if (response.code() == 403) {
                    parseSuspension(rawBody, apiEx.message.orEmpty())?.let { info ->
                        return Result.failure(AccountSuspendedException(info, apiEx.message.orEmpty()))
                    }
                }
                Result.failure(apiEx)
            }
        } catch (e: Exception) {
            Result.failure(Exception(ApiClient.formatNetworkError(e)))
        }
    }

    /**
     * Melakukan autentikasi menggunakan token Google (`idToken` atau `accessToken`)
     * dan mendeteksi status suspensi akun pada respons 403.
     */
    suspend fun loginGoogle(idToken: String?, accessToken: String? = null): Result<AuthData> {
        return try {
            val request = GoogleAuthRequest(
                idToken = idToken,
                accessToken = accessToken
            )
            val response = service.loginGoogle(request)
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                val rawBody = response.errorBody()?.string()
                val apiEx = ApiClient.parseApiException(rawBody, response.code())
                if (response.code() == 403) {
                    parseSuspension(rawBody, apiEx.message.orEmpty())?.let { info ->
                        return Result.failure(AccountSuspendedException(info, apiEx.message.orEmpty()))
                    }
                }
                Result.failure(apiEx)
            }
        } catch (e: Exception) {
            Result.failure(Exception(ApiClient.formatNetworkError(e)))
        }
    }

    /**
     * Mengekstrak detail sanksi akun (alasan, durasi/permanen) dari objek JSON `sanksi`
     * atau fallback regex pesan error.
     */
    private fun parseSuspension(rawBody: String?, fallbackMessage: String): AccountSuspensionInfo? {
        if (!rawBody.isNullOrBlank()) {
            try {
                val root = JsonParser.parseString(rawBody).asJsonObject
                val sanksi = root.getAsJsonObject("sanksi")
                if (sanksi != null) {
                    val reason = sanksi.get("alasan")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    val until = sanksi.get("berakhir_teks")?.takeIf { !it.isJsonNull }?.asString?.trim()
                    val permanent = sanksi.get("permanen")?.takeIf { !it.isJsonNull }?.asBoolean ?: (until == null)
                    if (reason.isNotEmpty() || until != null || permanent) {
                        return AccountSuspensionInfo(
                            reason = reason.ifBlank { fallbackMessage },
                            untilText = if (permanent) null else until,
                            isPermanent = permanent,
                        )
                    }
                }
            } catch (_: Exception) {
            }
        }

        // Fallback parsing dari teks pesan bila backend lama tidak mengirim objek sanksi
        val reasonMatch = Regex("""(?i)(?:Alasan|Reason)\s*:\s*(.+)$""").find(fallbackMessage)
        val untilMatch = Regex("""(?i)(?:sampai|until)\s+([^.]+)\.""").find(fallbackMessage)
        val isPerm = fallbackMessage.contains("permanen", ignoreCase = true) ||
            fallbackMessage.contains("permanent", ignoreCase = true)
        if (reasonMatch != null || untilMatch != null || isPerm) {
            return AccountSuspensionInfo(
                reason = reasonMatch?.groupValues?.getOrNull(1)?.trim()?.ifBlank { fallbackMessage } ?: fallbackMessage,
                untilText = if (isPerm) null else untilMatch?.groupValues?.getOrNull(1)?.trim(),
                isPermanent = isPerm,
            )
        }
        return null
    }

    /**
     * Mengakhiri sesi autentikasi di server melalui endpoint `/auth/keluar`.
     */
    suspend fun logout(): Result<String> {
        return try {
            val response = service.logout()
            if (response.isSuccessful) {
                val message = response.body()?.message ?: "Logout berhasil."
                Result.success(message)
            } else {
                val rawBody = response.errorBody()?.string()
                val apiEx = ApiClient.parseApiException(rawBody, response.code())
                Result.failure(ApiHttpException(response.code(), apiEx.message.orEmpty()))
            }
        } catch (e: Exception) {
            Result.failure(Exception(ApiClient.formatNetworkError(e)))
        }
    }

    /**
     * Meminta pembaruan token autentikasi aktif dari endpoint `/auth/refresh`.
     */
    suspend fun refresh(): Result<AuthData> {
        return try {
            val response = service.refresh()
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                val errorMsg = ApiClient.parseError(response.errorBody()?.string(), response.code())
                Result.failure(ApiHttpException(response.code(), errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(ApiClient.formatNetworkError(e), e))
        }
    }

    /**
     * Mengirim permintaan kode OTP lupa kata sandi ke email pengguna.
     */
    suspend fun lupaKataSandi(email: String): Result<ForgotOtpResult> =
        requestForgotOtp(
            call = { service.lupaKataSandi(KirimOtpRequest(email = email.trim())) },
            defaultMessage = "Jika email terdaftar, kode verifikasi telah dikirim.",
        )

    /**
     * Meminta pengiriman ulang kode OTP lupa kata sandi untuk email terkait.
     */
    suspend fun kirimUlangOtpLupaKataSandi(email: String): Result<ForgotOtpResult> =
        requestForgotOtp(
            call = { service.kirimUlangOtpLupaKataSandi(KirimOtpRequest(email = email.trim())) },
            defaultMessage = "Kode verifikasi baru telah dikirim ke email Anda.",
        )

    /**
     * Memverifikasi kode OTP lupa kata sandi dan mengembalikan sisa waktu berlaku token reset dalam detik.
     */
    suspend fun verifikasiOtpLupaKataSandi(email: String, otp: String): Result<Int> {
        return try {
            val response = service.verifikasiOtpLupaKataSandi(
                VerifikasiOtpLupaKataSandiRequest(
                    email = email.trim(),
                    otp = otp.trim(),
                ),
            )
            if (response.isSuccessful) {
                val remainingSeconds = (response.body()?.data?.sisaBerlakuDetik ?: 600).coerceAtLeast(1)
                Result.success(remainingSeconds)
            } else {
                val errorMsg = ApiClient.parseError(response.errorBody()?.string(), response.code())
                Result.failure(ApiHttpException(response.code(), errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(ApiClient.formatNetworkError(e)))
        }
    }

    /**
     * Menjalankan pemanggilan endpoint OTP lupa kata sandi secara seragam beserta penanganan cooldown 429
     * dan error validasi 422.
     */
    private suspend fun requestForgotOtp(
        call: suspend () -> Response<ApiResponse<ForgotOtpData>>,
        defaultMessage: String,
    ): Result<ForgotOtpResult> {
        return try {
            val response = call()
            if (response.isSuccessful) {
                val body = response.body()
                val data = body?.data
                Result.success(
                    ForgotOtpResult(
                        message = body?.message?.takeIf { it.isNotBlank() } ?: defaultMessage,
                        cooldownDetik = (data?.cooldownDetik ?: 60).coerceAtLeast(1),
                        berlakuMenit = (data?.berlakuMenit ?: 10).coerceAtLeast(1),
                    ),
                )
            } else {
                val rawBody = response.errorBody()?.string()
                val apiEx = ApiClient.parseApiException(rawBody, response.code())
                val errorMsg = apiEx.message.orEmpty()
                if (response.code() == 429) {
                    parseCooldownSeconds(rawBody)?.let { sisaDetik ->
                        return Result.failure(OtpCooldownException(sisaDetik, errorMsg))
                    }
                }
                if (response.code() == 422 && apiEx.fieldErrors.isNotEmpty()) {
                    return Result.failure(apiEx)
                }
                Result.failure(ApiHttpException(response.code(), errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(ApiClient.formatNetworkError(e)))
        }
    }

    /**
     * Mengambil sisa waktu jeda (`sisa_detik`) dari respons JSON error 429.
     */
    private fun parseCooldownSeconds(rawBody: String?): Int? {
        if (rawBody.isNullOrBlank()) return null
        return runCatching {
            val root = JsonParser.parseString(rawBody).asJsonObject
            val data = root.getAsJsonObject("data") ?: return@runCatching null
            data.get("sisa_detik")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it > 0 }
        }.getOrNull()
    }

    /**
     * Mengatur ulang kata sandi pengguna menggunakan email, kode OTP valid, dan kata sandi baru.
     */
    suspend fun resetKataSandi(email: String, otp: String, kataSandiBaru: String): Result<String> {
        return try {
            val request = ResetKataSandiRequest(
                email = email.trim(),
                otp = otp.trim(),
                kataSandi = kataSandiBaru
            )
            val response = service.resetKataSandi(request)
            if (response.isSuccessful) {
                val message = response.body()?.message ?: "Kata sandi berhasil diubah."
                Result.success(message)
            } else {
                val errorMsg = ApiClient.parseError(response.errorBody()?.string(), response.code())
                Result.failure(ApiHttpException(response.code(), errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(ApiClient.formatNetworkError(e)))
        }
    }
}

