package org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.match

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.*
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.MatchRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.PlayerRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.TeamRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.usecase.team.JerseyNumberParser
import org.ahmetyusufoguz.simplevolleyballstats.utils.currentTimeMillis

class MatchViewModel(
    private val teamId: String,
    private val matchId: String?,
    private val teamRepository: TeamRepository,
    private val playerRepository: PlayerRepository,
    private val matchRepository: MatchRepository,
    /**
     * DualTeam modu: slave VM (deplasman) skor/servis/set bitişişini yönetmez.
     * Sadece aksiyon kaydeder. Tüm durum master VM (ev sahibi) tarafından senkronize edilir.
     */
    private val isDualTeamSlave: Boolean = false
) : ViewModel() {

    private val _state = MutableStateFlow(MatchState())
    val state: StateFlow<MatchState> = _state.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }

            val team = teamRepository.getTeamById(teamId)
            val players = playerRepository.getPlayersByTeam(teamId).first()

            if (matchId != null) {
                // Mevcut maçı yükle
                loadExistingMatch(team, players)
            } else {
                // Yeni maç oluştur
                createNewMatch(team, players)
            }
        }
    }

    private suspend fun loadExistingMatch(team: Team?, players: List<Player>) {
        val match = matchRepository.getMatchById(matchId!!)

        if (match == null) {
            createNewMatch(team, players)
            return
        }

        // Court positions'ı JSON'dan çöz
        val courtPositions = mutableMapOf<CourtPosition, Player>()
        if (isDualTeamSlave) {
            // Slave VM: diziliş bilgisi match.notes içerisinde "AWAY_POS:...|LIB:id|ON:1|REP:id" formatında saklanır
            val notes = match.notes ?: ""
            val partsMap = notes.split("|").mapNotNull { token ->
                val idx = token.indexOf(':')
                if (idx > 0) token.substring(0, idx) to token.substring(idx + 1) else null
            }.toMap()
            partsMap["AWAY_POS"]?.split(";")?.forEach { entry ->
                val kv = entry.split("=")
                if (kv.size == 2) {
                    val pos = try { CourtPosition.valueOf(kv[0]) } catch (e: Exception) { null }
                    val player = players.find { it.id == kv[1] }
                    if (pos != null && player != null) courtPositions[pos] = player
                }
            }
            val slaveLibero = players.find { it.id == partsMap["LIB"] }
            val slaveLiberoReplaced = players.find { it.id == partsMap["REP"] }
            val slaveActualLiberoPos = findLiberoPositionOnCourt(courtPositions, slaveLibero?.id)
            val slaveLiberoOnCourt = slaveActualLiberoPos != null
            val validSlaveReplaced = if (slaveLiberoOnCourt) {
                slaveLiberoReplaced?.takeIf { rep -> courtPositions.values.none { it.id == rep.id } }
            } else {
                null
            }
            val onCourt = courtPositions.values.toList()
            val benchPlayers = players.filter { it !in onCourt && it != slaveLibero }
            val allActions = matchRepository.getActionsByMatch(matchId).first()
            val teamActions = allActions.filter { it.teamId == teamId }
            val hasLineup = courtPositions.size == 6

            _state.update {
                it.copy(
                    masterMatchId = match.id,
                    homeTeam = team,
                    players = players,
                    benchPlayers = benchPlayers,
                    courtPositions = courtPositions,
                    homeScore = match.awayScore,
                    awayScore = match.homeScore,
                    currentSet = match.currentSet,
                    setsWon = match.awaySetsWon to match.homeSetsWon,
                    opponentName = match.homeTeamName,
                    homeServing = match.servingTeam != ServingTeam.HOME,
                    libero = slaveLibero,
                    liberoOnCourt = slaveLiberoOnCourt,
                    liberoReplacedPlayer = validSlaveReplaced,
                    liberoReplacedPosition = slaveActualLiberoPos,
                    actions = teamActions,
                    lastAction = teamActions.lastOrNull(),
                    isLoading = false,
                    showServeChoiceDialog = !hasLineup,
                    showStartingLineupDialog = !hasLineup,
                    isResumingMatch = hasLineup
                )
            }
            return
        }

        match.courtPositionsJson?.split(";")?.forEach { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val position = try { CourtPosition.valueOf(parts[0]) } catch (e: Exception) { null }
                val player = players.find { it.id == parts[1] }
                if (position != null && player != null) {
                    courtPositions[position] = player
                }
            }
        }

        // Libero ve replaced player'ı bul
        val libero = players.find { it.id == match.liberoId }
        val loadedReplacedPlayer = players.find { it.id == match.liberoReplacedPlayerId }
        val actualLiberoPos = findLiberoPositionOnCourt(courtPositions, libero?.id)
        val actualLiberoOnCourt = actualLiberoPos != null
        val liberoReplacedPlayer = if (actualLiberoOnCourt) {
            loadedReplacedPlayer?.takeIf { rep -> courtPositions.values.none { it.id == rep.id } }
        } else {
            null
        }

        // Bench players hesapla
        val onCourt = courtPositions.values.toList()
        val benchPlayers = players.filter { player ->
            player !in onCourt && player != libero
        }

        // Aksiyonları yükle
        val actions = matchRepository.getActionsByMatch(matchId).first()
        val hasLineup = courtPositions.size == 6
        val completedSets = match.setScores.take((match.currentSet - 1).coerceAtLeast(0))
            .map { it.homeScore to it.awayScore }

        _state.update {
            it.copy(
                match = match,
                homeTeam = team,
                players = players,
                benchPlayers = benchPlayers,
                courtPositions = courtPositions,
                homeScore = match.homeScore,
                awayScore = match.awayScore,
                currentSet = match.currentSet,
                setsWon = match.homeSetsWon to match.awaySetsWon,
                setScores = completedSets,
                opponentName = match.awayTeamName,
                homeServing = match.servingTeam == ServingTeam.HOME,
                ballState = match.ballState,
                libero = libero,
                liberoOnCourt = actualLiberoOnCourt,
                liberoReplacedPlayer = liberoReplacedPlayer,
                liberoReplacedPosition = actualLiberoPos,
                actions = actions,
                lastAction = actions.lastOrNull(),
                isLoading = false,
                showServeChoiceDialog = !hasLineup,
                showStartingLineupDialog = !hasLineup,  // Pozisyon yoksa sor
                isResumingMatch = hasLineup
            )
        }
    }

    private suspend fun createNewMatch(team: Team?, players: List<Player>) {
        if (isDualTeamSlave) {
            // Slave VM: kendi maçını oluşturma, master'dan SetMasterMatchId gelecek
            _state.update {
                it.copy(
                    homeTeam = team,
                    players = players,
                    benchPlayers = players,
                    isLoading = false,
                    showStartingLineupDialog = true
                )
            }
            return
        }

        val match = Match.create(
            homeTeamId = teamId,
            homeTeamName = team?.name ?: "Ev Sahibi"
        )

        // Maçı DB'ye kaydet
        matchRepository.createMatch(match)

        _state.update {
            it.copy(
                match = match,
                homeTeam = team,
                players = players,
                benchPlayers = players,
                isLoading = false,
                showStartingLineupDialog = true
            )
        }
    }


    fun handleIntent(intent: MatchIntent) {
        when (intent) {
            is MatchIntent.SetOpponentName -> setOpponentName(intent.name)
            is MatchIntent.SetHomeTeamName -> setHomeTeamName(intent.name)
            is MatchIntent.BulkAddNumbers -> bulkAddNumbers(intent.numbersInput)
            is MatchIntent.SetInitialServe -> setInitialServe(intent.homeServes)
            is MatchIntent.ShowEditOpponentDialog -> _state.update { it.copy(showEditOpponentDialog = true) }
            is MatchIntent.HideEditOpponentDialog -> _state.update { it.copy(showEditOpponentDialog = false) }

            is MatchIntent.SetStartingLineup -> setStartingLineup(intent.positions, intent.libero)
            is MatchIntent.HideStartingLineupDialog -> _state.update { it.copy(showStartingLineupDialog = false) }

            is MatchIntent.AddHomePoint -> addHomePoint()
            is MatchIntent.AddAwayPoint -> addAwayPoint()
            is MatchIntent.SubtractHomePoint -> subtractHomePoint()
            is MatchIntent.SubtractAwayPoint -> subtractAwayPoint()

            is MatchIntent.SelectPlayer -> selectPlayer(intent.position)
            is MatchIntent.ClearSelection -> clearSelection()

            is MatchIntent.StartAction -> startAction(intent.actionType)
            is MatchIntent.RecordAction -> recordAction(intent.result)
            is MatchIntent.CancelAction -> cancelAction()
            is MatchIntent.UndoLastAction -> undoLastAction()

            is MatchIntent.ShowRallyLog -> _state.update { it.copy(showRallyLogDialog = true) }
            is MatchIntent.HideRallyLog -> _state.update { it.copy(showRallyLogDialog = false) }

            is MatchIntent.Rotate -> rotate()

            is MatchIntent.ShowSubstitutionDialog -> _state.update { it.copy(showSubstitutionDialog = true) }
            is MatchIntent.HideSubstitutionDialog -> _state.update { it.copy(showSubstitutionDialog = false) }
            is MatchIntent.SubstitutePlayer -> substitutePlayer(intent.outPlayer, intent.inPlayer, intent.updateInPlayerPosition)

            is MatchIntent.ToggleLibero -> toggleLibero()
            is MatchIntent.SwitchToLibero -> switchToLibero(intent.libero)
            is MatchIntent.RemoveLiberoFromCourt -> removeLiberoFromCourt()

            is MatchIntent.AssignPlayerToEmptySlot -> assignPlayerToEmptySlot(intent.position, intent.player)
            is MatchIntent.QuickAddAndAssignToSlot -> quickAddAndAssignToSlot(intent.position, intent.number)
            is MatchIntent.DismissEmptySlotPicker -> _state.update { it.copy(emptySlotPositionToAssign = null) }

            is MatchIntent.ShowAddPlayerDialog -> _state.update { it.copy(showAddPlayerDialog = true, error = null) }
            is MatchIntent.HideAddPlayerDialog -> _state.update { it.copy(showAddPlayerDialog = false, error = null) }
            is MatchIntent.AddPlayerDuringMatch -> addPlayerDuringMatch(intent.number, intent.name, intent.position, intent.notes)

            is MatchIntent.ShowRosterEditDialog -> _state.update { it.copy(showRosterEditDialog = true) }
            is MatchIntent.HideRosterEditDialog -> _state.update { it.copy(showRosterEditDialog = false) }
            is MatchIntent.UpdatePlayerInfo -> updatePlayerInfo(intent.player, intent.newName, intent.newPosition, intent.newNotes)

            is MatchIntent.TogglePositionEditMode -> togglePositionEditMode()
            is MatchIntent.SwapCourtPositions -> swapCourtPositions(intent.posA, intent.posB)

            is MatchIntent.PauseMatch -> _state.update { it.copy(isPaused = true) }
            is MatchIntent.ResumeMatch -> _state.update { it.copy(isPaused = false) }
            is MatchIntent.EndSet -> endSet()
            is MatchIntent.EndMatch -> endMatch()

            is MatchIntent.ShowExitConfirm -> _state.update { it.copy(showExitConfirmDialog = true) }
            is MatchIntent.HideExitConfirm -> _state.update { it.copy(showExitConfirmDialog = false) }
            is MatchIntent.ConfirmExit -> confirmExit()
            is MatchIntent.SaveAndPauseExit -> saveAndPauseExit()
            is MatchIntent.DiscardAndExit -> discardAndExit()
            is MatchIntent.SaveDualAwayLineup -> saveDualAwayLineup(intent.awayLineupNotes)

            is MatchIntent.ShowGeneralPointDialog -> _state.update { it.copy(showGeneralPointDialog = true) }
            is MatchIntent.HideGeneralPointDialog -> _state.update { it.copy(showGeneralPointDialog = false) }
            is MatchIntent.RecordGeneralPoint -> recordGeneralPoint(intent.reason, intent.player)
            is MatchIntent.SwapServe -> swapServe()

            is MatchIntent.DismissMatchEndDialog -> _state.update { it.copy(showMatchEndDialog = false) }

            is MatchIntent.SyncPeerState    -> syncPeerState(intent)
            is MatchIntent.UpdateBallState  -> _state.update { it.copy(ballState = intent.ballState) }
            is MatchIntent.SetAwayTeamInfo  -> setAwayTeamInfo(intent.awayTeamId, intent.awayTeamName)
            is MatchIntent.SetMasterMatchId -> _state.update { it.copy(masterMatchId = intent.matchId) }
            is MatchIntent.SetSmartSelectionEnabled -> _state.update { it.copy(smartSelectionEnabled = intent.enabled) }
            is MatchIntent.SetMatchRules -> _state.update {
                it.copy(
                    maxSets = if (intent.maxSets == 3) 3 else 5,
                    setTargetScore = if (intent.setTargetScore in listOf(25, 21, 15)) intent.setTargetScore else 25
                )
            }
            is MatchIntent.RecordComplementaryAction -> recordComplementaryAction(
                intent.player,
                intent.position,
                intent.actionType,
                intent.result
            )

            else -> {}
        }
    }

    private fun setOpponentName(name: String) {
        val currentState = _state.value
        _state.update { state ->
            val updatedMatch = state.match?.copy(awayTeamName = name)
            state.copy(
                opponentName = name,
                match = updatedMatch,
                showEditOpponentDialog = false
            )
        }
        // DB'ye isim güncellemesi — updateMatchTeamInfo ile kalıcı yaz
        viewModelScope.launch {
            val matchId = currentState.match?.id ?: return@launch
            val homeTeamName = currentState.homeTeam?.name ?: currentState.match?.homeTeamName ?: ""
            matchRepository.updateMatchTeamInfo(
                matchId      = matchId,
                awayTeamId   = currentState.match.awayTeamId,
                awayTeamName = name,
                homeTeamName = homeTeamName
            )
        }
    }

    private fun setHomeTeamName(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val currentState = _state.value
        val updatedTeam = currentState.homeTeam?.copy(name = clean)
        val updatedMatch = currentState.match?.copy(homeTeamName = clean)
        _state.update {
            it.copy(
                homeTeam = updatedTeam,
                match = updatedMatch
            )
        }
        viewModelScope.launch {
            teamRepository.updateTeamName(teamId, clean)
            if (!isDualTeamSlave && updatedMatch != null) {
                matchRepository.updateMatchTeamInfo(
                    matchId = updatedMatch.id,
                    awayTeamId = updatedMatch.awayTeamId,
                    awayTeamName = updatedMatch.awayTeamName,
                    homeTeamName = clean
                )
            }
        }
    }

    private fun bulkAddNumbers(numbersInput: String) {
        val currentState = _state.value
        val existingNums = currentState.players.map { it.number }.toSet()
        val parsed = JerseyNumberParser.parse(numbersInput).filter { it !in existingNums }
        if (parsed.isEmpty()) return

        val createdPlayers = parsed.map { num ->
            Player.create(
                teamId = teamId,
                number = num,
                name = "",
                position = null
            )
        }

        viewModelScope.launch {
            createdPlayers.forEach { p ->
                playerRepository.addPlayer(p)
            }
            _state.update { state ->
                val updatedPlayers = (state.players + createdPlayers).sortedBy { it.number }
                val updatedBench = (state.benchPlayers + createdPlayers).sortedBy { it.number }
                state.copy(
                    players = updatedPlayers,
                    benchPlayers = updatedBench
                )
            }
        }
    }

    /**
     * DualTeam modunda ev sahibi VM'e deplasman bilgilerini yaz.
     * Ték maç satırında homeTeamId ve awayTeamId doğru dolar.
     */
    private fun setAwayTeamInfo(awayTeamId: String, awayTeamName: String) {
        val currentState = _state.value
        val match = currentState.match ?: return
        val updatedMatch = match.copy(awayTeamId = awayTeamId, awayTeamName = awayTeamName)
        _state.update { it.copy(match = updatedMatch, opponentName = awayTeamName) }
        viewModelScope.launch {
            matchRepository.updateMatchTeamInfo(
                matchId      = match.id,
                awayTeamId   = awayTeamId,
                awayTeamName = awayTeamName,
                homeTeamName = match.homeTeamName
            )
        }
    }

    private fun setInitialServe(homeServes: Boolean) {
        val ballState = if (homeServes) BallState.HOME_SERVE else BallState.AWAY_SERVE
        val smart = _state.value.smartSelectionEnabled
        val selectedPos = if (smart && homeServes) CourtPosition.POSITION_1 else null
        val selectedPlayer = if (smart && homeServes) _state.value.courtPositions[CourtPosition.POSITION_1] else null

        _state.update {
            it.copy(
                homeServing = homeServes,
                ballState = ballState,
                showServeChoiceDialog = false,
                setStartedWithHomeServing = homeServes,
                selectedPosition = selectedPos,
                selectedPlayer = selectedPlayer
            )
        }
    }

    private fun setStartingLineup(positions: Map<CourtPosition, Player>, libero: Player?) {
        val onCourt = positions.values.toList()
        val onBench = _state.value.players.filter { player ->
            player !in onCourt && player != libero
        }
        val actualLiberoPos = findLiberoPositionOnCourt(positions, libero?.id)

        _state.update { state ->
            // Maç durumunu IN_PROGRESS yap
            val updatedMatch = state.match?.copy(
                status = MatchStatus.IN_PROGRESS
            )
            // Akıllı seçim açıksa ve servis bizdeyse 1 numaradaki oyuncuyu otomatik seç
            val autoPos = if (state.smartSelectionEnabled && state.homeServing) CourtPosition.POSITION_1 else state.selectedPosition
            val autoPlayer = if (state.smartSelectionEnabled && state.homeServing) positions[CourtPosition.POSITION_1] else state.selectedPlayer
            state.copy(
                match = updatedMatch,
                courtPositions = positions,
                benchPlayers = onBench,
                libero = libero,
                liberoOnCourt = actualLiberoPos != null,
                liberoReplacedPlayer = null,
                liberoReplacedPosition = actualLiberoPos,
                selectedPosition = autoPos,
                selectedPlayer = autoPlayer,
                showStartingLineupDialog = false
            )
        }
        // DB güncelle
        saveMatchToDb()

        saveMatchState()
    }

    /** Sahadaki Pasörün (SETTER / P) pozisyon ve oyuncu bilgisini bulur (varsa) */
    private fun findSetterOnCourt(courtPositions: Map<CourtPosition, Player>): Pair<CourtPosition, Player>? {
        return courtPositions.entries.find { it.value.position == PlayerPosition.SETTER }?.let { it.key to it.value }
    }

    /** Ön sıradaki (4, 2, 3) Köşe Smaçörünün (OUTSIDE_HITTER / KS) pozisyon ve oyuncu bilgisini bulur (varsa) */
    private fun findFrontRowOutsideHitter(courtPositions: Map<CourtPosition, Player>): Pair<CourtPosition, Player>? {
        val frontRowOrder = listOf(
            CourtPosition.POSITION_4,
            CourtPosition.POSITION_2,
            CourtPosition.POSITION_3
        )
        for (pos in frontRowOrder) {
            val player = courtPositions[pos]
            if (player?.position == PlayerPosition.OUTSIDE_HITTER) {
                return pos to player
            }
        }
        return null
    }

    private fun addHomePoint() {
        val wasAwayServing = !_state.value.homeServing

        _state.update {
            it.copy(
                homeScore = it.homeScore + 1,
                homeServing = true,
                ballState = BallState.HOME_SERVE
            )
        }

        if (wasAwayServing) {
            rotate()
        } else {
            saveMatchState()
        }

        // Rotasyon sonrası 1 numaradaki yeni servisçiyi otomatik seç
        if (_state.value.smartSelectionEnabled) {
            _state.update { state ->
                state.copy(
                    selectedPosition = CourtPosition.POSITION_1,
                    selectedPlayer = state.courtPositions[CourtPosition.POSITION_1]
                )
            }
        }

        checkSetEnd()
    }

    private fun addAwayPoint() {
        _state.update {
            it.copy(
                awayScore = it.awayScore + 1,
                homeServing = false,
                ballState = BallState.AWAY_SERVE,
                selectedPosition = if (it.smartSelectionEnabled) null else it.selectedPosition,
                selectedPlayer = if (it.smartSelectionEnabled) null else it.selectedPlayer
            )
        }
        saveMatchState()
        checkSetEnd()
    }

    private fun subtractHomePoint() {
        if (_state.value.homeScore <= 0) return
        _state.update { it.copy(homeScore = (it.homeScore - 1).coerceAtLeast(0)) }
        saveMatchState()
    }

    private fun subtractAwayPoint() {
        if (_state.value.awayScore <= 0) return
        _state.update { it.copy(awayScore = (it.awayScore - 1).coerceAtLeast(0)) }
        saveMatchState()
    }

    /** Sahada fiilen duran liberonun güncel pozisyonunu courtPositions üzerinden bulur (tek doğruluk kaynağı). */
    private fun findLiberoPositionOnCourt(
        courtPositions: Map<CourtPosition, Player>,
        activeLiberoId: String?
    ): CourtPosition? {
        if (activeLiberoId != null) {
            courtPositions.entries.find { it.value.id == activeLiberoId }?.key?.let { return it }
        }
        return courtPositions.entries.find { it.value.position == PlayerPosition.LIBERO }?.key
    }

    /** Libero çıkarken yerine dönecek oyuncuyu güvenli biçimde belirler (sahada zaten olan birini tekrar koymaz). */
    private fun resolveLiberoReplacementPlayer(state: MatchState, liberoPosition: CourtPosition): Player? {
        val otherOnCourtIds = state.courtPositions
            .filterKeys { it != liberoPosition }
            .values.map { it.id }.toSet()
        val tracked = state.liberoReplacedPlayer
        if (tracked != null && tracked.id !in otherOnCourtIds) {
            return state.players.find { it.id == tracked.id } ?: tracked
        }
        // Yedek/kurtarma: liberoReplacedPlayer kayıpsa ve saha dışında tam olarak 1 Orta Oyuncu varsa onu döndür
        val offCourtMiddles = state.players.filter {
            it.position == PlayerPosition.MIDDLE_BLOCKER && it.id !in otherOnCourtIds
        }
        return if (offCourtMiddles.size == 1) offCourtMiddles.first() else null
    }

    private fun computeBenchPlayers(
        allPlayers: List<Player>,
        courtPositions: Map<CourtPosition, Player>,
        activeLiberoId: String?
    ): List<Player> {
        val onCourtIds = courtPositions.values.map { it.id }.toSet()
        return allPlayers
            .filter { it.id !in onCourtIds && it.id != activeLiberoId }
            .sortedBy { it.number }
    }

    private fun checkLiberoAfterRotation() {
        val currentState = _state.value
        val liberoPosition = findLiberoPositionOnCourt(currentState.courtPositions, currentState.libero?.id)
        if (liberoPosition == null) {
            if (currentState.liberoOnCourt || currentState.liberoReplacedPosition != null || currentState.liberoReplacedPlayer != null) {
                _state.update {
                    it.copy(
                        liberoOnCourt = false,
                        liberoReplacedPlayer = null,
                        liberoReplacedPosition = null
                    )
                }
            }
            return
        }

        if (liberoPosition.isFrontRow()) {
            val replacedPlayer = resolveLiberoReplacementPlayer(currentState, liberoPosition)
            val newPositions = currentState.courtPositions.toMutableMap()
            if (replacedPlayer != null) {
                newPositions[liberoPosition] = replacedPlayer
            } else {
                newPositions.remove(liberoPosition)
            }

            _state.update {
                it.copy(
                    courtPositions = newPositions,
                    benchPlayers = computeBenchPlayers(it.players, newPositions, it.libero?.id),
                    liberoOnCourt = false,
                    liberoReplacedPlayer = null,
                    liberoReplacedPosition = null,
                    selectedPlayer = if (it.selectedPosition == liberoPosition) replacedPlayer else it.selectedPlayer,
                    selectedPosition = if (it.selectedPosition == liberoPosition && replacedPlayer == null) null else it.selectedPosition
                )
            }
        } else if (!currentState.liberoOnCourt || currentState.liberoReplacedPosition != liberoPosition) {
            _state.update {
                it.copy(
                    liberoOnCourt = true,
                    liberoReplacedPosition = liberoPosition
                )
            }
        }
    }

    private fun toggleLibero() {
        val currentState = _state.value
        val onCourtLibPos = findLiberoPositionOnCourt(currentState.courtPositions, currentState.libero?.id)
        if (onCourtLibPos != null || currentState.liberoOnCourt) {
            removeLiberoFromCourt()
        } else {
            val libero = currentState.libero ?: currentState.players.find { it.position == PlayerPosition.LIBERO } ?: return
            switchToLibero(libero)
        }
    }

    private fun switchToLibero(targetLibero: Player) {
        val currentState = _state.value
        // Zaten bu libero sahadaysa sadece durum bayraklarını senkronize et
        val sameLibPos = currentState.courtPositions.entries.find { it.value.id == targetLibero.id }?.key
        if (sameLibPos != null) {
            _state.update {
                it.copy(
                    libero = targetLibero,
                    liberoOnCourt = true,
                    liberoReplacedPosition = sameLibPos
                )
            }
            saveMatchState()
            return
        }

        // Başka bir libero zaten sahadaysa: doğrudan onun sahadaki güncel pozisyonuna yeni liberoyu koy (libero ↔ libero)
        val activeLibPos = findLiberoPositionOnCourt(currentState.courtPositions, currentState.libero?.id)
        if (activeLibPos != null) {
            val newPositions = currentState.courtPositions.toMutableMap()
            newPositions[activeLibPos] = targetLibero
            _state.update {
                it.copy(
                    courtPositions = newPositions,
                    benchPlayers = computeBenchPlayers(it.players, newPositions, targetLibero.id),
                    libero = targetLibero,
                    liberoOnCourt = true,
                    liberoReplacedPosition = activeLibPos,
                    selectedPlayer = if (it.selectedPosition == activeLibPos) targetLibero else it.selectedPlayer
                )
            }
            saveMatchState()
            return
        }

        // Sahada libero yoksa: arka sıradaki orta oyuncuyu (veya pozisyonu bilinmiyorsa 6/5/1'deki pasör olmayan oyuncuyu) değiştir
        val backRowTarget = findBackRowMiddleBlocker() ?: findFallbackBackRowPlayerForLibero()
        if (backRowTarget != null) {
            val (position, replacedPlayer) = backRowTarget
            val newPositions = currentState.courtPositions.toMutableMap()
            newPositions[position] = targetLibero

            _state.update {
                it.copy(
                    courtPositions = newPositions,
                    benchPlayers = computeBenchPlayers(it.players, newPositions, targetLibero.id),
                    libero = targetLibero,
                    liberoOnCourt = true,
                    liberoReplacedPlayer = replacedPlayer,
                    liberoReplacedPosition = position,
                    selectedPlayer = if (it.selectedPosition == position) targetLibero else it.selectedPlayer
                )
            }
            saveMatchState()
        }
    }

    private fun removeLiberoFromCourt() {
        val currentState = _state.value
        val liberoPosition = findLiberoPositionOnCourt(currentState.courtPositions, currentState.libero?.id)
        if (liberoPosition == null) {
            if (currentState.liberoOnCourt || currentState.liberoReplacedPosition != null || currentState.liberoReplacedPlayer != null) {
                _state.update {
                    it.copy(
                        liberoOnCourt = false,
                        liberoReplacedPlayer = null,
                        liberoReplacedPosition = null
                    )
                }
                saveMatchState()
            }
            return
        }

        val replacedPlayer = resolveLiberoReplacementPlayer(currentState, liberoPosition)
        val newPositions = currentState.courtPositions.toMutableMap()

        if (replacedPlayer != null) {
            newPositions[liberoPosition] = replacedPlayer
            _state.update {
                it.copy(
                    courtPositions = newPositions,
                    benchPlayers = computeBenchPlayers(it.players, newPositions, it.libero?.id),
                    liberoOnCourt = false,
                    liberoReplacedPlayer = null,
                    liberoReplacedPosition = null,
                    selectedPlayer = if (it.selectedPosition == liberoPosition) replacedPlayer else it.selectedPlayer
                )
            }
        } else {
            newPositions.remove(liberoPosition)
            _state.update {
                it.copy(
                    courtPositions = newPositions,
                    benchPlayers = computeBenchPlayers(it.players, newPositions, it.libero?.id),
                    liberoOnCourt = false,
                    liberoReplacedPlayer = null,
                    liberoReplacedPosition = null,
                    emptySlotPositionToAssign = liberoPosition,
                    selectedPlayer = if (it.selectedPosition == liberoPosition) null else it.selectedPlayer,
                    selectedPosition = if (it.selectedPosition == liberoPosition) null else it.selectedPosition
                )
            }
        }
        saveMatchState()
    }

    private fun findFallbackBackRowPlayerForLibero(): Pair<CourtPosition, Player>? {
        val currentState = _state.value
        val backRowOrder = listOf(
            CourtPosition.POSITION_6,
            CourtPosition.POSITION_5,
            CourtPosition.POSITION_1
        )
        for (pos in backRowOrder) {
            val p = currentState.courtPositions[pos]
            if (p != null && p.position != PlayerPosition.SETTER && p.position != PlayerPosition.LIBERO) {
                return pos to p
            }
        }
        return null
    }

    private fun findBackRowMiddleBlocker(): Pair<CourtPosition, Player>? {
        val currentState = _state.value
        val backRowPositions = listOf(
            CourtPosition.POSITION_1,
            CourtPosition.POSITION_5,
            CourtPosition.POSITION_6
        )

        for (position in backRowPositions) {
            val player = currentState.courtPositions[position]
            if (player?.position == PlayerPosition.MIDDLE_BLOCKER) {
                return position to player
            }
        }
        return null
    }

    private fun selectPlayer(position: CourtPosition) {
        val currentState = _state.value

        // Saha içi yer değiştirme modu aktifse: iki tıklamayla iki hücredeki oyuncuları yer değiştir
        if (currentState.isPositionEditMode) {
            val first = currentState.positionEditFirstSelection
            if (first == null) {
                _state.update { it.copy(positionEditFirstSelection = position) }
            } else if (first == position) {
                _state.update { it.copy(positionEditFirstSelection = null) }
            } else {
                swapCourtPositions(first, position)
            }
            return
        }

        val player = currentState.courtPositions[position]
        if (player == null) {
            // Boş pozisyona tıklandı: hızlı oyuncu yerleştirme penceresini aç
            _state.update {
                it.copy(
                    emptySlotPositionToAssign = position,
                    selectedPlayer = null,
                    selectedPosition = null
                )
            }
            return
        }

        _state.update {
            it.copy(
                selectedPlayer = player,
                selectedPosition = position
            )
        }
    }

    private fun assignPlayerToEmptySlot(position: CourtPosition, player: Player) {
        _state.update { state ->
            val newCourt = state.courtPositions.toMutableMap()
            // Eğer bu oyuncu başka bir pozisyondaysa oradan çıkar
            val oldPos = newCourt.entries.find { it.value.id == player.id }?.key
            if (oldPos != null) newCourt.remove(oldPos)
            newCourt[position] = player

            val newLibero = if (player.position == PlayerPosition.LIBERO) player else state.libero
            val actualLiberoPos = findLiberoPositionOnCourt(newCourt, newLibero?.id)
            val updatedReplaced = if (actualLiberoPos == null || player.id == state.liberoReplacedPlayer?.id) {
                null
            } else {
                state.liberoReplacedPlayer
            }
            val newBench = computeBenchPlayers(state.players, newCourt, newLibero?.id)

            state.copy(
                courtPositions = newCourt,
                benchPlayers = newBench,
                libero = newLibero,
                liberoOnCourt = actualLiberoPos != null,
                liberoReplacedPosition = actualLiberoPos,
                liberoReplacedPlayer = updatedReplaced,
                selectedPosition = position,
                selectedPlayer = player,
                emptySlotPositionToAssign = null
            )
        }
        saveMatchState()
    }

    private fun quickAddAndAssignToSlot(position: CourtPosition, number: Int) {
        if (number !in 1..99) return
        val currentState = _state.value
        val existing = currentState.players.find { it.number == number }
        if (existing != null) {
            assignPlayerToEmptySlot(position, existing)
            return
        }

        val newPlayer = Player.create(
            teamId = teamId,
            number = number,
            name = "",
            position = null
        )
        viewModelScope.launch {
            playerRepository.addPlayer(newPlayer)
            _state.update { state ->
                val updatedPlayers = (state.players + newPlayer).sortedBy { it.number }
                val newCourt = state.courtPositions.toMutableMap()
                newCourt[position] = newPlayer
                val onCourtIds = newCourt.values.map { it.id }.toSet()
                val updatedBench = updatedPlayers.filter { it.id !in onCourtIds && it.id != state.libero?.id }
                state.copy(
                    players = updatedPlayers,
                    courtPositions = newCourt,
                    benchPlayers = updatedBench,
                    selectedPosition = position,
                    selectedPlayer = newPlayer,
                    emptySlotPositionToAssign = null
                )
            }
            saveMatchState()
        }
    }

    private fun togglePositionEditMode() {
        _state.update {
            it.copy(
                isPositionEditMode = !it.isPositionEditMode,
                positionEditFirstSelection = null,
                selectedPlayer = null,
                selectedPosition = null
            )
        }
    }

    private fun swapCourtPositions(posA: CourtPosition, posB: CourtPosition) {
        _state.update { state ->
            val playerA = state.courtPositions[posA]
            val playerB = state.courtPositions[posB]
            val newMap = state.courtPositions.toMutableMap()
            if (playerB != null) newMap[posA] = playerB else newMap.remove(posA)
            if (playerA != null) newMap[posB] = playerA else newMap.remove(posB)

            val updatedLiberoPos = findLiberoPositionOnCourt(newMap, state.libero?.id)

            state.copy(
                courtPositions = newMap,
                liberoOnCourt = updatedLiberoPos != null,
                liberoReplacedPosition = updatedLiberoPos,
                positionEditFirstSelection = null,
                isPositionEditMode = false
            )
        }
        checkLiberoAfterRotation()
        saveMatchState()
    }

    private fun addPlayerDuringMatch(number: Int, name: String, position: PlayerPosition?, notes: String?) {
        val currentState = _state.value
        if (currentState.players.any { it.number == number }) {
            _state.update { it.copy(error = "#$number numaralı oyuncu zaten takımda mevcut.") }
            return
        }

        val newPlayer = Player.create(
            teamId = teamId,
            number = number,
            name = name.trim(),
            position = position,
            notes = notes?.trim()?.ifBlank { null }
        )

        viewModelScope.launch {
            playerRepository.addPlayer(newPlayer)
            _state.update { state ->
                val updatedPlayers = (state.players + newPlayer).sortedBy { it.number }
                val updatedBench = (state.benchPlayers + newPlayer).sortedBy { it.number }
                val updatedLibero = if (state.libero == null && position == PlayerPosition.LIBERO) newPlayer else state.libero
                state.copy(
                    players = updatedPlayers,
                    benchPlayers = updatedBench,
                    libero = updatedLibero,
                    showAddPlayerDialog = false,
                    error = null
                )
            }
        }
    }

    private fun updatePlayerInfo(player: Player, newName: String, newPosition: PlayerPosition?, newNotes: String?) {
        val updated = player.copy(
            name = newName.trim(),
            position = newPosition,
            notes = newNotes?.trim()?.ifBlank { null }
        )
        viewModelScope.launch {
            playerRepository.updatePlayer(updated)
            _state.update { state ->
                val newPlayers = state.players.map { if (it.id == updated.id) updated else it }
                val newCourt = state.courtPositions.mapValues { (_, p) -> if (p.id == updated.id) updated else p }
                val newBench = state.benchPlayers.map { if (it.id == updated.id) updated else it }
                val newSelected = if (state.selectedPlayer?.id == updated.id) updated else state.selectedPlayer
                val newLibero = when {
                    state.libero?.id == updated.id && newPosition == PlayerPosition.LIBERO -> updated
                    state.libero?.id == updated.id && newPosition != PlayerPosition.LIBERO ->
                        newPlayers.find { it.position == PlayerPosition.LIBERO }
                    state.libero == null && newPosition == PlayerPosition.LIBERO -> updated
                    else -> state.libero
                }
                val actualLiberoPos = findLiberoPositionOnCourt(newCourt, newLibero?.id)
                val updatedReplaced = when {
                    actualLiberoPos == null -> null
                    state.liberoReplacedPlayer?.id == updated.id -> updated
                    else -> state.liberoReplacedPlayer
                }
                state.copy(
                    players = newPlayers,
                    courtPositions = newCourt,
                    benchPlayers = newBench,
                    selectedPlayer = newSelected,
                    libero = newLibero,
                    liberoOnCourt = actualLiberoPos != null,
                    liberoReplacedPosition = actualLiberoPos,
                    liberoReplacedPlayer = updatedReplaced
                )
            }
        }
    }

    private fun clearSelection() {
        _state.update {
            it.copy(
                selectedPlayer = null,
                selectedPosition = null,
                pendingActionType = null,
                showActionResultDialog = false
            )
        }
    }

    private fun startAction(actionType: ActionType) {
        if (_state.value.selectedPlayer == null) return

        _state.update {
            it.copy(
                pendingActionType = actionType,
                showActionResultDialog = true
            )
        }
    }

    private fun recordAction(result: ActionResult) {
        val currentState = _state.value
        val player = currentState.selectedPlayer ?: return
        val position = currentState.selectedPosition ?: return
        val actionType = currentState.pendingActionType ?: return

        val wasAwayServing = !currentState.homeServing

        val action = Action.create(
            // Slave: masterMatchId kullan; master: kendi maç ID'si
            matchId = if (isDualTeamSlave) currentState.masterMatchId ?: "" else currentState.match?.id ?: "",
            playerId = player.id,
            teamId = teamId,
            setNumber = currentState.currentSet,
            homeScore = currentState.homeScore,
            awayScore = currentState.awayScore,
            courtPosition = position,
            actionType = actionType,
            result = result
        )

        // DB'ye aksiyonu kaydet
        viewModelScope.launch {
            matchRepository.addAction(action)
        }

        // ─── SLAVE MODU: Sadece aksiyonu kaydet, skoru master yönetir ───
        if (isDualTeamSlave) {
            _state.update { state ->
                // Akıllı seçim: Karşılama/Savunma sonrası Pasörü (P), Pas sonrası öndeki KS'yi otomatik seç
                val autoSelectedPair = when {
                    !state.smartSelectionEnabled -> null
                    (actionType == ActionType.RECEIVE || actionType == ActionType.DIG) &&
                        result.ballStateChange == BallStateChange.TO_HOME ->
                        findSetterOnCourt(state.courtPositions)
                    actionType == ActionType.SET && result.pointValue == 0 ->
                        findFrontRowOutsideHitter(state.courtPositions)
                    else -> null
                }

                state.copy(
                    actions = state.actions + action,
                    lastAction = action,           // Master'daki LaunchedEffect bunu dinler
                    selectedPlayer = autoSelectedPair?.second,
                    selectedPosition = autoSelectedPair?.first,
                    pendingActionType = null,
                    showActionResultDialog = false
                )
            }
            // Skor güncelleme, rotasyon, set bitişi — master VM halleder
            return
        }

        // ─── NORMAL MOD: Tam skor + rotasyon + set-bitiş mantığı ───
        _state.update { state ->
            var newHomeScore = state.homeScore
            var newAwayScore = state.awayScore
            var newHomeServing = state.homeServing

            // Top durumu değişimi
            val newBallState = when (result.ballStateChange) {
                BallStateChange.POINT_HOME -> {
                    newHomeScore++
                    newHomeServing = true
                    BallState.HOME_SERVE
                }
                BallStateChange.POINT_AWAY -> {
                    newAwayScore++
                    newHomeServing = false
                    BallState.AWAY_SERVE
                }
                BallStateChange.TO_HOME -> BallState.IN_PLAY_HOME
                BallStateChange.TO_AWAY -> BallState.IN_PLAY_AWAY
                BallStateChange.SERVE_TO_AWAY -> BallState.AWAY_RECEIVING
                BallStateChange.SERVE_TO_HOME -> BallState.HOME_RECEIVING
                BallStateChange.STAY -> state.ballState
                BallStateChange.NONE -> state.ballState
            }

            // Akıllı seçim:
            // 1) Pas sonrası (hata değilse) ön sıradaki Köşe Smaçörünü (KS) seç
            // 2) Servis bize geçtiyse (HOME_SERVE) 1 numarayı seç
            // 3) Karşılama veya Savunma sonrası top bizde kaldıysa (IN_PLAY_HOME) sahadaki Pasörü (P) seç
            var newSelectedPlayer: Player? = null
            var newSelectedPosition: CourtPosition? = null

            if (state.smartSelectionEnabled) {
                when {
                    actionType == ActionType.SET && result.pointValue == 0 -> {
                        val ksPair = findFrontRowOutsideHitter(state.courtPositions)
                        newSelectedPosition = ksPair?.first
                        newSelectedPlayer = ksPair?.second
                    }
                    newBallState == BallState.HOME_SERVE -> {
                        newSelectedPosition = CourtPosition.POSITION_1
                        newSelectedPlayer = state.courtPositions[CourtPosition.POSITION_1]
                    }
                    newBallState == BallState.IN_PLAY_HOME &&
                        (actionType == ActionType.RECEIVE || actionType == ActionType.DIG) -> {
                        val setterPair = findSetterOnCourt(state.courtPositions)
                        newSelectedPosition = setterPair?.first
                        newSelectedPlayer = setterPair?.second
                    }
                }
            }

            state.copy(
                actions = state.actions + action,
                lastAction = action,
                homeScore = newHomeScore,
                awayScore = newAwayScore,
                homeServing = newHomeServing,
                ballState = newBallState,
                selectedPlayer = newSelectedPlayer,
                selectedPosition = newSelectedPosition,
                pendingActionType = null,
                showActionResultDialog = false
            )
        }

        // Servis kazanınca rotasyon — rotasyon sonrası 1 numaradaki yeni servisçiyi seç
        // (Servis aksiyonundan sayı geldiyse zaten servis bizdeydi, serbest giriş modunda yanlışlıkla rotasyon yapmasın)
        if (result.pointValue > 0 && wasAwayServing && actionType != ActionType.SERVE) {
            rotate()
            if (_state.value.smartSelectionEnabled) {
                _state.update { state ->
                    state.copy(
                        selectedPosition = CourtPosition.POSITION_1,
                        selectedPlayer = state.courtPositions[CourtPosition.POSITION_1]
                    )
                }
            }
        }

        saveMatchState()
        checkSetEnd()
    }

    private fun cancelAction() {
        _state.update {
            it.copy(
                pendingActionType = null,
                showActionResultDialog = false
            )
        }
    }

    /**
     * Çift takım modunda karşı takımın tamamlayıcı aksiyonunu (ör. Ace sonrası Manşet Hatası,
     * Bloklandı sonrası Rakip Blok Sayısı) skoru ve top durumunu değiştirmeden kaydeder.
     */
    private fun recordComplementaryAction(
        player: Player,
        position: CourtPosition,
        actionType: ActionType,
        result: ActionResult
    ) {
        val currentState = _state.value
        val matchId = if (isDualTeamSlave) currentState.masterMatchId ?: "" else currentState.match?.id ?: ""
        if (matchId.isBlank()) return

        val action = Action.create(
            matchId = matchId,
            playerId = player.id,
            teamId = teamId,
            setNumber = currentState.currentSet,
            homeScore = currentState.homeScore,
            awayScore = currentState.awayScore,
            courtPosition = position,
            actionType = actionType,
            result = result
        )

        viewModelScope.launch {
            matchRepository.addAction(action)
        }

        // lastAction'ı güncellemiyoruz ki slave → master puan senkronizasyonu tetiklenmesin
        _state.update { state ->
            state.copy(actions = state.actions + action)
        }
    }

    private fun undoLastAction() {
        val currentState = _state.value
        val lastAction = currentState.lastAction ?: return

        // DB'den aksiyonu sil
        viewModelScope.launch {
            matchRepository.deleteAction(lastAction.id)
        }

        _state.update { state ->
            var newHomeScore = state.homeScore
            var newAwayScore = state.awayScore

            when {
                lastAction.result.pointValue > 0 -> newHomeScore--
                lastAction.result.pointValue < 0 -> newAwayScore--
            }

            val newActions = state.actions.dropLast(1)
            val previousAction = newActions.lastOrNull()

            // Önceki aksiyonun durumuna göre ball state belirle
            val newBallState = if (previousAction == null) {
                if (state.homeServing) BallState.HOME_SERVE else BallState.AWAY_SERVE
            } else {
                when (previousAction.result.ballStateChange) {
                    BallStateChange.POINT_HOME -> BallState.HOME_SERVE
                    BallStateChange.POINT_AWAY -> BallState.AWAY_SERVE
                    BallStateChange.TO_HOME -> BallState.IN_PLAY_HOME
                    BallStateChange.TO_AWAY -> BallState.IN_PLAY_AWAY
                    else -> if (state.homeServing) BallState.HOME_SERVE else BallState.AWAY_SERVE
                }
            }

            state.copy(
                actions = newActions,
                lastAction = previousAction,
                homeScore = newHomeScore,
                awayScore = newAwayScore,
                ballState = newBallState
            )
        }
    }

    private fun rotate() {
        _state.update { state ->
            val newPositions = state.courtPositions.mapKeys { (pos, _) ->
                pos.rotateClockwise()
            }
            val newLiberoPos = findLiberoPositionOnCourt(newPositions, state.libero?.id)
            val newSelectedPos = state.selectedPosition?.rotateClockwise()
            val newSelectedPlayer = newSelectedPos?.let { newPositions[it] } ?: state.selectedPlayer
            state.copy(
                courtPositions = newPositions,
                liberoOnCourt = newLiberoPos != null,
                liberoReplacedPosition = newLiberoPos,
                selectedPosition = newSelectedPos,
                selectedPlayer = newSelectedPlayer
            )
        }
        checkLiberoAfterRotation()

        saveMatchState()
    }

    private fun substitutePlayer(outPlayer: Player, inPlayer: Player, updateInPlayerPosition: Boolean = false) {
        val effectiveInPlayer = if (updateInPlayerPosition && outPlayer.position != null && inPlayer.position != outPlayer.position) {
            val updated = inPlayer.copy(position = outPlayer.position)
            viewModelScope.launch {
                playerRepository.updatePlayer(updated)
            }
            updated
        } else {
            inPlayer
        }

        _state.update { state ->
            val position = state.courtPositions.entries
                .find { it.value.id == outPlayer.id }?.key
                ?: return@update state

            val newPlayers = if (effectiveInPlayer != inPlayer) {
                state.players.map { if (it.id == effectiveInPlayer.id) effectiveInPlayer else it }
            } else {
                state.players
            }

            val newCourtPositions = state.courtPositions.toMutableMap()
            newCourtPositions[position] = effectiveInPlayer

            val newBench = state.benchPlayers.toMutableList()
            newBench.removeAll { it.id == inPlayer.id }
            newBench.add(outPlayer)

            val isSubbingInLibero = effectiveInPlayer.position == PlayerPosition.LIBERO ||
                (state.libero != null && effectiveInPlayer.id == state.libero.id)
            val isSubbingOutLibero = outPlayer.position == PlayerPosition.LIBERO ||
                (state.libero != null && outPlayer.id == state.libero.id)
            val newLibero = if (isSubbingInLibero) effectiveInPlayer else state.libero
            val actualLiberoPos = findLiberoPositionOnCourt(newCourtPositions, newLibero?.id)
            val updatedReplaced = when {
                isSubbingInLibero && !isSubbingOutLibero -> outPlayer
                actualLiberoPos == null -> null
                effectiveInPlayer.id == state.liberoReplacedPlayer?.id -> null
                else -> state.liberoReplacedPlayer
            }

            state.copy(
                players = newPlayers,
                courtPositions = newCourtPositions,
                benchPlayers = newBench,
                showSubstitutionDialog = false,
                libero = newLibero,
                liberoOnCourt = actualLiberoPos != null,
                liberoReplacedPlayer = updatedReplaced,
                liberoReplacedPosition = actualLiberoPos
            )
        }
        saveMatchState()
    }

    /**
     * DualTeam slave modu: master VM'den gelen durum güncellemesini uygula.
     *
     * Koordinat dönüşmü (master → slave perspektifi):
     *   score : slave.homeScore = master.awayScore, slave.awayScore = master.homeScore
     *   serve : slave.homeServing = !master.homeServing
     *   ball  : HOME_SERVE ↔ AWAY_SERVE, IN_PLAY_HOME ↔ IN_PLAY_AWAY
     */
    private fun syncPeerState(intent: MatchIntent.SyncPeerState) {
        val currentState = _state.value
        val wasServing = currentState.homeServing
        val setChanged = intent.masterCurrentSet != currentState.currentSet

        val myNewScore  = intent.masterAwayScore   // Master'dan: bize karsı skoru = bizim skorumuz
        val oppNewScore = intent.masterHomeScore    // Master'dan: kendi skoru   = rakibimizin skoru
        val nowServing  = !intent.masterHomeServing

        // Top hakimiyeti koordinat dönüşmü:
        //   Master'da HOME_SERVE   → Slave'de AWAY_SERVE  (master servis atıyor = biz alıyoruz)
        //   Master'da AWAY_SERVE   → Slave'de HOME_SERVE  (master alıyor    = biz servis atıyoruz)
        //   Master'da IN_PLAY_HOME → Slave'de IN_PLAY_AWAY (top master'da   = bizim rakibimizde)
        //   Master'da IN_PLAY_AWAY → Slave'de IN_PLAY_HOME (top master'da dep = bizde!)  ← KRITIK
        val slaveBallState = when (intent.masterBallState) {
            BallState.HOME_SERVE   -> BallState.AWAY_SERVE
            BallState.AWAY_SERVE   -> BallState.HOME_SERVE
            BallState.HOME_RECEIVING -> BallState.AWAY_RECEIVING
            BallState.AWAY_RECEIVING -> BallState.HOME_RECEIVING
            BallState.IN_PLAY_HOME -> BallState.IN_PLAY_AWAY
            BallState.IN_PLAY_AWAY -> BallState.IN_PLAY_HOME  // Top bize geçti!
        }

        // Auto-select server for slave
        val newSelectedPos = if (slaveBallState == BallState.HOME_SERVE && currentState.ballState != BallState.HOME_SERVE) CourtPosition.POSITION_1 else currentState.selectedPosition
        val newSelectedPlayer = if (slaveBallState == BallState.HOME_SERVE && currentState.ballState != BallState.HOME_SERVE) currentState.courtPositions[CourtPosition.POSITION_1] else currentState.selectedPlayer

        _state.update {
            it.copy(
                homeScore          = myNewScore,
                awayScore          = oppNewScore,
                homeServing        = nowServing,
                currentSet         = intent.masterCurrentSet,
                setsWon            = intent.masterAwaySetsWon to intent.masterHomeSetsWon,
                ballState          = slaveBallState,
                selectedPosition   = newSelectedPos,
                selectedPlayer     = newSelectedPlayer,
                isMatchFinished    = intent.masterIsMatchFinished,
                showMatchEndDialog = if (intent.masterIsMatchFinished) true else it.showMatchEndDialog,
                setStartedWithHomeServing = !intent.masterHomeServing
            )
        }

        // Side-out rotasyon: biz servis kazandıysak (alıcı → servisci) rota yap
        if (!wasServing && nowServing && !setChanged && currentState.lastAction?.actionType != ActionType.SERVE) {
            rotate()
        }

        // Rotasyon sonrası (veya servis bizdeyse) 1 numaradaki servisçiyi seç
        if (_state.value.smartSelectionEnabled && slaveBallState == BallState.HOME_SERVE && currentState.ballState != BallState.HOME_SERVE) {
            _state.update { state ->
                state.copy(
                    selectedPosition = CourtPosition.POSITION_1,
                    selectedPlayer = state.courtPositions[CourtPosition.POSITION_1]
                )
            }
        }
    }

    private fun checkSetEnd() {
        val state = _state.value
        val home = state.homeScore
        val away = state.awayScore

        // Tie-break (3 setlik maçta 3. set, 5 setlik maçta 5. set) 15 sayıda biter; normal setler seçili hedef sayıda biter
        val isTieBreakSet = state.currentSet >= state.maxSets
        val targetScore = if (isTieBreakSet) 15 else state.setTargetScore
        val isSetOver = (home >= targetScore || away >= targetScore) &&
                kotlin.math.abs(home - away) >= 2

        if (isSetOver) {
            // Otomatik olarak seti bitir
            endSet()
        }
    }

    private fun endSet() {
        val state = _state.value
        val homeWon = state.homeScore > state.awayScore

        val newSetsWon = if (homeWon) {
            state.setsWon.first + 1 to state.setsWon.second
        } else {
            state.setsWon.first to state.setsWon.second + 1
        }

        val newSetScores = state.setScores + (state.homeScore to state.awayScore)

        // Set skorunu DB'ye kaydet
        viewModelScope.launch {
            matchRepository.saveSetResult(
                matchId = state.match?.id ?: "",
                setNumber = state.currentSet,
                homeScore = state.homeScore,
                awayScore = state.awayScore
            )
        }

        // Maç bitti mi kontrol — 3 sette 2, 5 sette 3 set kazanan maçı alır
        val setsToWin = (state.maxSets / 2) + 1
        if (newSetsWon.first >= setsToWin || newSetsWon.second >= setsToWin) {
            _state.update {
                it.copy(
                    setsWon = newSetsWon,
                    setScores = newSetScores,
                    showMatchEndDialog = true,
                    isMatchFinished = true
                )
            }
            finalizeMatch()
            return
        }

        // Yeni set için: önceki sette ALICI olan takım yeni sette servis atar
        // Kural: setStartedWithHomeServing'i flip et
        val newHomeServing = !state.setStartedWithHomeServing
        val newPositions = state.courtPositions

        _state.update {
            val newSelectedPos = if (newHomeServing) CourtPosition.POSITION_1 else null
            val newSelectedPlayer = if (newHomeServing) newPositions[CourtPosition.POSITION_1] else null

            it.copy(
                homeScore = 0,
                awayScore = 0,
                currentSet = it.currentSet + 1,
                setsWon = newSetsWon,
                homeServing = newHomeServing,
                ballState = if (newHomeServing) BallState.HOME_SERVE else BallState.AWAY_SERVE,
                courtPositions = newPositions,
                selectedPosition = newSelectedPos,
                selectedPlayer = newSelectedPlayer,
                showMatchEndDialog = true,
                setStartedWithHomeServing = newHomeServing
            )
        }

        // Maç durumunu güncelle
        saveMatchToDb()
    }

    private fun endMatch() {
        _state.update { it.copy(showMatchEndDialog = true) }
    }

    private fun finalizeMatch() {
        val state = _state.value

        viewModelScope.launch {
            val match = state.match ?: return@launch
            val updatedSetScores = buildUpdatedSetScores(state.setScores, state.currentSet, state.homeScore, state.awayScore)
            val updatedMatch = match.copy(
                awayTeamName = state.opponentName,
                setScores = updatedSetScores,
                currentSet = state.currentSet,
                status = MatchStatus.FINISHED,
                homeSetsWon = state.setsWon.first,
                awaySetsWon = state.setsWon.second,
                endedAt = currentTimeMillis()
            )
            matchRepository.updateMatch(updatedMatch)
        }
    }

    private fun confirmExit() {
        // Maçı "Tamamlandı" olarak kaydet — devam ettirme özelliği kaldırıldı
        viewModelScope.launch {
            val state = _state.value
            val match = state.match ?: return@launch

            // Son set skorunu kaydet (eğer devam eden set varsa veya hiç set kaydedilmemişse)
            if (state.homeScore > 0 || state.awayScore > 0 || state.setScores.isEmpty()) {
                matchRepository.saveSetResult(
                    matchId = match.id,
                    setNumber = state.currentSet,
                    homeScore = state.homeScore,
                    awayScore = state.awayScore
                )
            }

            val updatedSetScores = buildUpdatedSetScores(state.setScores, state.currentSet, state.homeScore, state.awayScore)

            // Maçı FINISHED olarak işaretle — kullanıcı devam edemez
            val updatedMatch = match.copy(
                awayTeamName = state.opponentName,
                setScores = updatedSetScores,
                currentSet = state.currentSet,
                status = MatchStatus.FINISHED,
                homeSetsWon = state.setsWon.first,
                awaySetsWon = state.setsWon.second,
                endedAt = currentTimeMillis()
            )
            matchRepository.updateMatch(updatedMatch)
        }

        _state.update { it.copy(showExitConfirmDialog = false, shouldExit = true) }
    }

    private fun saveAndPauseExit() {
        // Maçı yarım bırakılmış (IN_PROGRESS) olarak kaydet — daha sonra kaldığı yerden devam edilebilir
        viewModelScope.launch {
            if (!isDualTeamSlave) {
                val state = _state.value
                val match = state.match
                if (match != null) {
                    val positionsJson = state.courtPositions.entries.joinToString(";") { (pos, player) ->
                        "${pos.name}:${player.id}"
                    }
                    val updatedSetScores = buildUpdatedSetScores(state.setScores, state.currentSet, state.homeScore, state.awayScore)
                    val updatedMatch = match.copy(
                        awayTeamName = state.opponentName,
                        homeSetsWon = state.setsWon.first,
                        awaySetsWon = state.setsWon.second,
                        currentSet = state.currentSet,
                        setScores = updatedSetScores,
                        servingTeam = if (state.homeServing) ServingTeam.HOME else ServingTeam.AWAY,
                        ballState = state.ballState,
                        courtPositionsJson = positionsJson,
                        liberoId = state.libero?.id,
                        liberoOnCourt = state.liberoOnCourt,
                        liberoReplacedPlayerId = state.liberoReplacedPlayer?.id,
                        status = MatchStatus.IN_PROGRESS
                    )
                    matchRepository.updateMatch(updatedMatch)
                }
            }
            _state.update { it.copy(showExitConfirmDialog = false, shouldExit = true) }
        }
    }

    private fun saveDualAwayLineup(awayLineupNotes: String) {
        if (isDualTeamSlave) return
        _state.update { state ->
            val updated = state.match?.copy(notes = awayLineupNotes)
            state.copy(match = updated)
        }
        saveMatchState()
    }

    fun encodeLineupForNotes(): String {
        val state = _state.value
        val posStr = state.courtPositions.entries.joinToString(";") { (pos, player) ->
            "${pos.name}=${player.id}"
        }
        return "AWAY_POS:$posStr|LIB:${state.libero?.id ?: ""}|ON:${if (state.liberoOnCourt) "1" else "0"}|REP:${state.liberoReplacedPlayer?.id ?: ""}"
    }

    private fun buildUpdatedSetScores(
        completedSets: List<Pair<Int, Int>>,
        currentSet: Int,
        homeScore: Int,
        awayScore: Int
    ): List<SetScore> {
        val idx = (currentSet - 1).coerceAtLeast(0)
        val mutable = completedSets.map { SetScore(it.first, it.second) }.toMutableList()
        while (mutable.size <= idx) {
            mutable.add(SetScore())
        }
        mutable[idx] = SetScore(homeScore, awayScore)
        return mutable
    }

    private fun discardAndExit() {
        // Maçı kaydetmeden çık: veritabanındaki maç kaydını, setlerini ve aksiyonlarını tamamen sil
        viewModelScope.launch {
            if (!isDualTeamSlave) {
                val matchIdToDelete = _state.value.match?.id
                if (matchIdToDelete != null) {
                    matchRepository.deleteMatch(matchIdToDelete)
                }
            }
            _state.update { it.copy(showExitConfirmDialog = false, shouldExit = true) }
        }
    }

    private fun saveMatchToDb() {
        viewModelScope.launch {
            val state = _state.value
            val match = state.match ?: return@launch

            val updatedSetScores = buildUpdatedSetScores(state.setScores, state.currentSet, state.homeScore, state.awayScore)
            val updatedMatch = match.copy(
                awayTeamName = state.opponentName,
                setScores = updatedSetScores,
                homeSetsWon = state.setsWon.first,
                awaySetsWon = state.setsWon.second,
                currentSet = state.currentSet
            )
            matchRepository.updateMatch(updatedMatch)
        }
    }

    /**
     * Aksiyon aktif mi kontrolü — Tüm ballState ve pozisyon kısıtlamaları kaldırıldı.
     * Sahadan bir oyuncu seçildiği anda 6 aksiyonun tamamı her an girilebilir.
     */
    fun isActionEnabled(actionType: ActionType, player: Player?, position: CourtPosition?): Boolean {
        if (player == null || position == null) return false
        return actionType != ActionType.GENERAL_POINT
    }

    fun isActionEnabledForSelected(actionType: ActionType): Boolean {
        val state = _state.value
        return isActionEnabled(actionType, state.selectedPlayer, state.selectedPosition)
    }

    /**
     * Skoru veya rotasyonu değiştirmeden servisi diğer takıma geçirir (hakem kararı / yanlış giriş düzeltmesi).
     */
    private fun swapServe() {
        _state.update { state ->
            val newHomeServing = !state.homeServing
            val newBallState = if (newHomeServing) BallState.HOME_SERVE else BallState.AWAY_SERVE
            val newSelectedPos = if (newHomeServing) CourtPosition.POSITION_1 else null
            val newSelectedPlayer = if (newHomeServing) state.courtPositions[CourtPosition.POSITION_1] else null

            state.copy(
                homeServing = newHomeServing,
                ballState = newBallState,
                selectedPosition = newSelectedPos,
                selectedPlayer = newSelectedPlayer
            )
        }
        saveMatchState()
    }

    private fun recordGeneralPoint(reason: GeneralPointReason, player: Player? = null) {
        val currentState = _state.value
        val wasAwayServing = !currentState.homeServing

        val result = ActionResult.fromGeneralPointReason(reason)
        val effectivePlayer = if (reason.supportsPlayer) player else null
        val actionPosition = effectivePlayer?.let { p ->
            currentState.courtPositions.entries.find { it.value.id == p.id }?.key
        } ?: CourtPosition.POSITION_6

        val action = Action.create(
            matchId = if (isDualTeamSlave) currentState.masterMatchId ?: "" else currentState.match?.id ?: "",
            playerId = effectivePlayer?.id ?: "TEAM",
            teamId = teamId,
            setNumber = currentState.currentSet,
            homeScore = currentState.homeScore,
            awayScore = currentState.awayScore,
            courtPosition = actionPosition,
            actionType = ActionType.GENERAL_POINT,
            result = result
        )

        // DB'ye kaydet
        viewModelScope.launch {
            matchRepository.addAction(action)
        }

        // Slave modunda: skoru master VM (lastAwayAction üzerinden) günceller
        if (isDualTeamSlave) {
            _state.update { state ->
                state.copy(
                    actions = state.actions + action,
                    lastAction = action,
                    showGeneralPointDialog = false
                )
            }
            return
        }

        // Puan değiştirmeyen kartlar (Sarı, Sarı+Kırmızı İhraç/Diskalifiye, Yeşil)
        if (result.pointValue == 0) {
            _state.update { state ->
                state.copy(
                    actions = state.actions + action,
                    lastAction = action,
                    showGeneralPointDialog = false
                )
            }
            saveMatchState()
            return
        }

        _state.update { state ->
            if (result.pointValue > 0) {
                state.copy(
                    actions = state.actions + action,
                    lastAction = action,
                    homeScore = state.homeScore + 1,
                    homeServing = true,
                    ballState = BallState.HOME_SERVE,
                    showGeneralPointDialog = false
                )
            } else {
                state.copy(
                    actions = state.actions + action,
                    lastAction = action,
                    awayScore = state.awayScore + 1,
                    homeServing = false,
                    ballState = BallState.AWAY_SERVE,
                    selectedPosition = if (state.smartSelectionEnabled) null else state.selectedPosition,
                    selectedPlayer = if (state.smartSelectionEnabled) null else state.selectedPlayer,
                    showGeneralPointDialog = false
                )
            }
        }

        if (result.pointValue > 0) {
            if (wasAwayServing) {
                rotate()
            } else {
                saveMatchState()
            }
            // Sayı sonrası servisi biz atacaksak (rotasyon dahil) 1 numaradaki servisçiyi seç
            if (_state.value.smartSelectionEnabled) {
                _state.update { state ->
                    state.copy(
                        selectedPosition = CourtPosition.POSITION_1,
                        selectedPlayer = state.courtPositions[CourtPosition.POSITION_1]
                    )
                }
            }
        } else {
            saveMatchState()
        }

        checkSetEnd()
    }

    fun isGeneralPointReasonEnabled(reason: GeneralPointReason): Boolean = true

    fun getRallies(): List<Rally> {
        val actions = _state.value.actions
        val rallies = mutableListOf<Rally>()
        var currentRallyActions = mutableListOf<Action>()
        var rallyStartScore = 0 to 0

        actions.forEach { action ->
            if (currentRallyActions.isEmpty()) {
                rallyStartScore = action.homeScore to action.awayScore
            }

            currentRallyActions.add(action)

            if (action.result.pointValue != 0) {
                val endScore = if (action.result.pointValue > 0) {
                    (action.homeScore + 1) to action.awayScore
                } else {
                    action.homeScore to (action.awayScore + 1)
                }

                rallies.add(Rally(
                    number = rallies.size + 1,
                    startScore = rallyStartScore,
                    endScore = endScore,
                    actions = currentRallyActions.toList(),
                    weScored = action.result.pointValue > 0
                ))
                currentRallyActions = mutableListOf()
            }
        }

        if (currentRallyActions.isNotEmpty()) {
            rallies.add(Rally(
                number = rallies.size + 1,
                startScore = rallyStartScore,
                endScore = _state.value.homeScore to _state.value.awayScore,
                actions = currentRallyActions.toList(),
                weScored = null
            ))
        }

        return rallies
    }

    private fun saveMatchState() {
        if (isDualTeamSlave) return
        viewModelScope.launch {
            val state = _state.value
            val match = state.match ?: return@launch

            // Court positions'ı JSON'a çevir
            val positionsJson = state.courtPositions.entries.joinToString(";") { (pos, player) ->
                "${pos.name}:${player.id}"
            }

            val updatedSetScores = buildUpdatedSetScores(state.setScores, state.currentSet, state.homeScore, state.awayScore)

            val updatedMatch = match.copy(
                awayTeamName = state.opponentName,
                homeSetsWon = state.setsWon.first,
                awaySetsWon = state.setsWon.second,
                currentSet = state.currentSet,
                setScores = updatedSetScores,
                servingTeam = if (state.homeServing) ServingTeam.HOME else ServingTeam.AWAY,
                ballState = state.ballState,
                courtPositionsJson = positionsJson,
                liberoId = state.libero?.id,
                liberoOnCourt = state.liberoOnCourt,
                liberoReplacedPlayerId = state.liberoReplacedPlayer?.id,
                status = MatchStatus.IN_PROGRESS
            )

            matchRepository.updateMatch(updatedMatch)
        }
    }

    data class Rally(
        val number: Int,
        val startScore: Pair<Int, Int>,
        val endScore: Pair<Int, Int>,
        val actions: List<Action>,
        val weScored: Boolean?
    )
}