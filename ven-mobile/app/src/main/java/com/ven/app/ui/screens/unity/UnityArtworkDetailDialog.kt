package com.ven.app.ui.screens.unity

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ven.app.ui.components.ui.AutoPlayVideoPlayer
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonVariant
import com.ven.app.ui.components.ui.rememberAsyncImageBitmap
import com.ven.app.ui.icons.VexIcon
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

data class UnityArtworkDetailState(
    val title: String = "",
    val description: String = "",
    val contentType: String = "image",
    val contentUrl: String = "",
)

/**
 * Pop-up Detail Karya minimalis & responsif di dalam PlayScene:
 * - Portrait: kartu vertikal rapi dengan preview proporsional (ContentScale.Fit).
 * - Landscape: layout 2 kolom berdampingan (kiri: media penuh tanpa terpotong, kanan: judul, deskripsi scrollable & tombol Tutup).
 * - Tema (Light/Dark) dan label UI mengikuti pengaturan aplikasi; judul & deskripsi karya ditampilkan asli apa adanya.
 */
@Composable
fun UnityArtworkDetailDialog(
    visible: Boolean,
    detail: UnityArtworkDetailState,
    isIndonesian: Boolean,
    onDismiss: () -> Unit,
) {
    val colors = VexTheme.colors
    val config = LocalConfiguration.current
    val isLandscape = config.screenWidthDp > config.screenHeightDp

    val isVideo = detail.contentType.equals("video", ignoreCase = true)
    val previewBitmap = rememberAsyncImageBitmap(
        if (!isVideo && detail.contentUrl.isNotBlank()) detail.contentUrl else null,
    )

    val labelHeader = if (isIndonesian) "Detail Karya" else "Artwork Details"
    val labelDesc = if (isIndonesian) "Deskripsi" else "Description"
    val labelEmptyDesc = if (isIndonesian) "Tidak ada deskripsi." else "No description."
    val labelClose = if (isIndonesian) "Tutup" else "Close"
    val labelTapToZoom = if (isIndonesian) "Ketuk untuk perbesar" else "Tap to zoom"

    var isZoomViewerOpen by remember { mutableStateOf(false) }

    LaunchedEffect(visible, detail.contentUrl) {
        if (!visible) isZoomViewerOpen = false
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut() + scaleOut(targetScale = 0.94f),
        ) {
            val cardShape = RoundedCornerShape(VexRadius.lg)

            if (isLandscape) {
                // ---- LANDSCAPE: 2-Column Side-by-Side Card ----
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .widthIn(max = 680.dp)
                        .fillMaxHeight(0.84f)
                        .heightIn(max = 360.dp)
                        .clip(cardShape)
                        .background(colors.bg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    // Compact Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = VexSpace.s5, end = VexSpace.s2, top = VexSpace.s2, bottom = VexSpace.s2),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = labelHeader,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.text,
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(34.dp),
                        ) {
                            VexIcon(
                                id = VexIcons.Close,
                                contentDescription = labelClose,
                                tint = colors.textMuted,
                                size = 20.dp,
                            )
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.5f))

                    // Body: Left = Media Preview, Right = Title + Description + Close
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(VexSpace.s4),
                        horizontalArrangement = Arrangement.spacedBy(VexSpace.s4),
                    ) {
                        if (detail.contentUrl.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .weight(1.1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(VexRadius.md))
                                    .background(colors.surfaceInput)
                                    .padding(VexSpace.s2),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isVideo) {
                                    AutoPlayVideoPlayer(
                                        videoUrl = detail.contentUrl,
                                        isPlaying = visible,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else if (previewBitmap != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { isZoomViewerOpen = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Image(
                                            bitmap = previewBitmap,
                                            contentDescription = detail.title,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        ZoomHintPill(
                                            label = labelTapToZoom,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp),
                                        )
                                    }
                                } else {
                                    VexIcon(
                                        id = VexIcons.Tab.Posts.filled,
                                        contentDescription = null,
                                        size = 36.dp,
                                        tint = colors.textMuted,
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(VexSpace.s2),
                            ) {
                                if (detail.title.isNotBlank()) {
                                    Text(
                                        text = detail.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.text,
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(VexSpace.s1)) {
                                    Text(
                                        text = labelDesc,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                        color = colors.textMuted,
                                    )
                                    Text(
                                        text = detail.description.ifBlank { labelEmptyDesc },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (detail.description.isNotBlank()) colors.text else colors.textMuted,
                                    )
                                }
                            }

                            VexButton(
                                text = labelClose,
                                onClick = onDismiss,
                                variant = VexButtonVariant.Outline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = VexSpace.s3),
                            )
                        }
                    }
                }
            } else {
                // ---- PORTRAIT: Clean Vertical Card ----
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VexSpace.s6, vertical = VexSpace.s8)
                        .heightIn(max = 560.dp)
                        .clip(cardShape)
                        .background(colors.bg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = VexSpace.s5, end = VexSpace.s2, top = VexSpace.s3, bottom = VexSpace.s2),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = labelHeader,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.text,
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(36.dp),
                        ) {
                            VexIcon(
                                id = VexIcons.Close,
                                contentDescription = labelClose,
                                tint = colors.textMuted,
                                size = 20.dp,
                            )
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.5f))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = VexSpace.s5, vertical = VexSpace.s4),
                        verticalArrangement = Arrangement.spacedBy(VexSpace.s4),
                    ) {
                        if (detail.contentUrl.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 10f)
                                    .clip(RoundedCornerShape(VexRadius.md))
                                    .background(colors.surfaceInput)
                                    .padding(VexSpace.s2),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isVideo) {
                                    AutoPlayVideoPlayer(
                                        videoUrl = detail.contentUrl,
                                        isPlaying = visible,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else if (previewBitmap != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { isZoomViewerOpen = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Image(
                                            bitmap = previewBitmap,
                                            contentDescription = detail.title,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        ZoomHintPill(
                                            label = labelTapToZoom,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp),
                                        )
                                    }
                                } else {
                                    VexIcon(
                                        id = VexIcons.Tab.Posts.filled,
                                        contentDescription = null,
                                        size = 36.dp,
                                        tint = colors.textMuted,
                                    )
                                }
                            }
                        }

                        if (detail.title.isNotBlank()) {
                            Text(
                                text = detail.title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.text,
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(VexSpace.s1)) {
                            Text(
                                text = labelDesc,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.textMuted,
                            )
                            Text(
                                text = detail.description.ifBlank { labelEmptyDesc },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (detail.description.isNotBlank()) colors.text else colors.textMuted,
                            )
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.5f))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = VexSpace.s5, vertical = VexSpace.s3),
                    ) {
                        VexButton(
                            text = labelClose,
                            onClick = onDismiss,
                            variant = VexButtonVariant.Outline,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        // Fullscreen Pinch-to-Zoom & Double-Tap Zoom Viewer
        if (visible && isZoomViewerOpen && previewBitmap != null) {
            FullscreenZoomImageOverlay(
                bitmap = previewBitmap,
                title = detail.title,
                isIndonesian = isIndonesian,
                onDismiss = { isZoomViewerOpen = false },
            )
        }
    }
}

