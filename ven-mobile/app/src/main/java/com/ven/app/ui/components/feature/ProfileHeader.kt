package com.ven.app.ui.components.feature

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.ven.app.R
import com.ven.app.ui.components.ui.Avatar
import com.ven.app.ui.components.ui.AvatarSize
import com.ven.app.ui.components.ui.VexBottomSheet
import com.ven.app.ui.components.ui.VexCounterChip
import com.ven.app.ui.components.ui.VexIconTabs
import com.ven.app.ui.components.ui.VexSkillChip
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.screens.profile.ProfileTab
import com.ven.app.ui.theme.CategoryColorMap
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileHeader(
    initials: String,
    fullName: String,
    postCount: Int,
    exhibitCount: Int,
    skills: List<String>,
    bio: String,
    selectedTab: ProfileTab,
    onTabSelected: (ProfileTab) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes avatarRes: Int? = null,
    avatarBitmap: ImageBitmap? = null,
    avatarUrl: String? = null,
    maxVisibleSkills: Int = 4,
    onSkillsClick: (() -> Unit)? = null,
) {
    val colors = VexTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.bg)
            .padding(horizontal = VexSpace.s6, vertical = VexSpace.s4),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(
                initials = initials,
                size = AvatarSize.Lg,
                imageRes = avatarRes,
                imageBitmap = avatarBitmap,
                imageUrl = avatarUrl,
                contentDescription = fullName,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = VexSpace.s5),
            ) {
                Text(
                    text = fullName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.text,
                    maxLines = 2,
                )

                Spacer(modifier = Modifier.height(VexSpace.s3))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(VexSpace.s8),
                ) {
                    ProfileStatBlock(
                        value = postCount,
                        label = stringResource(R.string.profile_stat_posts),
                    )
                    ProfileStatBlock(
                        value = exhibitCount,
                        label = stringResource(R.string.profile_stat_exhibits),
                    )
                }
            }
        }

        if (skills.isNotEmpty()) {
            val visibleSkills = skills.take(maxVisibleSkills)
            val extraSkillCount = (skills.size - maxVisibleSkills).coerceAtLeast(0)

            Spacer(modifier = Modifier.height(VexSpace.s4))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VexSpace.s2),
                verticalArrangement = Arrangement.spacedBy(VexSpace.s2),
            ) {
                visibleSkills.forEach { skillLabel ->
                    val categoryColor = CategoryColorMap[skillLabel]
                        ?: CategoryColorMap["Others"]
                        ?: colors.primary
                    VexSkillChip(
                        text = skillLabel,
                        categoryColor = categoryColor,
                        onClick = onSkillsClick,
                    )
                }

                if (extraSkillCount > 0) {
                    VexCounterChip(
                        count = extraSkillCount,
                        onClick = onSkillsClick,
                    )
                }
            }
        }

        if (bio.isNotBlank()) {
            Spacer(modifier = Modifier.height(VexSpace.s4))
            Text(
                text = bio,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.text,
            )
        }

        Spacer(modifier = Modifier.height(VexSpace.s4))

        VexIconTabs(
            tabs = listOf(ProfileTab.Posts, ProfileTab.Exhibits),
            selectedTab = selectedTab,
            onTabSelected = onTabSelected,
            iconFor = { tab, isSelected ->
                when (tab) {
                    ProfileTab.Posts -> if (isSelected) VexIcons.Tab.Posts.filled else VexIcons.Tab.Posts.outline
                    ProfileTab.Exhibits -> if (isSelected) VexIcons.Tab.Exhibits.filled else VexIcons.Tab.Exhibits.outline
                }
            },
            contentDescriptionFor = { tab ->
                when (tab) {
                    ProfileTab.Posts -> stringResource(R.string.profile_tab_posts)
                    ProfileTab.Exhibits -> stringResource(R.string.profile_tab_exhibits)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProfileSkillsBottomSheet(
    skills: List<String>,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors

    VexBottomSheet(
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = VexSpace.s6)
                .padding(bottom = VexSpace.s8)
                .navigationBarsPadding(),
        ) {
            Text(
                text = stringResource(R.string.profile_skills_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.text,
                modifier = Modifier.padding(bottom = VexSpace.s4),
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VexSpace.s2),
                verticalArrangement = Arrangement.spacedBy(VexSpace.s2),
            ) {
                skills.forEach { skillLabel ->
                    val categoryColor = CategoryColorMap[skillLabel]
                        ?: CategoryColorMap["Others"]
                        ?: colors.primary
                    VexSkillChip(
                        text = skillLabel,
                        categoryColor = categoryColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileStatBlock(
    value: Int,
    label: String,
) {
    val colors = VexTheme.colors
    Column {
        Text(
            text = "$value",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
            ),
            color = colors.text,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted,
        )
    }
}

@Preview(name = "ProfileHeader - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun ProfileHeaderDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        ProfileHeader(
            initials = "gra._.aph",
            fullName = "Terra Faqih Satria Madjid",
            postCount = 2,
            exhibitCount = 1,
            skills = listOf("3D", "2D", "Animation", "Game Dev", "UI/UX", "Software"),
            bio = "Seorang yang memiliki ketertarikan pada dunia 3D dan gameDev yang sedang membuka pameran.",
            selectedTab = ProfileTab.Posts,
            onTabSelected = {},
            onSkillsClick = {},
        )
    }
}

@Preview(name = "ProfileHeader - Light Mode", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun ProfileHeaderLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        ProfileHeader(
            initials = "gra._.aph",
            fullName = "Terra Faqih Satria Madjid",
            postCount = 2,
            exhibitCount = 1,
            skills = listOf("3D", "2D", "Animation", "Game Dev", "UI/UX", "Software"),
            bio = "Seorang yang memiliki ketertarikan pada dunia 3D dan gameDev yang sedang membuka pameran.",
            selectedTab = ProfileTab.Posts,
            onTabSelected = {},
            onSkillsClick = {},
        )
    }
}
