package com.ven.app.ui.components.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ven.app.R
import com.ven.app.ui.icons.VexIcon
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.icons.VexLogo
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexSize
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

object VexTopBar {

    @Composable
    fun Home(
        onCreateClick: () -> Unit,
        onSettingsClick: () -> Unit = {},
        onNotificationClick: () -> Unit = {},
        unreadNotificationCount: Int = 0,
        modifier: Modifier = Modifier,
    ) {
        val colors = VexTheme.colors

        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(colors.bg)
                .statusBarsPadding()
                .height(VexSize.topBar),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VexSpace.s6),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onCreateClick,
                    modifier = Modifier.padding(start = 0.dp),
                ) {
                    VexIcon(
                        id = VexIcons.Add,
                        contentDescription = stringResource(R.string.home_create_post),
                        size = VexSize.icon,
                        tint = colors.text,
                    )
                }

                VexLogo(
                    modifier = Modifier.height(28.dp),
                    contentDescription = stringResource(R.string.app_name),
                )

                IconButton(
                    onClick = onNotificationClick,
                    modifier = Modifier.padding(end = 0.dp),
                ) {
                    Box {
                        VexIcon(
                            id = VexIcons.Bell,
                            contentDescription = stringResource(R.string.home_notifications_desc),
                            size = VexSize.icon,
                            tint = colors.text,
                        )
                        if (unreadNotificationCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(colors.danger),
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun Back(
        title: String,
        onBackClick: () -> Unit,
        modifier: Modifier = Modifier,
        showDivider: Boolean = true,
        trailingContent: @Composable (() -> Unit)? = null,
    ) {
        val colors = VexTheme.colors

        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(colors.bg)
                .statusBarsPadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VexSize.topBar),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VexSpace.s4),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        IconButton(
                            onClick = onBackClick,
                        ) {
                            VexIcon(
                                id = VexIcons.Back,
                                contentDescription = stringResource(R.string.common_back),
                                size = VexSize.icon,
                                tint = colors.text,
                            )
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.text,
                            modifier = Modifier.padding(start = VexSpace.s2),
                        )
                    }

                    if (trailingContent != null) {
                        trailingContent()
                    }
                }
            }

            if (showDivider) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = colors.border,
                )
            }
        }
    }

    @Composable
    fun Profile(
        username: String,
        onCreateClick: () -> Unit,
        onMenuClick: () -> Unit,
        modifier: Modifier = Modifier,
        showDivider: Boolean = false,
        onUsernameClick: (() -> Unit)? = null,
    ) {
        val colors = VexTheme.colors

        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(colors.bg)
                .statusBarsPadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VexSize.topBar),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VexSpace.s6),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onCreateClick,
                        modifier = Modifier.padding(start = 0.dp),
                    ) {
                        VexIcon(
                            id = VexIcons.Add,
                            contentDescription = stringResource(R.string.profile_add),
                            size = VexSize.icon,
                            tint = colors.text,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = VexSpace.s2)
                            .then(
                                if (onUsernameClick != null) {
                                    Modifier.clickable(role = Role.Button, onClick = onUsernameClick)
                                } else {
                                    Modifier
                                },
                            )
                            .padding(vertical = VexSpace.s1),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = username,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.text,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (onUsernameClick != null && username.isNotBlank()) {
                            Spacer(modifier = Modifier.width(4.dp))
                            VexIcon(
                                id = VexIcons.ChevronDown,
                                contentDescription = stringResource(R.string.settings_switch_account),
                                size = 16.dp,
                                tint = colors.textMuted,
                            )
                        }
                    }

                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier.padding(end = 0.dp),
                    ) {
                        VexIcon(
                            id = VexIcons.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                            size = VexSize.icon,
                            tint = colors.text,
                        )
                    }
                }
            }

            if (showDivider) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = colors.border,
                )
            }
        }
    }

    @Composable
    fun Create(
        title: String,
        actionText: String = "",
        onActionClick: () -> Unit = {},
        onCloseOrBackClick: () -> Unit,
        modifier: Modifier = Modifier,
        isBack: Boolean = false,
        actionEnabled: Boolean = true,
        showDivider: Boolean = false,
    ) {
        val colors = VexTheme.colors

        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(colors.bg)
                .statusBarsPadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VexSize.topBar),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VexSpace.s4),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onCloseOrBackClick) {
                            VexIcon(
                                id = if (isBack) VexIcons.Back else VexIcons.Close,
                                contentDescription = if (isBack) {
                                    stringResource(R.string.create_post_back_desc)
                                } else {
                                    stringResource(R.string.create_post_close_desc)
                                },
                                size = VexSize.icon,
                                tint = colors.text,
                            )
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.text,
                            modifier = Modifier.padding(start = VexSpace.s2),
                        )
                    }

                    if (actionText.isNotEmpty()) {
                        Text(
                            text = actionText,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (actionEnabled) colors.primaryText else colors.textMuted,
                            modifier = Modifier
                                .clickable(
                                    enabled = actionEnabled,
                                    role = Role.Button,
                                    onClick = onActionClick,
                                )
                                .padding(horizontal = VexSpace.s3, vertical = VexSpace.s2),
                        )
                    }
                }
            }

            if (showDivider) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = colors.border,
                )
            }
        }
    }
}

// ---------------------------------------------------------
// Previews
// ---------------------------------------------------------

@Preview(name = "Profile TopBar - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun ProfileTopBarDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        VexTopBar.Profile(
            username = "gra._.aph",
            onCreateClick = {},
            onMenuClick = {},
        )
    }
}

@Preview(name = "Profile TopBar - Light Mode", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun ProfileTopBarLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        VexTopBar.Profile(
            username = "gra._.aph",
            onCreateClick = {},
            onMenuClick = {},
        )
    }
}


@Preview(name = "Home TopBar - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun HomeTopBarDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        VexTopBar.Home(
            onCreateClick = {},
            onSettingsClick = {},
        )
    }
}

@Preview(name = "Home TopBar - Light Mode", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun HomeTopBarLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        VexTopBar.Home(
            onCreateClick = {},
            onSettingsClick = {},
        )
    }
}

@Preview(name = "Back TopBar - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun BackTopBarDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        VexTopBar.Back(title = "Forgot Password", onBackClick = {})
    }
}

@Preview(name = "Back TopBar - Light Mode", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun BackTopBarLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        VexTopBar.Back(title = "Forgot Password", onBackClick = {})
    }
}
