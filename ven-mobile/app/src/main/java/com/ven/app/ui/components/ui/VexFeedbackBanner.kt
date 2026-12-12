package com.ven.app.ui.components.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.ven.app.ui.icons.VexIcon
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSize
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

enum class VexFeedbackTone {
    Success,
    Error,
    Warning,
    Info,
}

/**
 * Banner umpan balik terpadu (Sukses, Error, Peringatan, Info) berbasis token resmi `DESIGN.md`:
 * - Teks isi memakai `colors.text` agar nyaman dibaca pada Dark & Light mode.
 * - Aksen semantik (`successText`, `dangerText`, `accentWarning`, `primaryText`) menandai status
 *   secara tenang lewat tint halus, border tipis, dan lencana ikon.
 */
@Composable
fun VexFeedbackBanner(
    message: String,
    tone: VexFeedbackTone,
    modifier: Modifier = Modifier,
    title: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val colors = VexTheme.colors
    val accent = when (tone) {
        VexFeedbackTone.Success -> colors.successText
        VexFeedbackTone.Error -> colors.dangerText
        VexFeedbackTone.Warning -> colors.accentWarning
        VexFeedbackTone.Info -> colors.primaryText
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(VexRadius.md),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(VexSize.strokeThin, accent.copy(alpha = 0.26f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VexSpace.s4, vertical = VexSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(VexSize.feedbackBadge)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                if (tone == VexFeedbackTone.Success) {
                    VexIcon(
                        id = VexIcons.Check,
                        contentDescription = null,
                        tint = accent,
                        size = VexSize.feedbackIcon,
                    )
                } else {
                    Text(
                        text = if (tone == VexFeedbackTone.Info) "i" else "!",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        color = accent,
                    )
                }
            }

            Spacer(modifier = Modifier.width(VexSpace.s3))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(VexSpace.s1 / 2),
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = accent,
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.text,
                )
            }

            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                Spacer(modifier = Modifier.width(VexSpace.s2))
                TextButton(onClick = onActionClick) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = accent,
                    )
                }
            }
        }
    }
}

/**
 * Pembungkus [VexFeedbackBanner] dengan transisi [AnimatedVisibility] halus
 * sehingga banner tidak muncul/hilang secara mendadak.
 */
@Composable
fun VexFeedbackBannerSlot(
    message: String?,
    tone: VexFeedbackTone,
    modifier: Modifier = Modifier,
    title: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        if (!message.isNullOrBlank()) {
            VexFeedbackBanner(
                message = message,
                tone = tone,
                title = title,
                actionLabel = actionLabel,
                onActionClick = onActionClick,
            )
        }
    }
}

@Preview(name = "VexFeedbackBanner - Dark", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun VexFeedbackBannerDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        Column(modifier = Modifier.padding(VexSpace.s4)) {
            VexFeedbackBanner(
                message = "Kode verifikasi baru telah dikirim ke email Anda.",
                tone = VexFeedbackTone.Success,
            )
            Spacer(modifier = Modifier.height(VexSpace.s3))
            VexFeedbackBanner(
                message = "Email ini sudah terdaftar. Gunakan email lain atau masuk ke akun Anda.",
                tone = VexFeedbackTone.Error,
            )
        }
    }
}

@Preview(name = "VexFeedbackBanner - Light", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun VexFeedbackBannerLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        Column(modifier = Modifier.padding(VexSpace.s4)) {
            VexFeedbackBanner(
                message = "A new verification code has been sent to your email.",
                tone = VexFeedbackTone.Success,
            )
            Spacer(modifier = Modifier.height(VexSpace.s3))
            VexFeedbackBanner(
                message = "Unable to reach the server. Please check your internet connection.",
                tone = VexFeedbackTone.Error,
                actionLabel = "Retry",
                onActionClick = {},
            )
        }
    }
}
