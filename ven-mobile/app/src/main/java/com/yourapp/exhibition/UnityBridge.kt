package com.yourapp.exhibition

import android.util.Log
import com.unity3d.player.UnityPlayer
import com.ven.app.BuildConfig
import java.util.concurrent.ConcurrentLinkedQueue
import org.json.JSONObject

/**
 * Bridge Kotlin <-> Unity menggunakan kontrak JSON Versi 1:
 * - Kotlin -> Unity: antrean pesan (`pendingMessages`) di-flush otomatis saat Unity mengirim event `"ready"`.
 * - Unity -> Kotlin: `onUnityEvent(json)` menerima event `"ready" | "joined" | "left" | "error" | "open_catalog" | "open_private_meeting"`.
 */
object UnityBridge {

    private const val TAG = "UnityBridge"

    @Volatile
    var currentRoomJson: String? = null

    @Volatile
    var currentSessionToken: String? = null

    @Volatile
    private var isUnityReady: Boolean = false

    private val pendingMessages = ConcurrentLinkedQueue<String>()

    var onUnityEventListener: ((event: String, roomId: String, exhibitionId: String, message: String) -> Unit)? = null

    fun resetSessionState() {
        currentRoomJson = null
        currentSessionToken = null
        isUnityReady = false
        pendingMessages.clear()
    }

    /**
     * Mengirim pesan JSON v1 ke Unity (`PlayBridge.OnBridgeMessage`), atau
     * menahannya di antrean hingga Unity mengirim event `"ready"`.
     */
    fun enqueueBridgeMessage(jsonV1: String) {
        if (isUnityReady) {
            runCatching { UnityPlayer.UnitySendMessage("PlayBridge", "OnBridgeMessage", jsonV1) }
                .onFailure { pendingMessages.add(jsonV1) }
        } else {
            pendingMessages.add(jsonV1)
        }
    }

    private fun flushPendingMessages() {
        while (true) {
            val next = pendingMessages.poll() ?: break
            runCatching {
                UnityPlayer.UnitySendMessage("PlayBridge", "OnBridgeMessage", next)
            }.onFailure { e ->
                if (BuildConfig.DEBUG) Log.w(TAG, "Flush bridge message failed: ${e.message}")
            }
        }
    }

