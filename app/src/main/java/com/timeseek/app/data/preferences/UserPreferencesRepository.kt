package com.timeseek.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.timeseek.app.domain.model.AppLanguage
import com.timeseek.app.domain.model.SortOption
import com.timeseek.app.domain.model.ThemeMode
import com.timeseek.app.domain.model.Tolerance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.timeSeekDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "timeseek_preferences"
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val lastSelectedTolerance: Tolerance = Tolerance.DEFAULT,
    val defaultTolerance: Tolerance = Tolerance.DEFAULT,
    val defaultSortOption: SortOption = SortOption.CLOSEST_MATCH,
    val autoPlaySingleResult: Boolean = false
)

interface PreferencesRepository {
    val preferencesFlow: Flow<UserPreferences>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setAppLanguage(language: AppLanguage)
    suspend fun setLastSelectedTolerance(tolerance: Tolerance)
    suspend fun setDefaultTolerance(tolerance: Tolerance)
    suspend fun setDefaultSortOption(sortOption: SortOption)
    suspend fun setAutoPlaySingleResult(enabled: Boolean)
}

class UserPreferencesRepository(
    private val context: Context
) : PreferencesRepository {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val LAST_TOLERANCE = stringPreferencesKey("last_tolerance")
        val DEFAULT_TOLERANCE = stringPreferencesKey("default_tolerance")
        val DEFAULT_SORT = stringPreferencesKey("default_sort")
        val AUTO_PLAY_SINGLE = booleanPreferencesKey("auto_play_single")
    }

    override val preferencesFlow: Flow<UserPreferences> =
        context.timeSeekDataStore.data.map { prefs ->
            val defaultTol = Tolerance.deserialize(prefs[Keys.DEFAULT_TOLERANCE])
            val lastTol = prefs[Keys.LAST_TOLERANCE]?.let { Tolerance.deserialize(it) } ?: defaultTol
            UserPreferences(
                themeMode = ThemeMode.fromNameOrDefault(prefs[Keys.THEME_MODE]),
                appLanguage = AppLanguage.fromNameOrDefault(prefs[Keys.APP_LANGUAGE]),
                lastSelectedTolerance = lastTol,
                defaultTolerance = defaultTol,
                defaultSortOption = SortOption.fromNameOrDefault(prefs[Keys.DEFAULT_SORT]),
                autoPlaySingleResult = prefs[Keys.AUTO_PLAY_SINGLE] ?: false
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.timeSeekDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setAppLanguage(language: AppLanguage) {
        context.timeSeekDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    override suspend fun setLastSelectedTolerance(tolerance: Tolerance) {
        context.timeSeekDataStore.edit { it[Keys.LAST_TOLERANCE] = tolerance.serialize() }
    }

    override suspend fun setDefaultTolerance(tolerance: Tolerance) {
        context.timeSeekDataStore.edit {
            it[Keys.DEFAULT_TOLERANCE] = tolerance.serialize()
            it[Keys.LAST_TOLERANCE] = tolerance.serialize()
        }
    }

    override suspend fun setDefaultSortOption(sortOption: SortOption) {
        context.timeSeekDataStore.edit { it[Keys.DEFAULT_SORT] = sortOption.name }
    }

    override suspend fun setAutoPlaySingleResult(enabled: Boolean) {
        context.timeSeekDataStore.edit { it[Keys.AUTO_PLAY_SINGLE] = enabled }
    }
}
