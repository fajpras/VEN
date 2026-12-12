package com.ven.app.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Sumber tunggal alamat dukungan VEN yang dipakai halaman Help dan Privacy Policy.
 * Ganti [EMAIL] bila alamat resmi dukungan berubah agar kedua halaman tetap sinkron.
 */
object SettingsSupport {
    const val EMAIL = "halo@ven.app"

    /**
     * Membuka aplikasi surel pengguna dengan alamat dukungan terisi.
     * Kegagalan (mis. tidak ada aplikasi surel) diabaikan agar halaman tidak crash.
     */
    fun openEmail(context: Context, subject: String) {
        val uri = Uri.parse("mailto:$EMAIL").buildUpon()
            .appendQueryParameter("subject", subject)
            .build()
        val intent = Intent(Intent.ACTION_SENDTO, uri)
        runCatching { context.startActivity(intent) }
    }
}
