package com.ven.app.ui.screens.auth

import com.ven.app.data.api.ApiHttpException
import com.ven.app.data.api.ForgotOtpResult
import com.ven.app.data.api.OtpCooldownException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForgotPasswordViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_hasDefaultEmptyValues() {
        val state = ForgotPasswordUiState()
        assertEquals("", state.email)
        assertEquals("", state.otp)
        assertEquals("", state.newPassword)
        assertEquals("", state.confirmPassword)
        assertEquals(0, state.resendCooldown)
        assertNull(state.otpRemainingSeconds)
        assertFalse(state.isOtpExpired)
        assertFalse(state.isLoading)
        assertFalse(state.isResendingOtp)
        assertFalse(state.isOtpSessionInvalidOnReset)
        assertNull(state.infoMessage)
        assertNull(state.errorMessage)
        assertFalse(state.isOtpComplete)
    }

    @Test
    fun isOtpComplete_trueOnlyWhenSixDigits() {
        val stateShort = ForgotPasswordUiState(otp = "12345")
        assertFalse(stateShort.isOtpComplete)

        val stateExact = ForgotPasswordUiState(otp = "123456")
        assertTrue(stateExact.isOtpComplete)

        val stateLong = ForgotPasswordUiState(otp = "1234567")
        assertFalse(stateLong.isOtpComplete)
    }

    @Test
    fun isPasswordMatch_trueOnlyWhenMatchingAndNotEmpty() {
        val stateEmpty = ForgotPasswordUiState(newPassword = "", confirmPassword = "")
        assertTrue(stateEmpty.isPasswordMatch)

        val stateMismatch = ForgotPasswordUiState(newPassword = "Pass1234!", confirmPassword = "Pass")
        assertFalse(stateMismatch.isPasswordMatch)

        val stateMatch = ForgotPasswordUiState(newPassword = "Pass1234!", confirmPassword = "Pass1234!")
        assertTrue(stateMatch.isPasswordMatch)
    }

    @Test
    fun canReset_requiresStrongPasswordAndMatchAndNotLoading() {
        val weakState = ForgotPasswordUiState(
            newPassword = "weak",
            confirmPassword = "weak",
            isLoading = false,
        )
        assertFalse(weakState.canReset)

        val strongState = ForgotPasswordUiState(
            newPassword = "Password123!",
            confirmPassword = "Password123!",
            isLoading = false,
        )
        assertTrue(strongState.canReset)

        val loadingState = strongState.copy(isLoading = true)
        assertFalse(loadingState.canReset)

        val resendingState = strongState.copy(isResendingOtp = true)
        assertFalse(resendingState.canReset)
    }

    @Test
    fun viewModel_stateUpdatesCorrectly() {
        val vm = ForgotPasswordViewModel()

        vm.onEmailChange("test@example.com")
        assertEquals("test@example.com", vm.uiState.value.email)

        vm.onOtpChange("654321")
        assertEquals("654321", vm.uiState.value.otp)
        assertTrue(vm.uiState.value.isOtpComplete)

        vm.onNewPasswordChange("NewSecret1!")
        assertEquals("NewSecret1!", vm.uiState.value.newPassword)

        vm.onConfirmPasswordChange("NewSecret1!")
        assertEquals("NewSecret1!", vm.uiState.value.confirmPassword)
        assertTrue(vm.uiState.value.canReset)
    }

    @Test
    fun sendOtp_startsCooldownAndExpiryTimersAndEmitsNavigateToVerifyOtp() = runTest(dispatcher) {
        val vm = createViewModel(
            sendOtpRequest = {
                Result.success(
                    ForgotOtpResult(
                        message = "Kode dikirim.",
                        cooldownDetik = 60,
                        berlakuMenit = 10,
                    ),
                )
            },
        )

        vm.onEmailChange("user@ven.test")
        vm.sendOtp()
        runCurrent()

        val state = vm.uiState.value
        assertEquals(60, state.resendCooldown)
        assertEquals(600, state.otpRemainingSeconds)
        assertFalse(state.isOtpExpired)
        assertEquals("Kode dikirim.", state.infoMessage)
        assertEquals(ForgotPasswordEvent.NavigateToVerifyOtp, vm.events.first())

        vm.resetFlow()
    }

    @Test
    fun resendOtp_clearsOldOtpResetsExpiredSessionAndRestartsTimers() = runTest(dispatcher) {
        var resendCount = 0
        val vm = createViewModel(
            sendOtpRequest = {
                Result.success(ForgotOtpResult("Kode dikirim.", cooldownDetik = 2, berlakuMenit = 1))
            },
            resendOtpRequest = {
                resendCount++
                Result.success(ForgotOtpResult("Kode baru dikirim.", cooldownDetik = 60, berlakuMenit = 10))
            },
        )

        vm.onEmailChange("user@ven.test")
        vm.sendOtp()
        runCurrent()
        vm.onOtpChange("111222")

        // Lewati cooldown (2 detik) dan masa berlaku sesi OTP (60 detik)
        advanceTimeBy(61_000L)
        runCurrent()
        assertEquals(0, vm.uiState.value.resendCooldown)
        assertTrue(vm.uiState.value.isOtpExpired)

        // Verifikasi harus ditolak saat sesi habis
        vm.verifyOtp()
        assertTrue(vm.uiState.value.errorMessage != null)

        // Kirim ulang OTP saat sesi habis
        vm.resendOtp()
        runCurrent()

        assertEquals(1, resendCount)
        val state = vm.uiState.value
        assertEquals("", state.otp)
        assertFalse(state.isOtpExpired)
        assertEquals(60, state.resendCooldown)
        assertEquals(600, state.otpRemainingSeconds)
        assertEquals("Kode baru dikirim.", state.infoMessage)
        assertNull(state.errorMessage)

        vm.resetFlow()
    }

    @Test
    fun resendOtp_whenServerReturns429Cooldown_syncsRemainingSeconds() = runTest(dispatcher) {
        val vm = createViewModel(
            resendOtpRequest = {
                Result.failure(OtpCooldownException(sisaDetik = 42, message = "Tunggu 42 detik lagi."))
            },
        )

        vm.onEmailChange("user@ven.test")
        vm.resendOtp()
        runCurrent()

        val state = vm.uiState.value
        assertFalse(state.isResendingOtp)
        assertEquals(42, state.resendCooldown)
        assertEquals("Tunggu 42 detik lagi.", state.errorMessage)

        vm.resetFlow()
    }

    @Test
    fun verifyOtp_validCode_navigatesToResetPassword() = runTest(dispatcher) {
        var verifiedOtp = ""
        val vm = createViewModel(
            verifyOtpRequest = { _, otp ->
                verifiedOtp = otp
                Result.success(510)
            },
        )

        vm.onEmailChange("user@ven.test")
        vm.onOtpChange("123456")
        vm.verifyOtp()
        runCurrent()

        assertEquals("123456", verifiedOtp)
        assertEquals(510, vm.uiState.value.otpRemainingSeconds)
        assertEquals(ForgotPasswordEvent.NavigateToResetPassword, vm.events.first())

        vm.resetFlow()
    }

    @Test
    fun resetPassword_422InvalidOtp_enablesResendRecoveryAndNavigatesBack() = runTest(dispatcher) {
        var resendCalled = false
        val vm = createViewModel(
            resendOtpRequest = {
                resendCalled = true
                Result.success(ForgotOtpResult("Kode baru dikirim.", cooldownDetik = 60, berlakuMenit = 10))
            },
            resetPasswordRequest = { _, _, _ ->
                Result.failure(ApiHttpException(422, "Kode OTP telah kedaluwarsa."))
            },
        )

        vm.onEmailChange("user@ven.test")
        vm.onOtpChange("123456")
        vm.onNewPasswordChange("Password123!")
        vm.onConfirmPasswordChange("Password123!")

        vm.resetPassword()
        runCurrent()

        val failedState = vm.uiState.value
        assertTrue(failedState.isOtpSessionInvalidOnReset)
        assertTrue(failedState.isOtpExpired)
        assertEquals("Kode OTP telah kedaluwarsa.", failedState.errorMessage)

        vm.resendOtpFromResetScreen()
        runCurrent()

        assertTrue(resendCalled)
        assertFalse(vm.uiState.value.isOtpSessionInvalidOnReset)
        assertFalse(vm.uiState.value.isOtpExpired)
        assertEquals("", vm.uiState.value.otp)
        assertEquals(ForgotPasswordEvent.NavigateBackToVerifyOtp, vm.events.first())

        vm.resetFlow()
    }

    private fun createViewModel(
        sendOtpRequest: suspend (String) -> Result<ForgotOtpResult> = {
            Result.success(ForgotOtpResult("Kode dikirim."))
        },
        resendOtpRequest: suspend (String) -> Result<ForgotOtpResult> = {
            Result.success(ForgotOtpResult("Kode baru dikirim."))
        },
        verifyOtpRequest: suspend (String, String) -> Result<Int> = { _, _ ->
            Result.success(600)
        },
        resetPasswordRequest: suspend (String, String, String) -> Result<String> = { _, _, _ ->
            Result.success("Berhasil.")
        },
    ) = ForgotPasswordViewModel(
        sendOtpRequest = sendOtpRequest,
        resendOtpRequest = resendOtpRequest,
        verifyOtpRequest = verifyOtpRequest,
        resetPasswordRequest = resetPasswordRequest,
    )
}
