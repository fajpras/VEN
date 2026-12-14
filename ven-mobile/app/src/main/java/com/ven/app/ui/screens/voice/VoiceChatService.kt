package com.ven.app.ui.screens.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ven.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Foreground service pemilik koneksi voice chat (LiveKit) di proses utama (`:main`).
 *
 * Berkomunikasi lintas proses dengan [VenUnityActivity] (`:unity`) via Intent/Broadcast
 * paket-internal ([ACTION_SET_MIC], [ACTION_TOGGLE_MIC], [ACTION_LEAVE_VOICE] -> `:main`,
 * dan `:main` -> [ACTION_VOICE_STATE] -> `:unity`).
 */
class VoiceChatService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val micMutex = Mutex()
    private var klien: KlienVoice? = null
    private var meterJob: Job? = null
    @Volatile
    private var desiredMicAktif: Boolean = true
    private var lastBroadcastLevel: Float = -1f
    private var lastBroadcastMic: Boolean? = null
    private var lastBroadcastConnected: Boolean? = null

    private val ipcReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_SET_MIC -> {
                    val micOn = intent.getBooleanExtra(EXTRA_MIC_ON, false)
                    setMic(micOn)
                }
                ACTION_TOGGLE_MIC, AKSI_GANTI_MIC -> gantiMic()
                ACTION_LEAVE_VOICE, AKSI_TUTUP -> putuskanDanBerhenti()
                ACTION_REQUEST_VOICE_STATE -> {
                    val st = VoiceSesiStatus.state.value
                    broadcastVoiceState(
                        connected = st.sesi == VoiceSesi.Tersambung,
                        micOn = st.micAktif,
                        inputLevel = st.inputLevel,
                        force = true,
                    )
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter().apply {
            addAction(ACTION_SET_MIC)
            addAction(ACTION_TOGGLE_MIC)
            addAction(ACTION_LEAVE_VOICE)
            addAction(ACTION_REQUEST_VOICE_STATE)
        }
        ContextCompat.registerReceiver(
            this,
            ipcReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SET_MIC -> {
                if (klien == null && VoiceSesiStatus.state.value.sesi == VoiceSesi.Jeda) {
                    stopSelf()
                } else {
                    setMic(intent.getBooleanExtra(EXTRA_MIC_ON, false))
                }
            }
            ACTION_TOGGLE_MIC, AKSI_GANTI_MIC -> {
                if (klien == null && VoiceSesiStatus.state.value.sesi == VoiceSesi.Jeda) {
                    stopSelf()
                } else {
                    gantiMic()
                }
            }
            ACTION_LEAVE_VOICE, AKSI_TUTUP -> putuskanDanBerhenti()
            else -> gabung(intent)
        }
        return START_NOT_STICKY
    }

    /**
     * Membuka koneksi LiveKit WebRTC dari URL & token hasil endpoint `/voice-token`,
     * lalu menyelaraskan kondisi mic awal dengan [desiredMicAktif] agar tombol
     * mute yang ditekan lebih dulu sebelum tersambung tidak tertimpa.
     */
    private fun gabung(intent: Intent?) {
        val url = intent?.getStringExtra(EXTRA_URL).orEmpty()
        val token = intent?.getStringExtra(EXTRA_TOKEN).orEmpty()

        mulaiSebagaiForeground()

        if (url.isBlank() || token.isBlank()) {
            VoiceSesiStatus.gagal(getString(R.string.voice_error_token))
            putuskanDanBerhenti()
            return
        }

        meterJob?.cancel()
        desiredMicAktif = true
        VoiceSesiStatus.menyiapkan()
        broadcastVoiceState(connected = false, micOn = false, inputLevel = 0f, force = true)

        scope.launch {
            try {
                runCatching { klien?.putuskan() }
                val penyambung = KlienVoiceLivekit(applicationContext)
                klien = penyambung
                penyambung.hubungkan(url, token)
                val targetMic = desiredMicAktif
                micMutex.withLock {
                    penyambung.setMicAktif(targetMic)
                }
                VoiceSesiStatus.setMicAktif(targetMic)
                VoiceSesiStatus.tersambung()
                perbaruiNotifikasi()
                broadcastVoiceState(connected = true, micOn = targetMic, inputLevel = 0f, force = true)
                startMeterLoop(penyambung)
                amatiPeristiwa(penyambung)
            } catch (e: Exception) {
                VoiceSesiStatus.gagal(e.message ?: getString(R.string.voice_error_gagal))
                putuskanDanBerhenti()
            }
        }
    }

    /**
     * Mengukur amplitudo mic setiap 100 ms selama sesi tersambung dan mengirimnya
     * ke proses `:unity` (otomatis mengirim 0f saat mic dalam kondisi mute).
     */
    private fun startMeterLoop(penyambung: KlienVoice) {
        meterJob?.cancel()
        meterJob = scope.launch {
            while (isActive && VoiceSesiStatus.state.value.sesi == VoiceSesi.Tersambung) {
                val micOn = VoiceSesiStatus.state.value.micAktif
                val level = if (micOn) penyambung.inputLevel() else 0f
                VoiceSesiStatus.setInputLevel(level)
                broadcastVoiceState(connected = true, micOn = micOn, inputLevel = level, force = false)
                delay(METER_POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun amatiPeristiwa(penyambung: KlienVoice) {
        penyambung.peristiwa.collect { peristiwa ->
            when (peristiwa) {
                PeristiwaVoice.PesertaBerubah ->
                    VoiceSesiStatus.setJumlahPeserta(penyambung.jumlahPeserta())

                PeristiwaVoice.Terputus -> putuskanDanBerhenti()
            }
        }
    }

    /**
     * Memperbarui status mute lokal & notifikasi, lalu mengeksekusi perubahan ke
     * SDK secara berurutan lewat [micMutex] agar klik cepat tidak saling menimpa.
     */
    private fun setMic(aktif: Boolean) {
        desiredMicAktif = aktif
        VoiceSesiStatus.setMicAktif(aktif)
        if (!aktif) {
            VoiceSesiStatus.setInputLevel(0f)
        }
        val sesiSekarang = VoiceSesiStatus.state.value.sesi
        if (sesiSekarang != VoiceSesi.Jeda) {
            perbaruiNotifikasi()
        }
        val connected = sesiSekarang == VoiceSesi.Tersambung
        broadcastVoiceState(
            connected = connected,
            micOn = aktif,
            inputLevel = if (aktif) VoiceSesiStatus.state.value.inputLevel else 0f,
            force = true,
        )

        scope.launch {
            micMutex.withLock {
                val target = desiredMicAktif
                runCatching { klien?.setMicAktif(target) }
                    .onFailure { e -> Log.w(TAG, "Gagal mengatur mic=$target: ${e.message}") }
            }
        }
    }

    private fun gantiMic() {
        setMic(!VoiceSesiStatus.state.value.micAktif)
    }

    private fun putuskanDanBerhenti() {
        meterJob?.cancel()
        meterJob = null
        broadcastVoiceState(connected = false, micOn = false, inputLevel = 0f, force = true)
        VoiceSesiStatus.reset()
        scope.launch {
            runCatching { klien?.putuskan() }
            klien = null
            stopSelf()
        }
    }

    private fun broadcastVoiceState(
        connected: Boolean,
        micOn: Boolean,
        inputLevel: Float,
        force: Boolean,
    ) {
        val clampedLevel = inputLevel.coerceIn(0f, 1f)
        if (!force &&
            lastBroadcastConnected == connected &&
            lastBroadcastMic == micOn &&
            kotlin.math.abs(lastBroadcastLevel - clampedLevel) < 0.02f
        ) {
            return
        }
        lastBroadcastConnected = connected
        lastBroadcastMic = micOn
        lastBroadcastLevel = clampedLevel

        val intent = Intent(ACTION_VOICE_STATE).apply {
            setPackage(packageName)
            putExtra(EXTRA_MIC_ON, micOn)
            putExtra(EXTRA_CONNECTED, connected)
            putExtra(EXTRA_INPUT_LEVEL, clampedLevel)
        }
        runCatching { sendBroadcast(intent) }
    }

    private fun mulaiSebagaiForeground() {
        buatChannel()
        ServiceCompat.startForeground(
            this,
            ID_NOTIFIKASI,
            buatNotifikasi(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
        )
    }

    private fun perbaruiNotifikasi() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(ID_NOTIFIKASI, buatNotifikasi())
    }

    private fun buatChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            ID_CHANNEL,
            getString(R.string.voice_channel_nama),
            NotificationManager.IMPORTANCE_LOW,
        ).apply { description = getString(R.string.voice_channel_deskripsi) }

        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun buatNotifikasi(): Notification {
        val micAktif = VoiceSesiStatus.state.value.micAktif
        val sesi = VoiceSesiStatus.state.value.sesi

        val aksiMic = PendingIntent.getService(
            this,
            PERMINTAAN_GANTI_MIC,
            Intent(this, VoiceChatService::class.java).setAction(AKSI_GANTI_MIC),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val aksiTutup = PendingIntent.getService(
            this,
            PERMINTAAN_TUTUP,
            Intent(this, VoiceChatService::class.java).setAction(AKSI_TUTUP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val teks = when (sesi) {
            VoiceSesi.Menyiapkan -> getString(R.string.voice_notif_menyiapkan)
            else -> getString(R.string.voice_notif_tersambung)
        }

        val builder = NotificationCompat.Builder(this, ID_CHANNEL)
            .setSmallIcon(R.drawable.ic_voice_mic)
            .setContentTitle(getString(R.string.voice_notif_judul))
            .setContentText(teks)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, getString(if (micAktif) R.string.voice_notif_bisu else R.string.voice_notif_nyala), aksiMic)
            .addAction(0, getString(R.string.voice_notif_tutup), aksiTutup)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val pengguna = androidx.core.app.Person.Builder()
                .setName(getString(R.string.voice_notif_judul))
                .setImportant(true)
                .build()

            builder.setStyle(NotificationCompat.CallStyle.forOngoingCall(pengguna, aksiTutup))
        }

        return builder.build()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(ipcReceiver) }
        runCatching {
            val audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager
            if (audioManager != null) {
                audioManager.isMicrophoneMute = false
            }
        }
        meterJob?.cancel()
        scope.cancel()
        VoiceSesiStatus.reset()
        super.onDestroy()
    }

    companion object {

        private const val TAG = "VoiceChatService"
        private const val ID_CHANNEL = "voice_chat_privat"
        private const val ID_NOTIFIKASI = 41
        private const val PERMINTAAN_GANTI_MIC = 42
        private const val PERMINTAAN_TUTUP = 43
        private const val METER_POLL_INTERVAL_MS = 100L

        private const val AKSI_GANTI_MIC = "com.ven.app.voice.GANTI_MIC"
        private const val AKSI_TUTUP = "com.ven.app.voice.TUTUP"

        const val ACTION_SET_MIC = "com.ven.app.voice.SET_MIC"
        const val ACTION_TOGGLE_MIC = "com.ven.app.voice.TOGGLE_MIC"
        const val ACTION_LEAVE_VOICE = "com.ven.app.voice.LEAVE"
        const val ACTION_REQUEST_VOICE_STATE = "com.ven.app.voice.REQUEST_STATE"
        const val ACTION_VOICE_STATE = "com.ven.app.voice.STATE"

        const val EXTRA_MIC_ON = "extra_mic_on"
        const val EXTRA_CONNECTED = "extra_connected"
        const val EXTRA_INPUT_LEVEL = "extra_input_level"

        private const val EXTRA_URL = "extra_voice_url"
        private const val EXTRA_TOKEN = "extra_voice_token"

        /** Nyalakan sesi voice: foreground service + koneksi LiveKit. */
        fun mulai(context: Context, url: String?, token: String) {
            val intent = Intent(context, VoiceChatService::class.java)
                .putExtra(EXTRA_URL, url.orEmpty())
                .putExtra(EXTRA_TOKEN, token)

            ContextCompat.startForegroundService(context, intent)
        }

        /** Akhiri sesi voice yang sedang berjalan (jika ada). */
        fun akhiri(context: Context) {
            sendLeave(context)
        }

        /**
         * Mengirim perintah nyala/mati mic lintas proses (`:unity` -> `:main`) via
         * explicit `startService`, dengan fallback broadcast bila ditolak OS.
         */
        fun sendSetMic(context: Context, micOn: Boolean) {
            val serviceIntent = Intent(context, VoiceChatService::class.java).apply {
                action = ACTION_SET_MIC
                putExtra(EXTRA_MIC_ON, micOn)
            }
            val delivered = runCatching { context.startService(serviceIntent) != null }.getOrDefault(false)
            if (!delivered) {
                val broadcast = Intent(ACTION_SET_MIC).apply {
                    setPackage(context.packageName)
                    putExtra(EXTRA_MIC_ON, micOn)
                }
                runCatching { context.sendBroadcast(broadcast) }
            }
        }

        fun sendToggleMic(context: Context) {
            val serviceIntent = Intent(context, VoiceChatService::class.java).apply {
                action = ACTION_TOGGLE_MIC
            }
            val delivered = runCatching { context.startService(serviceIntent) != null }.getOrDefault(false)
            if (!delivered) {
                val broadcast = Intent(ACTION_TOGGLE_MIC).apply {
                    setPackage(context.packageName)
                }
                runCatching { context.sendBroadcast(broadcast) }
            }
        }

        fun sendLeave(context: Context) {
            val serviceIntent = Intent(context, VoiceChatService::class.java).apply {
                action = ACTION_LEAVE_VOICE
            }
            val delivered = runCatching { context.startService(serviceIntent) != null }.getOrDefault(false)
            if (!delivered) {
                val broadcast = Intent(ACTION_LEAVE_VOICE).apply {
                    setPackage(context.packageName)
                }
                runCatching { context.sendBroadcast(broadcast) }
            }
        }

        fun sendRequestState(context: Context) {
            val intent = Intent(ACTION_REQUEST_VOICE_STATE).apply {
                setPackage(context.packageName)
            }
            context.sendBroadcast(intent)
        }
    }
}