@Composable
private fun ZoomHintPill(
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.62f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VexIcon(
            id = VexIcons.Search,
            contentDescription = label,
            tint = Color.White,
            size = 13.dp,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
        )
    }
}

@Composable
private fun FullscreenZoomImageOverlay(
    bitmap: ImageBitmap,
    title: String,
    isIndonesian: Boolean,
    onDismiss: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val labelHint = if (isIndonesian) "Cubit atau ketuk 2x untuk zoom" else "Pinch or double-tap to zoom"
    val labelReset = if (isIndonesian) "Reset" else "Reset"
    val labelClose = if (isIndonesian) "Tutup" else "Close"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    if (newScale > 1f) {
                        val maxOffsetX = (size.width * (newScale - 1f)) / 2f
                        val maxOffsetY = (size.height * (newScale - 1f)) / 2f
                        val nextOffset = offset + pan
                        offset = Offset(
                            x = nextOffset.x.coerceIn(-maxOffsetX, maxOffsetX),
                            y = nextOffset.y.coerceIn(-maxOffsetY, maxOffsetY),
                        )
                    } else {
                        offset = Offset.Zero
                    }
                    scale = newScale
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = Offset.Zero
                        }
                    },
                )
            },
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = title,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
        )

        // Top Bar: Title + Reset Zoom + Close
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = VexSpace.s4, vertical = VexSpace.s3),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title.ifBlank { labelHint },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(end = VexSpace.s3),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(VexSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (scale > 1.05f) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.18f))
                            .clickable {
                                scale = 1f
                                offset = Offset.Zero
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "${(scale * 10).toInt() / 10f}x · $labelReset",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f)),
                ) {
                    VexIcon(
                        id = VexIcons.Close,
                        contentDescription = labelClose,
                        tint = Color.White,
                        size = 20.dp,
                    )
                }
            }
        }

        // Bottom Hint
        if (scale <= 1.05f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = VexSpace.s6)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = labelHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
        }
    }
}
