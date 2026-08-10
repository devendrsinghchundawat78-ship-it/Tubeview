package com.tubeview.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "tubeview_theme")

enum class AppTheme(val displayName: String) {
    Dark("Dark (Default)"),
    Amoled("AMOLED Black"),
    Red("YouTube Red"),
    Blue("Ocean Blue"),
    Green("Forest Green"),
    Purple("Neon Purple")
}

class ThemeStore(private val context: Context) {
    private val DYNAMIC_KEY = booleanPreferencesKey("dynamic_theme")
    private val THEME_KEY = stringPreferencesKey("app_theme")
    private val VIDEO_DYNAMIC_KEY = booleanPreferencesKey("video_dynamic")

    val dynamicEnabled: Flow<Boolean> = context.themeDataStore.data.map { it[DYNAMIC_KEY] ?: false }
    val videoDynamicEnabled: Flow<Boolean> = context.themeDataStore.data.map { it[VIDEO_DYNAMIC_KEY] ?: true }
    val appTheme: Flow<AppTheme> = context.themeDataStore.data.map {
        try { AppTheme.valueOf(it[THEME_KEY] ?: AppTheme.Dark.name) } catch (_: Exception) { AppTheme.Dark }
    }

    suspend fun setDynamic(enabled: Boolean) { context.themeDataStore.edit { it[DYNAMIC_KEY] = enabled } }
    suspend fun setVideoDynamic(enabled: Boolean) { context.themeDataStore.edit { it[VIDEO_DYNAMIC_KEY] = enabled } }
    suspend fun setTheme(theme: AppTheme) { context.themeDataStore.edit { it[THEME_KEY] = theme.name } }
}
