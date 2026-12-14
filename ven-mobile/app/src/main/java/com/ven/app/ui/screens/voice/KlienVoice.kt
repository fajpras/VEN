package com.ven.app.ui.screens.voice

import android.content.Context
import android.media.AudioManager
import android.util.Log
import io.livekit.android.LiveKit
import io.livekit.android.events.RoomEvent
import io.livekit.android.room.Room
import io.livekit.android.room.track.LocalAudioTrack
import io.livekit.android.room.track.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull

/** Peristiwa koneksi voice dalam istilah domain VEN (bebas tipe SDK). */
sealed interface PeristiwaVoice {
    /** Peserta masuk atau keluar — hitungan peserta perlu disegarkan. */
    data object PesertaBerubah : PeristiwaVoice

    /** Koneksi terputus dari sisi server. */
    data object Terputus : PeristiwaVoice
}

/**
 * Koneksi voice chat yang digunakan VoiceChatService. Diabstraksi agar
 * logika pemilik koneksi dapat diuji tanpa SDK WebRTC.
 */
interface KlienVoice {
    val peristiwa: Flow<PeristiwaVoice>

    suspend fun hubungkan(url: String, token: String)

    suspend fun setMicAktif(aktif: Boolean)

    suspend fun putuskan()

    fun jumlahPeserta(): Int

    fun inputLevel(): Float = 0f
}

/**
 * Implementasi LiveKit: audio-only, tanpa video. Satu koneksi mewakili
 * satu sesi diskusi ruangan privat.
 */
class KlienVoiceLivekit(context: Context) : KlienVoice {

    private val appContext = context.applicationContext
    private var room: Room? = null

    @Volatile
    private var micEnabled: Boolean = false

    override val peristiwa: Flow<PeristiwaVoice>
        get() {
            val ruang = room ?: return kotlinx.coroutines.flow.emptyFlow()
            return ruang.events.events.mapNotNull { event ->
                when (event) {
                    is RoomEvent.ParticipantConnected, is RoomEvent.ParticipantDisconnected ->
                        PeristiwaVoice.PesertaBerubah

                    is RoomEvent.Disconnected -> PeristiwaVoice.Terputus

                    else -> null
                }
            }
        }

    /**
     * Menghubungkan peserta ke room LiveKit (`url` & `token` dari backend)
     * serta memastikan hardware mic tidak tertinggal dalam kondisi mute.
     */
    override suspend fun hubungkan(url: String, token: String) {
        val ruang = LiveKit.create(appContext)
        room = ruang
        ruang.connect(url, token)
        setAudioManagerMicMute(muted = false)
        ruang.localParticipant.setMicrophoneEnabled(true)
        micEnabled = true
    }

    /**
     * Mematikan atau menyalakan mic di 3 lapis sekaligus: AudioManager OS (HAL),
     * `LocalParticipant.setMicrophoneEnabled`, dan `LocalAudioTrack.enabled`
     * agar tidak ada audio bocor saat tombol mute aktif.
     */
    override suspend fun setMicAktif(aktif: Boolean) {
        micEnabled = aktif
        // Mute/unmute di level OS Audio HAL sekaligus agar tidak ada kebocoran suara saat mute
        setAudioManagerMicMute(muted = !aktif)
        val lp = room?.localParticipant ?: return
        val ok = runCatching { lp.setMicrophoneEnabled(aktif) }
            .onFailure { e -> Log.w(TAG, "setMicrophoneEnabled($aktif) gagal: ${e.message}") }
            .getOrDefault(false)
        // Pastikan LocalAudioTrack yang sudah terpublikasi juga benar-benar mengikuti state enabled
        runCatching {
            val pub = lp.getTrackPublication(Track.Source.MICROPHONE)
            val audioTrack = pub?.track as? LocalAudioTrack
            if (audioTrack != null && audioTrack.enabled != aktif) {
                audioTrack.enabled = aktif
            }
        }.onFailure { e ->
            Log.w(TAG, "Sinkronisasi LocalAudioTrack.enabled=$aktif gagal: ${e.message}")
        }
        Log.d(TAG, "setMicAktif($aktif) -> sdkResult=$ok, isMicEnabled=${lp.isMicrophoneEnabled}")
    }

    override suspend fun putuskan() {
        micEnabled = false
        setAudioManagerMicMute(muted = false)
        room?.disconnect()
        room?.release()
        room = null
    }

    /**
     * Mengatur mute mikrofon pada level AudioManager Android; tidak memengaruhi
     * output speaker sehingga suara lawan bicara tetap terdengar.
     */
    private fun setAudioManagerMicMute(muted: Boolean) {
        runCatching {
            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager != null) {
                audioManager.isMicrophoneMute = muted
            }
        }.onFailure { e ->
            Log.w(TAG, "Gagal set AudioManager.isMicrophoneMute=$muted: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "KlienVoiceLivekit"
    }

    override fun jumlahPeserta(): Int = 1 + (room?.remoteParticipants?.size ?: 0)

    override fun inputLevel(): Float {
        if (!micEnabled) return 0f
        val lp = room?.localParticipant ?: return 0f
        if (!lp.isMicrophoneEnabled) return 0f
        val raw = lp.audioLevel.coerceIn(0f, 1f)
        return if (lp.isSpeaking && raw < 0.15f) 0.35f else raw
    }
}
