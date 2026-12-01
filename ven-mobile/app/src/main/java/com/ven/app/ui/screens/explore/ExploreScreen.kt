package com.ven.app.ui.screens.explore

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ven.app.R
import com.ven.app.ui.components.feature.MediaGrid
import com.ven.app.ui.components.feature.MediaGridItem
import com.ven.app.ui.components.layout.AppScaffold
import com.ven.app.ui.components.ui.SearchBar
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonVariant
import com.ven.app.ui.components.ui.VexSectionLabel
import com.ven.app.ui.components.ui.VexTextTabs
import com.ven.app.ui.icons.VexIcon
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.navigation.BottomNavTab
import com.ven.app.ui.screens.explore.components.CategoryFilterSheet
import com.ven.app.ui.screens.explore.components.ExhibitBannerCard
import com.ven.app.ui.screens.explore.components.SearchAccountRow
import com.ven.app.ui.screens.explore.components.SearchHistoryItem
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexSize
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    onTabSelected: (BottomNavTab) -> Unit,
    onMediaClick: (MediaGridItem) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    onTabReselected: ((BottomNavTab) -> Unit)? = null,
    onRefresh: () -> Unit = {},
    onExhibitClick: (ExhibitItem) -> Unit = {},
    onAccountClick: (userId: String) -> Unit = {},
    initialUiState: ExploreUiState = ExploreUiState(),
    viewModel: ExploreViewModel? = null,
) {
    var localUiState by remember { mutableStateOf(initialUiState) }
    val vmState = viewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val uiState = vmState ?: localUiState

    BackHandler(enabled = uiState.isSearchActive || uiState.isFilterSheetOpen) {
        if (uiState.isFilterSheetOpen) {
            if (viewModel != null) viewModel.setFilterSheetOpen(false) else localUiState = localUiState.copy(isFilterSheetOpen = false)
        } else {
            if (viewModel != null) viewModel.setSearchActive(false) else localUiState = localUiState.copy(isSearchActive = false, searchQuery = "")
        }
    }

    AppScaffold(
        currentTab = BottomNavTab.Explore,
        onTabSelected = onTabSelected,
        onTabReselected = onTabReselected,
        hideBarsOnScroll = !uiState.isSearchActive,
        modifier = modifier,
    ) { innerPadding ->
        ExploreContent(
            uiState = uiState,
            gridState = gridState,
            onRefresh = onRefresh,
            onSearchActiveChange = { active ->
                if (viewModel != null) {
                    viewModel.setSearchActive(active)
                } else {
                    localUiState = if (active) {
                        localUiState.copy(isSearchActive = true)
                    } else {
                        localUiState.copy(isSearchActive = false, searchQuery = "")
                    }
                }
            },
            onQueryChange = { query ->
                if (viewModel != null) {
                    viewModel.onQueryChange(query)
                } else {
                    localUiState = localUiState.copy(searchQuery = query)
                }
            },
            onSearchSubmit = { viewModel?.onSearchSubmit() },
            onTabChange = { tab ->
                if (viewModel != null) {
                    viewModel.onTabChange(tab)
                } else {
                    localUiState = localUiState.copy(selectedTab = tab)
                }
            },
            onOpenFilterSheet = {
                if (viewModel != null) {
                    viewModel.setFilterSheetOpen(true)
                } else {
                    localUiState = localUiState.copy(isFilterSheetOpen = true)
                }
            },
            onDismissFilterSheet = {
                if (viewModel != null) {
                    viewModel.setFilterSheetOpen(false)
                } else {
                    localUiState = localUiState.copy(isFilterSheetOpen = false)
                }
            },
            onCategoryToggle = { category ->
                if (viewModel != null) {
                    viewModel.toggleCategory(category)
                } else {
                    val updated = localUiState.selectedCategories.toMutableSet().apply {
                        if (!add(category)) remove(category)
                    }
                    localUiState = localUiState.copy(selectedCategories = updated)
                }
            },
            onResetFilter = {
                if (viewModel != null) {
                    viewModel.resetFilter()
                } else {
                    localUiState = localUiState.copy(selectedCategories = emptySet())
                }
            },
            onHistoryItemClick = { item ->
                when (item) {
                    is RecentSearchItem.Account -> {
                        onAccountClick(item.id)
                    }
                    is RecentSearchItem.Query -> {
                        if (viewModel != null) {
                            viewModel.onQueryChange(item.query)
                        } else {
                            localUiState = localUiState.copy(searchQuery = item.query)
                        }
                    }
                }
            },
            onRemoveHistoryItem = { item ->
                if (viewModel != null) {
                    viewModel.removeRecentSearch(item)
                } else {
                    localUiState = localUiState.copy(
                        recentSearches = localUiState.recentSearches.filterNot { it.id == item.id },
                    )
                }
            },
            onAccountClick = { account ->
                viewModel?.onAccountClicked(account)
                onAccountClick(account.id)
            },
            onMediaClick = onMediaClick,
            onExhibitClick = onExhibitClick,
            onLoadMore = { viewModel?.loadMorePostsChunk() },
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
        )
    }
}

