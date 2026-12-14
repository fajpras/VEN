package com.ven.app.data.preference

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

enum class AppLanguage(val tag: String) {
    English("en"),
    Indonesian("in"),
    ;

    companion object {
        /**
         * Mengonversi tag bahasa (mis. `in`/`id` atau `en`) menjadi enum [AppLanguage],
         * default ke Bahasa Inggris.
         */
        fun fromTag(tag: String?): AppLanguage {
            return when {
                tag == null -> English
                tag.startsWith("in") || tag.startsWith("id") -> Indonesian
                else -> English
            }
        }

        /**
         * Membaca bahasa aplikasi yang sedang aktif dari konfigurasi [AppCompatDelegate].
         */
        fun current(): AppLanguage {
            return fromTag(AppCompatDelegate.getApplicationLocales().toLanguageTags())
        }

        /**
         * Menerapkan pilihan bahasa aplikasi secara global melalui [AppCompatDelegate.setApplicationLocales].
         */
        fun select(language: AppLanguage) {
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(language.tag),
            )
        }
    }
}
