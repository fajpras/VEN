package com.ven.app.ui.screens.schedule

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.ven.app.ui.icons.VenStatusIconMapper
import com.ven.app.ui.icons.VenUiStateKind
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ven.app.R
import com.ven.app.ui.components.feature.EventListItem
import com.ven.app.ui.components.feature.RequestListItem
import com.ven.app.ui.components.layout.AppScaffold
import com.ven.app.ui.components.ui.SearchBar
import com.ven.app.ui.components.ui.VexTextTabs
import com.ven.app.ui.navigation.BottomNavTab
import com.ven.app.ui.screens.schedule.components.EventDetailSheet
import com.ven.app.ui.screens.schedule.components.RequestDetailSheet
import com.ven.app.ui.screens.voice.VoiceAcara
import com.ven.app.ui.screens.voice.VoiceChatService
import com.ven.app.ui.screens.voice.VoiceChatViewModel
import com.ven.app.ui.screens.voice.VoiceSesi
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme
import com.ven.app.util.PrivateRoomEntryCoordinator
import com.ven.app.util.UnityLauncher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    onTabSelected: (BottomNavTab) -> Unit,
    onHistoryClick: () -> Unit = {},
    onNotificationClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ScheduleViewModel = viewModel(),
    voiceViewModel: VoiceChatViewModel = viewModel(),
    onJoinRoom: ((exhibitId: String?, roomId: Int?) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val voiceState by voiceViewModel.uiState.collectAsStateWithLifecycle()

    var ruanganMenungguIzin by remember { mutableStateOf<Pair<Int, String?>?>(null) }
    var unreadNotifications by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        com.ven.app.data.api.ApiNotifikasi.getNotifikasi(page = 1, perPage = 1).onSuccess {
            unreadNotifications = it.unreadCount
        }
    }

    val izinMicLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { hasil ->
        val target = ruanganMenungguIzin
        ruanganMenungguIzin = null

        if (hasil[Manifest.permission.RECORD_AUDIO] == true && target != null) {
            voiceViewModel.mulaiSesi(target.first, target.second)
        } else if (hasil[Manifest.permission.RECORD_AUDIO] == false) {
            Toast.makeText(context, context.getString(R.string.voice_izin_ditolak), Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(uiState.userFeedbackMessage) {
        uiState.userFeedbackMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearFeedbackMessage()
        }
    }

    // Auto-refresh jadwal setiap 60 detik agar status undangan selalu mutakhir
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            viewModel.refresh()
        }
    }

    LaunchedEffect(Unit) {
        voiceViewModel.acara.collect { peristiwa ->
            when (peristiwa) {
                is VoiceAcara.SiapGabung -> {
                    VoiceChatService.mulai(context, peristiwa.token.url, peristiwa.token.token)
                    if (onJoinRoom != null) {
                        onJoinRoom(peristiwa.exhibitId, peristiwa.idRuangan)
                    } else {
                        UnityLauncher.launchViewer(context, peristiwa.exhibitId?.ifBlank { "4" } ?: "4", peristiwa.idRuangan)
                    }
                }

                is VoiceAcara.Gagal ->
                    Toast.makeText(context, peristiwa.pesan, Toast.LENGTH_SHORT).show()
            }
        }
    }

    AppScaffold(
        currentTab = BottomNavTab.Schedule,
        onTabSelected = onTabSelected,
        modifier = modifier,
    ) { innerPadding ->
        ScheduleContent(
            uiState = uiState,
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh,
            onHistoryClick = onHistoryClick,
            onNotificationClick = onNotificationClick,
            unreadNotificationCount = unreadNotifications,
            onTabSelected = viewModel::selectTab,
            onSearchQueryChange = viewModel::setSearchQuery,
            onEventClick = viewModel::selectEventDetail,
            onRequestClick = viewModel::selectRequestDetail,
            onDismissDetail = viewModel::dismissDetail,
            onCopyLink = { link ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("VEN Private Room", link))
                Toast.makeText(context, context.getString(R.string.schedule_link_copied), Toast.LENGTH_SHORT).show()
            },
            voiceStatus = voiceState.sesi,
            onJoinRoom = { event ->
                val idUndangan = event.id.toIntOrNull()
                if (idUndangan != null && event.isApproved && !event.isExpired) {
                    scope.launch {
                        val res = PrivateRoomEntryCoordinator.enterPrivateRoom(context, idUndangan)
                        res.onFailure { err ->
                            Toast.makeText(
                                context,
                                err.message ?: "Gagal masuk ke ruang privat.",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                } else if (onJoinRoom != null) {
                    onJoinRoom(event.exhibitId, null)
                } else {
                    val targetId = event.exhibitId?.ifBlank { "4" } ?: "4"
                    UnityLauncher.launchViewer(context, targetId)
                }
                viewModel.dismissDetail()
            },
            onCancelSession = viewModel::cancelInvitation,
            onApproveRequest = viewModel::approveRequest,
            onRejectRequest = viewModel::rejectRequest,
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleContent(
    uiState: ScheduleUiState,
    onTabSelected: (ScheduleTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onEventClick: (ScheduleEventItem) -> Unit,
    onRequestClick: (ScheduleRequestItem) -> Unit,
    onDismissDetail: () -> Unit,
    onJoinRoom: (ScheduleEventItem) -> Unit,
    onCancelSession: (ScheduleEventItem) -> Unit = {},
    onApproveRequest: (ScheduleRequestItem) -> Unit,
    onRejectRequest: (ScheduleRequestItem) -> Unit,
    modifier: Modifier = Modifier,
    onHistoryClick: () -> Unit = {},
    onNotificationClick: () -> Unit = {},
    unreadNotificationCount: Int = 0,
    onCopyLink: (String) -> Unit = {},
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    voiceStatus: VoiceSesi = VoiceSesi.Jeda,
) {
    val colors = VexTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding(),
    ) {
        // Minimalist Header: Title + History Icon di kanan atas
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = VexSpace.s5, end = VexSpace.s3, top = VexSpace.s4, bottom = VexSpace.s2),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.schedule_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.text,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                val notifVisual = VenStatusIconMapper.forNotificationBadge(unreadNotificationCount, colors)
                IconButton(onClick = onNotificationClick) {
                    Box {
                        Icon(
                            painter = painterResource(id = notifVisual.iconRes),
                            contentDescription = "Notifikasi",
                            tint = notifVisual.fgColor,
                            modifier = Modifier.size(22.dp),
                        )
                        if (unreadNotificationCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .align(Alignment.TopEnd)
                                    .background(colors.danger, androidx.compose.foundation.shape.CircleShape),
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onHistoryClick,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_settings_history),
                        contentDescription = stringResource(R.string.schedule_history_desc),
                        tint = colors.text,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VexSpace.s5)
                .padding(bottom = VexSpace.s3),
        ) {
            SearchBar(
                query = uiState.searchQuery,
                onQueryChange = onSearchQueryChange,
            )
        }

        VexTextTabs(
            tabs = ScheduleTab.entries,
            selectedTab = uiState.selectedTab,
            onTabSelected = onTabSelected,
            labelFor = { tab ->
                when (tab) {
                    ScheduleTab.Approved -> stringResource(R.string.schedule_tab_approved)
                    ScheduleTab.Request -> stringResource(R.string.schedule_tab_request)
                    ScheduleTab.Waiting -> stringResource(R.string.schedule_tab_waiting)
                }
            },
        )

        HorizontalDivider(
            thickness = 1.dp,
            color = colors.border,
        )

        if (uiState.selectedTab == ScheduleTab.Approved && uiState.hasUpcomingReminder) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = VexSpace.s5, vertical = VexSpace.s2),
            ) {
                Text(
                    text = stringResource(R.string.schedule_reminder_banner),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.textMuted,
                )
            }
            HorizontalDivider(thickness = 1.dp, color = colors.border)
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = VexSpace.s2),
            ) {
                if (uiState.isLoading && !isRefreshing) {
                    item {
                        val loadingVisual = VenStatusIconMapper.forUiState(VenUiStateKind.LOADING, colors)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = loadingVisual.fgColor,
                                strokeWidth = 2.5.dp,
                            )
                            Text(
                                text = loadingVisual.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted,
                            )
                        }
                    }
                } else when (uiState.selectedTab) {
                    ScheduleTab.Approved -> {
                        val items = uiState.filteredApprovedItems
                        if (items.isEmpty()) {
                            item {
                                EmptyScheduleView(
                                    message = stringResource(R.string.schedule_empty_approved),
                                )
                            }
                        } else {
                            items(items, key = { it.id }) { item ->
                                EventListItem(
                                    entry = item,
                                    onClick = { onEventClick(item) },
                                )
                            }
                        }
                    }

                    ScheduleTab.Request -> {
                        val items = uiState.filteredRequestItems
                        if (items.isEmpty()) {
                            item {
                                EmptyScheduleView(
                                    message = stringResource(R.string.schedule_empty_request),
                                )
                            }
                        } else {
                            items(items, key = { it.id }) { item ->
                                RequestListItem(
                                    entry = item,
                                    onClick = { onRequestClick(item) },
                                )
                            }
                        }
                    }

                    ScheduleTab.Waiting -> {
                        val items = uiState.filteredWaitingItems
                        if (items.isEmpty()) {
                            item {
                                EmptyScheduleView(
                                    message = stringResource(R.string.schedule_empty_waiting),
                                )
                            }
                        } else {
                            items(items, key = { it.id }) { item ->
                                EventListItem(
                                    entry = item,
                                    onClick = { onEventClick(item) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    uiState.activeEventDetail?.let { event ->
        EventDetailSheet(
            event = event,
            onDismissRequest = onDismissDetail,
            onJoinRoom = { onJoinRoom(event) },
            onCancelSession = { onCancelSession(event) },
            onCopyLink = onCopyLink,
            voiceStatus = voiceStatus,
        )
    }

    uiState.activeRequestDetail?.let { request ->
        RequestDetailSheet(
            request = request,
            onDismissRequest = onDismissDetail,
            onApprove = { onApproveRequest(request) },
            onReject = { onRejectRequest(request) },
        )
    }
}

@Composable
private fun EmptyScheduleView(
    message: String,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val emptyVisual = VenStatusIconMapper.forUiState(VenUiStateKind.EMPTY, colors)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            painter = painterResource(id = emptyVisual.iconRes),
            contentDescription = emptyVisual.label,
            tint = emptyVisual.fgColor,
            modifier = Modifier.size(34.dp),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted,
        )
    }
}

@Preview(name = "ScheduleScreen - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun ScheduleScreenApprovedDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        ScheduleContent(
            uiState = ScheduleUiState(),
            onTabSelected = {},
            onSearchQueryChange = {},
            onEventClick = {},
            onRequestClick = {},
            onDismissDetail = {},
            onJoinRoom = {},
            onApproveRequest = {},
            onRejectRequest = {},
        )
    }
}
