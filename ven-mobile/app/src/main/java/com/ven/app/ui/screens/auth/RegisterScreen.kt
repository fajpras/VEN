package com.ven.app.ui.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ven.app.R
import com.ven.app.ui.components.layout.AuthLayout
import com.ven.app.ui.components.ui.OtpInput
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonShape
import com.ven.app.ui.components.ui.VexButtonVariant
import com.ven.app.ui.components.ui.VexFeedbackBannerSlot
import com.ven.app.ui.components.ui.VexFeedbackTone
import com.ven.app.ui.components.ui.VexPasswordField
import com.ven.app.ui.components.ui.VexPopupContainer
import com.ven.app.ui.components.ui.VexTextField
import com.ven.app.ui.components.ui.VexTextFieldVariant
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexSize
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

@Composable
fun RegisterScreen(
    state: RegisterUiState,
    onEmailChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onRegisterClick: () -> Unit,
    onGoogleClick: () -> Unit,
    onLoginClick: () -> Unit,
    onOtpChange: (String) -> Unit = {},
    onSubmitOtpClick: () -> Unit = {},
    onResendOtpClick: () -> Unit = {},
    onDismissOtpDialog: () -> Unit = {},
    onBackClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors

    if (state.isOtpDialogOpen) {
        VexPopupContainer(
            onDismissRequest = onDismissOtpDialog,
            dismissOnBackPress = !state.isLoading,
            dismissOnClickOutside = !state.isLoading,
        ) {
            Text(
                text = stringResource(R.string.verify_otp_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.text,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(VexSpace.s3))

            Text(
                text = stringResource(R.string.verify_otp_subtitle, state.email),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(VexSpace.s4))

            val otpDialogError = state.otpError ?: state.errorMessage
            OtpInput(
                value = state.otp,
                onValueChange = onOtpChange,
                digitCount = 6,
                isError = otpDialogError != null,
                onOtpComplete = { onSubmitOtpClick() },
            )

            val otpFeedback = otpDialogError ?: state.infoMessage
            val otpTone = if (otpDialogError != null) VexFeedbackTone.Error else VexFeedbackTone.Success
            VexFeedbackBannerSlot(
                message = otpFeedback,
                tone = otpTone,
                modifier = Modifier.padding(top = VexSpace.s3),
            )

            Spacer(Modifier.height(VexSpace.s4))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.verify_otp_didnt_receive),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.width(4.dp))
                VexButton(
                    text = stringResource(R.string.verify_otp_resend),
                    onClick = onResendOtpClick,
                    variant = VexButtonVariant.TextLink,
                    enabled = !state.isSendingOtp,
                )
            }

            Spacer(Modifier.height(VexSpace.s6))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(VexSpace.s2),
            ) {
                VexButton(
                    text = stringResource(R.string.verify_otp_button),
                    onClick = onSubmitOtpClick,
                    variant = VexButtonVariant.Primary,
                    shape = VexButtonShape.Boxed,
                    loading = state.isLoading,
                    enabled = state.otp.trim().length >= 6,
                )

                VexButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = onDismissOtpDialog,
                    variant = VexButtonVariant.Outline,
                    shape = VexButtonShape.Boxed,
                    enabled = !state.isLoading,
                )
            }
        }
    }

    AuthLayout(
        title = stringResource(R.string.register_title),
        modifier = modifier,
        onBackClick = onBackClick,
        formContent = {
            val emailInvalid = state.email.isNotEmpty() && !state.isEmailValid
            val usernameInvalid = state.username.isNotEmpty() && !state.isUsernameValid
            val passwordWeak = state.password.isNotEmpty() && !state.isPasswordStrong
            val confirmMismatch = state.confirmPassword.isNotEmpty() && !state.isPasswordMatch

            val emailErrorText = state.emailError
                ?: if (emailInvalid) stringResource(R.string.register_error_email) else ""
            val usernameErrorText = state.usernameError
                ?: if (usernameInvalid) stringResource(R.string.register_error_username) else ""
            val passwordErrorText = state.passwordError
                ?: if (passwordWeak) stringResource(R.string.error_password_weak) else ""
            val confirmErrorText = state.confirmPasswordError
                ?: if (confirmMismatch) stringResource(R.string.register_error_confirm) else ""

            VexTextField(
                value = state.email,
                onValueChange = onEmailChange,
                label = stringResource(R.string.auth_placeholder_email),
                variant = VexTextFieldVariant.Boxed,
                isError = emailErrorText.isNotEmpty(),
                errorMessage = emailErrorText,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
            )

            Spacer(Modifier.height(VexSpace.s4))

            VexTextField(
                value = state.username,
                onValueChange = onUsernameChange,
                label = stringResource(R.string.auth_placeholder_username),
                variant = VexTextFieldVariant.Boxed,
                isError = usernameErrorText.isNotEmpty(),
                errorMessage = usernameErrorText,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                ),
            )

            Spacer(Modifier.height(VexSpace.s4))

            VexPasswordField(
                value = state.password,
                onValueChange = onPasswordChange,
                label = stringResource(R.string.auth_placeholder_password),
                placeholder = "",
                variant = VexTextFieldVariant.Boxed,
                isError = passwordWeak || passwordErrorText.isNotEmpty(),
                errorMessage = passwordErrorText,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next,
                ),
            )

            if (state.password.isNotEmpty()) {
                Spacer(Modifier.height(VexSpace.s2))
                PasswordRequirements(
                    password = state.password,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VexSpace.s4),
                )
            }

            Spacer(Modifier.height(VexSpace.s4))

            VexPasswordField(
                value = state.confirmPassword,
                onValueChange = onConfirmPasswordChange,
                label = stringResource(R.string.auth_placeholder_confirm_password),
                placeholder = "",
                variant = VexTextFieldVariant.Boxed,
                isError = confirmErrorText.isNotEmpty(),
                errorMessage = confirmErrorText,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
            )

            VexFeedbackBannerSlot(
                message = state.errorMessage,
                tone = VexFeedbackTone.Error,
                actionLabel = if (state.showSignInAction) stringResource(R.string.login_button) else null,
                onActionClick = if (state.showSignInAction) onLoginClick else null,
                modifier = Modifier.padding(top = VexSpace.s4),
            )

            Spacer(Modifier.height(VexSpace.s6))

            VexButton(
                text = stringResource(R.string.register_button),
                onClick = onRegisterClick,
                variant = VexButtonVariant.Primary,
                enabled = state.canSubmit,
                loading = state.isLoading,
                shape = VexButtonShape.Boxed,
            )

            Spacer(Modifier.height(VexSpace.s6))

            HorizontalDivider(
                color = colors.border,
                thickness = 1.dp,
            )

            Spacer(Modifier.height(VexSpace.s6))

            VexButton(
                text = stringResource(R.string.google_sign_in),
                onClick = onGoogleClick,
                variant = VexButtonVariant.Outline,
                icon = R.drawable.ic_google,
                shape = VexButtonShape.Boxed,
            )
        },
        footerContent = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.already_have_account),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.text,
                )

                Spacer(Modifier.height(VexSpace.s3))

                VexButton(
                    text = stringResource(R.string.login_button),
                    onClick = onLoginClick,
                    variant = VexButtonVariant.Inverse,
                    shape = VexButtonShape.Boxed,
                )
            }
        },
    )
}

@Composable
private fun PasswordRequirements(password: String, modifier: Modifier = Modifier) {
    val colors = VexTheme.colors
    val rules = PasswordValidator.rules(password)

    Column(modifier = modifier) {
        rules.forEach { rule ->
            val color = if (rule.isMet) colors.success else colors.textMuted
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 2.dp),
            ) {
                Text(
                    text = if (rule.isMet) "✓" else "•",
                    color = color,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.width(20.dp),
                )
                Text(
                    text = rule.label,
                    color = color,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Preview(name = "RegisterScreen - Dark", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun RegisterScreenDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        RegisterScreen(
            state = RegisterUiState(),
            onEmailChange = {},
            onUsernameChange = {},
            onPasswordChange = {},
            onConfirmPasswordChange = {},
            onRegisterClick = {},
            onGoogleClick = {},
            onLoginClick = {},
        )
    }
}

@Preview(name = "RegisterScreen - Light", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun RegisterScreenLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        RegisterScreen(
            state = RegisterUiState(),
            onEmailChange = {},
            onUsernameChange = {},
            onPasswordChange = {},
            onConfirmPasswordChange = {},
            onRegisterClick = {},
            onGoogleClick = {},
            onLoginClick = {},
        )
    }
}
