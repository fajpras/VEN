package com.ven.app.util

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Layanan penerima push notification FCM secara real-time saat aplikasi aktif
 * maupun berjalan di latar belakang.
 */
class VenFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        FcmTokenManager.onNewToken(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val notifId = data["id_notifikasi"]
            ?.takeIf { it.isNotBlank() }
            ?: message.messageId
            ?: System.currentTimeMillis().toString()
        val title = message.notification?.title
            ?.takeIf { it.isNotBlank() }
            ?: data["judul"]
            ?: "VEN"
        val body = message.notification?.body
            ?.takeIf { it.isNotBlank() }
            ?: data["pesan"]
            ?: data["judul_pameran"]
            ?: ""
        val navigateTo = if (!data["id_undangan"].isNullOrBlank()) {
            FcmTokenManager.NAV_SCHEDULE
        } else {
            FcmTokenManager.NAV_NOTIFICATIONS
        }

        FcmTokenManager.showLocalNotification(
            context = applicationContext,
            notifId = notifId,
            title = title,
            body = body,
            navigateTo = navigateTo,
        )
    }
}
