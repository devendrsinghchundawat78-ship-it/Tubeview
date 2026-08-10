package com.tubeview.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.modeDataStore by preferencesDataStore(name = "tubeview_mode")

enum class AppMode { VIDEO, MUSIC }

class AppModeStore(private val context: Context) {
    private val MODE_KEY = stringPreferencesKey("app_mode")
    val mode: Flow<AppMode> = context.modeDataStore.data.map {
        try { AppMode.valueOf(it[MODE_KEY] ?: AppMode.VIDEO.name) } catch (_: Exception) { AppMode.VIDEO }
    }
    suspend fun setMode(mode: AppMode) { context.modeDataStore.edit { it[MODE_KEY] = mode.name } }
}
