package com.ven.app.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ven.app.BuildConfig
import com.ven.app.R
import com.ven.app.ui.components.layout.VexTopBar
import com.ven.app.ui.components.ui.VexButton
import com.ven.app.ui.components.ui.VexButtonVariant
import com.ven.app.ui.components.ui.VexListRow
import com.ven.app.ui.icons.VexIcon
import com.ven.app.ui.icons.VexIcons
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexRadius
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme

/** Satu pasangan tanya-jawab pada halaman Bantuan. */
private data class HelpFaq(
    @StringRes val question: Int,
    @StringRes val answer: Int,
)

private val HelpFaqs = listOf(
    HelpFaq(R.string.help_faq_q_create_exhibit, R.string.help_faq_a_create_exhibit),
    HelpFaq(R.string.help_faq_q_microphone, R.string.help_faq_a_microphone),
    HelpFaq(R.string.help_faq_q_otp, R.string.help_faq_a_otp),
    HelpFaq(R.string.help_faq_q_change_credentials, R.string.help_faq_a_change_credentials),
    HelpFaq(R.string.help_faq_q_account_inactive, R.string.help_faq_a_account_inactive),
    HelpFaq(R.string.help_faq_q_data_safety, R.string.help_faq_a_data_safety),
    HelpFaq(R.string.help_faq_q_report, R.string.help_faq_a_report),
    HelpFaq(R.string.help_faq_q_delete_account, R.string.help_faq_a_delete_account),
)

/**
 * Halaman Bantuan VEN (Settings > Bantuan).
 * Berisi daftar FAQ yang bisa dibuka-tutup, pintasan ke pengaturan akun,
 * dan kartu kontak dukungan lewat surel.
 */
@Composable
fun SettingsHelpScreen(
    onBackClick: () -> Unit,
    onNavigateToChangePassword: () -> Unit,
    onNavigateToChangeEmail: () -> Unit,
    onNavigateToAccountStatus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val context = LocalContext.current
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp)
    var expandedFaq by rememberSaveable { mutableIntStateOf(NoFaqExpanded) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.bg,
        topBar = {
            VexTopBar.Back(
                title = stringResource(R.string.settings_item_help),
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
                .padding(bottom = VexSpace.s8),
        ) {
            Text(
                text = stringResource(R.string.help_intro),
                style = bodyStyle,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = VexSpace.s6, vertical = VexSpace.s4),
            )

            HelpSectionTitle(title = stringResource(R.string.help_faq_title))

            HelpFaqs.forEachIndexed { index, faq ->
                HelpFaqItem(
                    question = stringResource(faq.question),
                    answer = stringResource(faq.answer),
                    isExpanded = expandedFaq == index,
                    onToggle = {
                        expandedFaq = if (expandedFaq == index) NoFaqExpanded else index
                    },
                )
                HorizontalDivider(thickness = 1.dp, color = colors.border)
            }

            HelpSectionTitle(title = stringResource(R.string.help_quick_actions_title))

            VexListRow(
                icon = VexIcons.SettingsPassword,
                label = stringResource(R.string.settings_item_change_password),
                onClick = onNavigateToChangePassword,
            )
            VexListRow(
                icon = VexIcons.SettingsEmail,
                label = stringResource(R.string.settings_item_change_email),
                onClick = onNavigateToChangeEmail,
            )
            VexListRow(
                icon = VexIcons.SettingsAccountStatus,
                label = stringResource(R.string.settings_item_account_status),
                onClick = onNavigateToAccountStatus,
            )

            Spacer(modifier = Modifier.height(VexSpace.s5))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VexSpace.s6)
                    .background(colors.surface, RoundedCornerShape(VexRadius.lg))
                    .border(
                        width = 1.dp,
                        color = colors.border,
                        shape = RoundedCornerShape(VexRadius.lg),
                    )
                    .padding(VexSpace.s4),
            ) {
                Text(
                    text = stringResource(R.string.help_contact_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text,
                )

                Spacer(modifier = Modifier.height(VexSpace.s2))

                Text(
                    text = stringResource(
                        R.string.help_contact_desc,
                        SettingsSupport.EMAIL,
                        BuildConfig.VERSION_NAME,
                    ),
                    style = bodyStyle,
                    color = colors.textSecondary,
                )

                Spacer(modifier = Modifier.height(VexSpace.s4))

                VexButton(
                    text = stringResource(R.string.help_contact_button),
                    onClick = {
                        SettingsSupport.openEmail(
                            context = context,
                            subject = context.getString(R.string.help_contact_mail_subject),
                        )
                    },
                    variant = VexButtonVariant.Outline,
                    icon = VexIcons.SettingsEmail,
                )
            }
        }
    }
}

private const val NoFaqExpanded = -1

@Composable
private fun HelpSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors

    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = colors.text,
        modifier = modifier.padding(
            start = VexSpace.s6,
            end = VexSpace.s6,
            top = VexSpace.s6,
            bottom = VexSpace.s2,
        ),
    )
}

@Composable
private fun HelpFaqItem(
    question: String,
    answer: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VexTheme.colors
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = colors.text.copy(alpha = 0.15f)),
                role = Role.Button,
                onClick = onToggle,
            )
            .padding(horizontal = VexSpace.s6, vertical = VexSpace.s3),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = question,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.text,
                modifier = Modifier.weight(1f),
            )

            Spacer(modifier = Modifier.width(VexSpace.s3))

            VexIcon(
                id = VexIcons.ChevronDown,
                contentDescription = null,
                size = 18.dp,
                tint = colors.textMuted,
                modifier = Modifier.rotate(if (isExpanded) 180f else 0f),
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Text(
                text = answer,
                style = bodyStyle,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = VexSpace.s2),
            )
        }
    }
}

@Preview(name = "Help - Dark Mode", showBackground = true, backgroundColor = 0xFF1F1F1F)
@Composable
private fun SettingsHelpDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        SettingsHelpScreen(
            onBackClick = {},
            onNavigateToChangePassword = {},
            onNavigateToChangeEmail = {},
            onNavigateToAccountStatus = {},
        )
    }
}

@Preview(name = "Help - Light Mode", showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun SettingsHelpLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        SettingsHelpScreen(
            onBackClick = {},
            onNavigateToChangePassword = {},
            onNavigateToChangeEmail = {},
            onNavigateToAccountStatus = {},
        )
    }
}
