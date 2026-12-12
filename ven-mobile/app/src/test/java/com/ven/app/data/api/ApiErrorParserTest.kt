package com.ven.app.data.api

import com.ven.app.core.localization.AppStrings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException

class ApiErrorParserTest {

    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.ENGLISH)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun parseApiException_422_mapsLaravelFieldErrors_forEmailAndUsername() {
        val body = """
            {
              "message": "The given data was invalid.",
              "errors": {
                "email": ["The email has already been taken."],
                "nama_panggilan": ["Nama panggilan sudah digunakan."]
              }
            }
        """.trimIndent()

        val exEn = ApiClient.parseApiException(body, 422)
        assertEquals(422, exEn.httpCode)
        assertTrue(
            "Expected localized duplicate email error (EN), got: ${exEn.fieldError("email")}",
            exEn.fieldError("email").orEmpty().contains("already registered", ignoreCase = true),
        )
        assertTrue(
            "Expected localized duplicate username error (EN), got: ${exEn.fieldError("nama_panggilan")}",
            exEn.fieldError("nama_panggilan").orEmpty().contains("already taken", ignoreCase = true),
        )

        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        val exId = ApiClient.parseApiException(body, 422)
        assertTrue(
            "Expected localized duplicate email error (ID), got: ${exId.fieldError("email")}",
            exId.fieldError("email").orEmpty().contains("sudah terdaftar", ignoreCase = true),
        )
        assertTrue(
            "Expected localized duplicate username error (ID), got: ${exId.fieldError("nama_panggilan")}",
            exId.fieldError("nama_panggilan").orEmpty().contains("sudah digunakan", ignoreCase = true),
        )
    }

    @Test
    fun parseApiException_409_infersEmailFieldErrorWhenErrorsMapMissing() {
        val body = """{"message":"Email sudah terdaftar."}"""

        val ex = ApiClient.parseApiException(body, 409)
        assertEquals(409, ex.httpCode)
        assertNotNull(ex.fieldError("email"))
        assertTrue(ex.fieldError("email").orEmpty().contains("already registered", ignoreCase = true))
    }

    @Test
    fun parseApiException_422_mapsWrongCurrentPasswordAndInvalidOtp() {
        val pwdBody = """{"errors":{"kata_sandi_saat_ini":["Kata sandi saat ini salah."]}}"""
        val pwdEx = ApiClient.parseApiException(pwdBody, 422)
        assertTrue(
            pwdEx.fieldError("kata_sandi_saat_ini").orEmpty().contains("incorrect", ignoreCase = true),
        )

        val otpBody = """{"errors":{"otp":["Kode OTP sudah kadaluarsa."]}}"""
        val otpEx = ApiClient.parseApiException(otpBody, 422)
        assertTrue(
            otpEx.fieldError("otp").orEmpty().contains("expired", ignoreCase = true),
        )
    }

    @Test
    fun parseApiException_httpStatusFallbacks_areSpecificAndBilingual() {
        val codesEn = mapOf(
            401 to "session",
            403 to "permission",
            404 to "not be found",
            413 to "too large",
            429 to "too many",
            500 to "server",
        )

        codesEn.forEach { (code, keyword) ->
            val ex = ApiClient.parseApiException(null, code)
            assertEquals(code, ex.httpCode)
            assertTrue(
                "HTTP $code EN fallback '${ex.message}' should mention '$keyword'",
                ex.message.orEmpty().contains(keyword, ignoreCase = true),
            )
        }

        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        val codesId = mapOf(
            401 to "sesi",
            403 to "izin",
            404 to "tidak ditemukan",
            413 to "terlalu besar",
            429 to "terlalu banyak",
            500 to "server",
        )
        codesId.forEach { (code, keyword) ->
            val ex = ApiClient.parseApiException("", code)
            assertTrue(
                "HTTP $code ID fallback '${ex.message}' should mention '$keyword'",
                ex.message.orEmpty().contains(keyword, ignoreCase = true),
            )
        }
    }

    @Test
    fun formatNetworkError_returnsSpecificBilingualFallbacks() {
        assertTrue(ApiClient.formatNetworkError(SocketTimeoutException()).contains("timed out", ignoreCase = true))
        assertTrue(ApiClient.formatNetworkError(UnknownHostException()).contains("internet", ignoreCase = true))
        assertTrue(ApiClient.formatNetworkError(ConnectException()).contains("server", ignoreCase = true))
        assertTrue(ApiClient.formatNetworkError(SSLException("handshake")).contains("Secure", ignoreCase = true))

        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        assertTrue(ApiClient.formatNetworkError(SocketTimeoutException()).contains("batas waktu", ignoreCase = true))
        assertTrue(ApiClient.formatNetworkError(UnknownHostException()).contains("internet", ignoreCase = true))
        assertTrue(ApiClient.formatNetworkError(SSLException("handshake")).contains("aman", ignoreCase = true))
    }

    @Test
    fun parseApiException_googleAndUnregisteredEmail_areSpecificAndBilingual() {
        val regGoogleEx = ApiClient.parseApiException("""{"message":"Akun Google ini sudah terdaftar."}""", 409)
        assertTrue(regGoogleEx.message.orEmpty().contains("Google account is already registered", ignoreCase = true))

        val loginGoogleEx = ApiClient.parseApiException("""{"message":"Akun Google belum terdaftar."}""", 404)
        assertTrue(loginGoogleEx.message.orEmpty().contains("not registered", ignoreCase = true))

        val forgotEx = ApiClient.parseApiException("""{"errors":{"email":["Email ini tidak terdaftar."]}}""", 422)
        assertTrue(forgotEx.fieldError("email").orEmpty().contains("not registered", ignoreCase = true))

        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        val forgotId = ApiClient.parseApiException("""{"errors":{"email":["This email is not registered."]}}""", 422)
        assertTrue(forgotId.fieldError("email").orEmpty().contains("tidak terdaftar", ignoreCase = true))
    }
}
