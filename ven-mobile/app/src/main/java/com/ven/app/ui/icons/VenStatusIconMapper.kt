package com.ven.app.ui.icons

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.ven.app.R
import com.ven.app.ui.screens.schedule.ScheduleEventItem
import com.ven.app.ui.theme.DarkVexColors
import com.ven.app.ui.theme.LightVexColors
import com.ven.app.ui.theme.VexColors

/**
 * Representasi visual terstandarisasi (ikon drawable, label bahasa Indonesia,
 * warna foreground & background) hasil pemetaan [VenStatusIconMapper].
 */
@Immutable
data class VenStatusVisual(
    @param:DrawableRes val iconRes: Int,
    val label: String,
    val fgColor: Color,
    val bgColor: Color,
)

enum class VenUiStateKind {
    LOADING,
    EMPTY,
    ERROR,
    SUCCESS,
}

enum class VenUserRoleKind {
    CREATOR,
    VISITOR,
}

/**
 * Mapper terpusat (single source of truth) untuk memetakan status pengajuan,
 * kondisi jadwal, state layar (loading/kosong/error), peran pengguna, dan badge notifikasi
 * menjadi ikon, warna, dan label yang konsisten pada Dark & Light mode.
 */
object VenStatusIconMapper {

    fun palette(isDark: Boolean): VexColors = if (isDark) DarkVexColors else LightVexColors

    /**
     * Memetakan status undangan/pengajuan ruang privat ke ikon + warna + label Indonesia.
     */
    fun forInvitationStatus(
        status: String,
        bisaMasuk: Boolean = false,
        isExpired: Boolean = false,
        colors: VexColors = LightVexColors,
    ): VenStatusVisual {
        val normalized = status.trim().lowercase()
        val isDark = colors.bg == DarkVexColors.bg
        val bgAlpha = if (isDark) 0.22f else 0.14f

        return when {
            normalized == "dibatalkan" -> VenStatusVisual(
                iconRes = R.drawable.ic_action_close,
                label = "Dibatalkan",
                fgColor = colors.danger,
                bgColor = colors.danger.copy(alpha = bgAlpha),
            )

            normalized == "ditolak" -> VenStatusVisual(
                iconRes = R.drawable.ic_action_close,
                label = "Ditolak",
                fgColor = colors.danger,
                bgColor = colors.danger.copy(alpha = bgAlpha),
            )

            isExpired -> VenStatusVisual(
                iconRes = R.drawable.ic_action_history,
                label = "Sesi Berakhir",
                fgColor = colors.textMuted,
                bgColor = colors.border.copy(alpha = if (isDark) 0.45f else 0.65f),
            )

            normalized == "disetujui" && bisaMasuk -> VenStatusVisual(
                iconRes = R.drawable.ic_action_play,
                label = "Aktif Sekarang",
                fgColor = colors.success,
                bgColor = colors.success.copy(alpha = bgAlpha),
            )

            normalized == "disetujui" -> VenStatusVisual(
                iconRes = R.drawable.ic_action_check,
                label = "Disetujui • Terjadwal",
                fgColor = colors.primaryText,
                bgColor = colors.primary.copy(alpha = bgAlpha),
            )

            else -> VenStatusVisual(
                iconRes = R.drawable.ic_nav_schedule_outline,
                label = "Menunggu Persetujuan",
                fgColor = colors.accentWarning,
                bgColor = colors.accentWarning.copy(alpha = bgAlpha),
            )
        }
    }

    /**
     * Shortcut langsung dari [ScheduleEventItem].
     */
    fun forEvent(
        event: ScheduleEventItem,
        colors: VexColors = LightVexColors,
    ): VenStatusVisual = forInvitationStatus(
        status = event.status,
        bisaMasuk = event.isApproved && !event.isExpired && event.bisaMasuk,
        isExpired = event.isExpired,
        colors = colors,
    )

    /**
     * Memetakan kondisi tab Jadwal (kosong vs ada sesi aktif/segera mulai).
     */
    fun forScheduleContext(
        hasActiveSession: Boolean,
        pendingCount: Int = 0,
        colors: VexColors = LightVexColors,
    ): VenStatusVisual {
        val isDark = colors.bg == DarkVexColors.bg
        val bgAlpha = if (isDark) 0.22f else 0.14f
        return when {
            hasActiveSession -> VenStatusVisual(
                iconRes = R.drawable.ic_nav_schedule_filled,
                label = "Sesi Aktif",
                fgColor = colors.success,
                bgColor = colors.success.copy(alpha = bgAlpha),
            )

            pendingCount > 0 -> VenStatusVisual(
                iconRes = R.drawable.ic_nav_schedule_filled,
                label = "$pendingCount Menunggu",
                fgColor = colors.accentWarning,
                bgColor = colors.accentWarning.copy(alpha = bgAlpha),
            )

            else -> VenStatusVisual(
                iconRes = R.drawable.ic_nav_schedule_outline,
                label = "Jadwal Kosong",
                fgColor = colors.textMuted,
                bgColor = colors.border.copy(alpha = if (isDark) 0.35f else 0.5f),
            )
        }
    }

