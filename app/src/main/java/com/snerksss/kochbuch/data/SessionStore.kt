package com.snerksss.kochbuch.data

import android.content.Context
import android.content.SharedPreferences

class SessionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("kochbuch_prefs", Context.MODE_PRIVATE)

    var serverUrl: String
        get() = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL
        set(value) {
            val cleaned = value.trim().trimEnd('/')
            prefs.edit().putString(KEY_SERVER_URL, cleaned.ifEmpty { DEFAULT_SERVER_URL }).apply()
        }

    var accessToken: String?
        get() = prefs.getString(KEY_ACCESS_TOKEN, null)
        set(value) = prefs.edit().putString(KEY_ACCESS_TOKEN, value).apply()

    var refreshToken: String?
        get() = prefs.getString(KEY_REFRESH_TOKEN, null)
        set(value) = prefs.edit().putString(KEY_REFRESH_TOKEN, value).apply()

    var activeHouseholdId: String?
        get() = prefs.getString(KEY_HOUSEHOLD_ID, null)
        set(value) = prefs.edit().putString(KEY_HOUSEHOLD_ID, value).apply()

    var darkModePref: String
        get() = prefs.getString(KEY_DARK_MODE, "system") ?: "system"
        set(value) = prefs.edit().putString(KEY_DARK_MODE, value).apply()

    var recipePageSize: Int
        get() {
            val saved = prefs.getInt(KEY_RECIPE_PAGE_SIZE, DEFAULT_PAGE_SIZE)
            return if (saved in ALLOWED_PAGE_SIZES) saved else DEFAULT_PAGE_SIZE
        }
        set(value) {
            val valid = if (value in ALLOWED_PAGE_SIZES) value else DEFAULT_PAGE_SIZE
            prefs.edit().putInt(KEY_RECIPE_PAGE_SIZE, valid).apply()
        }

    fun clearAuth() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_HOUSEHOLD_ID)
            .apply()
    }

    companion object {
        const val DEFAULT_SERVER_URL = "https://api.kochbuch.lenaundsimon.de"
        const val DEFAULT_PAGE_SIZE = 24
        val ALLOWED_PAGE_SIZES = listOf(12, 24, 50, 100)
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_HOUSEHOLD_ID = "household_id"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_RECIPE_PAGE_SIZE = "recipe_page_size"
    }
}
