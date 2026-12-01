package com.ven.app.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ven.app.R
import com.ven.app.data.api.ApiClient
import com.ven.app.data.api.ApiPencarian
import com.ven.app.data.api.models.KategoriModel
import com.ven.app.data.api.models.UserProfileDetailModel
import com.ven.app.data.api.models.UserProfileInfoModel
import com.ven.app.ui.components.feature.MediaGridItem
import com.ven.app.ui.components.feature.MediaGridTile
import com.ven.app.ui.components.feature.ProfileHeader
import com.ven.app.ui.components.feature.ProfileSkillsBottomSheet
import com.ven.app.ui.components.layout.VexTopBar
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexAspect
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileDetailScreen(
    userId: String,
    onBackClick: () -> Unit,
    onMediaClick: (MediaGridItem) -> Unit,
    onExhibitClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val apiPencarian = remember { ApiClient.createService(ApiPencarian::class.java) }

    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var userDetail by remember { mutableStateOf<UserProfileDetailModel?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadTick by remember { mutableStateOf(0) }
    var selectedTab by remember { mutableStateOf(ProfileTab.Posts) }
    var isSkillSheetOpen by remember { mutableStateOf(false) }

    LaunchedEffect(userId, reloadTick) {
        if (userId.isBlank()) {
            loadError = null
            userDetail = null
            isLoading = false
            isRefreshing = false
            return@LaunchedEffect
        }
        val hasExistingContent = userDetail != null
        isLoading = !hasExistingContent
        isRefreshing = hasExistingContent
        loadError = null
        withContext(Dispatchers.IO) {
            try {
                val res = apiPencarian.getDetailPengguna(userId)
                if (res.isSuccessful) {
                    userDetail = res.body()?.data
                } else if (!hasExistingContent) {
                    loadError = ApiClient.parseError(res.errorBody()?.string())
                }
            } catch (e: Exception) {
                if (!hasExistingContent) {
                    loadError = e.localizedMessage ?: "Connection failed"
                }
            } finally {
                isLoading = false
                isRefreshing = false
            }
        }
    }

    UserProfileDetailContent(
        isLoading = isLoading,
        isRefreshing = isRefreshing,
        userDetail = userDetail,
        loadError = loadError,
        canRetry = userId.isNotBlank(),
        selectedTab = selectedTab,
        isSkillSheetOpen = isSkillSheetOpen,
        onBackClick = onBackClick,
        onRetryClick = { reloadTick += 1 },
        onTabSelected = { selectedTab = it },
        onSkillSheetToggle = { isSkillSheetOpen = it },
        onMediaClick = onMediaClick,
        onExhibitClick = onExhibitClick,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileDetailContent(
    isLoading: Boolean,
    isRefreshing: Boolean,
    userDetail: UserProfileDetailModel?,
    loadError: String?,
    canRetry: Boolean,
    selectedTab: ProfileTab,
    isSkillSheetOpen: Boolean,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onTabSelected: (ProfileTab) -> Unit,
    onSkillSheetToggle: (Boolean) -> Unit,
    onMediaClick: (MediaGridItem) -> Unit,
    onExhibitClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val userInfo = userDetail?.pengguna
    val usernameDisplay = userInfo?.namaPanggilan?.takeIf { it.isNotBlank() }?.let {
        if (it.startsWith("@")) it else "@$it"
    } ?: userInfo?.nama ?: stringResource(R.string.profile_unknown_user)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.bg,
        topBar = {
            VexTopBar.Back(
                title = usernameDisplay,
                onBackClick = onBackClick,
            )
        },
    ) { innerPadding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colors.primaryText)
            }
        } else if (userInfo == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = VexSpace.s6),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(VexSpace.s3),
                ) {
                    Text(
                        text = loadError ?: stringResource(R.string.profile_user_not_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center,
                    )
                    if (canRetry) {
                        TextButton(onClick = onRetryClick) {
                            Text(
                                text = stringResource(R.string.schedule_retry),
                                color = colors.primaryText,
                            )
                        }
                    }
                }
            }
        } else {
            val karyaItems = remember(userDetail.karya) {
                userDetail.karya.map { k ->
                    MediaGridItem(
                        id = k.idKarya,
                        title = k.judul,
                        imageUrl = k.fileUrl ?: k.file,
                    )
                }
            }

            val pameranItems = remember(userDetail.pameran) {
                userDetail.pameran.map { p ->
                    MediaGridItem(
                        id = p.idPameran.toString(),
                        title = p.judul,
                        imageUrl = p.banner,
                    )
                }
            }

            val skillLabels = remember(userInfo.kategori) {
                userInfo.kategori.map { it.nama }
            }

            val currentItems = if (selectedTab == ProfileTab.Posts) karyaItems else pameranItems
            val normalizedAvatarUrl = remember(userInfo.fotoProfil) {
                userInfo.fotoProfil?.takeIf { it.isNotBlank() }?.let {
                    ProfileViewModel.normalisasiUrl(it)
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRetryClick,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = VexSpace.s6),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ProfileHeader(
                            initials = userInfo.namaPanggilan ?: userInfo.nama ?: "U",
                            fullName = userInfo.nama.orEmpty(),
                            postCount = userInfo.postCount,
                            exhibitCount = userInfo.exhibitCount,
                            skills = skillLabels,
                            bio = userInfo.deskripsi.orEmpty(),
                            selectedTab = selectedTab,
                            onTabSelected = onTabSelected,
                            avatarUrl = normalizedAvatarUrl,
                            maxVisibleSkills = ProfileUiState.MAX_VISIBLE_SKILLS,
                            onSkillsClick = { onSkillSheetToggle(true) },
                        )
                    }

                    if (currentItems.isNotEmpty()) {
                        val isExhibits = selectedTab == ProfileTab.Exhibits
                        items(
                            items = currentItems,
                            key = { it.id },
                            span = {
                                if (isExhibits) GridItemSpan(maxLineSpan) else GridItemSpan(1)
                            },
                        ) { item ->
                            MediaGridTile(
                                item = item,
                                onClick = {
                                    if (selectedTab == ProfileTab.Posts) {
                                        onMediaClick(item)
                                    } else {
                                        onExhibitClick(item.id)
                                    }
                                },
                                aspectRatio = if (isExhibits) (16f / 9f) else VexAspect.poster,
                                modifier = if (isExhibits) {
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = VexSpace.s1, vertical = VexSpace.s1)
                                } else {
                                    Modifier
                                },
                            )
                        }
                    } else {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (selectedTab == ProfileTab.Posts) {
                                        stringResource(R.string.profile_empty_posts)
                                    } else {
                                        stringResource(R.string.profile_empty_exhibits)
                                    } ,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            if (isSkillSheetOpen) {
                ProfileSkillsBottomSheet(
                    skills = skillLabels,
                    onDismissRequest = { onSkillSheetToggle(false) },
                )
            }
        }
    }
}

