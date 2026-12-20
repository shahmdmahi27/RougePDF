package com.shahmdmahi.rougepdf.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shahmdmahi.rougepdf.engine.PageSizePreset
import com.shahmdmahi.rougepdf.ui.theme.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "rougepdf_settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val defaultPageSize: PageSizePreset = PageSizePreset.A4,
    val completedTasksCount: Int = 0,
    val lastReviewPromptEpochMs: Long = 0L,
    val debugUseFakeBilling: Boolean = false,
    val debugEeaConsent: Boolean = false,
)

@Singleton
class SettingsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyDynamicColor = booleanPreferencesKey("dynamic_color")
    private val keyDefaultPageSize = stringPreferencesKey("default_page_size")
    private val keyCompletedTasks = intPreferencesKey("completed_tasks_count")
    private val keyLastReview = longPreferencesKey("last_review_prompt_epoch_ms")
    private val keyDebugFakeBilling = booleanPreferencesKey("debug_fake_billing")
    private val keyDebugEeaConsent = booleanPreferencesKey("debug_eea_consent")

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[keyTheme]?.let { raw ->
                runCatching { ThemeMode.valueOf(raw) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            dynamicColor = prefs[keyDynamicColor] ?: false,
            defaultPageSize = prefs[keyDefaultPageSize]?.let { raw ->
                runCatching { PageSizePreset.valueOf(raw) }.getOrNull()
            } ?: PageSizePreset.A4,
            completedTasksCount = prefs[keyCompletedTasks] ?: 0,
            lastReviewPromptEpochMs = prefs[keyLastReview] ?: 0L,
            debugUseFakeBilling = prefs[keyDebugFakeBilling] ?: false,
            debugEeaConsent = prefs[keyDebugEeaConsent] ?: false,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[keyTheme] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { it[keyDynamicColor] = enabled }
    }

    suspend fun setDefaultPageSize(size: PageSizePreset) {
        context.settingsDataStore.edit { it[keyDefaultPageSize] = size.name }
    }

    suspend fun incrementCompletedTasks() {
        context.settingsDataStore.edit { prefs ->
            prefs[keyCompletedTasks] = (prefs[keyCompletedTasks] ?: 0) + 1
        }
    }

    suspend fun setLastReviewPromptEpochMs(epochMs: Long) {
        context.settingsDataStore.edit { it[keyLastReview] = epochMs }
    }

    suspend fun setDebugUseFakeBilling(enabled: Boolean) {
        context.settingsDataStore.edit { it[keyDebugFakeBilling] = enabled }
    }

    suspend fun setDebugEeaConsent(enabled: Boolean) {
        context.settingsDataStore.edit { it[keyDebugEeaConsent] = enabled }
    }
}
