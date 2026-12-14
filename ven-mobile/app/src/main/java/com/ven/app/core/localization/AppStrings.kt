package com.ven.app.core.localization

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import java.util.Locale

object AppStrings {
    private var context: Context? = null

    /**
     * Menginisialisasi context aplikasi untuk resolusi string terlokalisasi di luar komponen UI.
     */
    fun init(context: Context) {
        this.context = context.applicationContext
    }

    /**
     * Mengambil string resource sesuai locale aplikasi aktif menggunakan [createConfigurationContext],
     * dengan fallback ke context dasar jika gagal.
     */
    fun get(@StringRes id: Int, vararg args: Any): String {
        val base = context ?: return ""
        return try {
            val activeLocale = locale()
            val config = Configuration(base.resources.configuration).apply {
                setLocale(activeLocale)
            }
            val localizedContext = base.createConfigurationContext(config)
            localizedContext.getString(id, *args)
        } catch (_: Exception) {
            runCatching { base.getString(id, *args) }.getOrDefault("")
        }
    }

    /**
     * Menentukan [Locale] aktif dari preferensi bahasa aplikasi ([AppCompatDelegate])
     * atau konfigurasi sistem perangkat.
     */
    fun locale(): Locale {
        val appLocale = try {
            AppCompatDelegate.getApplicationLocales()[0]
        } catch (_: Exception) {
            null
        }
        return appLocale ?: context?.resources?.configuration?.locales?.get(0) ?: Locale.getDefault()
    }
}
