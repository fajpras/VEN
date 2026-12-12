package com.ven.app.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ven.app.R
import com.ven.app.ui.components.layout.VexTopBar
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonVariant
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

/**
 * Satu seksi kebijakan privasi.
 * [paragraphs] dirender sebagai paragraf berurutan, [bullets] sebagai daftar berpoin.
 */
private data class PrivacySection(
    @StringRes val title: Int,
    val paragraphs: List<Int> = emptyList(),
    val bullets: List<Int> = emptyList(),
)

private val PrivacySections = listOf(
    PrivacySection(
        title = R.string.privacy_data_title,
        paragraphs = listOf(R.string.privacy_data_body),
        bullets = listOf(
            R.string.privacy_data_bullet_account,
            R.string.privacy_data_bullet_auth,
            R.string.privacy_data_bullet_content,
            R.string.privacy_data_bullet_voice,
            R.string.privacy_data_bullet_technical,
        ),
    ),
    PrivacySection(
        title = R.string.privacy_use_title,
        bullets = listOf(
            R.string.privacy_use_bullet_account,
            R.string.privacy_use_bullet_showcase,
            R.string.privacy_use_bullet_rooms,
            R.string.privacy_use_bullet_ai,
            R.string.privacy_use_bullet_notification,
            R.string.privacy_use_bullet_security,
        ),
    ),
    PrivacySection(
        title = R.string.privacy_basis_title,
        paragraphs = listOf(R.string.privacy_basis_body),
    ),
    PrivacySection(
        title = R.string.privacy_share_title,
        paragraphs = listOf(R.string.privacy_share_body),
        bullets = listOf(
            R.string.privacy_share_bullet_google,
            R.string.privacy_share_bullet_gemini,
            R.string.privacy_share_bullet_voice,
            R.string.privacy_share_bullet_edgegap,
            R.string.privacy_share_bullet_fcm,
        ),
    ),
    PrivacySection(
        title = R.string.privacy_security_title,
        paragraphs = listOf(
            R.string.privacy_security_body,
            R.string.privacy_security_body_breach,
        ),
    ),
    PrivacySection(
        title = R.string.privacy_retention_title,
        paragraphs = listOf(
            R.string.privacy_retention_body,
            R.string.privacy_retention_body_delete,
        ),
    ),
    PrivacySection(
        title = R.string.privacy_rights_title,
        paragraphs = listOf(R.string.privacy_rights_body),
        bullets = listOf(
            R.string.privacy_rights_bullet_access,
            R.string.privacy_rights_bullet_consent,
            R.string.privacy_rights_bullet_delete,
            R.string.privacy_rights_bullet_complaint,
        ),
    ),
    PrivacySection(
        title = R.string.privacy_children_title,
        paragraphs = listOf(R.string.privacy_children_body),
    ),
    PrivacySection(
        title = R.string.privacy_changes_title,
        paragraphs = listOf(R.string.privacy_changes_body),
    ),
)

/** Halaman Kebijakan Privasi VEN (Settings > Kebijakan privasi). */
@Composable
fun SettingsPrivacyScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val context = LocalContext.current
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.bg,
        topBar = {
            VexTopBar.Back(
                title = stringResource(R.string.settings_item_privacy_policy),
                onBackClick = onBackClick,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(colors.bg)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = VexSpace.s6)
                .padding(top = VexSpace.s5, bottom = VexSpace.s8),
        ) {
            Text(
                text = stringResource(R.string.privacy_header_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.text,
            )

            Spacer(modifier = Modifier.height(VexSpace.s1))

            Text(
                text = stringResource(R.string.privacy_last_updated),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
            )

            Spacer(modifier = Modifier.height(VexSpace.s4))

            HorizontalDivider(thickness = 1.dp, color = colors.border)

            Spacer(modifier = Modifier.height(VexSpace.s4))

            Text(
                text = stringResource(R.string.privacy_intro),
                style = bodyStyle,
                color = colors.textSecondary,
            )

            PrivacySections.forEachIndexed { index, section ->
                PrivacySectionBlock(
                    number = index + 1,
                    section = section,
                )
            }

            PrivacySectionBlock(
                number = PrivacySections.size + 1,
                section = PrivacySection(
                    title = R.string.privacy_contact_title,
                    paragraphs = listOf(R.string.privacy_contact_body),
                ),
            )

            Spacer(modifier = Modifier.height(VexSpace.s3))

            VexButton(
                text = SettingsSupport.EMAIL,
                onClick = {
                    SettingsSupport.openEmail(
                        context = context,
                        subject = context.getString(R.string.privacy_contact_mail_subject),
                    )
                },
                variant = VexButtonVariant.Outline,
                icon = VexIcons.SettingsEmail,
            )
        }
    }
}

@Composable
private fun PrivacySectionBlock(
    number: Int,
    section: PrivacySection,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp)

    Column(modifier = modifier.fillMaxWidth().padding(top = VexSpace.s5)) {
        Text(
            text = "$number. ${stringResource(section.title)}",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.text,
        )

        section.paragraphs.forEach { paragraphRes ->
            Spacer(modifier = Modifier.height(VexSpace.s2))
            Text(
                text = stringResource(paragraphRes),
                style = bodyStyle,
                color = colors.textSecondary,
            )
        }

        if (section.bullets.isNotEmpty()) {
            Spacer(modifier = Modifier.height(VexSpace.s2))
        }

        section.bullets.forEach { bulletRes ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = VexSpace.s1),
            ) {
                Box(modifier = Modifier.width(VexSpace.s4)) {
                    Text(
                        text = "\u2022",
                        style = bodyStyle,
                        color = colors.textMuted,
                    )
                }
                Text(
                    text = stringResource(bulletRes),
                    style = bodyStyle,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Preview(name = "Privacy Policy - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun SettingsPrivacyDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        SettingsPrivacyScreen(onBackClick = {})
    }
}

@Preview(name = "Privacy Policy - Light Mode", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun SettingsPrivacyLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        SettingsPrivacyScreen(onBackClick = {})
    }
}
