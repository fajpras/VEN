package com.ven.app.data.preference

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

interface ExploreHistoryStore {
    fun load(): List<String>
    fun save(queries: List<String>)
    fun load(userId: String): List<String> = load()
    fun save(userId: String, queries: List<String>) = save(queries)
    fun clear(userId: String? = null) {}
}

class ExploreHistoryPreferences private constructor(context: Context) : ExploreHistoryStore {

    private val preferences: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val listType = object : TypeToken<List<String>>() {}.type

    override fun load(): List<String> = load("guest")

    override fun save(queries: List<String>) {
        save("guest", queries)
    }

    override fun load(userId: String): List<String> {
        val scopedKey = "${KEY_HISTORY}_${userId.ifBlank { "guest" }}"
        val json = preferences.getString(scopedKey, null)
            ?: if (userId == "guest") preferences.getString(KEY_HISTORY, null) else null
            ?: return emptyList()
        return try {
            gson.fromJson<List<String>>(json, listType) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun save(userId: String, queries: List<String>) {
        try {
            val scopedKey = "${KEY_HISTORY}_${userId.ifBlank { "guest" }}"
            preferences.edit().putString(scopedKey, gson.toJson(queries, listType)).apply()
        } catch (_: Exception) {
        }
    }

    override fun clear(userId: String?) {
        if (userId.isNullOrBlank()) {
            preferences.edit().clear().apply()
        } else {
            val scopedKey = "${KEY_HISTORY}_${userId}"
            preferences.edit().remove(scopedKey).apply()
        }
    }

    companion object {
        private const val PREF_NAME = "ven_explore_pref"
        private const val KEY_HISTORY = "key_explore_history"

        @Volatile
        private var INSTANCE: ExploreHistoryPreferences? = null

        fun getInstance(context: Context): ExploreHistoryPreferences {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ExploreHistoryPreferences(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
