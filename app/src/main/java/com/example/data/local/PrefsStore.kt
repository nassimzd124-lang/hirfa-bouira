package com.example.data.local

import android.content.Context
import com.example.data.AppLanguage
import com.example.data.AuthSession

/**
 * Lightweight SharedPreferences store for non-blocking UI preferences and
 * device-local auth session state (auth tokens are NEVER exported in JSON backups).
 */
class PrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("hirfa_bouira_prefs", Context.MODE_PRIVATE)

    var language: AppLanguage
        get() = AppLanguage.fromCode(prefs.getString(KEY_LANG, "ar"))
        set(value) {
            prefs.edit().putString(KEY_LANG, value.code).apply()
        }

    var darkMode: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()
        }

    /** Empty/null means ALL 45 Bouira municipalities (never hard-lock to El Asnam!). */
    var selectedCommuneFilter: String?
        get() = prefs.getString(KEY_COMMUNE_FILTER, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().putString(KEY_COMMUNE_FILTER, value).apply()
        }

    var lastProfilesSyncIso: String
        get() = prefs.getString(KEY_LAST_PROFILES_SYNC, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_LAST_PROFILES_SYNC, value).apply()
        }

    var lastListingsSyncIso: String
        get() = prefs.getString(KEY_LAST_LISTINGS_SYNC, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_LAST_LISTINGS_SYNC, value).apply()
        }

    var lastSyncDisplayTime: String
        get() = prefs.getString(KEY_LAST_SYNC_DISPLAY, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_LAST_SYNC_DISPLAY, value).apply()
        }

    var hasDismissedOnboarding: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ONBOARDED, value).apply()
        }

    fun saveSession(session: AuthSession?) {
        prefs.edit().apply {
            if (session == null) {
                remove(KEY_USER_ID)
                remove(KEY_USER_EMAIL)
                remove(KEY_ACCESS_TOKEN)
                remove(KEY_REFRESH_TOKEN)
                remove(KEY_EXPIRES_AT)
                remove(KEY_OFFLINE_GUEST)
            } else {
                putString(KEY_USER_ID, session.userId)
                putString(KEY_USER_EMAIL, session.email)
                putString(KEY_ACCESS_TOKEN, session.accessToken)
                putString(KEY_REFRESH_TOKEN, session.refreshToken)
                putLong(KEY_EXPIRES_AT, session.expiresAtEpochSec)
                putBoolean(KEY_OFFLINE_GUEST, session.isOfflineGuest)
            }
        }.apply()
    }

    fun loadSession(): AuthSession? {
        val uid = prefs.getString(KEY_USER_ID, null) ?: return null
        val email = prefs.getString(KEY_USER_EMAIL, "") ?: ""
        val access = prefs.getString(KEY_ACCESS_TOKEN, "") ?: ""
        val refresh = prefs.getString(KEY_REFRESH_TOKEN, "") ?: ""
        val exp = prefs.getLong(KEY_EXPIRES_AT, 0L)
        val offlineGuest = prefs.getBoolean(KEY_OFFLINE_GUEST, false)
        if (offlineGuest) return null
        return AuthSession(uid, email, access, refresh, exp, false)
    }

    companion object {
        private const val KEY_LANG = "pref_lang"
        private const val KEY_DARK_MODE = "pref_dark_mode"
        private const val KEY_COMMUNE_FILTER = "pref_commune_filter"
        private const val KEY_LAST_PROFILES_SYNC = "sync_profiles_iso"
        private const val KEY_LAST_LISTINGS_SYNC = "sync_listings_iso"
        private const val KEY_LAST_SYNC_DISPLAY = "sync_display_time"
        private const val KEY_ONBOARDED = "pref_onboarded"

        // Device-local auth session keys (strictly excluded from JSON backup/restore)
        private const val KEY_USER_ID = "auth_uid"
        private const val KEY_USER_EMAIL = "auth_email"
        private const val KEY_ACCESS_TOKEN = "auth_access_token"
        private const val KEY_REFRESH_TOKEN = "auth_refresh_token"
        private const val KEY_EXPIRES_AT = "auth_expires_at"
        private const val KEY_OFFLINE_GUEST = "auth_offline_guest"
    }
}
