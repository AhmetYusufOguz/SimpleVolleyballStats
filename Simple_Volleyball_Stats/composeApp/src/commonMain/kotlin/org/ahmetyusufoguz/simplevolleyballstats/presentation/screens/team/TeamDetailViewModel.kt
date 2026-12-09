package org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.team

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.Action
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.Match
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.Player
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.PlayerPosition
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.Team
import org.ahmetyusufoguz.simplevolleyballstats.domain.service.MatchReport
import org.ahmetyusufoguz.simplevolleyballstats.domain.service.MatchReportGenerator
import org.ahmetyusufoguz.simplevolleyballstats.domain.usecase.team.JerseyNumberParser
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.MatchRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.PlayerRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.TeamRepository

data class TeamDetailState(
    val team: Team? = null,
    val players: List<Player> = emptyList(),
    val matches: List<Match> = emptyList(),
    val teamActions: List<Action> = emptyList(),
    val cumulativeReport: MatchReport? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

class TeamDetailViewModel(
    private val teamId: String,
    private val teamRepository: TeamRepository,
    private val playerRepository: PlayerRepository,
    private val matchRepository: MatchRepository,
    private val reportGenerator: MatchReportGenerator = MatchReportGenerator()
) : ViewModel() {

    private val _state = MutableStateFlow(TeamDetailState())
    val state: StateFlow<TeamDetailState> = _state.asStateFlow()

    init {
        loadTeam()
        loadPlayers()
        loadMatches()
        loadTeamActions()
    }

    private fun loadTeam() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val team = teamRepository.getTeamById(teamId)
            _state.update { it.copy(team = team, isLoading = false) }
            recomputeCumulativeReport()
        }
    }

    private fun loadPlayers() {
        viewModelScope.launch {
            playerRepository.getPlayersByTeam(teamId).collect { players ->
                _state.update { it.copy(players = players) }
                recomputeCumulativeReport()
            }
        }
    }

    private fun loadMatches() {
        viewModelScope.launch {
            matchRepository.getMatchesByTeam(teamId).collect { matches ->
                _state.update { it.copy(matches = matches) }
                recomputeCumulativeReport()
            }
        }
    }

    private fun loadTeamActions() {
        viewModelScope.launch {
            matchRepository.getActionsByTeam(teamId).collect { actions ->
                _state.update { it.copy(teamActions = actions) }
                recomputeCumulativeReport()
            }
        }
    }

    private fun recomputeCumulativeReport() {
        val current = _state.value
        val team = current.team ?: return
        val report = reportGenerator.generateCumulativeTeamReport(
            team = team,
            players = current.players,
            teamActions = current.teamActions,
            matches = current.matches
        )
        _state.update { it.copy(cumulativeReport = report) }
    }

    /**
     * Seçilen maç ID'lerine göre filtrelenmiş kümülatif takım raporu üretir (PDF paylaşım filtresi için).
     */
    fun buildFilteredCumulativeReport(selectedMatchIds: Set<String>): MatchReport? {
        val current = _state.value
        val team = current.team ?: return null
        val filteredMatches = current.matches.filter { it.id in selectedMatchIds }
        val filteredActions = current.teamActions.filter { it.matchId in selectedMatchIds }
        return reportGenerator.generateCumulativeTeamReport(
            team = team,
            players = current.players,
            teamActions = filteredActions,
            matches = filteredMatches
        )
    }

    fun deletePlayer(playerId: String) {
        viewModelScope.launch {
            playerRepository.deletePlayer(playerId)
        }
    }

    fun updatePlayerPosition(player: Player, newPosition: PlayerPosition?) {
        viewModelScope.launch {
            playerRepository.updatePlayer(player.copy(position = newPosition))
        }
    }

    fun updatePlayerDetails(player: Player, newName: String, newPosition: PlayerPosition?, newNotes: String?) {
        viewModelScope.launch {
            playerRepository.updatePlayer(
                player.copy(
                    name = newName.trim(),
                    position = newPosition,
                    notes = newNotes?.trim()?.ifBlank { null }
                )
            )
        }
    }

    fun deleteMatch(matchId: String) {
        viewModelScope.launch {
            matchRepository.deleteMatch(matchId)
        }
    }

    fun bulkAddPlayersByNumbers(numbersInput: String, onDone: () -> Unit = {}) {
        val existing = _state.value.players.map { it.number }.toSet()
        val parsed = JerseyNumberParser.parse(numbersInput).filter { it !in existing }
        viewModelScope.launch {
            parsed.forEach { num ->
                val player = Player.create(
                    teamId = teamId,
                    number = num,
                    name = "",
                    position = null
                )
                playerRepository.addPlayer(player)
            }
            onDone()
        }
    }
}