package com.ven.app.ui.screens.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ven.app.R
import com.ven.app.data.api.AppUpdateState
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme
import kotlinx.coroutines.launch

/**
 * Membuka tautan pembaruan aplikasi secara aman (hanya skema http/https),
 * dengan fallback ke halaman Google Play Store aplikasi jika tautan kosong.
 */
fun openAppUpdateUrl(context: Context, updateUrl: String) {
    val trimmed = updateUrl.trim()
    val safeUrl = if (
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://play.google.com/store/apps/details?id=${context.packageName}"
    }

    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

/**
 * Layar penuh yang memblokir akses ketika versi aplikasi berada di bawah `min_version_code`
 * atau server mengembalikan HTTP 426 (`UPDATE_REQUIRED`).
 */
@Composable
fun ForceUpdateScreen(
    state: AppUpdateState,
    onRetry: suspend () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isChecking by remember { mutableStateOf(false) }

    val displayMessage = state.message.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.app_update_force_default_message)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .systemBarsPadding()
            .padding(horizontal = VexSpace.s6),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(VexRadius.xl))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(VexRadius.xl))
                .padding(horizontal = VexSpace.s6, vertical = VexSpace.s8),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(colors.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                val iconTint = colors.primary
                Canvas(modifier = Modifier.size(34.dp)) {
                    val stroke = size.minDimension * 0.09f
                    val cx = size.width / 2f
                    // Panah naik (ikon update)
                    drawLine(
                        color = iconTint,
                        start = Offset(cx, size.height * 0.72f),
                        end = Offset(cx, size.height * 0.22f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = iconTint,
                        start = Offset(cx, size.height * 0.22f),
                        end = Offset(size.width * 0.28f, size.height * 0.44f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = iconTint,
                        start = Offset(cx, size.height * 0.22f),
                        end = Offset(size.width * 0.72f, size.height * 0.44f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = iconTint,
                        start = Offset(size.width * 0.22f, size.height * 0.85f),
                        end = Offset(size.width * 0.78f, size.height * 0.85f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }

            Spacer(modifier = Modifier.height(VexSpace.s5))

            Text(
                text = stringResource(R.string.app_update_force_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.text,
                textAlign = TextAlign.Center,
            )

            if (state.latestVersionName.isNotBlank()) {
                Spacer(modifier = Modifier.height(VexSpace.s2))
                Text(
                    text = stringResource(R.string.app_update_version_badge, state.latestVersionName),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primary,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(VexSpace.s3))

            Text(
                text = displayMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(VexSpace.s6))

            Button(
                onClick = { openAppUpdateUrl(context, state.updateUrl) },
                shape = RoundedCornerShape(VexRadius.full),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_update_action_now),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            Spacer(modifier = Modifier.height(VexSpace.s3))

            OutlinedButton(
                onClick = {
                    if (!isChecking) {
                        isChecking = true
                        scope.launch {
                            try {
                                onRetry()
                            } finally {
                                isChecking = false
                            }
                        }
                    }
                },
                enabled = !isChecking,
                shape = RoundedCornerShape(VexRadius.full),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        color = colors.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.maintenance_retry),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.text,
                    )
                }
            }
        }
    }
}

/**
 * Dialog imbauan pembaruan opsional (Soft Update) yang dapat ditutup pengguna dengan tombol "Nanti".
 */
@Composable
fun OptionalUpdateDialog(
    state: AppUpdateState,
    onDismiss: () -> Unit,
) {
    val colors = VexTheme.colors
    val context = LocalContext.current
    val displayMessage = state.message.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.app_update_optional_default_message)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.text,
        textContentColor = colors.textMuted,
        shape = RoundedCornerShape(VexRadius.xl),
        title = {
            Column {
                Text(
                    text = stringResource(R.string.app_update_optional_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.text,
                )
                if (state.latestVersionName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.app_update_version_badge, state.latestVersionName),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primary,
                    )
                }
            }
        },
        text = {
            Text(
                text = displayMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    openAppUpdateUrl(context, state.updateUrl)
                    onDismiss()
                },
                shape = RoundedCornerShape(VexRadius.full),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text(
                    text = stringResource(R.string.app_update_action_now),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.app_update_action_later),
                    color = colors.textMuted,
                )
            }
        },
    )
}
