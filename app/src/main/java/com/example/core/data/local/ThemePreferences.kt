package com.example.core.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "apiclient_prefs")

class ThemePreferences(private val context: Context) {

    private val themeKey = stringPreferencesKey("theme_mode")
    private val activeEnvIdKey = longPreferencesKey("active_environment_id")

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val saved = prefs[themeKey]
        ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.DARK
    }

    val activeEnvironmentId: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[activeEnvIdKey]
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }

    suspend fun setActiveEnvironmentId(id: Long) {
        context.dataStore.edit { prefs ->
            prefs[activeEnvIdKey] = id
        }
    }
}
