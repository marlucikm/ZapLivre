package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "zaplivre_session")

class SessionPreferences(private val context: Context) {
    private object Keys {
        val ACTIVE_PHONE = stringPreferencesKey("active_phone")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val OVERLAY_PROMPTED = booleanPreferencesKey("overlay_prompted")
        val NOTIFICATION_PROMPTED = booleanPreferencesKey("notification_prompted")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    val activePhoneFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_PHONE]?.takeIf { it.isNotBlank() }
    }

    val darkModeFlow: Flow<Boolean?> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_MODE]
    }

    val overlayPromptedFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.OVERLAY_PROMPTED] ?: false
    }

    val appLanguageFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.APP_LANGUAGE] ?: "system"
    }

    suspend fun setActivePhone(phone: String?) {
        context.dataStore.edit { prefs ->
            if (phone.isNullOrBlank()) {
                prefs.remove(Keys.ACTIVE_PHONE)
            } else {
                prefs[Keys.ACTIVE_PHONE] = phone
            }
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = enabled
        }
    }

    suspend fun setOverlayPrompted() {
        context.dataStore.edit { prefs ->
            prefs[Keys.OVERLAY_PROMPTED] = true
        }
    }

    suspend fun setAppLanguage(languageCode: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = languageCode
        }
    }
}
