package com.ven.app.core.localization

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import java.util.Locale

object AppStrings {
    private var context: Context? = null

    fun init(context: Context) {
        this.context = context.applicationContext
    }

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

    fun locale(): Locale {
        val appLocale = try {
            AppCompatDelegate.getApplicationLocales()[0]
        } catch (_: Exception) {
            null
        }
        return appLocale ?: context?.resources?.configuration?.locales?.get(0) ?: Locale.getDefault()
    }
}
