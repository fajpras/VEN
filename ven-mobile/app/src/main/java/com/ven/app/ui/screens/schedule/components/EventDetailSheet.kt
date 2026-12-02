package com.ven.app.ui.screens.schedule.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.ven.app.ui.icons.VenStatusIconMapper
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ven.app.R
import com.ven.app.ui.components.ui.VexBottomSheet
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonVariant
import com.ven.app.ui.components.ui.rememberAsyncImageBitmap
import com.ven.app.ui.screens.schedule.ScheduleEventItem
import com.ven.app.ui.screens.voice.VoiceChatPanel
import com.ven.app.ui.screens.voice.VoiceSesi
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailSheet(
    event: ScheduleEventItem,
    onDismissRequest: () -> Unit,
    onJoinRoom: () -> Unit,
    onCancelSession: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    voiceStatus: VoiceSesi = VoiceSesi.Jeda,
) {
    val colors = VexTheme.colors
    val canJoin = event.isApproved && !event.isExpired && event.bisaMasuk

    VexBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = VexSpace.s5)
                .padding(bottom = VexSpace.s6)
                .navigationBarsPadding(),
        ) {
            // Banner ringkas (21:9 dengan bingkai & latar kontras agar selalu tampak jelas)
            val bannerShape = RoundedCornerShape(VexRadius.md)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(21f / 9f)
                    .clip(bannerShape)
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            colors = listOf(
                                colors.primary.copy(alpha = 0.14f),
                                colors.surfaceInput,
                            ),
                        ),
                    )
                    .border(1.dp, colors.border.copy(alpha = 0.8f), bannerShape),
                contentAlignment = Alignment.Center,
            ) {
                val bitmap = rememberAsyncImageBitmap(event.bannerUrl)
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = event.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    val isLogoFallback = event.bannerRes == R.drawable.logo_ven
                    Image(
                        painter = painterResource(id = event.bannerRes),
                        contentDescription = event.title,
                        modifier = if (isLogoFallback) {
                            Modifier
                                .fillMaxSize()
                                .padding(horizontal = 48.dp, vertical = 22.dp)
                        } else {
                            Modifier.fillMaxSize()
                        },
                        contentScale = if (isLogoFallback) ContentScale.Fit else ContentScale.Crop,
                    )
                }
            }

            Spacer(modifier = Modifier.height(VexSpace.s4))

            Text(
                text = event.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(VexSpace.s3))

            // Kartu ringkasan jadwal & catatan yang mudah dipindai
            Surface(
                shape = RoundedCornerShape(VexRadius.md),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(VexSpace.s4),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.schedule_detail_session_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted,
                        )
                        Text(
                            text = stringResource(R.string.schedule_estimated_duration, event.durationMinutes),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                        )
                    }

                    Text(
                        text = event.fullDateFormatted,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.text,
                    )

                    if (!event.note.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(colors.border.copy(alpha = 0.6f)),
                        )
                        Text(
                            text = stringResource(R.string.schedule_detail_note_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted,
                        )
                        Text(
                            text = event.note,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                            color = colors.text,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(VexSpace.s4))

            val primaryButtonText = when {
                event.isExpired -> stringResource(R.string.schedule_session_expired)
                event.isApproved && event.bisaMasuk -> stringResource(R.string.schedule_join_room)
                event.isApproved -> stringResource(R.string.schedule_not_time_yet)
                else -> stringResource(R.string.schedule_waiting_approval)
            }

            VexButton(
                text = primaryButtonText,
                onClick = onJoinRoom,
                enabled = canJoin,
                variant = VexButtonVariant.Primary,
                modifier = Modifier.fillMaxWidth(),
            )

            val showCancel = onCancelSession != null && !event.isExpired && (event.status == "diproses" || event.status == "disetujui")

            if (showCancel) {
                Spacer(modifier = Modifier.height(VexSpace.s3))
                VexButton(
                    text = stringResource(R.string.schedule_cancel_session),
                    onClick = { onCancelSession?.invoke() },
                    variant = VexButtonVariant.Danger,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Preview(name = "EventDetailSheet Approved - Dark Mode")
@Composable
private fun EventDetailSheetApprovedPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        EventDetailSheet(
            event = ScheduleEventItem(
                id = "1",
                title = "Open Source Competition",
                dateText = "24 Sep 2026",
                timeText = "14:00",
                fullDateFormatted = "Thursday, 24 September 2026, 14:00",
                isApproved = true,
                bisaMasuk = true,
                note = "Diskusi karya pameran virtual.",
            ),
            onDismissRequest = {},
            onJoinRoom = {},
            onCancelSession = {},
        )
    }
}
