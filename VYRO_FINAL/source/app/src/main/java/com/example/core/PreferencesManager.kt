package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vyroPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vyro_local_prefs"
)

data class LocalAppPrefs(
    val language: String = "ar",
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val notifyFriendRequests: Boolean = true,
    val notifyFriendAccepted: Boolean = true,
    val notifyFriendRejected: Boolean = true,
    val notifyNewMessages: Boolean = true,
    val notifyIncomingCalls: Boolean = true,
    val notifyMissedCalls: Boolean = true,
    val notifyCallUpdates: Boolean = true
)

class PreferencesManager(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("app_language")
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyNotifyRequests = booleanPreferencesKey("notify_friend_requests")
    private val keyNotifyAccepted = booleanPreferencesKey("notify_friend_accepted")
    private val keyNotifyRejected = booleanPreferencesKey("notify_friend_rejected")
    private val keyNotifyMessages = booleanPreferencesKey("notify_new_messages")
    private val keyNotifyIncomingCalls = booleanPreferencesKey("notify_incoming_calls")
    private val keyNotifyMissedCalls = booleanPreferencesKey("notify_missed_calls")
    private val keyNotifyCallUpdates = booleanPreferencesKey("notify_call_updates")

    val prefs: Flow<LocalAppPrefs> = context.applicationContext.vyroPrefsDataStore.data.map { p ->
        val lang = p[keyLanguage]?.takeIf { it == "ar" || it == "en" } ?: "ar"
        val modeRaw = p[keyTheme]
        val mode = ThemeMode.entries.firstOrNull { it.name == modeRaw } ?: ThemeMode.LIGHT
        LocalAppPrefs(
            language = lang,
            themeMode = mode,
            notifyFriendRequests = p[keyNotifyRequests] ?: true,
            notifyFriendAccepted = p[keyNotifyAccepted] ?: true,
            notifyFriendRejected = p[keyNotifyRejected] ?: true,
            notifyNewMessages = p[keyNotifyMessages] ?: true,
            notifyIncomingCalls = p[keyNotifyIncomingCalls] ?: true,
            notifyMissedCalls = p[keyNotifyMissedCalls] ?: true,
            notifyCallUpdates = p[keyNotifyCallUpdates] ?: true
        )
    }

    suspend fun setLanguage(language: String) {
        val safe = if (language == "en") "en" else "ar"
        context.applicationContext.vyroPrefsDataStore.edit { it[keyLanguage] = safe }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.applicationContext.vyroPrefsDataStore.edit { it[keyTheme] = mode.name }
    }

    suspend fun setNotifyFriendRequests(enabled: Boolean) {
        context.applicationContext.vyroPrefsDataStore.edit { it[keyNotifyRequests] = enabled }
    }

    suspend fun setNotifyFriendAccepted(enabled: Boolean) {
        context.applicationContext.vyroPrefsDataStore.edit { it[keyNotifyAccepted] = enabled }
    }

    suspend fun setNotifyFriendRejected(enabled: Boolean) {
        context.applicationContext.vyroPrefsDataStore.edit { it[keyNotifyRejected] = enabled }
    }

    suspend fun setNotifyNewMessages(enabled: Boolean) {
        context.applicationContext.vyroPrefsDataStore.edit { it[keyNotifyMessages] = enabled }
    }

    suspend fun setNotifyIncomingCalls(enabled: Boolean) {
        context.applicationContext.vyroPrefsDataStore.edit { it[keyNotifyIncomingCalls] = enabled }
    }

    suspend fun setNotifyMissedCalls(enabled: Boolean) {
        context.applicationContext.vyroPrefsDataStore.edit { it[keyNotifyMissedCalls] = enabled }
    }

    suspend fun setNotifyCallUpdates(enabled: Boolean) {
        context.applicationContext.vyroPrefsDataStore.edit { it[keyNotifyCallUpdates] = enabled }
    }
}
