package com.ven.app.ui.screens.unity

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.gson.JsonParser
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

data class UnityDeletePanelConfirmState(
    val receiverObject: String = "GridPlacer",
    val artworkTitle: String = "",
    val artworkDescription: String = "",
    val hasMedia: Boolean = false,
    val isVideo: Boolean = false,
) {
    companion object {
        fun fromJson(jsonPayload: String): UnityDeletePanelConfirmState {
            if (jsonPayload.isBlank()) return UnityDeletePanelConfirmState()
            return runCatching {
                val obj = JsonParser.parseString(jsonPayload).asJsonObject
                val receiver = obj.get("receiverObject")?.takeIf { !it.isJsonNull }?.asString.orEmpty().trim()
                val title = obj.get("artworkTitle")?.takeIf { !it.isJsonNull }?.asString.orEmpty().trim()
                val desc = obj.get("artworkDescription")?.takeIf { !it.isJsonNull }?.asString.orEmpty().trim()
                val hasMedia = obj.get("hasMedia")?.takeIf { !it.isJsonNull }?.asBoolean ?: false
                val isVideo = obj.get("isVideo")?.takeIf { !it.isJsonNull }?.asBoolean ?: false
                UnityDeletePanelConfirmState(
                    receiverObject = receiver.ifBlank { "GridPlacer" },
                    artworkTitle = title,
                    artworkDescription = desc,
                    hasMedia = hasMedia,
                    isVideo = isVideo,
                )
            }.getOrDefault(UnityDeletePanelConfirmState())
        }
    }
}

/**
 * Dialog konfirmasi minimalis saat menghapus panel 3D yang sudah berisi karya.
 */
@Composable
fun UnityDeletePanelConfirmDialog(
    visible: Boolean,
    state: UnityDeletePanelConfirmState,
    isIndonesian: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = VexTheme.colors

    val titleText = if (isIndonesian) "Hapus panel?" else "Delete panel?"
    val messageText = when {
        state.artworkTitle.isNotBlank() && isIndonesian ->
            "\"${state.artworkTitle}\" akan ikut terhapus dari pameran."
        state.artworkTitle.isNotBlank() ->
            "\"${state.artworkTitle}\" will also be removed."
        isIndonesian ->
            "Karya pada panel ini akan ikut terhapus."
        else ->
            "The artwork on this panel will also be removed."
    }
    val cancelLabel = if (isIndonesian) "Batal" else "Cancel"
    val deleteLabel = if (isIndonesian) "Hapus" else "Delete"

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
                    .background(Color.Black.copy(alpha = 0.50f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCancel,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + scaleIn(initialScale = 0.96f),
            exit = fadeOut() + scaleOut(targetScale = 0.96f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .widthIn(max = 320.dp)
                    .clip(RoundedCornerShape(VexRadius.md))
                    .background(colors.surface)
                    .border(1.dp, colors.border.copy(alpha = 0.5f), RoundedCornerShape(VexRadius.md))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(VexSpace.s5),
            ) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(VexSpace.s2))

                Text(
                    text = messageText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(VexSpace.s5))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VexSpace.s2, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onCancel)
                            .padding(horizontal = VexSpace.s4, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cancelLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.textMuted,
                            maxLines = 1,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.danger)
                            .clickable(onClick = onConfirm)
                            .padding(horizontal = VexSpace.s4, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = deleteLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
