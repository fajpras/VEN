package com.ven.app.ui.components.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ven.app.R
import com.ven.app.data.api.SavedAccount
import com.ven.app.ui.components.ui.Avatar
import com.ven.app.ui.components.ui.AvatarSize
import com.ven.app.ui.components.ui.VexBottomSheet
import com.ven.app.ui.icons.VexIcon
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.screens.profile.ProfileViewModel
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSize
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSwitcherBottomSheet(
    accounts: List<SavedAccount>,
    activeAccountId: String?,
    onSelectAccount: (SavedAccount) -> Unit,
    onAddAccount: () -> Unit,
    onRemoveAccount: (SavedAccount) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors

    VexBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = VexSpace.s6)
                .navigationBarsPadding(),
        ) {
            Text(
                text = stringResource(R.string.account_switcher_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.text,
                modifier = Modifier.padding(horizontal = VexSpace.s6, vertical = VexSpace.s3),
            )

            HorizontalDivider(thickness = 1.dp, color = colors.border)

            accounts.forEach { account ->
                val isActive = !activeAccountId.isNullOrBlank() && account.idPengguna == activeAccountId
                val needsSignIn = account.token.isNullOrBlank()
                val avatarUrl = remember(account.fotoProfil) {
                    account.fotoProfil?.takeIf { it.isNotBlank() }?.let { ProfileViewModel.normalisasiUrl(it) }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = colors.text.copy(alpha = 0.08f)),
                            role = Role.Button,
                            onClick = { onSelectAccount(account) },
                        )
                        .padding(horizontal = VexSpace.s6, vertical = VexSpace.s3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(
                        initials = account.namaPanggilan.ifBlank { account.nama.ifBlank { "U" } },
                        size = AvatarSize.Md,
                        imageUrl = avatarUrl,
                        contentDescription = account.nama,
                    )

                    Spacer(modifier = Modifier.width(VexSpace.s3))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = account.displayHandle.ifBlank { account.nama },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                            ),
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = when {
                            needsSignIn -> stringResource(R.string.account_switcher_reauth)
                            account.nama.isNotBlank() -> account.nama
                            else -> account.email
                        }
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (needsSignIn) colors.accentWarning else colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colors.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            VexIcon(
                                id = VexIcons.Check,
                                contentDescription = stringResource(R.string.account_switcher_active),
                                tint = colors.onPrimary,
                                size = 14.dp,
                            )
                        }
                    } else {
                        IconButton(
                            onClick = { onRemoveAccount(account) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            VexIcon(
                                id = VexIcons.Close,
                                contentDescription = stringResource(R.string.account_switcher_remove),
                                tint = colors.textMuted,
                                size = 16.dp,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(VexSpace.s1))
            HorizontalDivider(thickness = 1.dp, color = colors.border)
            Spacer(modifier = Modifier.height(VexSpace.s1))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = colors.text.copy(alpha = 0.08f)),
                        role = Role.Button,
                        onClick = onAddAccount,
                    )
                    .padding(horizontal = VexSpace.s6, vertical = VexSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(VexSize.avatarMd)
                        .clip(CircleShape)
                        .border(1.dp, colors.borderInput, CircleShape)
                        .background(colors.surfaceInput),
                    contentAlignment = Alignment.Center,
                ) {
                    VexIcon(
                        id = VexIcons.Add,
                        contentDescription = null,
                        tint = colors.text,
                        size = 18.dp,
                    )
                }

                Spacer(modifier = Modifier.width(VexSpace.s3))

                Text(
                    text = stringResource(R.string.settings_add_account),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text,
                )
            }
        }
    }
}
