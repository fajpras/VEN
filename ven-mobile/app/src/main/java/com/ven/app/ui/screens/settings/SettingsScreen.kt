package com.ven.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ven.app.R
import com.ven.app.ui.components.layout.VexTopBar
import com.ven.app.ui.components.ui.VexFeedbackBannerSlot
import com.ven.app.ui.components.ui.VexFeedbackTone
import com.ven.app.ui.components.ui.VexListRow
import com.ven.app.ui.components.ui.VexPopup
import com.ven.app.ui.components.ui.VexPopupTone
import com.ven.app.ui.components.ui.VexSectionLabel
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

/** Jenis pop-up sukses yang ditampilkan di atas [SettingsScreen]. */
enum class SettingsSuccessPopup {
    EmailChanged,
    PasswordChanged,
}

@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToChangeEmail: () -> Unit,
    onNavigateToChangePassword: () -> Unit,
    onNavigateToAccountStatus: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToTheme: () -> Unit,
    onNavigateToLanguage: () -> Unit,
    onNavigateToPrivacyPolicy: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onLogoutConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    isLoggingOut: Boolean = false,
    logoutError: String? = null,
    onDismissLogoutError: () -> Unit = {},
    successPopup: SettingsSuccessPopup? = null,
    onDismissSuccessPopup: () -> Unit = {},
    onSwitchAccountClick: (() -> Unit)? = null,
    onAddAccountClick: (() -> Unit)? = null,
) {
    val colors = VexTheme.colors
    var showLogoutDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.bg,
        topBar = {
            VexTopBar.Back(
                title = stringResource(R.string.settings_activity_title),
                onBackClick = onBackClick,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(colors.bg)
                .verticalScroll(rememberScrollState())
                .padding(bottom = VexSpace.s8),
        ) {
            VexSectionLabel(title = stringResource(R.string.settings_section_account))

            VexListRow(
                icon = R.drawable.ic_settings_profile,
                label = stringResource(R.string.settings_item_profile),
                onClick = onNavigateToProfile,
            )
            VexListRow(
                icon = R.drawable.ic_settings_email,
                label = stringResource(R.string.settings_item_change_email),
                onClick = onNavigateToChangeEmail,
            )
            VexListRow(
                icon = R.drawable.ic_settings_password,
                label = stringResource(R.string.settings_item_change_password),
                onClick = onNavigateToChangePassword,
            )
            VexListRow(
                icon = R.drawable.ic_settings_account_status,
                label = stringResource(R.string.settings_item_account_status),
                onClick = onNavigateToAccountStatus,
            )

            VexSectionLabel(title = stringResource(R.string.settings_section_interface))

            VexListRow(
                icon = R.drawable.ic_settings_theme,
                label = stringResource(R.string.settings_item_theme),
                onClick = onNavigateToTheme,
            )
            VexListRow(
                icon = R.drawable.ic_settings_language,
                label = stringResource(R.string.settings_item_language),
                onClick = onNavigateToLanguage,
            )

            VexSectionLabel(title = stringResource(R.string.settings_section_security_others))

            VexListRow(
                icon = R.drawable.ic_settings_privacy,
                label = stringResource(R.string.settings_item_privacy_policy),
                onClick = onNavigateToPrivacyPolicy,
            )
            VexListRow(
                icon = R.drawable.ic_settings_help,
                label = stringResource(R.string.settings_item_help),
                onClick = onNavigateToHelp,
            )

            VexSectionLabel(title = stringResource(R.string.settings_section_login))

            if (onSwitchAccountClick != null) {
                VexListRow(
                    icon = R.drawable.ic_settings_profile,
                    label = stringResource(R.string.settings_switch_account),
                    onClick = onSwitchAccountClick,
                )
            }
            if (onAddAccountClick != null) {
                VexListRow(
                    icon = R.drawable.ic_action_add,
                    label = stringResource(R.string.settings_add_account),
                    onClick = onAddAccountClick,
                )
            }

            VexListRow(
                icon = R.drawable.ic_settings_logout,
                label = stringResource(R.string.settings_item_logout),
                isDanger = true,
                onClick = {
                    onDismissLogoutError()
                    showLogoutDialog = true
                },
            )
        }

        if (showLogoutDialog) {
            LogoutConfirmationDialog(
                isLoading = isLoggingOut,
                errorMessage = logoutError,
                onConfirm = onLogoutConfirmed,
                onDismiss = {
                    if (!isLoggingOut) {
                        onDismissLogoutError()
                        showLogoutDialog = false
                    }
                },
            )
        }

        successPopup?.let { popup ->
            val (titleRes, msgRes) = when (popup) {
                SettingsSuccessPopup.EmailChanged ->
                    R.string.settings_email_changed_title to R.string.settings_email_changed_msg
                SettingsSuccessPopup.PasswordChanged ->
                    R.string.settings_password_changed_title to R.string.settings_password_changed_msg
            }
            VexPopup(
                onDismissRequest = onDismissSuccessPopup,
                icon = VexIcons.Check,
                tone = VexPopupTone.Success,
                title = stringResource(titleRes),
                message = stringResource(msgRes),
                confirmText = stringResource(R.string.common_done),
                onConfirm = onDismissSuccessPopup,
            )
        }
    }
}

@Composable
fun LogoutConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    errorMessage: String? = null,
) {
    VexPopup(
        onDismissRequest = onDismiss,
        modifier = modifier,
        icon = VexIcons.SettingsLogout,
        tone = VexPopupTone.Danger,
        title = stringResource(R.string.settings_logout_dialog_title),
        message = stringResource(R.string.settings_logout_dialog_msg),
        confirmText = stringResource(R.string.settings_logout_confirm),
        dismissText = stringResource(R.string.settings_logout_cancel),
        isLoading = isLoading,
        onConfirm = onConfirm,
        content = if (!errorMessage.isNullOrBlank()) {
            {
                VexFeedbackBannerSlot(
                    message = errorMessage,
                    tone = VexFeedbackTone.Error,
                )
            }
        } else {
            null
        },
    )
}

// ---------------------------------------------------------
// Previews
// ---------------------------------------------------------

@Preview(name = "Settings - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun SettingsDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        SettingsScreen(
            onBackClick = {},
            onNavigateToProfile = {},
            onNavigateToChangeEmail = {},
            onNavigateToChangePassword = {},
            onNavigateToAccountStatus = {},
            onNavigateToHistory = {},
            onNavigateToTheme = {},
            onNavigateToLanguage = {},
            onNavigateToPrivacyPolicy = {},
            onNavigateToHelp = {},
            onLogoutConfirmed = {},
        )
    }
}

@Preview(name = "Settings - Light Mode", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun SettingsLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        SettingsScreen(
            onBackClick = {},
            onNavigateToProfile = {},
            onNavigateToChangeEmail = {},
            onNavigateToChangePassword = {},
            onNavigateToAccountStatus = {},
            onNavigateToHistory = {},
            onNavigateToTheme = {},
            onNavigateToLanguage = {},
            onNavigateToPrivacyPolicy = {},
            onNavigateToHelp = {},
            onLogoutConfirmed = {},
        )
    }
}

@Preview(name = "Logout Dialog - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun LogoutDialogDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        LogoutConfirmationDialog(
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@Preview(name = "Logout Dialog - Light Mode", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun LogoutDialogLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        LogoutConfirmationDialog(
            onConfirm = {},
            onDismiss = {},
        )
    }
}
