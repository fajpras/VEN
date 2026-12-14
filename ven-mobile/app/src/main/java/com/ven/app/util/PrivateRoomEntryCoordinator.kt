package com.ven.app.util

import android.content.Context
import android.util.Log
import com.ven.app.data.api.ApiUndangan
import com.ven.app.data.api.models.MasukRuangPrivatModel
import com.ven.app.ui.screens.voice.VoiceChatService
import com.yourapp.exhibition.UnityBridge
import org.json.JSONObject

/**
 * Satu sumber kebenaran (single source of truth) untuk masuk ke Ruang Privat Unity 3D
 * dari tab Jadwal/Kalender.
 *
 * Alur: validasi akses ke server (`POST /api/undangan/{id}/masuk`) ->
 * bila `canVoice == true`, ambil token LiveKit (`GET /api/ruangan/{roomId}/voice`) dan
 * jalankan [VoiceChatService.mulai] (degradasi aman bila voice belum dikonfigurasi) ->
 * antrekan payload kontrak JSON v1 ke [UnityBridge] & extra Intent -> buka [VenUnityActivity].
 */
object PrivateRoomEntryCoordinator {

    private const val TAG = "PrivateRoomEntry"

    /**
     * Memvalidasi akses undangan ruang privat ke server, mengaktifkan layanan suara LiveKit
     * bila `canVoice` aktif, mengirim payload `session_init` ke [UnityBridge], dan membuka aktivitas Unity.
     */
    suspend fun enterPrivateRoom(
        context: Context,
        idUndangan: Int,
    ): Result<MasukRuangPrivatModel> {
        val result = ApiUndangan.masukRuangPrivat(idUndangan)
        val session = result.getOrNull() ?: return Result.failure(
            result.exceptionOrNull() ?: IllegalStateException("Gagal memverifikasi akses ruang privat."),
        )

        if (session.canVoice) {
            val numericRoomId = session.roomId.toIntOrNull()
            if (numericRoomId != null) {
                ApiUndangan.voiceToken(numericRoomId, idUndangan)
                    .onSuccess { voiceToken ->
                        if (!voiceToken.url.isNullOrBlank() && voiceToken.token.isNotBlank()) {
                            VoiceChatService.mulai(context, voiceToken.url, voiceToken.token)
                        }
                    }
                    .onFailure { err ->
                        Log.w(TAG, "Voice token unavailable (continuing without voice): ${err.message}")
                    }
            }
        }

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
            sessionInitJson = sessionInitJson,
        )
        context.startActivity(intent)

        return Result.success(session)
    }
}
