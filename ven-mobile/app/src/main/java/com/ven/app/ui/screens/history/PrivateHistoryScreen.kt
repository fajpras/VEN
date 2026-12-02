package com.ven.app.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ven.app.R
import com.ven.app.data.api.ApiUndangan
import com.ven.app.data.api.models.RiwayatPengajuanItemModel
import com.ven.app.ui.components.layout.VexTopBar
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonVariant
import com.ven.app.ui.components.ui.VexTextTabs
import com.ven.app.ui.icons.VenStatusIconMapper
import com.ven.app.ui.icons.VenUiStateKind
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme
import com.ven.app.util.DateFormatter
import kotlinx.coroutines.launch

private enum class HistoryRoleFilter(val apiKey: String?, val labelRes: Int) {
    All(null, R.string.history_role_all),
    Creator("kreator", R.string.history_role_creator),
    Visitor("pengunjung", R.string.history_role_visitor),
}

private data class HistoryStatusFilter(val apiKey: String?, val labelRes: Int)

private val StatusFilters = listOf(
    HistoryStatusFilter(null, R.string.history_status_all),
    HistoryStatusFilter("disetujui", R.string.history_status_approved),
    HistoryStatusFilter("diproses", R.string.history_status_pending),
    HistoryStatusFilter("ditolak", R.string.history_status_rejected),
    HistoryStatusFilter("dibatalkan", R.string.history_status_cancelled),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateHistoryScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedRole by remember { mutableStateOf(HistoryRoleFilter.All) }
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
                peran = selectedRole.apiKey,
                page = page,
            ).onSuccess { res ->
                items = if (page == 1) res.data else (items + res.data).distinctBy { it.idUndangan }
                currentPage = res.currentPage
                lastPage = res.lastPage
            }.onFailure { err ->
                errorMessage = err.message ?: context.getString(R.string.history_error_load)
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
            .background(colors.bg),
    ) {
        VexTopBar.Back(
            title = stringResource(R.string.history_title),
            onBackClick = onBackClick,
            showDivider = false,
        )

        VexTextTabs(
            tabs = HistoryRoleFilter.entries,
            selectedTab = selectedRole,
            onTabSelected = { selectedRole = it },
            labelFor = { tab -> stringResource(tab.labelRes) },
        )

        // Filter Status minimalis tanpa border/checkmark FilterChip berlapis
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = VexSpace.s5, vertical = VexSpace.s3),
            horizontalArrangement = Arrangement.spacedBy(VexSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusFilters.forEach { filter ->
                val selected = selectedStatus == filter.apiKey
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(VexRadius.full))
                        .background(
                            if (selected) colors.primary.copy(alpha = 0.14f) else colors.surfaceInput,
                        )
                        .clickable(role = Role.Tab) { selectedStatus = filter.apiKey }
                        .padding(horizontal = VexSpace.s3, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(filter.labelRes),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (selected) colors.primaryText else colors.textSecondary,
                    )
                }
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
                            text = stringResource(R.string.schedule_retry),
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
                            text = stringResource(R.string.history_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = VexSpace.s2),
                    ) {
                        items(items, key = { it.idUndangan }) { item ->
                            PrivateHistoryRow(item = item)
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.border.copy(alpha = 0.7f),
                                modifier = Modifier.padding(horizontal = VexSpace.s5),
                            )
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
                                            Text(stringResource(R.string.schedule_load_more), color = colors.primaryText)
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
private fun PrivateHistoryRow(item: RiwayatPengajuanItemModel) {
    val colors = VexTheme.colors
    val statusVisual = VenStatusIconMapper.forInvitationStatus(
        status = item.status,
        bisaMasuk = item.bisaMasuk,
        colors = colors,
    )
    val isCreator = item.peranSaya == "kreator"
    val roleLabel = stringResource(if (isCreator) R.string.history_role_creator else R.string.history_role_visitor)
    val counterpartName = item.pihakLain?.nama?.takeIf { it.isNotBlank() } ?: stringResource(R.string.common_user)
    val durationLabel = stringResource(R.string.schedule_duration_minutes, item.durasiMenit)
    val scheduleRaw = item.waktuIso?.takeIf { it.isNotBlank() } ?: item.waktu?.takeIf { it.isNotBlank() }
    val scheduleText = scheduleRaw?.let { DateFormatter.formatScheduleDateTime(it) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VexSpace.s5, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.judulPameran,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = VexSpace.s3),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(statusVisual.fgColor, shape = RoundedCornerShape(999.dp)),
                )
                Text(
                    text = statusVisual.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = statusVisual.fgColor,
                    maxLines = 1,
                )
            }
        }

        val metaParts = buildList {
            add(roleLabel)
            add(counterpartName)
            add(durationLabel)
        }.joinToString(" · ")

        Text(
            text = metaParts,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (scheduleText != null) {
            Text(
                text = scheduleText,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
            )
        }

        if (!item.alasan.isNullOrBlank()) {
            Text(
                text = item.alasan,
                style = MaterialTheme.typography.bodySmall,
                color = colors.danger,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        } else if (!item.catatan.isNullOrBlank()) {
            Text(
                text = item.catatan,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
