package com.ven.app.ui.screens.unity

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonVariant
import com.ven.app.ui.components.ui.rememberAsyncImageBitmap
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

@Immutable
data class CatalogArtworkItem(
    val idKarya: String,
    val title: String,
    val jenis: String,
    val description: String,
    val fileUrl: String?,
    val categoryName: String?,
    val creatorName: String?,
)

@Immutable
data class ExhibitionCatalogState(
    val exhibitionId: String = "",
    val exhibitionTitle: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val items: List<CatalogArtworkItem> = emptyList(),
)

/**
 * Katalog Karya Pameran di atas ruang 3D Unity (juga dapat dipakai ulang di Android).
 * Menyediakan grid thumbnail lazy-load + cache, detail karya, dan tombol "Teleport"
 * untuk berpindah langsung ke depan panel karya tersebut di ruangan 3D.
 */
@Composable
fun ExhibitionCatalogSheet(
    visible: Boolean,
    state: ExhibitionCatalogState,
    isIndonesian: Boolean,
    onTeleportToArtwork: (CatalogArtworkItem) -> Unit,
    onInspectArtwork: (CatalogArtworkItem) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VexTheme.colors
    val config = LocalConfiguration.current
    val isLandscape = config.screenWidthDp > config.screenHeightDp
    val columns = if (isLandscape) 3 else 2

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    color = colors.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(if (isLandscape) 0.88f else 0.78f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                    ) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(40.dp)
                                .height(4.dp)
                                .background(colors.border, RoundedCornerShape(2.dp)),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = VexSpace.s5, vertical = VexSpace.s3),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isIndonesian) "Katalog Karya" else "Artwork Catalog",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.text,
                                )
                                if (state.exhibitionTitle.isNotBlank()) {
                                    Text(
                                        text = state.exhibitionTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = if (isIndonesian) "Tutup" else "Close",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onDismiss)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }

                        HorizontalDivider(thickness = 1.dp, color = colors.border)

                        when {
                            state.isLoading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = colors.primary,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }

                            !state.errorMessage.isNullOrBlank() -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(VexSpace.s6),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = state.errorMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textMuted,
                                    )
                                    Spacer(modifier = Modifier.height(VexSpace.s4))
                                    VexButton(
                                        text = if (isIndonesian) "Coba Lagi" else "Retry",
                                        onClick = onRetry,
                                        variant = VexButtonVariant.Primary,
                                    )
                                }
                            }

                            state.items.isEmpty() -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(VexSpace.s6),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (isIndonesian) {
                                            "Belum ada karya yang terpasang di pameran ini."
                                        } else {
                                            "No artworks in this exhibition yet."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textMuted,
                                    )
                                }
                            }

                            else -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(columns),
                                    contentPadding = PaddingValues(VexSpace.s4),
                                    horizontalArrangement = Arrangement.spacedBy(VexSpace.s3),
                                    verticalArrangement = Arrangement.spacedBy(VexSpace.s3),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(state.items, key = { it.idKarya }) { item ->
                                        CatalogArtworkCard(
                                            item = item,
                                            isIndonesian = isIndonesian,
                                            onTeleport = { onTeleportToArtwork(item) },
                                            onInspect = { onInspectArtwork(item) },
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

@Composable
private fun CatalogArtworkCard(
    item: CatalogArtworkItem,
    isIndonesian: Boolean,
    onTeleport: () -> Unit,
    onInspect: () -> Unit,
) {
    val colors = VexTheme.colors
    val isVideo = item.jenis.equals("video", ignoreCase = true)

    Surface(
        shape = RoundedCornerShape(VexRadius.md),
        color = colors.bg,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .background(colors.border.copy(alpha = 0.25f))
                    .clickable(onClick = onInspect),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = if (!isVideo) rememberAsyncImageBitmap(item.fileUrl) else null
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = if (isVideo) "VIDEO" else "POSTER",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.textMuted,
                    )
                }

                if (!item.categoryName.isNullOrBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp),
                    ) {
                        Text(
                            text = item.categoryName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!item.creatorName.isNullOrBlank()) {
                    Text(
                        text = item.creatorName,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        color = colors.primary,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onTeleport),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Teleport",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                    Surface(
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onInspect),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (isIndonesian) "Detail" else "Detail",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.text,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
