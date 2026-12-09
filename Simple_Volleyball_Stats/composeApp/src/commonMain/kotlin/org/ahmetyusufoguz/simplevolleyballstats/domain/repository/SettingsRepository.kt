package org.ahmetyusufoguz.simplevolleyballstats.domain.repository

import kotlinx.coroutines.flow.Flow
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.AppLanguage
import org.ahmetyusufoguz.simplevolleyballstats.presentation.theme.AppTheme

interface SettingsRepository {
    fun getTheme(): Flow<AppTheme>
    suspend fun setTheme(theme: AppTheme)

    fun getLanguage(): Flow<AppLanguage>
    suspend fun setLanguage(language: AppLanguage)

    fun getSmartSelection(): Flow<Boolean>
    suspend fun setSmartSelection(enabled: Boolean)

    fun getMaxSets(): Flow<Int>
    suspend fun setMaxSets(maxSets: Int)

    fun getSetTargetScore(): Flow<Int>
    suspend fun setSetTargetScore(targetScore: Int)
}