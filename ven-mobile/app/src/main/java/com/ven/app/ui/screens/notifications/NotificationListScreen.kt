package com.ven.app.ui.screens.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ven.app.R
import com.ven.app.data.api.ApiNotifikasi
import com.ven.app.data.api.NotifikasiItemModel
import com.ven.app.ui.icons.VenStatusIconMapper
import com.ven.app.ui.icons.VenUiStateKind
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationListScreen(
    onBackClick: () -> Unit,
    onOpenScheduleDeepLink: (idUndangan: Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<NotifikasiItemModel>>(emptyList()) }
    var unreadCount by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun load(refresh: Boolean = false) {
        scope.launch {
            if (refresh) isRefreshing = true else isLoading = true
            errorMessage = null
            ApiNotifikasi.getNotifikasi(page = 1, perPage = 30)
                .onSuccess { page ->
                    items = page.data
                    unreadCount = page.unreadCount
                }
                .onFailure { err ->
                    errorMessage = err.message ?: "Gagal memuat notifikasi."
                }
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VexSpace.s3, vertical = VexSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_action_back),
                        contentDescription = "Kembali",
                        tint = colors.text,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Notifikasi",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text,
                )
                if (unreadCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    val badge = VenStatusIconMapper.forNotificationBadge(unreadCount, colors)
                    Surface(
                        color = badge.bgColor,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = badge.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = badge.fgColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            if (unreadCount > 0) {
                TextButton(
                    onClick = {
                        scope.launch {
                            ApiNotifikasi.tandaiSemuaTerbaca().onSuccess {
                                unreadCount = 0
                                items = items.map { it.copy(dibaca = true) }
                            }
                        }
                    },
                ) {
                    Text(
                        text = "Tandai semua",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primaryText,
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = colors.border)

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { load(refresh = true) },
            modifier = Modifier.weight(1f),
        ) {
            when {
                isLoading -> {
                    val visual = VenStatusIconMapper.forUiState(VenUiStateKind.LOADING, colors)
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(color = visual.fgColor, strokeWidth = 2.5.dp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = visual.label, color = colors.textMuted)
                    }
                }

                errorMessage != null -> {
                    val visual = VenStatusIconMapper.forUiState(VenUiStateKind.ERROR, colors)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            painter = painterResource(id = visual.iconRes),
                            contentDescription = visual.label,
                            tint = visual.fgColor,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = errorMessage ?: visual.label, color = colors.textMuted)
                        Spacer(modifier = Modifier.height(10.dp))
                        TextButton(onClick = { load() }) {
                            Text("Coba lagi", color = colors.primaryText)
                        }
                    }
                }

                items.isEmpty() -> {
                    val visual = VenStatusIconMapper.forUiState(VenUiStateKind.EMPTY, colors)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            painter = painterResource(id = visual.iconRes),
                            contentDescription = visual.label,
                            tint = visual.fgColor,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = "Belum ada notifikasi ruang privat.", color = colors.textMuted)
                    }
                }

                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(items, key = { it.id }) { notif ->
                            val statusKey = when (notif.event) {
                                "pengajuan_disetujui", "undangan_diterima" -> "disetujui"
                                "pengajuan_ditolak" -> "ditolak"
                                "pengajuan_dibatalkan" -> "dibatalkan"
                                "pengingat_sesi" -> "disetujui"
                                else -> "diproses"
                            }
                            val visual = VenStatusIconMapper.forInvitationStatus(
                                status = statusKey,
                                bisaMasuk = notif.event == "pengingat_sesi",
                                colors = colors,
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (!notif.dibaca) colors.primary.copy(alpha = 0.06f) else colors.bg,
                                    )
                                    .clickable {
                                        if (!notif.dibaca) {
                                            scope.launch {
                                                ApiNotifikasi.tandaiTerbaca(notif.id).onSuccess { res ->
                                                    unreadCount = res.unreadCount
                                                    items = items.map {
                                                        if (it.id == notif.id) it.copy(dibaca = true) else it
                                                    }
                                                }
                                            }
                                        }
                                        onOpenScheduleDeepLink(notif.idUndangan)
                                    }
                                    .padding(horizontal = VexSpace.s5, vertical = VexSpace.s3),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(VexRadius.md))
                                        .background(visual.bgColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(id = visual.iconRes),
                                        contentDescription = visual.label,
                                        tint = visual.fgColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }

                                Spacer(modifier = Modifier.width(VexSpace.s3))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = notif.judul,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (!notif.dibaca) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = colors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (!notif.dibaca) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.primary),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = notif.pesan,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    notif.dibuatPada?.let { ts ->
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = ts,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted,
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 1.dp, color = colors.border)
                        }
                    }
                }
            }
        }
    }
}
