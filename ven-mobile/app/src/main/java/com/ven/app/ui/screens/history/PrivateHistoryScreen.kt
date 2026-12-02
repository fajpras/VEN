package com.ven.app.ui.screens.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ven.app.R
import com.ven.app.data.api.ApiUndangan
import com.ven.app.data.api.models.RiwayatPengajuanItemModel
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonVariant
import com.ven.app.ui.icons.VenStatusIconMapper
import com.ven.app.ui.icons.VenUiStateKind
import com.ven.app.ui.icons.VenUserRoleKind
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme
import com.ven.app.util.DateFormatter
import kotlinx.coroutines.launch

private val RoleFilters = listOf(
    null to "Semua Peran",
    "kreator" to "Kreator",
    "pengunjung" to "Pengunjung",
)

private val StatusFilters = listOf(
    null to "Semua Status",
    "disetujui" to "Disetujui",
    "diproses" to "Menunggu",
    "ditolak" to "Ditolak",
    "dibatalkan" to "Dibatalkan",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateHistoryScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val scope = rememberCoroutineScope()

    var selectedRole by remember { mutableStateOf<String?>(null) }
    var selectedStatus by remember { mutableStateOf<String?>(null) }

    var items by remember { mutableStateOf<List<RiwayatPengajuanItemModel>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    var lastPage by remember { mutableIntStateOf(1) }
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

            ApiUndangan.getRiwayat(
                status = selectedStatus,
                peran = selectedRole,
                page = page,
            ).onSuccess { res ->
                items = if (page == 1) res.data else (items + res.data).distinctBy { it.idUndangan }
                currentPage = res.currentPage
                lastPage = res.lastPage
            }.onFailure { err ->
                errorMessage = err.message ?: "Gagal memuat riwayat pengajuan."
            }

            isLoading = false
            isRefreshing = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(selectedRole, selectedStatus) {
        fetchPage(page = 1)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VexSpace.s3, vertical = VexSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_action_back),
                    contentDescription = "Kembali",
                    tint = colors.text,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Riwayat Pengajuan Privat",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.text,
            )
        }

        // Filter Peran
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = VexSpace.s4),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RoleFilters.forEach { (key, label) ->
                val selected = selectedRole == key
                FilterChip(
                    selected = selected,
                    onClick = { selectedRole = key },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.primary.copy(alpha = 0.16f),
                        selectedLabelColor = colors.primaryText,
                    ),
                )
            }
        }

        // Filter Status
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = VexSpace.s4)
                .padding(bottom = VexSpace.s2),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusFilters.forEach { (key, label) ->
                val selected = selectedStatus == key
                FilterChip(
                    selected = selected,
                    onClick = { selectedStatus = key },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.primary.copy(alpha = 0.16f),
                        selectedLabelColor = colors.primaryText,
                    ),
                )
            }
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
                            modifier = Modifier.size(28.dp),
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
                        Icon(
                            painter = painterResource(id = visual.iconRes),
                            contentDescription = visual.label,
                            tint = visual.fgColor,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(errorMessage ?: visual.label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        Spacer(modifier = Modifier.height(16.dp))
                        VexButton(
                            text = "Coba Lagi",
                            onClick = { fetchPage(page = 1) },
                            variant = VexButtonVariant.Outline,
                        )
                    }
                }

                items.isEmpty() -> {
                    val visual = VenStatusIconMapper.forUiState(VenUiStateKind.EMPTY, colors)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = visual.iconRes),
                            contentDescription = visual.label,
                            tint = visual.fgColor,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Belum ada riwayat pengajuan ruang privat.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(VexSpace.s4),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(items, key = { it.idUndangan }) { item ->
                            PrivateHistoryCard(item = item)
                        }

                        if (currentPage < lastPage) {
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
private fun PrivateHistoryCard(item: RiwayatPengajuanItemModel) {
    val colors = VexTheme.colors
    val statusVisual = VenStatusIconMapper.forInvitationStatus(
        status = item.status,
        bisaMasuk = item.bisaMasuk,
        colors = colors,
    )
    val roleVisual = VenStatusIconMapper.forRole(
        role = if (item.peranSaya == "kreator") VenUserRoleKind.CREATOR else VenUserRoleKind.VISITOR,
        colors = colors,
    )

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
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = statusVisual.bgColor,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = statusVisual.iconRes),
                            contentDescription = statusVisual.label,
                            tint = statusVisual.fgColor,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = statusVisual.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = statusVisual.fgColor,
                        )
                    }
                }

                Surface(
                    color = roleVisual.bgColor,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = roleVisual.iconRes),
                            contentDescription = roleVisual.label,
                            tint = roleVisual.fgColor,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = roleVisual.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = roleVisual.fgColor,
                        )
                    }
                }
            }

            Text(
                text = item.judulPameran,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            val pihakLabel = if (item.peranSaya == "kreator") "Pengaju" else "Kreator"
            val durationText = stringResource(R.string.schedule_estimated_duration, item.durasiMenit)
            Text(
                text = "$pihakLabel: ${item.pihakLain?.nama ?: "Pengguna"} · $durationText",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )

            val scheduleRaw = item.waktuIso?.takeIf { it.isNotBlank() } ?: item.waktu?.takeIf { it.isNotBlank() }
            if (scheduleRaw != null) {
                Text(
                    text = DateFormatter.formatScheduleDateTime(scheduleRaw),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                )
            }

            if (!item.catatan.isNullOrBlank()) {
                Text(
                    text = "Catatan: ${item.catatan}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!item.alasan.isNullOrBlank()) {
                Text(
                    text = "Alasan: ${item.alasan}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.danger,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
