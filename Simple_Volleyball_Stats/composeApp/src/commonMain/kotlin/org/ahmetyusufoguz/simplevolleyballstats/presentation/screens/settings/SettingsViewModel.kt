package org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.AppLanguage
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.MatchStatus
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.MatchRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.PlayerRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.SettingsRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.TeamRepository
import org.ahmetyusufoguz.simplevolleyballstats.presentation.theme.AppTheme

data class SettingsState(
    val currentTheme: AppTheme = AppTheme.LIGHT,
    val currentLanguage: AppLanguage = AppLanguage.TURKISH,
    val smartSelection: Boolean = true,
    val maxSets: Int = 5,
    val setTargetScore: Int = 25,
    val teamCount: Int = 0,
    val playerCount: Int = 0,
    val finishedMatchCount: Int = 0,
    val unfinishedMatchCount: Int = 0,
    val statusMessage: String? = null,
    val isLoading: Boolean = true
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val teamRepository: TeamRepository,
    private val playerRepository: PlayerRepository,
    private val matchRepository: MatchRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    init {
        loadSettings()
        observeDatabaseStats()
    }

    private fun loadSettings() {
        viewModelScope.launch {
            settingsRepository.getTheme().collect { theme ->
                _state.update { it.copy(currentTheme = theme, isLoading = false) }
            }
        }
        viewModelScope.launch {
            settingsRepository.getLanguage().collect { language ->
                _state.update { it.copy(currentLanguage = language) }
            }
        }
        viewModelScope.launch {
            settingsRepository.getSmartSelection().collect { enabled ->
                _state.update { it.copy(smartSelection = enabled) }
            }
        }
        viewModelScope.launch {
            settingsRepository.getMaxSets().collect { maxSets ->
                _state.update { it.copy(maxSets = maxSets) }
            }
        }
        viewModelScope.launch {
            settingsRepository.getSetTargetScore().collect { score ->
                _state.update { it.copy(setTargetScore = score) }
            }
        }
    }

    private fun observeDatabaseStats() {
        viewModelScope.launch {
            teamRepository.getAllTeams().collect { teams ->
                var totalPlayers = 0
                for (team in teams) {
                    totalPlayers += playerRepository.getPlayerCount(team.id)
                }
                _state.update {
                    it.copy(
                        teamCount = teams.size,
                        playerCount = totalPlayers
                    )
                }
            }
        }
        viewModelScope.launch {
            matchRepository.getAllMatches().collect { matches ->
                val finished = matches.count { it.status == MatchStatus.FINISHED }
                val unfinished = matches.count { it.status != MatchStatus.FINISHED }
                _state.update {
                    it.copy(
                        finishedMatchCount = finished,
                        unfinishedMatchCount = unfinished
                    )
                }
            }
        }
    }

    fun setTheme(theme: AppTheme) {
        viewModelScope.launch {
            settingsRepository.setTheme(theme)
        }
    }

    fun setSmartSelection(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSmartSelection(enabled)
        }
    }

    fun setMaxSets(maxSets: Int) {
        viewModelScope.launch {
            settingsRepository.setMaxSets(maxSets)
        }
    }

    fun setSetTargetScore(targetScore: Int) {
        viewModelScope.launch {
            settingsRepository.setSetTargetScore(targetScore)
        }
    }

    fun clearUnfinishedMatches() {
        viewModelScope.launch {
            val allMatches = matchRepository.getAllMatches().first()
            val unfinished = allMatches.filter { it.status != MatchStatus.FINISHED }
            unfinished.forEach { match ->
                matchRepository.deleteMatch(match.id)
            }
            _state.update {
                it.copy(statusMessage = "${unfinished.size} yarım kalan maç temizlendi.")
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            val allMatches = matchRepository.getAllMatches().first()
            allMatches.forEach { match ->
                matchRepository.deleteMatch(match.id)
            }
            val allTeams = teamRepository.getAllTeams().first()
            allTeams.forEach { team ->
                teamRepository.deleteTeam(team.id)
            }
            _state.update {
                it.copy(
                    teamCount = 0,
                    playerCount = 0,
                    finishedMatchCount = 0,
                    unfinishedMatchCount = 0,
                    statusMessage = "Tüm takım, oyuncu ve maç verileri sıfırlandı."
                )
            }
        }
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }
}
