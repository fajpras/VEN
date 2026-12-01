package com.ven.app.ui.screens.schedule.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
    onCopyLink: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    voiceStatus: VoiceSesi = VoiceSesi.Jeda,
) {
    val colors = VexTheme.colors
    val canJoin = event.isApproved && !event.isExpired && event.bisaMasuk
    val statusVisual = VenStatusIconMapper.forEvent(event, colors)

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
            // Banner ringkas (21:9 agar hemat ruang vertikal & langsung fokus ke detail + tombol aksi)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(21f / 9f)
                    .clip(RoundedCornerShape(VexRadius.md)),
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
                    Image(
                        painter = painterResource(id = event.bannerRes),
                        contentDescription = event.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }

                // Status pill di pojok kiri atas banner (via VenStatusIconMapper)
                Surface(
                    color = statusVisual.bgColor.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(id = statusVisual.iconRes),
                            contentDescription = statusVisual.label,
                            tint = statusVisual.fgColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = statusVisual.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusVisual.fgColor,
                        )
                    }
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
                            text = "Jadwal Sesi",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted,
                        )
                        Surface(
                            color = colors.primary.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "${event.durationMinutes} menit",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Text(
                        text = "${event.fullDateFormatted} WIB",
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
                            text = "Catatan",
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

            if (canJoin && event.roomId != null) {
                VoiceChatPanel(status = voiceStatus)
                Spacer(modifier = Modifier.height(VexSpace.s4))
            }

            val primaryButtonText = when {
                event.isExpired -> stringResource(R.string.schedule_session_expired)
                event.isApproved && event.bisaMasuk -> "Masuk Ruang Privat"
                event.isApproved -> "Belum Waktunya Masuk"
                else -> stringResource(R.string.schedule_waiting_approval)
            }

            VexButton(
                text = primaryButtonText,
                onClick = onJoinRoom,
                enabled = canJoin,
                variant = VexButtonVariant.Primary,
                modifier = Modifier.fillMaxWidth(),
            )

            val showCopy = event.isApproved && !event.isExpired && !event.deepLink.isNullOrBlank()
            val showCancel = onCancelSession != null && !event.isExpired && (event.status == "diproses" || event.status == "disetujui")

            if (showCopy || showCancel) {
                Spacer(modifier = Modifier.height(VexSpace.s3))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VexSpace.s3),
                ) {
                    if (showCopy) {
                        VexButton(
                            text = "Salin Link",
                            onClick = { event.deepLink?.let(onCopyLink) },
                            variant = VexButtonVariant.Outline,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (showCancel) {
                        VexButton(
                            text = "Batalkan",
                            onClick = { onCancelSession?.invoke() },
                            variant = VexButtonVariant.Danger,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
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
                timeText = "02:00 PM",
                fullDateFormatted = "24 Sep 2026, 14:00",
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
