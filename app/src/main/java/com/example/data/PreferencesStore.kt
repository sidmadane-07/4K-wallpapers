package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pinspirationPrefs: DataStore<Preferences> by preferencesDataStore(name = "pinspiration_prefs")

class PreferencesStore(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
    }

    val themeMode: Flow<ThemeMode> = appContext.pinspirationPrefs.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val recentSearches: Flow<List<String>> = appContext.pinspirationPrefs.data.map { prefs ->
        val raw = prefs[Keys.RECENT_SEARCHES].orEmpty()
        if (raw.isBlank()) emptyList()
        else raw.split("||").map { it.trim() }.filter { it.isNotBlank() }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.pinspirationPrefs.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun addRecentSearch(query: String) {
        val cleaned = query.trim().replace("||", " ")
        if (cleaned.isBlank()) return
        appContext.pinspirationPrefs.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                .orEmpty()
                .split("||")
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.equals(cleaned, ignoreCase = true) }
            val updated = (listOf(cleaned) + current).take(10)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("||")
        }
    }

    suspend fun clearRecentSearches() {
        appContext.pinspirationPrefs.edit { prefs ->
            prefs.remove(Keys.RECENT_SEARCHES)
        }
    }
}
