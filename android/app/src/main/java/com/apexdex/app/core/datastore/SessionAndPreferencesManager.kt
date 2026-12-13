package com.apexdex.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.apexDexDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "apexdex_preferences"
)

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

data class SessionState(
    val token: String? = null,
    val userId: Int? = null,
    val username: String? = null,
    val isGuestMode: Boolean = false,
    val interests: Set<String> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.LIGHT
) {
    val isLoggedIn: Boolean get() = !token.isNullOrBlank() && userId != null
    val hasEnteredApp: Boolean get() = isLoggedIn || isGuestMode
}

class SessionAndPreferencesManager(private val context: Context) {

    private object Keys {
        val TOKEN = stringPreferencesKey("auth_token")
        val USER_ID = intPreferencesKey("user_id")
        val USERNAME = stringPreferencesKey("username")
        val IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
        val INTERESTS = stringSetPreferencesKey("user_interests")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val sessionFlow: Flow<SessionState> = context.apexDexDataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
        val theme = runCatching { ThemeMode.valueOf(rawTheme) }.getOrDefault(ThemeMode.LIGHT)
        SessionState(
            token = prefs[Keys.TOKEN],
            userId = prefs[Keys.USER_ID],
            username = prefs[Keys.USERNAME],
            isGuestMode = prefs[Keys.IS_GUEST_MODE] ?: false,
            interests = prefs[Keys.INTERESTS] ?: emptySet(),
            themeMode = theme
        )
    }

    suspend fun getAccessToken(): String? = sessionFlow.first().token

    suspend fun saveAuthenticatedSession(
        token: String,
        userId: Int,
        username: String,
        interests: List<String>
    ) {
        context.apexDexDataStore.edit { prefs ->
            prefs[Keys.TOKEN] = token
            prefs[Keys.USER_ID] = userId
            prefs[Keys.USERNAME] = username
            prefs[Keys.IS_GUEST_MODE] = false
            prefs[Keys.INTERESTS] = interests.toSet()
        }
    }

    suspend fun enterGuestMode() {
        context.apexDexDataStore.edit { prefs ->
            prefs.remove(Keys.TOKEN)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USERNAME)
            prefs[Keys.IS_GUEST_MODE] = true
        }
    }

    suspend fun clearSession() {
        context.apexDexDataStore.edit { prefs ->
            prefs.remove(Keys.TOKEN)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USERNAME)
            prefs[Keys.IS_GUEST_MODE] = false
            prefs.remove(Keys.INTERESTS)
        }
    }

    suspend fun updateInterests(interests: List<String>) {
        context.apexDexDataStore.edit { prefs ->
            prefs[Keys.INTERESTS] = interests.toSet()
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.apexDexDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun toggleLightDarkTheme() {
        context.apexDexDataStore.edit { prefs ->
            val current = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
            val next = if (current == ThemeMode.DARK.name) ThemeMode.LIGHT.name else ThemeMode.DARK.name
            prefs[Keys.THEME_MODE] = next
        }
    }
}
