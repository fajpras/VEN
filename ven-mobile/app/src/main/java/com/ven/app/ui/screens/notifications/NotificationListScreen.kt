package com.ven.app.ui.screens.notifications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ven.app.R
import com.ven.app.data.api.ApiNotifikasi
import com.ven.app.data.api.NotifikasiItemModel
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonVariant
import com.ven.app.ui.components.ui.VexTextTabs
import com.ven.app.ui.icons.VexIcon
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSize
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme
import com.ven.app.util.DateFormatter
import kotlinx.coroutines.launch

private enum class NotificationFilterTab {
    All,
    Unread,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationListScreen(
    onBackClick: () -> Unit,
    onOpenScheduleDeepLink: (idUndangan: Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<NotifikasiItemModel>>(emptyList()) }
    var unreadCount by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(1) }
    var lastPage by remember { mutableIntStateOf(1) }
    var selectedTab by remember { mutableStateOf(NotificationFilterTab.All) }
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
                    errorMessage = err.message ?: context.getString(R.string.notifications_error_load)
                }

            isLoading = false
            isRefreshing = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(Unit) {
        fetchPage(page = 1)
    }

    val onlyUnread = selectedTab == NotificationFilterTab.Unread
    val visibleItems = remember(items, onlyUnread) {
        if (onlyUnread) items.filter { !it.dibaca } else items
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding(),
    ) {
        // Header minimalis: tombol kembali, judul, dan aksi teks "Tandai semua dibaca"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(VexSize.topBar)
                .padding(horizontal = VexSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackClick) {
                    VexIcon(
                        id = VexIcons.Back,
                        contentDescription = stringResource(R.string.common_back),
                        tint = colors.text,
                        size = VexSize.icon,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.notifications_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text,
                )
            }

            if (unreadCount > 0) {
                Text(
                    text = stringResource(R.string.notifications_mark_all_read),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryText,
                    modifier = Modifier
                        .clip(RoundedCornerShape(VexRadius.md))
                        .clickable(role = Role.Button) {
                            items = items.map { it.copy(dibaca = true) }
                            unreadCount = 0
                            scope.launch { ApiNotifikasi.tandaiSemuaTerbaca() }
                        }
                        .padding(horizontal = VexSpace.s3, vertical = VexSpace.s2),
                )
            }
        }

        VexTextTabs(
            tabs = NotificationFilterTab.entries,
            selectedTab = selectedTab,
            onTabSelected = { selectedTab = it },
            labelFor = { tab ->
                when (tab) {
                    NotificationFilterTab.All -> stringResource(R.string.notifications_tab_all)
                    NotificationFilterTab.Unread -> stringResource(R.string.notifications_tab_unread)
                }
            },
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { fetchPage(page = 1, refresh = true) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                isLoading && items.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = colors.primaryText,
                            strokeWidth = 2.dp,
                        )
                    }
                }

                errorMessage != null && items.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(VexSpace.s6),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(VexSpace.s4))
                        VexButton(
                            text = stringResource(R.string.notifications_retry),
                            onClick = { fetchPage(page = 1) },
                            variant = VexButtonVariant.Outline,
                        )
                    }
                }

                visibleItems.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(VexSpace.s6),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceInput),
                            contentAlignment = Alignment.Center,
                        ) {
                            VexIcon(
                                id = VexIcons.Bell,
                                contentDescription = null,
                                tint = colors.textMuted,
                                size = 24.dp,
                            )
                        }
                        Spacer(modifier = Modifier.height(VexSpace.s3))
                        Text(
                            text = stringResource(
                                if (onlyUnread) R.string.notifications_empty_unread else R.string.notifications_empty,
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.text,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.notifications_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(VexSpace.s4),
                        verticalArrangement = Arrangement.spacedBy(VexSpace.s2),
                    ) {
                        items(visibleItems, key = { it.id }) { item ->
                            MinimalNotificationRow(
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
                                            Text(
                                                text = stringResource(R.string.notifications_load_more),
                                                color = colors.primaryText,
                                            )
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
private fun MinimalNotificationRow(
    item: NotifikasiItemModel,
    onClick: () -> Unit,
) {
    val colors = VexTheme.colors
    val isUnread = !item.dibaca
    val timestampText = remember(item.waktuIso, item.dibuatPada) {
        val schedule = item.waktuIso?.takeIf { it.isNotBlank() }?.let {
            DateFormatter.formatScheduleDateTime(it)
        }
        val created = item.dibuatPada?.takeIf { it.isNotBlank() }?.let {
            DateFormatter.formatRelativeTime(it)
        }
        listOfNotNull(schedule, created).distinct().joinToString(" · ")
    }

    Surface(
        shape = RoundedCornerShape(VexRadius.md),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VexSpace.s4, vertical = VexSpace.s3),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(VexSpace.s3),
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceInput),
                contentAlignment = Alignment.Center,
            ) {
                VexIcon(
                    id = VexIcons.Bell,
                    contentDescription = null,
                    tint = if (isUnread) colors.primaryText else colors.textMuted,
                    size = 18.dp,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.judul,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isUnread) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.primary),
                        )
                    }
                }

                if (item.pesan.isNotBlank()) {
                    Text(
                        text = item.pesan,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (timestampText.isNotBlank()) {
                    Text(
                        text = timestampText,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
