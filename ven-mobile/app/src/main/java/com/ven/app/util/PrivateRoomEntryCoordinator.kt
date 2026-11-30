package com.ven.app.util

import android.content.Context
import com.ven.app.data.api.ApiUndangan
import com.ven.app.data.api.models.MasukRuangPrivatModel
import com.yourapp.exhibition.UnityBridge
import org.json.JSONObject

/**
 * Satu sumber kebenaran (single source of truth) untuk masuk ke Ruang Privat Unity 3D.
 * Dipakai bersama oleh:
 * 1. Jalur UTAMA: tombol "Masuk" di tab Jadwal
 * 2. Jalur PINTASAN: kartu "Ruang Privat" di slider Pameran Home
 *
 * Alur: validasi ke server (POST /api/undangan/{id}/masuk) -> terbitkan token sesi jangka pendek ->
 * antrekan payload kontrak JSON v1 ke UnityBridge -> buka VenUnityActivity mode ruang privat.
 */
object PrivateRoomEntryCoordinator {

    suspend fun enterPrivateRoom(
        context: Context,
        idUndangan: Int,
    ): Result<MasukRuangPrivatModel> {
        val result = ApiUndangan.masukRuangPrivat(idUndangan)
        val session = result.getOrNull() ?: return Result.failure(
            result.exceptionOrNull() ?: IllegalStateException("Gagal memverifikasi akses ruang privat."),
        )

        val sessionInitJson = JSONObject().apply {
            put("version", 1)
            put("type", "session_init")
            put("room_id", session.roomId)
            put("exhibition_id", session.exhibitionId)
            put("session_token", session.sessionToken)
            put("user_id", session.userId)
            put("role", session.role)
            put("display_name", session.displayName)
            put("mode", session.mode)
            put("can_voice", session.canVoice)
        }.toString()

        UnityBridge.resetSessionState()
        UnityBridge.currentSessionToken = session.sessionToken
        UnityBridge.enqueueBridgeMessage(sessionInitJson)

        val intent = UnityLauncher.createPrivateRoomIntent(
            context = context,
            exhibitionId = session.exhibitionId,
            roomId = session.roomId.toIntOrNull() ?: 0,
            sessionToken = session.sessionToken,
            role = session.role,
            title = session.exhibitionTitle,
        )
        context.startActivity(intent)

        return Result.success(session)
    }
}
