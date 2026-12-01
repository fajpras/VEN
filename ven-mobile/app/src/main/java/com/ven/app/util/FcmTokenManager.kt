package com.ven.app.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ven.app.MainActivity
import com.ven.app.R
import com.ven.app.data.api.ApiNotifikasi
import com.ven.app.data.api.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Mengelola siklus hidup token FCM perangkat (simpan, refresh, dan hapus saat logout)
 * serta pengiriman notifikasi lokal dengan deep link ke layar Jadwal/Sesi Ruang Privat.
 */
object FcmTokenManager {
    private const val PREF_NAME = "ven_fcm_pref"
    private const val KEY_FCM_TOKEN = "fcm_token"
    private const val KEY_LAST_NOTIF_ID = "last_notified_id"
    private const val CHANNEL_ID = "ven_private_room_notif"
    private const val CHANNEL_NAME = "Ruang Privat VEN"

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

    /** Sinkronkan token FCM tersimpan setelah pengguna berhasil login. */
    fun syncIfLoggedIn(context: Context) {
        val appCtx = context.applicationContext
        if (!SessionManager.getInstance(appCtx).isLoggedIn()) return
        val token = getCachedToken(appCtx) ?: return
        CoroutineScope(Dispatchers.IO).launch {
            ApiNotifikasi.simpanTokenFcm(token)
        }
    }

    /** Hapus token FCM dari backend dan cache lokal saat pengguna logout. */
    fun clearOnLogout(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_FCM_TOKEN, null)
        prefs.edit().remove(KEY_FCM_TOKEN).remove(KEY_LAST_NOTIF_ID).apply()

        if (SessionManager.getInstance(appCtx).isLoggedIn()) {
            CoroutineScope(Dispatchers.IO).launch {
                ApiNotifikasi.hapusTokenFcm(cached)
            }
        }
    }

    /**
     * Tampilkan notifikasi lokal Android secara idempoten (tidak duplikat untuk notifId sama)
     * dan tidak tampil bila pengguna sudah logout.
     */
    fun showLocalNotification(
        context: Context,
        notifId: String,
        title: String,
        body: String,
        deepLink: String? = null,
    ) {
        val appCtx = context.applicationContext
        if (!SessionManager.getInstance(appCtx).isLoggedIn()) return

        val prefs = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_NOTIF_ID, null) == notifId) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(appCtx)

        val intent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!deepLink.isNullOrBlank()) {
                action = Intent.ACTION_VIEW
                data = Uri.parse(deepLink)
                putExtra("ven_deep_link", deepLink)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appCtx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nav_schedule_filled)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(appCtx).notify(notifId.hashCode(), notification)
            prefs.edit().putString(KEY_LAST_NOTIF_ID, notifId).apply()
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Notifikasi pengajuan, persetujuan, dan pengingat sesi Ruang Privat VEN"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }
}
