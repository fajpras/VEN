package com.ven.app.ui.screens.unity

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonShape
import com.ven.app.ui.components.ui.VexButtonVariant
import com.ven.app.ui.components.ui.VexTextField
import com.ven.app.ui.components.ui.VexTextFieldVariant
import com.ven.app.ui.components.ui.rememberAsyncImageBitmap
import com.ven.app.ui.icons.VexIcon
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

data class UnityExhibitDetailsState(
    val title: String = "",
    val description: String = "",
    val bannerUrl: String = "",
    val localPreviewBitmap: ImageBitmap? = null,
    val isUploadingBanner: Boolean = false,
    val errorMessage: String? = null,
)

@Composable
fun UnityExhibitDetailsSheet(
    visible: Boolean,
    state: UnityExhibitDetailsState,
    isIndonesian: Boolean,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPickBannerClick: () -> Unit,
    onSaveClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VexTheme.colors
    val headerTitle = if (isIndonesian) "Detail Pameran" else "Exhibition Details"
    val labelBanner = if (isIndonesian) "Thumbnail / Banner" else "Thumbnail / Banner"
    val labelChangeBanner = if (isIndonesian) "Ketuk untuk mengganti gambar" else "Tap to change image"
    val labelTitle = if (isIndonesian) "Judul Pameran" else "Exhibition Title"
    val labelTitleHint = if (isIndonesian) "Masukkan judul pameran" else "Enter exhibition title"
    val labelDesc = if (isIndonesian) "Deskripsi" else "Description"
    val labelDescHint = if (isIndonesian) "Ceritakan konsep pameran Anda" else "Describe your exhibition concept"
    val labelSave = if (isIndonesian) "Simpan Perubahan" else "Save Details"
    val labelClose = if (isIndonesian) "Tutup" else "Close"

    val remoteBitmap = rememberAsyncImageBitmap(
        if (state.localPreviewBitmap == null && state.bannerUrl.isNotBlank()) state.bannerUrl else null,
    )
    val displayBitmap = state.localPreviewBitmap ?: remoteBitmap

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (!state.isUploadingBanner) onDismiss() },
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(colors.bg)
                    .navigationBarsPadding()
                    .imePadding()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.border),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = VexSpace.s5, end = VexSpace.s2, top = VexSpace.s2, bottom = VexSpace.s2),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.text,
                    )
                    IconButton(
                        onClick = { if (!state.isUploadingBanner) onDismiss() },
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
                    Column(verticalArrangement = Arrangement.spacedBy(VexSpace.s2)) {
                        Text(
                            text = labelBanner,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.text,
                        )
                        val bannerShape = RoundedCornerShape(VexRadius.md)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(bannerShape)
                                .background(colors.surfaceInput)
                                .border(1.dp, colors.border, bannerShape)
                                .clickable(enabled = !state.isUploadingBanner, onClick = onPickBannerClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (displayBitmap != null) {
                                Image(
                                    bitmap = displayBitmap,
                                    contentDescription = state.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    VexIcon(
                                        id = VexIcons.Tab.Exhibits.filled,
                                        contentDescription = null,
                                        tint = colors.textMuted,
                                        size = 28.dp,
                                    )
                                    Text(
                                        text = labelChangeBanner,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted,
                                    )
                                }
                            }

                            if (state.isUploadingBanner) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = Color.White,
                                        strokeWidth = 2.5.dp,
                                    )
                                }
                            }
                        }
                    }

                    VexTextField(
                        value = state.title,
                        onValueChange = onTitleChange,
                        label = labelTitle,
                        placeholder = labelTitleHint,
                        variant = VexTextFieldVariant.Boxed,
                        singleLine = true,
                    )

                    VexTextField(
                        value = state.description,
                        onValueChange = onDescriptionChange,
                        label = labelDesc,
                        placeholder = labelDescHint,
                        variant = VexTextFieldVariant.Boxed,
                        singleLine = false,
                    )

                    if (!state.errorMessage.isNullOrBlank()) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.danger,
                        )
                    }

                    Spacer(modifier = Modifier.height(VexSpace.s1))

                    VexButton(
                        text = labelSave,
                        onClick = onSaveClick,
                        variant = VexButtonVariant.Primary,
                        shape = VexButtonShape.Boxed,
                        enabled = !state.isUploadingBanner,
                        loading = state.isUploadingBanner,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
