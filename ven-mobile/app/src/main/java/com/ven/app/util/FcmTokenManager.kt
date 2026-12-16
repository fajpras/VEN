package com.ven.app.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.ven.app.MainActivity
import com.ven.app.R
import com.ven.app.data.api.ApiNotifikasi
import com.ven.app.data.api.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Mengelola siklus hidup token FCM perangkat (simpan, refresh, dan hapus saat logout)
 * serta pengiriman notifikasi lokal native Android dengan intent eksplisit ke [MainActivity].
 */
object FcmTokenManager {
    private const val PREF_NAME = "ven_fcm_pref"
    private const val KEY_FCM_TOKEN = "fcm_token"
    private const val KEY_SEEN_NOTIF_IDS = "seen_notif_ids"
    private const val MAX_SEEN_IDS = 100
    private const val CHANNEL_ID = "ven_private_room_notif"
    private const val CHANNEL_NAME = "Notifikasi VEN"

    const val EXTRA_NAVIGATE_TO = "navigate_to"
    const val NAV_NOTIFICATIONS = "notifications"
    const val NAV_SCHEDULE = "schedule"

    /**
     * Mengambil token FCM perangkat yang tersimpan di SharedPreferences lokal.
     */
    fun getCachedToken(context: Context): String? {
        return context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FCM_TOKEN, null)
    }

    /** Dipanggil saat token FCM baru diterima atau diperbarui. */
    fun onNewToken(context: Context, token: String) {
        val appCtx = context.applicationContext
        val trimmed = token.trim()
        if (trimmed.length < 10) return

        appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FCM_TOKEN, trimmed)
            .apply()

        if (SessionManager.getInstance(appCtx).isLoggedIn()) {
            CoroutineScope(Dispatchers.IO).launch {
                ApiNotifikasi.simpanTokenFcm(trimmed)
            }
        }
    }

    /** Sinkronkan token FCM tersimpan setelah pengguna berhasil login atau berpindah akun. */
    fun syncIfLoggedIn(context: Context) {
        val appCtx = context.applicationContext
        if (!SessionManager.getInstance(appCtx).isLoggedIn()) return
        val token = getCachedToken(appCtx) ?: return
        CoroutineScope(Dispatchers.IO).launch {
            ApiNotifikasi.simpanTokenFcm(token)
        }
    }

    /** Ambil token FCM aktif dari Firebase SDK lalu sinkronkan ke backend saat pengguna login. */
    fun refreshAndSyncToken(context: Context) {
        val appCtx = context.applicationContext
        if (!SessionManager.getInstance(appCtx).isLoggedIn()) return
        syncIfLoggedIn(appCtx)
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    onNewToken(appCtx, token)
                }
            }
        }
    }

    /**
     * Menghapus daftar ID notifikasi yang pernah ditampilkan (dipanggil saat berpindah akun).
     */
    fun clearSeenNotifications(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SEEN_NOTIF_IDS)
            .apply()
    }

    /** Hapus token FCM dari backend dan cache lokal saat pengguna logout. */
    fun clearOnLogout(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_FCM_TOKEN, null)
        prefs.edit().remove(KEY_FCM_TOKEN).remove(KEY_SEEN_NOTIF_IDS).apply()

        if (SessionManager.getInstance(appCtx).isLoggedIn()) {
            CoroutineScope(Dispatchers.IO).launch {
                ApiNotifikasi.hapusTokenFcm(cached)
            }
        }
    }

    /**
     * Memeriksa notifikasi belum terbaca dari `/api/notifikasi` lalu menampilkan
     * notifikasi native Android untuk setiap ID yang belum pernah ditampilkan.
     */
    suspend fun pollAndNotify(context: Context) {
        val appCtx = context.applicationContext
        if (!SessionManager.getInstance(appCtx).isLoggedIn()) return

        val res = ApiNotifikasi.getNotifikasi(page = 1, perPage = 10)
        val payload = res.getOrNull() ?: return
        payload.data
            .filter { !it.dibaca && it.id.isNotBlank() }
            .asReversed()
            .forEach { item ->
                val localSchedule = item.waktuIso?.takeIf { it.isNotBlank() }?.let {
                    DateFormatter.formatScheduleDateTime(it)
                }
                val body = listOfNotNull(
                    item.pesan.takeIf { it.isNotBlank() },
                    localSchedule,
                ).joinToString(" · ")
                val destination = if (item.idUndangan != null) NAV_SCHEDULE else NAV_NOTIFICATIONS
                showLocalNotification(
                    context = appCtx,
                    notifId = item.id,
                    title = item.judul.ifBlank { "VEN" },
                    body = body.ifBlank { item.judulPameran.orEmpty() },
                    navigateTo = destination,
                )
            }
    }

    /**
     * Tampilkan notifikasi lokal Android secara idempoten (melacak himpunan ID terbatas)
     * dan tidak tampil bila pengguna sudah logout.
     */
    fun showLocalNotification(
        context: Context,
        notifId: String,
        title: String,
        body: String,
        navigateTo: String = NAV_NOTIFICATIONS,
    ) {
        val appCtx = context.applicationContext
        if (notifId.isBlank()) return
        if (!SessionManager.getInstance(appCtx).isLoggedIn()) return

        val prefs = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val seenIds = prefs.getStringSet(KEY_SEEN_NOTIF_IDS, emptySet()).orEmpty()
        if (notifId in seenIds) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(appCtx)

        val targetDest = if (navigateTo == NAV_SCHEDULE) NAV_SCHEDULE else NAV_NOTIFICATIONS
        val intent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAVIGATE_TO, targetDest)
        }

        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appCtx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(appCtx).notify(notifId.hashCode(), notification)
            val updated = LinkedHashSet<String>(seenIds)
            updated.add(notifId)
            while (updated.size > MAX_SEEN_IDS) {
                val oldest = updated.firstOrNull() ?: break
                updated.remove(oldest)
            }
            prefs.edit().putStringSet(KEY_SEEN_NOTIF_IDS, updated).apply()
        }
    }

    /**
     * Membuat kanal notifikasi Android (Oreo+) dengan prioritas tinggi apabila belum terdaftar.
     */
    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Notifikasi pembaruan pengajuan dan pengingat sesi Ruang Privat VEN"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }
}
