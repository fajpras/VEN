package com.ven.app.ui.components.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ven.app.ui.icons.VexIcon
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSize
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

/** Variasi nada visual dan semantik untuk [VexPopup]. */
enum class VexPopupTone {
    Neutral,
    Primary,
    Success,
    Warning,
    Danger,
}

/** Tata letak tombol aksi pada [VexPopup] ketika terdapat dua tombol. */
enum class VexPopupButtonLayout {
    Horizontal,
    Vertical,
}

/**
 * Kontainer pop-up modal terpusat yang dapat dipakai ulang untuk konten kustom
 * (seperti verifikasi OTP atau form singkat) dengan gaya card VEN yang seragam.
 */
@Composable
fun VexPopupContainer(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VexTheme.colors
    val shape = RoundedCornerShape(VexRadius.lg)

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = VexSpace.s6)
                .widthIn(max = VexSize.popupMaxWidth),
            shape = shape,
            color = colors.surface,
            contentColor = colors.text,
            border = BorderStroke(1.dp, colors.border),
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = VexSpace.s6,
                        end = VexSpace.s6,
                        top = VexSpace.s8,
                        bottom = VexSpace.s6,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content,
            )
        }
    }
}

/**
 * Komponen pop-up modal standar VEN yang mendukung:
 * - Lencana ikon lingkaran ber-outline dengan warna nada semantik [VexPopupTone].
 * - Judul dan pesan rata tengah.
 * - Slot konten tambahan opsional.
 * - 1 atau 2 tombol aksi berbentuk [VexButtonShape.Boxed] (sejajar atau bertumpuk).
 */
@Composable
fun VexPopup(
    onDismissRequest: () -> Unit,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    @DrawableRes icon: Int? = null,
    tone: VexPopupTone = VexPopupTone.Neutral,
    confirmVariant: VexButtonVariant? = null,
    dismissText: String? = null,
    onDismissButtonClick: () -> Unit = onDismissRequest,
    buttonLayout: VexPopupButtonLayout = VexPopupButtonLayout.Horizontal,
    isLoading: Boolean = false,
    confirmEnabled: Boolean = true,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = VexTheme.colors

    val (iconColor, iconBg, defaultConfirmVariant) = when (tone) {
        VexPopupTone.Success -> Triple(
            colors.success,
            colors.success.copy(alpha = 0.10f),
            VexButtonVariant.Inverse,
        )
        VexPopupTone.Danger -> Triple(
            colors.danger,
            colors.danger.copy(alpha = 0.10f),
            VexButtonVariant.Danger,
        )
        VexPopupTone.Warning -> Triple(
            colors.accentWarning,
            colors.accentWarning.copy(alpha = 0.10f),
            VexButtonVariant.Primary,
        )
        VexPopupTone.Primary -> Triple(
            colors.primary,
            colors.primary.copy(alpha = 0.10f),
            VexButtonVariant.Primary,
        )
        VexPopupTone.Neutral -> Triple(
            colors.text,
            Color.Transparent,
            VexButtonVariant.Inverse,
        )
    }

    val resolvedConfirmVariant = confirmVariant ?: defaultConfirmVariant

    VexPopupContainer(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        dismissOnBackPress = dismissOnBackPress && !isLoading,
        dismissOnClickOutside = dismissOnClickOutside && !isLoading,
    ) {
        if (icon != null && icon != 0) {
            Box(
                modifier = Modifier
                    .size(VexSize.popupIconBadge)
                    .clip(CircleShape)
                    .background(iconBg)
                    .border(VexSize.popupIconStroke, iconColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                VexIcon(
                    id = icon,
                    contentDescription = null,
                    tint = iconColor,
                    size = VexSize.iconLg,
                )
            }
            Spacer(modifier = Modifier.height(VexSpace.s5))
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.text,
            textAlign = TextAlign.Center,
        )

        if (!message.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(VexSpace.s3))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }

        if (content != null) {
            Spacer(modifier = Modifier.height(VexSpace.s4))
            content()
        }

        Spacer(modifier = Modifier.height(VexSpace.s6))

        if (dismissText == null) {
            VexButton(
                text = confirmText,
                onClick = onConfirm,
                variant = resolvedConfirmVariant,
                shape = VexButtonShape.Boxed,
                enabled = confirmEnabled,
                loading = isLoading,
            )
        } else {
            when (buttonLayout) {
                VexPopupButtonLayout.Horizontal -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(VexSpace.s3),
                    ) {
                        VexButton(
                            text = dismissText,
                            onClick = onDismissButtonClick,
                            variant = VexButtonVariant.Outline,
                            shape = VexButtonShape.Boxed,
                            enabled = !isLoading,
                            modifier = Modifier.weight(1f),
                        )
                        VexButton(
                            text = confirmText,
                            onClick = onConfirm,
                            variant = resolvedConfirmVariant,
                            shape = VexButtonShape.Boxed,
                            enabled = confirmEnabled,
                            loading = isLoading,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                VexPopupButtonLayout.Vertical -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(VexSpace.s2),
                    ) {
                        VexButton(
                            text = confirmText,
                            onClick = onConfirm,
                            variant = resolvedConfirmVariant,
                            shape = VexButtonShape.Boxed,
                            enabled = confirmEnabled,
                            loading = isLoading,
                        )
                        VexButton(
                            text = dismissText,
                            onClick = onDismissButtonClick,
                            variant = VexButtonVariant.Outline,
                            shape = VexButtonShape.Boxed,
                            enabled = !isLoading,
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "VexPopup Success - Dark", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun VexPopupSuccessDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        VexPopup(
            onDismissRequest = {},
            icon = VexIcons.Check,
            tone = VexPopupTone.Success,
            title = "Email changed successfully",
            message = "Your email address has been updated.\nYou can now use it to log in.",
            confirmText = "Done",
            onConfirm = {},
        )
    }
}

@Preview(name = "VexPopup Success - Light", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun VexPopupSuccessLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        VexPopup(
            onDismissRequest = {},
            icon = VexIcons.Check,
            tone = VexPopupTone.Success,
            title = "Email changed successfully",
            message = "Your email address has been updated.\nYou can now use it to log in.",
            confirmText = "Done",
            onConfirm = {},
        )
    }
}

@Preview(name = "VexPopup Danger - Dark", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun VexPopupDangerDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        VexPopup(
            onDismissRequest = {},
            icon = VexIcons.SettingsLogout,
            tone = VexPopupTone.Danger,
            title = "Log Out",
            message = "Are you sure you want to log out of your account?",
            confirmText = "Log Out",
            dismissText = "Cancel",
            onConfirm = {},
        )
    }
}

@Preview(name = "VexPopup Danger - Light", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun VexPopupDangerLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        VexPopup(
            onDismissRequest = {},
            icon = VexIcons.SettingsLogout,
            tone = VexPopupTone.Danger,
            title = "Log Out",
            message = "Are you sure you want to log out of your account?",
            confirmText = "Log Out",
            dismissText = "Cancel",
            onConfirm = {},
        )
    }
}

@Preview(name = "VexPopup Loading - Dark", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun VexPopupLoadingDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        VexPopup(
            onDismissRequest = {},
            icon = VexIcons.SettingsAccountStatus,
            tone = VexPopupTone.Danger,
            title = "Confirm Account Deactivation",
            message = "Are you sure you want to temporarily deactivate your account?",
            confirmText = "Yes",
            dismissText = "Cancel",
            isLoading = true,
            onConfirm = {},
        )
    }
}