@Preview(name = "User Profile Detail - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun UserProfileDetailDarkPreview() {
    val sampleDetail = UserProfileDetailModel(
        pengguna = UserProfileInfoModel(
            idPengguna = "u1",
            nama = "Terra Faqih Satria Madjid",
            namaPanggilan = "gra._.aph",
            deskripsi = "Seorang yang memiliki ketertarikan pada dunia 3D dan gameDev yang sedang membuka pameran.",
            postCount = 2,
            exhibitCount = 1,
            kategori = listOf(
                KategoriModel(1, "3D"),
                KategoriModel(2, "2D"),
                KategoriModel(3, "Animation"),
                KategoriModel(4, "Game Dev"),
                KategoriModel(5, "UI/UX"),
            ),
        ),
    )
    VexTheme(mode = ThemeMode.Dark) {
        UserProfileDetailContent(
            isLoading = false,
            isRefreshing = false,
            userDetail = sampleDetail,
            loadError = null,
            canRetry = false,
            selectedTab = ProfileTab.Posts,
            isSkillSheetOpen = false,
            onBackClick = {},
            onRetryClick = {},
            onTabSelected = {},
            onSkillSheetToggle = {},
            onMediaClick = {},
            onExhibitClick = {},
        )
    }
}

@Preview(name = "User Profile Detail - Light Mode", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun UserProfileDetailLightPreview() {
    val sampleDetail = UserProfileDetailModel(
        pengguna = UserProfileInfoModel(
            idPengguna = "u1",
            nama = "Terra Faqih Satria Madjid",
            namaPanggilan = "gra._.aph",
            deskripsi = "Seorang yang memiliki ketertarikan pada dunia 3D dan gameDev yang sedang membuka pameran.",
            postCount = 2,
            exhibitCount = 1,
            kategori = listOf(
                KategoriModel(1, "3D"),
                KategoriModel(2, "2D"),
                KategoriModel(3, "Animation"),
                KategoriModel(4, "Game Dev"),
                KategoriModel(5, "UI/UX"),
            ),
        ),
    )
    VexTheme(mode = ThemeMode.Light) {
        UserProfileDetailContent(
            isLoading = false,
            isRefreshing = false,
            userDetail = sampleDetail,
            loadError = null,
            canRetry = false,
            selectedTab = ProfileTab.Posts,
            isSkillSheetOpen = false,
            onBackClick = {},
            onRetryClick = {},
            onTabSelected = {},
            onSkillSheetToggle = {},
            onMediaClick = {},
            onExhibitClick = {},
        )
    }
}
