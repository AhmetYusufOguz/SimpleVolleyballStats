package org.ahmetyusufoguz.simplevolleyballstats.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.AppLanguage
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.SettingsRepository
import org.ahmetyusufoguz.simplevolleyballstats.presentation.theme.AppTheme

class SettingsRepositoryImpl(
    private val dataStore: DataStore<Preferences>
) : SettingsRepository {

    companion object {
        private val THEME_KEY = stringPreferencesKey("app_theme")
        private val LANGUAGE_KEY = stringPreferencesKey("app_language")
        private val SMART_SELECTION_KEY = booleanPreferencesKey("smart_selection")
        private val MAX_SETS_KEY = intPreferencesKey("match_max_sets")
        private val SET_TARGET_SCORE_KEY = intPreferencesKey("match_set_target_score")
    }

    override fun getTheme(): Flow<AppTheme> {
        return dataStore.data.map { preferences ->
            val themeName = preferences[THEME_KEY] ?: AppTheme.LIGHT.name
            AppTheme.valueOf(themeName)
        }
    }

    override suspend fun setTheme(theme: AppTheme) {
        dataStore.edit { preferences ->
            preferences[THEME_KEY] = theme.name
        }
    }

    override fun getLanguage(): Flow<AppLanguage> {
        return dataStore.data.map { preferences ->
            val langCode = preferences[LANGUAGE_KEY] ?: AppLanguage.TURKISH.code
            AppLanguage.fromCode(langCode)
        }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { preferences ->
            preferences[LANGUAGE_KEY] = language.code
        }
    }

    override fun getSmartSelection(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[SMART_SELECTION_KEY] ?: true
        }
    }

    override suspend fun setSmartSelection(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SMART_SELECTION_KEY] = enabled
        }
    }

    override fun getMaxSets(): Flow<Int> {
        return dataStore.data.map { preferences ->
            val raw = preferences[MAX_SETS_KEY] ?: 5
            if (raw == 3 || raw == 5) raw else 5
        }
    }

    override suspend fun setMaxSets(maxSets: Int) {
        val valid = if (maxSets == 3) 3 else 5
        dataStore.edit { preferences ->
            preferences[MAX_SETS_KEY] = valid
        }
    }

    override fun getSetTargetScore(): Flow<Int> {
        return dataStore.data.map { preferences ->
            val raw = preferences[SET_TARGET_SCORE_KEY] ?: 25
            if (raw in listOf(25, 21, 15)) raw else 25
        }
    }

    override suspend fun setSetTargetScore(targetScore: Int) {
        val valid = if (targetScore in listOf(25, 21, 15)) targetScore else 25
        dataStore.edit { preferences ->
            preferences[SET_TARGET_SCORE_KEY] = valid
        }
    }
}