package com.ven.app.ui.icons

import com.ven.app.ui.theme.DarkVexColors
import com.ven.app.ui.theme.LightVexColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class VenStatusIconMapperTest {

    @Test
    fun `forInvitationStatus maps all statuses consistently in light and dark mode`() {
        val activeLight = VenStatusIconMapper.forInvitationStatus("disetujui", bisaMasuk = true, colors = LightVexColors)
        val activeDark = VenStatusIconMapper.forInvitationStatus("disetujui", bisaMasuk = true, colors = DarkVexColors)
        assertEquals("Aktif Sekarang", activeLight.label)
        assertEquals(activeLight.label, activeDark.label)
        assertNotEquals(activeLight.fgColor, activeDark.fgColor)

        assertEquals(
            "Disetujui • Terjadwal",
            VenStatusIconMapper.forInvitationStatus("disetujui", bisaMasuk = false, colors = LightVexColors).label,
        )
        assertEquals(
            "Menunggu Persetujuan",
            VenStatusIconMapper.forInvitationStatus("diproses", colors = LightVexColors).label,
        )
        assertEquals(
            "Ditolak",
            VenStatusIconMapper.forInvitationStatus("ditolak", colors = LightVexColors).label,
        )
        assertEquals(
            "Dibatalkan",
            VenStatusIconMapper.forInvitationStatus("dibatalkan", colors = LightVexColors).label,
        )
        assertEquals(
            "Sesi Berakhir",
            VenStatusIconMapper.forInvitationStatus("disetujui", isExpired = true, colors = LightVexColors).label,
        )
    }

    @Test
    fun `forUiState and forNotificationBadge and forRole cover all states`() {
        assertEquals("Memuat data...", VenStatusIconMapper.forUiState(VenUiStateKind.LOADING).label)
        assertEquals("Belum ada data", VenStatusIconMapper.forUiState(VenUiStateKind.EMPTY).label)
        assertEquals("Terjadi kesalahan", VenStatusIconMapper.forUiState(VenUiStateKind.ERROR).label)
        assertEquals("Berhasil", VenStatusIconMapper.forUiState(VenUiStateKind.SUCCESS).label)

        assertEquals("Kreator", VenStatusIconMapper.forRole(VenUserRoleKind.CREATOR).label)
        assertEquals("Pengunjung", VenStatusIconMapper.forRole(VenUserRoleKind.VISITOR).label)

        assertEquals("Notifikasi", VenStatusIconMapper.forNotificationBadge(0).label)
        assertEquals("5", VenStatusIconMapper.forNotificationBadge(5).label)
        assertEquals("99+", VenStatusIconMapper.forNotificationBadge(120).label)
    }
}
