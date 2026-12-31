package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.NotesViewMode
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.midadDataStore: DataStore<Preferences> by preferencesDataStore(name = "midad_prefs")

class PreferencesRepository(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val viewModeKey = stringPreferencesKey("view_mode")

    val themeMode: Flow<ThemeMode> = context.applicationContext.midadDataStore.data.map { prefs ->
        val raw = prefs[themeModeKey]
        enumValues<ThemeMode>().firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val viewMode: Flow<NotesViewMode> = context.applicationContext.midadDataStore.data.map { prefs ->
        val raw = prefs[viewModeKey]
        enumValues<NotesViewMode>().firstOrNull { it.name == raw } ?: NotesViewMode.GRID
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.applicationContext.midadDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun setViewMode(mode: NotesViewMode) {
        context.applicationContext.midadDataStore.edit { prefs ->
            prefs[viewModeKey] = mode.name
        }
    }
}
