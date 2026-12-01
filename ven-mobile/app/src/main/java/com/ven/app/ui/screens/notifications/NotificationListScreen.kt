package com.ven.app.ui.screens.notifications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.unit.sp
import com.ven.app.R
import com.ven.app.data.api.ApiNotifikasi
import com.ven.app.data.api.NotifikasiItemModel
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonVariant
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
    var currentPage by remember { mutableIntStateOf(1) }
    var lastPage by remember { mutableIntStateOf(1) }
    var onlyUnread by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun fetchPage(page: Int, refresh: Boolean = false) {
        scope.launch {
            if (refresh) isRefreshing = true
            else if (page == 1) isLoading = true
            else isLoadingMore = true
            errorMessage = null

            ApiNotifikasi.getNotifikasi(page = page)
                .onSuccess { payload ->
                    items = if (page == 1) payload.data else (items + payload.data).distinctBy { it.id }
                    unreadCount = payload.unreadCount
                    currentPage = payload.currentPage
                    lastPage = payload.lastPage
                }
                .onFailure { err ->
                    errorMessage = err.message ?: "Gagal memuat notifikasi."
                }

            isLoading = false
            isRefreshing = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(Unit) {
        fetchPage(page = 1)
    }

    val visibleItems = remember(items, onlyUnread) {
        if (onlyUnread) items.filter { !it.dibaca } else items
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding(),
    ) {
        // Header modern dengan badge unread & tombol Tandai Semua
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VexSpace.s3, vertical = VexSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_action_back),
                        contentDescription = "Kembali",
                        tint = colors.text,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Notifikasi",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.text,
                        )
                        if (unreadCount > 0) {
                            Surface(
                                color = colors.primary,
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = if (unreadCount > 0) "$unreadCount pembaruan ruang privat belum dibaca" else "Semua notifikasi sudah terbaca",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                    )
                }
            }

            if (unreadCount > 0) {
                Surface(
                    onClick = {
                        items = items.map { it.copy(dibaca = true) }
                        unreadCount = 0
                        scope.launch { ApiNotifikasi.tandaiSemuaTerbaca() }
                    },
                    color = colors.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = "Baca Semua",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primaryText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Filter cepat: Semua vs Belum Dibaca
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VexSpace.s4)
                .padding(bottom = VexSpace.s2),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = !onlyUnread,
                onClick = { onlyUnread = false },
                label = { Text("Semua (${items.size})", style = MaterialTheme.typography.labelMedium) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.primary.copy(alpha = 0.16f),
                    selectedLabelColor = colors.primaryText,
                ),
            )
            FilterChip(
                selected = onlyUnread,
                onClick = { onlyUnread = true },
                label = { Text("Belum Dibaca ($unreadCount)", style = MaterialTheme.typography.labelMedium) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.primary.copy(alpha = 0.16f),
                    selectedLabelColor = colors.primaryText,
                ),
            )
        }

        HorizontalDivider(thickness = 1.dp, color = colors.border)

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { fetchPage(page = 1, refresh = true) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                isLoading && items.isEmpty() -> {
                    val visual = VenStatusIconMapper.forUiState(VenUiStateKind.LOADING, colors)
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = visual.fgColor,
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(visual.label, style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                    }
                }

                errorMessage != null && items.isEmpty() -> {
                    val visual = VenStatusIconMapper.forUiState(VenUiStateKind.ERROR, colors)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(visual.bgColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(id = visual.iconRes),
                                contentDescription = visual.label,
                                tint = visual.fgColor,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = errorMessage ?: visual.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        VexButton(
                            text = "Coba Lagi",
                            onClick = { fetchPage(page = 1) },
                            variant = VexButtonVariant.Outline,
                        )
                    }
                }

                visibleItems.isEmpty() -> {
                    val visual = VenStatusIconMapper.forUiState(VenUiStateKind.EMPTY, colors)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(colors.surface)
                                .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(id = visual.iconRes),
                                contentDescription = visual.label,
                                tint = colors.textMuted,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (onlyUnread) "Tidak ada notifikasi belum dibaca" else "Belum ada notifikasi",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.text,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Pembaruan pengajuan dan pengingat sesi Ruang Privat akan muncul di sini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(VexSpace.s4),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(visibleItems, key = { it.id }) { item ->
                            ModernNotificationCard(
                                item = item,
                                onClick = {
                                    if (!item.dibaca) {
                                        items = items.map { if (it.id == item.id) it.copy(dibaca = true) else it }
                                        unreadCount = (unreadCount - 1).coerceAtLeast(0)
                                        scope.launch {
                                            ApiNotifikasi.tandaiTerbaca(item.id).onSuccess { res ->
                                                unreadCount = res.unreadCount
                                            }
                                        }
                                    }
                                    onOpenScheduleDeepLink(item.idUndangan)
                                },
                            )
                        }

                        if (!onlyUnread && currentPage < lastPage) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isLoadingMore) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.primaryText,
                                        )
                                    } else {
                                        TextButton(onClick = { fetchPage(page = currentPage + 1) }) {
                                            Text("Muat lebih banyak", color = colors.primaryText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernNotificationCard(
    item: NotifikasiItemModel,
    onClick: () -> Unit,
) {
    val colors = VexTheme.colors
    val (statusKey, categoryLabel) = when (item.event) {
        "pengajuan_disetujui" -> "disetujui" to "Disetujui"
        "undangan_diterima" -> "disetujui" to "Undangan Diterima"
        "pengajuan_ditolak" -> "ditolak" to "Ditolak"
        "pengajuan_dibatalkan" -> "dibatalkan" to "Dibatalkan"
        "pengingat_sesi" -> "disetujui" to "Pengingat Sesi"
        "pengajuan_dibuat" -> "diproses" to "Pengajuan Baru"
        else -> "diproses" to "Info Sesi"
    }
    val visual = VenStatusIconMapper.forInvitationStatus(
        status = statusKey,
        bisaMasuk = item.event == "pengingat_sesi",
        colors = colors,
    )

    val isUnread = !item.dibaca

    Surface(
        shape = RoundedCornerShape(VexRadius.lg),
        color = if (isUnread) colors.primary.copy(alpha = 0.07f) else colors.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isUnread) colors.primary.copy(alpha = 0.35f) else colors.border,
        ),
        shadowElevation = if (isUnread) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            // Garis aksen kiri untuk notifikasi belum dibaca
            if (isUnread) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(colors.primary),
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = VexSpace.s4, vertical = 14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Wadah ikon modern berbingkai lembut
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = visual.bgColor,
                    border = BorderStroke(1.dp, visual.fgColor.copy(alpha = 0.25f)),
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = visual.iconRes),
                            contentDescription = categoryLabel,
                            tint = visual.fgColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Baris atas: badge kategori + waktu dibuat
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = visual.bgColor,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = categoryLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = visual.fgColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (!item.dibuatPada.isNullOrBlank()) {
                                Text(
                                    text = item.dibuatPada,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted,
                                )
                            }
                            if (isUnread) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary),
                                )
                            }
                        }
                    }

                    // Judul notifikasi
                    Text(
                        text = item.judul,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    // Pesan detail
                    Text(
                        text = item.pesan,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = colors.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )

                    // Footer: nama pameran & jadwal sesi WIB
                    if (!item.judulPameran.isNullOrBlank() || !item.waktuWib.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!item.judulPameran.isNullOrBlank()) {
                                Text(
                                    text = item.judulPameran,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                            }
                            if (!item.waktuWib.isNullOrBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = item.waktuWib,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
