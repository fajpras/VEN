package com.ven.app.ui.screens.maintenance

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ven.app.R
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private fun parseIsoTimestampMillis(raw: String): Long? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
    )

    for (pattern in patterns) {
        val parsed = runCatching {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                if (pattern.endsWith("'Z'")) {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
            }
            sdf.parse(trimmed)?.time
        }.getOrNull()
        if (parsed != null) return parsed
    }

    return null
}

private fun formatLocalSchedule(millis: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm z", Locale.getDefault()).apply {
        timeZone = TimeZone.getDefault()
    }
    return formatter.format(Date(millis))
}

/**
 * Layar penuh yang ditampilkan saat backend mengaktifkan Mode Maintenance (HTTP 503).
 * Menampilkan pesan admin, jadwal mulai/estimasi selesai (zona waktu perangkat), serta hitung mundur.
 */
@Composable
fun MaintenanceScreen(
    message: String,
    onRetry: suspend () -> Unit,
    modifier: Modifier = Modifier,
    startsAt: String = "",
    endsAt: String = "",
) {
    val colors = VexTheme.colors
    val scope = rememberCoroutineScope()
    var isChecking by remember { mutableStateOf(false) }

    val startsAtMillis = remember(startsAt) { parseIsoTimestampMillis(startsAt) }
    val endsAtMillis = remember(endsAt) { parseIsoTimestampMillis(endsAt) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(endsAtMillis) {
        if (endsAtMillis != null) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                if (nowMillis >= endsAtMillis) break
                delay(30_000L)
            }
        }
    }

    val remainingMinutes = remember(endsAtMillis, nowMillis) {
        if (endsAtMillis == null) {
            null
        } else {
            val diffMs = endsAtMillis - nowMillis
            if (diffMs > 0L) ((diffMs + 59_999L) / 60_000L) else 0L
        }
    }

    val displayMessage = message.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.maintenance_default_message)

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
                    val strokeWidth = size.minDimension * 0.085f
                    drawCircle(
                        color = iconTint,
                        radius = (size.minDimension - strokeWidth) / 2f,
                        style = Stroke(width = strokeWidth),
                    )
                    drawLine(
                        color = iconTint,
                        start = Offset(size.width / 2f, size.height * 0.28f),
                        end = Offset(size.width / 2f, size.height * 0.56f),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = iconTint,
                        radius = strokeWidth * 0.65f,
                        center = Offset(size.width / 2f, size.height * 0.72f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(VexSpace.s5))

            Text(
                text = stringResource(R.string.maintenance_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.text,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(VexSpace.s3))

            Text(
                text = displayMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
                textAlign = TextAlign.Center,
            )

            if (startsAtMillis != null || endsAtMillis != null) {
                Spacer(modifier = Modifier.height(VexSpace.s5))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(VexRadius.lg))
                        .background(colors.bg)
                        .border(1.dp, colors.border, RoundedCornerShape(VexRadius.lg))
                        .padding(horizontal = VexSpace.s4, vertical = VexSpace.s3),
                    verticalArrangement = Arrangement.spacedBy(VexSpace.s2),
                ) {
                    if (startsAtMillis != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.maintenance_starts_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textMuted,
                            )
                            Text(
                                text = formatLocalSchedule(startsAtMillis),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.text,
                            )
                        }
                    }

                    if (startsAtMillis != null && endsAtMillis != null) {
                        HorizontalDivider(color = colors.border)
                    }

                    if (endsAtMillis != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.maintenance_ends_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textMuted,
                            )
                            Text(
                                text = formatLocalSchedule(endsAtMillis),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary,
                            )
                        }

                        if (remainingMinutes != null && remainingMinutes > 0L) {
                            val hours = remainingMinutes / 60L
                            val mins = remainingMinutes % 60L
                            val countdownText = when {
                                hours > 0L && mins > 0L -> stringResource(
                                    R.string.maintenance_countdown_hours_minutes,
                                    hours,
                                    mins,
                                )
                                hours > 0L -> stringResource(R.string.maintenance_countdown_hours, hours)
                                else -> stringResource(R.string.maintenance_countdown_minutes, mins)
                            }
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(VexSpace.s6))

            Button(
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        color = colors.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.maintenance_retry),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}