    /**
     * Titik masuk event JSON v1 dari C# Unity ke Kotlin (mengatur flush antrean
     * saat `"ready"`, mute/unmute mic saat `"set_mic"`, serta keluar sesi voice).
     */
    @JvmStatic
    fun onUnityEvent(json: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, "Unity event v1: $json")
        runCatching {
            val obj = JSONObject(json)
            val version = obj.optInt("version", 0)
            if (version != 1) {
                Log.w(TAG, "Ignoring unsupported Unity event version: $version")
                return
            }
            val event = obj.optString("event", "")
            val roomId = obj.optString("room_id", "")
            val exhibitionId = obj.optString("exhibition_id", "")
            val message = obj.optString("message", "")

            if (event == "ready") {
                isUnityReady = true
                flushPendingMessages()
                UnityPlayer.currentActivity?.let {
                    com.ven.app.ui.screens.voice.VoiceChatService.sendRequestState(it)
                }
            } else if (event == "left") {
                leaveVoice()
                resetSessionState()
            } else if (event == "leave_voice") {
                leaveVoice()
            } else if (event == "set_mic") {
                val micOn = runCatching {
                    val payload = JSONObject(message)
                    when {
                        payload.has("micOn") -> payload.optBoolean("micOn", false)
                        payload.has("mic_on") -> payload.optBoolean("mic_on", false)
                        else -> false
                    }
                }.getOrDefault(false)
                setVoiceMic(micOn)
            }

            onUnityEventListener?.invoke(event, roomId, exhibitionId, message)
        }.onFailure { e ->
            if (BuildConfig.DEBUG) Log.w(TAG, "Failed parsing Unity event JSON: ${e.message}")
        }
    }

    @JvmStatic
    fun requestRoom() {
        if (BuildConfig.DEBUG) Log.d(TAG, "Unity requested room data")
        Thread {
            var json: String? = null
            var lastErrorCode = 0
            var lastErrorMessage: String? = null
            var roomType = "pameran"
            try {
                val activity = UnityPlayer.currentActivity
                val intent = activity?.intent
                val roomId = intent?.getStringExtra("roomId")?.takeIf { it.isNotBlank() }
                    ?: intent?.getStringExtra("room_id")?.takeIf { it.isNotBlank() }
                val apiBaseUrl = intent?.getStringExtra("apiBaseUrl")?.takeIf { it.isNotBlank() }
                    ?: intent?.getStringExtra("api_base_url")?.takeIf { it.isNotBlank() }
                    ?: BuildConfig.BASE_URL
                val authToken = intent?.getStringExtra("authToken").orEmpty()
                val sessionToken = intent?.getStringExtra("sessionToken")?.takeIf { it.isNotBlank() }
                    ?: currentSessionToken.orEmpty()
                roomType = intent?.getStringExtra("roomType")?.takeIf { it.isNotBlank() } ?: "pameran"

                val isValidBackendId = !roomId.isNullOrBlank() &&
                    (roomId.all { it.isDigit() } || roomId.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")))

                if (isValidBackendId) {
                    val endpoint = if (roomType == "ruangan") {
                        apiBaseUrl.trimEnd('/') + "/ruangan/$roomId/room-dto"
                    } else {
                        apiBaseUrl.trimEnd('/') + "/pameran/$roomId/room-dto"
                    }
                    if (BuildConfig.DEBUG) Log.d(TAG, "Fetching room DTO from: $endpoint")
                    val conn = (java.net.URL(endpoint).openConnection() as java.net.HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 8000
                        setRequestProperty("Accept", "application/json")
                        if (authToken.isNotBlank()) {
                            setRequestProperty("Authorization", "Bearer $authToken")
                        }
                        if (sessionToken.isNotBlank()) {
                            setRequestProperty("X-Session-Token", sessionToken)
                        }
                    }
                    lastErrorCode = conn.responseCode
                    if (conn.responseCode in 200..299) {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        if (body.contains("\"roomId\"") && body.contains("\"templateId\"")) {
                            json = body
                            currentRoomJson = body
                            if (BuildConfig.DEBUG) Log.i(TAG, "Fetched room DTO from backend for room $roomId")
                        }
                    } else {
                        val errorStream = conn.errorStream?.bufferedReader()?.use { it.readText() }
                        lastErrorMessage = errorStream
                        if (BuildConfig.DEBUG) Log.w(TAG, "Backend room-dto returned HTTP ${conn.responseCode}: $errorStream")
                    }
                }
            } catch (e: Exception) {
                lastErrorMessage = e.message
                if (BuildConfig.DEBUG) Log.w(TAG, "Failed to fetch room-dto from backend: ${e.message}")
            }

            if (json.isNullOrBlank()) {
                if (roomType == "ruangan") {
                    val message = when (lastErrorCode) {
                        401 -> "Token sesi ruang privat kedaluwarsa atau telah dicabut."
                        403 -> "Akses ruangan privat ditolak. Jadwal belum dimulai atau tidak terdaftar."
                        404 -> "Ruangan privat tidak ditemukan."
                        410 -> "Sesi ruangan privat telah berakhir atau dibatalkan."
                        else -> "Gagal memuat ruangan privat: ${lastErrorMessage ?: "Koneksi terputus"}"
                    }
                    UnityPlayer.UnitySendMessage("PlayBridge", "OnRoomError", message)
                    return@Thread
                }
                json = """{"roomId":"viewer_room","templateId":"template01","title":"Pameran 3D","description":"","wallColor":"#FFFFFF","isPublic":true,"ownerId":"owner","viewerId":"visitor","items":[
                    {"prefabId":"hpanel_01","position":{"x":0,"y":1.8,"z":5.2},"rotation":{"x":0,"y":180,"z":0}},
                    {"prefabId":"vpanel_01","position":{"x":-4.8,"y":1.8,"z":1.5},"rotation":{"x":0,"y":90,"z":0}}
                ]}"""
            }
            UnityPlayer.UnitySendMessage("PlayBridge", "OnRoomData", json)
        }.start()
    }

    @JvmStatic
    fun openPrivateMeetingRequest(exhibitionId: String, exhibitionTitle: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, "Unity requested private meeting sheet for exhibition: $exhibitionId")
        com.ven.app.ui.screens.unity.VenUnityActivity.openPrivateMeetingRequestSheet(
            exhibitionId = exhibitionId,
            exhibitionTitle = exhibitionTitle,
        )
    }

    @JvmStatic
    fun openCatalog(exhibitionId: String, exhibitionTitle: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, "Unity requested catalog for exhibition: $exhibitionId")
        com.ven.app.ui.screens.unity.VenUnityActivity.openCatalogSheet(
            exhibitionId = exhibitionId,
            exhibitionTitle = exhibitionTitle,
        )
    }

    @JvmStatic
    fun openArtworkDetail(
        title: String,
        description: String,
        contentType: String,
        contentUrl: String,
    ) {
        if (BuildConfig.DEBUG) Log.d(TAG, "Unity requested artwork detail: title='$title', type='$contentType'")
        com.ven.app.ui.screens.unity.VenUnityActivity.showArtworkDetail(
            title = title,
            description = description,
            contentType = contentType,
            contentUrl = contentUrl,
        )
    }

    @JvmStatic
    fun sendRoomData(json: String) {
        currentRoomJson = json
        UnityPlayer.UnitySendMessage("PlayBridge", "OnRoomData", json)
    }

    @JvmStatic
    fun sendError(message: String) {
        UnityPlayer.UnitySendMessage("PlayBridge", "OnRoomError", message)
    }

    @JvmStatic
    fun setVoiceMic(micOn: Boolean) {
        val ctx = UnityPlayer.currentActivity ?: return
        com.ven.app.ui.screens.voice.VoiceChatService.sendSetMic(ctx, micOn)
    }

    @JvmStatic
    fun toggleVoiceMic() {
        val ctx = UnityPlayer.currentActivity ?: return
        com.ven.app.ui.screens.voice.VoiceChatService.sendToggleMic(ctx)
    }

    @JvmStatic
    fun leaveVoice() {
        val ctx = UnityPlayer.currentActivity ?: return
        com.ven.app.ui.screens.voice.VoiceChatService.sendLeave(ctx)
    }
}