/**
 * Komponen konten murni (stateless) untuk [ExploreScreen].
 */
@Composable
fun ExploreContent(
    uiState: ExploreUiState,
    onSearchActiveChange: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onTabChange: (ExploreSearchTab) -> Unit,
    onOpenFilterSheet: () -> Unit,
    onDismissFilterSheet: () -> Unit,
    onCategoryToggle: (String) -> Unit,
    onResetFilter: () -> Unit,
    onHistoryItemClick: (RecentSearchItem) -> Unit,
    onRemoveHistoryItem: (RecentSearchItem) -> Unit,
    onMediaClick: (MediaGridItem) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    onRefresh: () -> Unit = {},
    onExhibitClick: (ExhibitItem) -> Unit = {},
    onAccountClick: (ExploreAccountItem) -> Unit = {},
    onLoadMore: () -> Unit = {},
) {
    val colors = VexTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding(),
    ) {
        ExploreTopBar(
            isSearchActive = uiState.isSearchActive,
            query = uiState.searchQuery,
            onQueryChange = onQueryChange,
            onSearchSubmit = onSearchSubmit,
            onSearchActivate = { onSearchActiveChange(true) },
            onBackClick = { onSearchActiveChange(false) },
            onFilterClick = onOpenFilterSheet,
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                uiState.isShowingResults -> {
                    ExploreResults(
                        uiState = uiState,
                        onTabChange = onTabChange,
                        onAccountClick = onAccountClick,
                        onMediaClick = onMediaClick,
                        onExhibitClick = onExhibitClick,
                        onLoadMore = onLoadMore,
                        onRetry = onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                uiState.isShowingHistory -> {
                    ExploreSearchHistory(
                        items = uiState.recentSearches,
                        onItemClick = onHistoryItemClick,
                        onRemoveClick = onRemoveHistoryItem,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                else -> {
                    ExploreDiscovery(
                        items = uiState.discoveryMedia,
                        onMediaClick = onMediaClick,
                        onLoadMore = onLoadMore,
                        onRetry = onRefresh,
                        isLoadingMore = uiState.isLoadingMorePosts,
                        isLoading = uiState.isLoadingDiscovery,
                        hasError = uiState.hasDiscoveryError,
                        gridState = gridState,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    // Modal Bottom Sheet Filter Kategori
    if (uiState.isFilterSheetOpen) {
        CategoryFilterSheet(
            categories = uiState.availableCategories,
            selectedCategories = uiState.selectedCategories,
            onCategoryToggle = onCategoryToggle,
            onResetClick = onResetFilter,
            onDismissRequest = onDismissFilterSheet,
            resetLabel = stringResource(R.string.explore_filter_reset),
            titleLabel = stringResource(R.string.explore_filter_title),
        )
    }
}

/**
 * Top bar Explore: SearchBar (weight 1f) + tombol filter.
 * Mode Search Active: tombol kembali di kiri + SearchBar mengisi sisa lebar.
 * Di mode Discovery, mengetuk SearchBar mengaktifkan mode pencarian.
 */
@Composable
private fun ExploreTopBar(
    isSearchActive: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSearchActivate: () -> Unit,
    onBackClick: () -> Unit,
    onFilterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = VexSpace.s6)
            .padding(top = VexSpace.s4, bottom = VexSpace.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isSearchActive) {
            IconButton(onClick = onBackClick) {
                VexIcon(
                    id = VexIcons.Back,
                    contentDescription = stringResource(R.string.explore_back_action),
                    size = VexSize.icon,
                    tint = colors.text,
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            SearchBar(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.explore_search_placeholder),
                onSearch = onSearchSubmit,
                enabled = isSearchActive,
                modifier = Modifier.fillMaxWidth(),
            )

            // Overlay transparan di mode Discovery: tap untuk mengaktifkan pencarian
            if (!isSearchActive) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onSearchActivate,
                        ),
                )
            }
        }

        Spacer(modifier = Modifier.width(VexSpace.s2))
        IconButton(onClick = onFilterClick) {
            VexIcon(
                id = VexIcons.Filter,
                contentDescription = stringResource(R.string.explore_filter_action),
                size = VexSize.icon,
                tint = colors.text,
            )
        }
    }
}

/**
 * State Discovery: grid media 3 kolom.
 */
@Composable
private fun ExploreDiscovery(
    items: List<MediaGridItem>,
    onMediaClick: (MediaGridItem) -> Unit,
    modifier: Modifier = Modifier,
    onLoadMore: () -> Unit = {},
    onRetry: () -> Unit = {},
    isLoadingMore: Boolean = false,
    isLoading: Boolean = false,
    hasError: Boolean = false,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    if (items.isEmpty()) {
        when {
            isLoading -> LoadingExploreView(modifier = modifier)
            hasError -> EmptyExploreView(
                title = stringResource(R.string.explore_error_title),
                message = stringResource(R.string.explore_error_discovery),
                isError = true,
                onRetry = onRetry,
                modifier = modifier,
            )
            else -> EmptyExploreView(
                title = stringResource(R.string.explore_empty_discovery),
                message = stringResource(R.string.explore_empty_discovery_hint),
                modifier = modifier,
            )
        }
        return
    }

    MediaGrid(
        items = items,
        columns = 3,
        onItemClick = onMediaClick,
        contentPadding = PaddingValues(bottom = VexSpace.s6),
        modifier = modifier,
        onLoadMore = onLoadMore,
        isLoadingMore = isLoadingMore,
        gridState = gridState,
    )
}

/**
 * State Search History ("Recents").
 */
@Composable
private fun ExploreSearchHistory(
    items: List<RecentSearchItem>,
    onItemClick: (RecentSearchItem) -> Unit,
    onRemoveClick: (RecentSearchItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors

    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.explore_recents_title),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.text,
            modifier = Modifier.padding(horizontal = VexSpace.s6, vertical = VexSpace.s2),
        )

        if (items.isEmpty()) {
            EmptyExploreView(
                title = stringResource(R.string.explore_empty_history),
                message = stringResource(R.string.explore_empty_history_hint),
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = VexSpace.s6),
            ) {
                items(items = items, key = { it.id }) { item ->
                    SearchHistoryItem(
                        item = item,
                        onItemClick = onItemClick,
                        onRemoveClick = onRemoveClick,
                    )
                }
            }
        }
    }
}