    /**
     * Memetakan state UI eksplisit (Loading, Empty, Error, Success).
     */
    fun forUiState(
        state: VenUiStateKind,
        colors: VexColors = LightVexColors,
    ): VenStatusVisual {
        val isDark = colors.bg == DarkVexColors.bg
        val bgAlpha = if (isDark) 0.20f else 0.12f
        return when (state) {
            VenUiStateKind.LOADING -> VenStatusVisual(
                iconRes = R.drawable.ic_action_history,
                label = "Memuat data...",
                fgColor = colors.primaryText,
                bgColor = colors.primary.copy(alpha = bgAlpha),
            )

            VenUiStateKind.EMPTY -> VenStatusVisual(
                iconRes = R.drawable.ic_nav_schedule_outline,
                label = "Belum ada data",
                fgColor = colors.textMuted,
                bgColor = colors.border.copy(alpha = if (isDark) 0.35f else 0.5f),
            )

            VenUiStateKind.ERROR -> VenStatusVisual(
                iconRes = R.drawable.ic_settings_help,
                label = "Terjadi kesalahan",
                fgColor = colors.danger,
                bgColor = colors.danger.copy(alpha = bgAlpha),
            )

            VenUiStateKind.SUCCESS -> VenStatusVisual(
                iconRes = R.drawable.ic_action_check,
                label = "Berhasil",
                fgColor = colors.success,
                bgColor = colors.success.copy(alpha = bgAlpha),
            )
        }
    }

    /**
     * Memetakan peran pengguna (Kreator vs Pengunjung).
     */
    fun forRole(
        role: VenUserRoleKind,
        colors: VexColors = LightVexColors,
    ): VenStatusVisual {
        val isDark = colors.bg == DarkVexColors.bg
        val bgAlpha = if (isDark) 0.22f else 0.14f
        return when (role) {
            VenUserRoleKind.CREATOR -> VenStatusVisual(
                iconRes = R.drawable.ic_category_star,
                label = "Kreator",
                fgColor = colors.primaryText,
                bgColor = colors.primary.copy(alpha = bgAlpha),
            )

            VenUserRoleKind.VISITOR -> VenStatusVisual(
                iconRes = R.drawable.ic_settings_profile,
                label = "Pengunjung",
                fgColor = colors.textSecondary,
                bgColor = colors.border.copy(alpha = if (isDark) 0.35f else 0.5f),
            )
        }
    }

    /**
     * Memetakan ikon notifikasi berdasarkan jumlah notifikasi belum terbaca.
     */
    fun forNotificationBadge(
        unreadCount: Int,
        colors: VexColors = LightVexColors,
    ): VenStatusVisual {
        val isDark = colors.bg == DarkVexColors.bg
        val bgAlpha = if (isDark) 0.22f else 0.14f
        return if (unreadCount > 0) {
            VenStatusVisual(
                iconRes = R.drawable.ic_notification_bell,
                label = if (unreadCount > 99) "99+" else unreadCount.toString(),
                fgColor = colors.primaryText,
                bgColor = colors.primary.copy(alpha = bgAlpha),
            )
        } else {
            VenStatusVisual(
                iconRes = R.drawable.ic_notification_bell,
                label = "Notifikasi",
                fgColor = colors.text,
                bgColor = Color.Transparent,
            )
        }
    }

    /**
     * Ikon Katalog Karya terpusat.
     */
    fun forCatalog(colors: VexColors = LightVexColors): VenStatusVisual = VenStatusVisual(
        iconRes = R.drawable.ic_tab_exhibits_filled,
        label = "Katalog Karya",
        fgColor = colors.primaryText,
        bgColor = colors.primary.copy(alpha = if (colors.bg == DarkVexColors.bg) 0.22f else 0.14f),
    )

    /**
     * Ikon pengajuan menunggu untuk daftar permintaan masuk.
     */
    fun forPendingRequest(colors: VexColors = LightVexColors): VenStatusVisual = VenStatusVisual(
        iconRes = R.drawable.ic_nav_schedule_outline,
        label = "Perlu Tanggapan",
        fgColor = colors.accentWarning,
        bgColor = colors.accentWarning.copy(alpha = if (colors.bg == DarkVexColors.bg) 0.22f else 0.14f),
    )
}