/**
 * State Search Results dengan 4 tab: For you | Accounts | Posts | Exhibits.
 */
@Composable
private fun ExploreResults(
    uiState: ExploreUiState,
    onTabChange: (ExploreSearchTab) -> Unit,
    onAccountClick: (ExploreAccountItem) -> Unit,
    onMediaClick: (MediaGridItem) -> Unit,
    onExhibitClick: (ExhibitItem) -> Unit,
    modifier: Modifier = Modifier,
    onLoadMore: () -> Unit = {},
    onRetry: () -> Unit = {},
) {
    val colors = VexTheme.colors

    Column(modifier = modifier.fillMaxWidth()) {
        VexTextTabs(
            tabs = ExploreSearchTab.entries,
            selectedTab = uiState.selectedTab,
            onTabSelected = onTabChange,
            labelFor = { tab ->
                when (tab) {
                    ExploreSearchTab.ForYou -> stringResource(R.string.explore_tab_for_you)
                    ExploreSearchTab.Accounts -> stringResource(R.string.explore_tab_accounts)
                    ExploreSearchTab.Posts -> stringResource(R.string.explore_tab_posts)
                    ExploreSearchTab.Exhibits -> stringResource(R.string.explore_tab_exhibits)
                }
            },
        )

        HorizontalDivider(
            thickness = 1.dp,
            color = colors.border,
        )

        when {
            uiState.isLoading -> {
                LoadingExploreView(modifier = Modifier.fillMaxSize())
            }

            uiState.hasSearchError -> {
                EmptyExploreView(
                    title = stringResource(R.string.explore_error_title),
                    message = stringResource(R.string.explore_error_search),
                    isError = true,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            else -> when (uiState.selectedTab) {
            ExploreSearchTab.ForYou -> {
                val hasContent = uiState.resultAccounts.isNotEmpty() ||
                    uiState.resultExhibits.isNotEmpty() ||
                    uiState.resultPosts.isNotEmpty()

                if (!hasContent) {
                    EmptyExploreView(
                        message = stringResource(R.string.explore_empty_results, uiState.searchQuery),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    MediaGrid(
                        items = uiState.resultPosts,
                        columns = 2,
                        onItemClick = onMediaClick,
                        contentPadding = PaddingValues(bottom = VexSpace.s6),
                        onLoadMore = onLoadMore,
                        isLoadingMore = uiState.isLoadingMorePosts,
                        header = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (uiState.resultAccounts.isNotEmpty()) {
                                    VexSectionLabel(
                                        title = stringResource(R.string.explore_section_accounts),
                                    )
                                    uiState.resultAccounts.take(3).forEach { account ->
                                        SearchAccountRow(
                                            account = account,
                                            onClick = { onAccountClick(account) },
                                        )
                                    }
                                }
                                if (uiState.resultExhibits.isNotEmpty()) {
                                    VexSectionLabel(
                                        title = stringResource(R.string.explore_section_exhibits),
                                    )
                                    uiState.resultExhibits.take(3).forEach { exhibit ->
                                        ExhibitBannerCard(
                                            title = exhibit.title,
                                            bannerUrl = exhibit.bannerUrl,
                                            imageRes = exhibit.bannerRes,
                                            onClick = { onExhibitClick(exhibit) },
                                            modifier = Modifier.padding(horizontal = VexSpace.s6, vertical = VexSpace.s2),
                                        )
                                    }
                                }
                                if (uiState.resultPosts.isNotEmpty()) {
                                    VexSectionLabel(
                                        title = stringResource(R.string.explore_section_posts),
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            ExploreSearchTab.Accounts -> {
                if (uiState.resultAccounts.isEmpty()) {
                    EmptyExploreView(
                        message = stringResource(R.string.explore_empty_results, uiState.searchQuery),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = VexSpace.s6),
                    ) {
                        items(items = uiState.resultAccounts, key = { it.id }) { account ->
                            SearchAccountRow(
                                account = account,
                                onClick = { onAccountClick(account) },
                            )
                        }
                    }
                }
            }

            ExploreSearchTab.Posts -> {
                if (uiState.resultPosts.isEmpty()) {
                    EmptyExploreView(
                        message = stringResource(R.string.explore_empty_results, uiState.searchQuery),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    MediaGrid(
                        items = uiState.resultPosts,
                        columns = 2,
                        onItemClick = onMediaClick,
                        contentPadding = PaddingValues(bottom = VexSpace.s6),
                        onLoadMore = onLoadMore,
                        isLoadingMore = uiState.isLoadingMorePosts,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            ExploreSearchTab.Exhibits -> {
                if (uiState.resultExhibits.isEmpty()) {
                    EmptyExploreView(
                        message = stringResource(R.string.explore_empty_results, uiState.searchQuery),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = VexSpace.s4,
                            end = VexSpace.s4,
                            top = VexSpace.s4,
                            bottom = VexSpace.s6,
                        ),
                        verticalArrangement = Arrangement.spacedBy(VexSpace.s3),
                    ) {
                        items(items = uiState.resultExhibits, key = { it.id }) { exhibit ->
                            ExhibitBannerCard(
                                title = exhibit.title,
                                imageRes = exhibit.bannerRes,
                                bannerUrl = exhibit.bannerUrl,
                                onClick = { onExhibitClick(exhibit) },
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun LoadingExploreView(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            color = VexTheme.colors.primaryText,
            strokeWidth = 2.dp,
        )
    }
}

/**
 * Tampilan kosong / error (Empty & Error fallback state) untuk Explore.
 * Scrollable agar gesture Pull-to-Refresh tetap berjalan mulus dan menyediakan tombol Coba Lagi saat error.
 */
@Composable
private fun EmptyExploreView(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    isError: Boolean = false,
    onRetry: (() -> Unit)? = null,
) {
    val colors = VexTheme.colors
    val displayTitle = title ?: message
    val displaySubtitle = if (title != null) {
        message
    } else {
        stringResource(R.string.explore_empty_results_hint)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = VexSpace.s6, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(
                    if (isError) colors.danger.copy(alpha = 0.12f)
                    else colors.surfaceInput,
                ),
            contentAlignment = Alignment.Center,
        ) {
            VexIcon(
                id = if (isError) VexIcons.Nav.Explore.outline else VexIcons.Search,
                contentDescription = null,
                size = 26.dp,
                tint = if (isError) colors.danger else colors.textMuted,
            )
        }

        Spacer(modifier = Modifier.height(VexSpace.s4))

        Text(
            text = displayTitle,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.text,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(VexSpace.s2))

        Text(
            text = displaySubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 280.dp),
        )

        if (isError && onRetry != null) {
            Spacer(modifier = Modifier.height(VexSpace.s5))

            VexButton(
                text = stringResource(R.string.explore_retry_action),
                onClick = onRetry,
                variant = VexButtonVariant.Primary,
                modifier = Modifier.widthIn(min = 160.dp),
            )
        }
    }
}

// ---------------------------------------------------------
// Previews
// ---------------------------------------------------------

@Preview(name = "ExploreScreen Discovery - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun ExploreScreenDiscoveryDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        ExploreContent(
            uiState = dummyExploreUiState,
            onSearchActiveChange = {},
            onQueryChange = {},
            onSearchSubmit = {},
            onTabChange = {},
            onOpenFilterSheet = {},
            onDismissFilterSheet = {},
            onCategoryToggle = {},
            onResetFilter = {},
            onHistoryItemClick = {},
            onRemoveHistoryItem = {},
            onMediaClick = {},
        )
    }
}

@Preview(name = "ExploreScreen History - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun ExploreScreenHistoryDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        ExploreContent(
            uiState = dummyExploreUiState.copy(isSearchActive = true, searchQuery = ""),
            onSearchActiveChange = {},
            onQueryChange = {},
            onSearchSubmit = {},
            onTabChange = {},
            onOpenFilterSheet = {},
            onDismissFilterSheet = {},
            onCategoryToggle = {},
            onResetFilter = {},
            onHistoryItemClick = {},
            onRemoveHistoryItem = {},
            onMediaClick = {},
        )
    }
}

@Preview(name = "ExploreScreen Results - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun ExploreScreenResultsDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        ExploreContent(
            uiState = dummyExploreUiState.copy(isSearchActive = true, searchQuery = "vex"),
            onSearchActiveChange = {},
            onQueryChange = {},
            onSearchSubmit = {},
            onTabChange = {},
            onOpenFilterSheet = {},
            onDismissFilterSheet = {},
            onCategoryToggle = {},
            onResetFilter = {},
            onHistoryItemClick = {},
            onRemoveHistoryItem = {},
            onMediaClick = {},
        )
    }
}
