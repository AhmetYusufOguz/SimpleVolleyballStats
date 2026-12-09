package org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.match

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.*
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.MatchRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.PlayerRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.SettingsRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.TeamRepository
import org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.match.components.InMatchAddPlayerDialog
import org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.match.components.InMatchRosterEditDialog
import org.koin.compose.koinInject

/**
 * Çift Takım Maç Ekranı
 *
 * Mimari:
 *  - homeViewModel (MASTER): Skor, servis, set geçişi yönetiminin tek kaynağı.
 *  - awayViewModel  (SLAVE) : Sadece aksiyon/istatistik kaydeder. Skor/servis master'dan
 *                             SyncPeerState intent'iyle senkronize edilir.
 *
 * Veri akışı:
 *  1. homeVM action → homeVM state değişir → LaunchedEffect → awayVM.SyncPeerState
 *  2. awayVM action (slave, sadece lastAction günceller) → LaunchedEffect →
 *     POINT_HOME/AWAY → homeVM.AddHomePoint/AddAwayPoint → homeVM state değişir → (1)'e döner
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DualTeamMatchScreen(
    homeTeamId: String,
    awayTeamId: String,
    matchId: String? = null,
    onBackClick: () -> Unit
) {
    val teamRepository: TeamRepository = koinInject()
    val playerRepository: PlayerRepository = koinInject()
    val matchRepository: MatchRepository = koinInject()
    val settingsRepository: SettingsRepository = koinInject()

    // Master VM: Score, substitution vb. yönetir
    val homeViewModel: MatchViewModel = viewModel(key = "home_${homeTeamId}_${matchId ?: "new"}") {
        MatchViewModel(homeTeamId, matchId, teamRepository, playerRepository, matchRepository, false)
    }
    // awayVM = SLAVE (isDualTeamSlave=true: sadece aksiyon kaydeder)
    val awayViewModel: MatchViewModel = viewModel(key = "away_${awayTeamId}_${matchId ?: "new"}") {
        MatchViewModel(awayTeamId, matchId, teamRepository, playerRepository, matchRepository, true)
    }

    val homeState by homeViewModel.state.collectAsStateWithLifecycle()
    val awayState  by awayViewModel.state.collectAsStateWithLifecycle()
    val smartSelectionEnabled by settingsRepository.getSmartSelection().collectAsState(initial = true)
    val maxSets by settingsRepository.getMaxSets().collectAsState(initial = 5)
    val setTargetScore by settingsRepository.getSetTargetScore().collectAsState(initial = 25)

    LaunchedEffect(smartSelectionEnabled) {
        homeViewModel.handleIntent(MatchIntent.SetSmartSelectionEnabled(smartSelectionEnabled))
        awayViewModel.handleIntent(MatchIntent.SetSmartSelectionEnabled(smartSelectionEnabled))
    }

    LaunchedEffect(maxSets, setTargetScore) {
        homeViewModel.handleIntent(MatchIntent.SetMatchRules(maxSets, setTargetScore))
        awayViewModel.handleIntent(MatchIntent.SetMatchRules(maxSets, setTargetScore))
    }

    val coroutineScope = rememberCoroutineScope()

    // Çıkış yalnızca BİR kez tetiklenmeli. ConfirmExit hem home hem away VM'e gönderildiği için
    // iki shouldExit efekti birden çalışıyor → popBackStack() iki kez çağrılıp ana ekran da
    // yığından atılıyordu (bembeyaz ekran). Bu bayrak ikinci çağrıyı engeller.
    var hasExited by remember { mutableStateOf(false) }

    val handleExit = {
        if (!hasExited) {
            hasExited = true
            onBackClick()
        }
    }

    // Android'in fiziksel geri tuşunu ele alıyoruz — doğrudan çıkmak yerine onay penceresi açılır
    BackHandler(enabled = true) {
        homeViewModel.handleIntent(MatchIntent.ShowExitConfirm)
    }

    // Aktif takım: son dokunulan taraf
    var activeTeam by remember { mutableStateOf(ActiveTeam.HOME) }
    val activeViewModel = if (activeTeam == ActiveTeam.HOME) homeViewModel else awayViewModel
    val activeState    = if (activeTeam == ActiveTeam.HOME) homeState   else awayState

    // Çift takım modunda sayı/blok sonrası karşı takımdan tamamlayıcı aksiyon istemi
    var pendingComplementary by remember { mutableStateOf<ComplementaryPrompt?>(null) }

    // ─── shouldExit ───
    LaunchedEffect(homeState.shouldExit) { if (homeState.shouldExit) handleExit() }
    LaunchedEffect(awayState.shouldExit) { if (awayState.shouldExit) handleExit() }

    // ─── FIX 1 & 3: Takım bilgileri bağlama ───
    // Her iki takım yüklenince:
    //  a) Karşılıklı rakip adı state'e yaz (opponent name)
    //  b) homeVM maç kaydına awayTeamId + awayTeamName kaydet (DB'de tek satır)
    val homeTeamName = homeState.homeTeam?.name
    val awayTeamName  = awayState.homeTeam?.name
    LaunchedEffect(homeTeamName, awayTeamName) {
        if (homeTeamName != null && awayTeamName != null) {
            homeViewModel.handleIntent(MatchIntent.SetOpponentName(awayTeamName))
            awayViewModel.handleIntent(MatchIntent.SetOpponentName(homeTeamName))
            // Madde 3: homeVM'in DB satırında awayTeamId ve awayTeamName doğru dolsun
            homeViewModel.handleIntent(MatchIntent.SetAwayTeamInfo(awayTeamId, awayTeamName))
        }
    }

    // ─── FIX 3: Slave VM → Master maç ID'sine bağla ───
    // homeVM maçını oluşturur; awayVM (slave) bu ID altında aksiyon kaydeder.
    // Tek bir maç satırı oluşur (homeTeamId + awayTeamId dolu).
    val masterMatchId = homeState.match?.id
    LaunchedEffect(masterMatchId) {
        if (masterMatchId != null) {
            awayViewModel.handleIntent(MatchIntent.SetMasterMatchId(masterMatchId))
        }
    }

    // ─── Deplasman (slave) saha dizilişini master maç kaydına yedekle (yarıda kalan maça devam için) ───
    LaunchedEffect(
        awayState.courtPositions,
        awayState.libero?.id,
        awayState.liberoOnCourt,
        awayState.liberoReplacedPlayer?.id,
        masterMatchId
    ) {
        if (masterMatchId != null && awayState.courtPositions.isNotEmpty()) {
            homeViewModel.handleIntent(
                MatchIntent.SaveDualAwayLineup(awayViewModel.encodeLineupForNotes())
            )
        }
    }

    // ─── Master → Slave durum senkronizasyonu ───
    // homeVM (master) her değiştiğinde awayVM (slave) koordinat-swap ile güncellenir.
    // ballState de dahil: karşılama sonrası hücum aksiyonları aktifleşir (Madde 1).
    LaunchedEffect(
        homeState.homeScore,
        homeState.awayScore,
        homeState.homeServing,
        homeState.currentSet,
        homeState.setsWon,
        homeState.isMatchFinished,
        homeState.ballState          // ← Yeni: top geçişi de slave'e aktar
    ) {
        awayViewModel.handleIntent(
            MatchIntent.SyncPeerState(
                masterHomeScore       = homeState.homeScore,
                masterAwayScore       = homeState.awayScore,
                masterHomeServing     = homeState.homeServing,
                masterCurrentSet      = homeState.currentSet,
                masterHomeSetsWon     = homeState.setsWon.first,
                masterAwaySetsWon     = homeState.setsWon.second,
                masterIsMatchFinished = homeState.isMatchFinished,
                masterBallState       = homeState.ballState      // ← Koordinat-swap ile slave'e
            )
        )
    }

    // ─── FIX 1 & 2: Away takım aksiyonlarını master'a çapraz-yayımlama ───
    // awayVM aksiyon kaydeder (slave = skor güncellemez).
    // Sonuç POINT_HOME/AWAY ise homeVM puanı işler.
    // Sonuç TO_HOME/TO_AWAY ise top hakimiyeti homeVM'e aktarılır (Madde 1 düzeltmesi).
    val lastAwayAction = awayState.lastAction
    LaunchedEffect(lastAwayAction?.id) {
        val action = lastAwayAction ?: return@LaunchedEffect
        when (action.result.ballStateChange) {
            BallStateChange.POINT_AWAY ->
                // awayVM'de POINT_AWAY = fiziksel ev sahibi (master) puan alır
                homeViewModel.handleIntent(MatchIntent.AddHomePoint)

            BallStateChange.POINT_HOME ->
                // awayVM'de POINT_HOME = fiziksel deplasman (slave) puan alır
                homeViewModel.handleIntent(MatchIntent.AddAwayPoint)

            BallStateChange.TO_HOME ->
                // Slave'de TO_HOME = top fiziksel dep takımında = master için IN_PLAY_AWAY
                homeViewModel.handleIntent(MatchIntent.UpdateBallState(BallState.IN_PLAY_AWAY))

            BallStateChange.TO_AWAY, BallStateChange.SERVE_TO_AWAY ->
                // Slave servis attı veya topu karşıya gönderdi → top fiziksel ev sahibinde (master)
                homeViewModel.handleIntent(
                    MatchIntent.UpdateBallState(
                        if (action.result.ballStateChange == BallStateChange.SERVE_TO_AWAY)
                            BallState.HOME_RECEIVING
                        else
                            BallState.IN_PLAY_HOME
                    )
                )

            else -> {} // STAY veya NONE — değişiklik yok
        }
    }

    // ─── Akıllı Otomatik Takım Geçişi (Çift Takım Modu) ───
    // Top veya servis hangi takımın sahasına geçtiyse o sahayı otomatik aktif yap:
    //  • Servis sonrası → karşılayan takım aktif olur
    //  • Sayı sonrası   → servisi atacak takım aktif olur (ve 1 numarası zaten seçilidir)
    //  • Hücum/Serbest top karşıya geçince → savunma yapacak takım aktif olur
    LaunchedEffect(homeState.ballState, smartSelectionEnabled) {
        if (!smartSelectionEnabled) return@LaunchedEffect
        activeTeam = when (homeState.ballState) {
            BallState.HOME_SERVE,
            BallState.HOME_RECEIVING,
            BallState.IN_PLAY_HOME -> ActiveTeam.HOME

            BallState.AWAY_SERVE,
            BallState.AWAY_RECEIVING,
            BallState.IN_PLAY_AWAY -> ActiveTeam.AWAY
        }
    }

    // ─── ADIM 1: Ortak Servis Seçimi ───
    val needsServeChoice = homeState.showServeChoiceDialog || awayState.showServeChoiceDialog
    if (needsServeChoice) {
        AlertDialog(
            onDismissRequest = { /* zorunlu seçim */ },
            title = { Text("İlk Servis", fontWeight = FontWeight.Bold) },
            text = { Text("İlk servisi hangi takım atacak?") },
            confirmButton = {
                Button(onClick = {
                    homeViewModel.handleIntent(MatchIntent.SetInitialServe(true))
                    awayViewModel.handleIntent(MatchIntent.SetInitialServe(false))
                }) { Text(homeState.homeTeam?.name ?: "Ev Sahibi") }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    homeViewModel.handleIntent(MatchIntent.SetInitialServe(false))
                    awayViewModel.handleIntent(MatchIntent.SetInitialServe(true))
                }) { Text(awayState.homeTeam?.name ?: "Deplasman") }
            }
        )
        return
    }

    // ─── ADIM 2: Başlangıç Dizilişi Dialogları (sıralı) ───
    if (homeState.showStartingLineupDialog) {
        StartingLineupDialog(
            teamName = homeState.homeTeam?.name ?: "Ev Sahibi",
            players = homeState.players,
            homeServing = homeState.homeServing,
            onBulkAddNumbers = { nums ->
                homeViewModel.handleIntent(MatchIntent.BulkAddNumbers(nums))
            },
            onConfirm = { positions, libero ->
                homeViewModel.handleIntent(MatchIntent.SetStartingLineup(positions, libero))
            },
            onDismiss = { homeViewModel.handleIntent(MatchIntent.HideStartingLineupDialog) }
        )
        return
    }

    if (awayState.showStartingLineupDialog) {
        StartingLineupDialog(
            teamName = awayState.homeTeam?.name ?: "Deplasman",
            players = awayState.players,
            homeServing = awayState.homeServing,
            onBulkAddNumbers = { nums ->
                awayViewModel.handleIntent(MatchIntent.BulkAddNumbers(nums))
            },
            onConfirm = { positions, libero ->
                awayViewModel.handleIntent(MatchIntent.SetStartingLineup(positions, libero))
            },
            onDismiss = { awayViewModel.handleIntent(MatchIntent.HideStartingLineupDialog) }
        )
        return
    }

    // ─── Aksiyon Sonucu Dialog ───
    if (activeState.showActionResultDialog && activeState.pendingActionType != null) {
        val actingTeam = activeTeam
        val actingActionType = activeState.pendingActionType!!
        ActionResultDialog(
            actionType = actingActionType,
            playerName = activeState.selectedPlayer?.name ?: "",
            onResultSelected = { result ->
                activeViewModel.handleIntent(MatchIntent.RecordAction(result))
                val oppTeam = if (actingTeam == ActiveTeam.HOME) ActiveTeam.AWAY else ActiveTeam.HOME
                pendingComplementary = when {
                    actingActionType == ActionType.SERVE && result == ActionResult.SERVE_PERFECT ->
                        ComplementaryPrompt(
                            targetTeam = oppTeam,
                            title = "🙌 Servisi Kim Kaçırdı? (Ace Yedi)",
                            actionType = ActionType.RECEIVE,
                            result = ActionResult.RECEIVE_ERROR,
                            frontRowOnly = false
                        )
                    actingActionType == ActionType.SPIKE && result == ActionResult.ATTACK_BLOCKED ->
                        ComplementaryPrompt(
                            targetTeam = oppTeam,
                            title = "🛡️ Bloku Kim Yaptı?",
                            actionType = ActionType.BLOCK,
                            result = ActionResult.BLOCK_PERFECT,
                            frontRowOnly = true
                        )
                    actingActionType == ActionType.BLOCK && result == ActionResult.BLOCK_PERFECT ->
                        ComplementaryPrompt(
                            targetTeam = oppTeam,
                            title = "🔥 Kimin Hücumu Bloklandı?",
                            actionType = ActionType.SPIKE,
                            result = ActionResult.ATTACK_BLOCKED,
                            frontRowOnly = false
                        )
                    else -> null
                }
            },
            onDismiss = { activeViewModel.handleIntent(MatchIntent.CancelAction) }
        )
    }

    // ─── Karşı Takım Tamamlayıcı Aksiyon Dialog (Blok / Karşılama Hatası) ───
    val comp = pendingComplementary
    if (comp != null && !homeState.showMatchEndDialog) {
        val targetVm = if (comp.targetTeam == ActiveTeam.HOME) homeViewModel else awayViewModel
        val targetSt = if (comp.targetTeam == ActiveTeam.HOME) homeState else awayState

        ComplementaryActionDialog(
            title = comp.title,
            teamName = targetSt.homeTeam?.name ?: "Rakip",
            courtPositions = targetSt.courtPositions,
            frontRowOnly = comp.frontRowOnly,
            disallowLibero = comp.frontRowOnly || comp.actionType == ActionType.SPIKE,
            onPlayerPicked = { pos, player ->
                targetVm.handleIntent(
                    MatchIntent.RecordComplementaryAction(
                        player = player,
                        position = pos,
                        actionType = comp.actionType,
                        result = comp.result
                    )
                )
                pendingComplementary = null
            },
            onSkip = { pendingComplementary = null }
        )
    }

    // ─── Oyuncu Değişikliği Dialog ───
    if (activeState.showSubstitutionDialog) {
        val activeCourtIds = activeState.courtPositions.values.map { it.id }.toSet()
        val activeBenchPlayers = activeState.players.filter { it.id !in activeCourtIds }
        SubstitutionDialog(
            courtPositions = activeState.courtPositions,
            benchPlayers = activeBenchPlayers,
            onDismiss = { activeViewModel.handleIntent(MatchIntent.HideSubstitutionDialog) },
            onSubstitute = { outPlayer, inPlayer, updatePos ->
                activeViewModel.handleIntent(MatchIntent.SubstitutePlayer(outPlayer, inPlayer, updatePos))
            },
            onAddPlayerClick = {
                activeViewModel.handleIntent(MatchIntent.HideSubstitutionDialog)
                activeViewModel.handleIntent(MatchIntent.ShowAddPlayerDialog)
            }
        )
    }

    // ─── Boş Saha Pozisyonuna (+) Tıklayarak Oyuncu Yerleştirme Dialog ───
    val activeEmptySlotPos = activeState.emptySlotPositionToAssign
    if (activeEmptySlotPos != null) {
        val onCourtIds = activeState.courtPositions.values.map { it.id }.toSet()
        val availablePlayers = activeState.players.filter { it.id !in onCourtIds }.sortedBy { it.number }
        AssignEmptySlotDialog(
            position = activeEmptySlotPos,
            teamName = activeState.homeTeam?.name ?: "Takım",
            availablePlayers = availablePlayers,
            onPlayerSelected = { player ->
                activeViewModel.handleIntent(MatchIntent.AssignPlayerToEmptySlot(activeEmptySlotPos, player))
            },
            onQuickAddNumber = { number ->
                activeViewModel.handleIntent(MatchIntent.QuickAddAndAssignToSlot(activeEmptySlotPos, number))
            },
            onDismiss = { activeViewModel.handleIntent(MatchIntent.DismissEmptySlotPicker) }
        )
    }

    // ─── Maç Anında Oyuncu Ekleme Dialog (aktif takıma) ───
    if (activeState.showAddPlayerDialog) {
        InMatchAddPlayerDialog(
            teamName = activeState.homeTeam?.name ?: "Takım",
            existingNumbers = activeState.players.map { it.number }.toSet(),
            errorMessage = activeState.error,
            onAddPlayer = { number, name, pos, notes ->
                activeViewModel.handleIntent(MatchIntent.AddPlayerDuringMatch(number, name, pos, notes))
            },
            onDismiss = { activeViewModel.handleIntent(MatchIntent.HideAddPlayerDialog) }
        )
    }

    // ─── Maç Anında Kadro ve Rol Düzenleme Dialog (aktif takıma) ───
    if (activeState.showRosterEditDialog) {
        InMatchRosterEditDialog(
            teamName = activeState.homeTeam?.name ?: "Takım",
            players = activeState.players,
            courtPositions = activeState.courtPositions,
            onUpdatePlayer = { player, newName, newPos, newNotes ->
                activeViewModel.handleIntent(MatchIntent.UpdatePlayerInfo(player, newName, newPos, newNotes))
            },
            onOpenAddPlayer = {
                activeViewModel.handleIntent(MatchIntent.HideRosterEditDialog)
                activeViewModel.handleIntent(MatchIntent.ShowAddPlayerDialog)
            },
            onDismiss = { activeViewModel.handleIntent(MatchIntent.HideRosterEditDialog) }
        )
    }

    // ─── Aksiyon Listesi (Rally Log) Dialog ───
    if (activeState.showRallyLogDialog) {
        val playersMap = activeState.players.associateBy { it.id }
        RallyLogDialog(
            currentSet = activeState.currentSet,
            homeScore = activeState.homeScore,
            awayScore = activeState.awayScore,
            homeName = activeState.homeTeam?.name ?: "Ev Sahibi",
            awayName = activeState.opponentName,
            rallies = activeViewModel.getRallies(),
            players = playersMap,
            onDismiss = { activeViewModel.handleIntent(MatchIntent.HideRallyLog) }
        )
    }

    // ─── Genel Sayı (±) Dialog ───
    if (activeState.showGeneralPointDialog) {
        GeneralPointDialog(
            ballState = activeState.ballState,
            isReasonEnabled = { activeViewModel.isGeneralPointReasonEnabled(it) },
            onReasonSelected = { reason, player ->
                activeViewModel.handleIntent(MatchIntent.RecordGeneralPoint(reason, player))
            },
            onDismiss = { activeViewModel.handleIntent(MatchIntent.HideGeneralPointDialog) },
            courtPositions = activeState.courtPositions,
            allPlayers = activeState.players,
            teamName = activeState.homeTeam?.name ?: if (activeTeam == ActiveTeam.HOME) "Ev Sahibi" else "Deplasman",
            opponentName = activeState.opponentName
        )
    }

    // ─── Set / Maç Bitti Dialog ───
    // Sadece homeVM (master) set/maç bitişini tetikler
    if (homeState.showMatchEndDialog) {
        var endHomeName by remember(homeState.homeTeam?.name) { mutableStateOf(homeState.homeTeam?.name ?: "") }
        var endAwayName by remember(awayState.homeTeam?.name) { mutableStateOf(awayState.homeTeam?.name ?: "") }

        val applyEndTeamNames = {
            val hClean = endHomeName.trim()
            val aClean = endAwayName.trim()
            if (hClean.isNotEmpty() && hClean != homeState.homeTeam?.name) {
                homeViewModel.handleIntent(MatchIntent.SetHomeTeamName(hClean))
                awayViewModel.handleIntent(MatchIntent.SetOpponentName(hClean))
            }
            if (aClean.isNotEmpty() && aClean != awayState.homeTeam?.name) {
                awayViewModel.handleIntent(MatchIntent.SetHomeTeamName(aClean))
                homeViewModel.handleIntent(MatchIntent.SetOpponentName(aClean))
                homeViewModel.handleIntent(MatchIntent.SetAwayTeamInfo(awayTeamId, aClean))
            }
        }

        AlertDialog(
            onDismissRequest = {
                applyEndTeamNames()
                homeViewModel.handleIntent(MatchIntent.DismissMatchEndDialog)
                awayViewModel.handleIntent(MatchIntent.DismissMatchEndDialog)
            },
            icon = {
                Text(
                    if (homeState.isMatchFinished) "🏆" else "🏐",
                    style = MaterialTheme.typography.displayMedium
                )
            },
            title = {
                Text(
                    if (homeState.isMatchFinished) "Maç Bitti!" else "Set Bitti!",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Set Durumu: ${homeState.setsWon.first}-${homeState.setsWon.second}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (!homeState.isMatchFinished) {
                        Text(
                            "Yeni sette ilk servis: ${if (homeState.homeServing) homeState.homeTeam?.name else awayState.homeTeam?.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            "Takım isimlerini kaydetmeden önce düzenleyebilirsiniz:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = endHomeName,
                                onValueChange = { endHomeName = it },
                                label = { Text("Ev Sahibi") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endAwayName,
                                onValueChange = { endAwayName = it },
                                label = { Text("Deplasman") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    applyEndTeamNames()
                    homeViewModel.handleIntent(MatchIntent.DismissMatchEndDialog)
                    awayViewModel.handleIntent(MatchIntent.DismissMatchEndDialog)
                    if (homeState.isMatchFinished) handleExit()
                }) {
                    Text(if (homeState.isMatchFinished) "Kaydet ve Bitir" else "Devam Et")
                }
            }
        )
    }

    // ─── Çıkış Dialog ───
    if (homeState.showExitConfirmDialog || awayState.showExitConfirmDialog) {
        var editedHomeName by remember(homeState.homeTeam?.name) { mutableStateOf(homeState.homeTeam?.name ?: "") }
        var editedAwayName by remember(awayState.homeTeam?.name) { mutableStateOf(awayState.homeTeam?.name ?: "") }

        val applyNamesIfChanged = {
            val hClean = editedHomeName.trim()
            val aClean = editedAwayName.trim()
            if (hClean.isNotEmpty() && hClean != homeState.homeTeam?.name) {
                homeViewModel.handleIntent(MatchIntent.SetHomeTeamName(hClean))
                awayViewModel.handleIntent(MatchIntent.SetOpponentName(hClean))
            }
            if (aClean.isNotEmpty() && aClean != awayState.homeTeam?.name) {
                awayViewModel.handleIntent(MatchIntent.SetHomeTeamName(aClean))
                homeViewModel.handleIntent(MatchIntent.SetOpponentName(aClean))
                homeViewModel.handleIntent(MatchIntent.SetAwayTeamInfo(awayTeamId, aClean))
            }
        }

        androidx.compose.ui.window.Dialog(
            onDismissRequest = {
                homeViewModel.handleIntent(MatchIntent.HideExitConfirm)
                awayViewModel.handleIntent(MatchIntent.HideExitConfirm)
            },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(0.80f)
                    .widthIn(max = 640.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Maçtan Çık",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = {
                            homeViewModel.handleIntent(MatchIntent.HideExitConfirm)
                            awayViewModel.handleIntent(MatchIntent.HideExitConfirm)
                        }) { Text("İptal") }
                    }

                    Text(
                        "Kaydetmeden önce takım isimlerini kontrol edebilir veya güncelleyebilirsiniz:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editedHomeName,
                            onValueChange = { editedHomeName = it },
                            label = { Text("Ev Sahibi Takım") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editedAwayName,
                            onValueChange = { editedAwayName = it },
                            label = { Text("Deplasman Takım") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        "• Duraklat ve Çık: Maç ve takımlar kaydedilir, sonra kaldığınız yerden devam edebilirsiniz.\n" +
                        "• Maçı Bitir: Maç tamamlanmış sayılır ve raporu oluşturulur.\n" +
                        "• Kaydetmeden Çık: Bu maç ve girilen tüm istatistikler tamamen silinir.",
                        style = MaterialTheme.typography.bodySmall
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                homeViewModel.handleIntent(MatchIntent.DiscardAndExit)
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text("Kaydetmeden Çık", fontSize = 12.sp, maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = {
                                applyNamesIfChanged()
                                if (awayState.courtPositions.isNotEmpty()) {
                                    homeViewModel.handleIntent(
                                        MatchIntent.SaveDualAwayLineup(awayViewModel.encodeLineupForNotes())
                                    )
                                }
                                homeViewModel.handleIntent(MatchIntent.SaveAndPauseExit)
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text("Duraklat ve Çık", fontSize = 12.sp, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                applyNamesIfChanged()
                                homeViewModel.handleIntent(MatchIntent.ConfirmExit)
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text("Maçı Bitir", fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    // Skor tabelası üst barda — orta sütunda aksiyonlara yer açar.
                    // Her iki skor da homeVM'den (master) okunur; skora dokunmak sayı ekler.
                    CompactScoreBar(
                        homeName = homeState.homeTeam?.name ?: "Ev Sahibi",
                        awayName = awayState.homeTeam?.name ?: "Deplasman",
                        homeScore = homeState.homeScore,
                        awayScore = homeState.awayScore,
                        homeServing = homeState.homeServing,
                        setsWon = homeState.setsWon,
                        currentSet = homeState.currentSet,
                        onHomeScoreClick = { homeViewModel.handleIntent(MatchIntent.AddHomePoint) },
                        onAwayScoreClick = { homeViewModel.handleIntent(MatchIntent.AddAwayPoint) },
                        onHomeScoreMinusClick = { homeViewModel.handleIntent(MatchIntent.SubtractHomePoint) },
                        onAwayScoreMinusClick = { homeViewModel.handleIntent(MatchIntent.SubtractAwayPoint) }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        homeViewModel.handleIntent(MatchIntent.ShowExitConfirm)
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                }
            )
        }
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ─── Sol: Ev Sahibi Sahası ───
            TeamCourtPanel(
                state = homeState,
                isActive = activeTeam == ActiveTeam.HOME,
                teamColor = MaterialTheme.colorScheme.primary,
                onActivate = { activeTeam = ActiveTeam.HOME },
                onPositionClick = { pos ->
                    activeTeam = ActiveTeam.HOME
                    homeViewModel.handleIntent(MatchIntent.SelectPlayer(pos))
                },
                modifier = Modifier
                    .weight(0.30f)
                    .fillMaxHeight()
            )

            // ─── Orta: Skor + Aksiyon ───
            Column(
                modifier = Modifier
                    .weight(0.40f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Aksiyon paneli — aktif takıma göre (3 sütun, kaydırmasız)
                ActionPanel(
                    selectedPlayer = activeState.selectedPlayer,
                    ballState = activeState.ballState,
                    isActionEnabled = { activeViewModel.isActionEnabledForSelected(it) },
                    onActionClick = { actionType ->
                        activeViewModel.handleIntent(MatchIntent.StartAction(actionType))
                    },
                    onClearSelection = { activeViewModel.handleIntent(MatchIntent.ClearSelection) },
                    onUpdatePlayerNote = { player, newName, newNotes ->
                        activeViewModel.handleIntent(MatchIntent.UpdatePlayerInfo(player, newName, player.position, newNotes))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    columns = 3
                )

                // Alt butonlar (aktif takıma etki eder; kalabalığı önlemek için ikincil işlemler ⋯ menüsünde)
                var showMoreMenu by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val liberoOnCourt = activeState.isLiberoActuallyOnCourt

                    // Genel Sayı (±)
                    FilledTonalIconButton(
                        onClick = { activeViewModel.handleIntent(MatchIntent.ShowGeneralPointDialog) },
                        modifier = Modifier.size(36.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        Text("±", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }

                    // Servis El Değiştir (🏐↔) — her zaman master (homeViewModel) üzerinden
                    FilledTonalIconButton(
                        onClick = { homeViewModel.handleIntent(MatchIntent.SwapServe) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Text("🏐↔", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // Libero (2+ libero varsa seçim menüsü açar, tek libero varsa direkt değiştirir)
                    var showLiberoMenu by remember { mutableStateOf(false) }
                    val activeTeamLiberos = remember(activeState.players, activeState.libero) {
                        (activeState.players.filter { it.position == PlayerPosition.LIBERO } + listOfNotNull(activeState.libero))
                            .distinctBy { it.id }
                            .sortedBy { it.number }
                    }
                    Box {
                        FilledTonalIconButton(
                            onClick = {
                                if (activeTeamLiberos.size >= 2) {
                                    showLiberoMenu = true
                                } else {
                                    activeViewModel.handleIntent(MatchIntent.ToggleLibero)
                                }
                            },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (liberoOnCourt) Color(0xFFFFD700) else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Text("L", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        DropdownMenu(
                            expanded = showLiberoMenu,
                            onDismissRequest = { showLiberoMenu = false }
                        ) {
                            val onCourtIds = activeState.courtPositions.values.map { it.id }.toSet()
                            activeTeamLiberos.forEach { lib ->
                                val isOnCourt = lib.id in onCourtIds
                                val nm = lib.name.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                                DropdownMenuItem(
                                    enabled = !isOnCourt,
                                    text = {
                                        Text(
                                            if (isOnCourt) "✅ #${lib.number}$nm (Sahada)"
                                            else "🔄 #${lib.number}$nm Sahaya Girsin"
                                        )
                                    },
                                    onClick = {
                                        showLiberoMenu = false
                                        activeViewModel.handleIntent(MatchIntent.SwitchToLibero(lib))
                                    }
                                )
                            }
                            if (liberoOnCourt) {
                                HorizontalDivider()
                                val repTag = activeState.liberoReplacedPlayer?.let { " (#${it.number} dönsün)" } ?: ""
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "⬅️ Liberoyu Sahadan Çıkar$repTag",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showLiberoMenu = false
                                        activeViewModel.handleIntent(MatchIntent.RemoveLiberoFromCourt)
                                    }
                                )
                            }
                        }
                    }

                    // Rotate
                    FilledTonalIconButton(
                        onClick = { activeViewModel.handleIntent(MatchIntent.Rotate) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Rotasyon", modifier = Modifier.size(18.dp))
                    }

                    // Sub (Saha ↔ Yedek)
                    FilledTonalIconButton(
                        onClick = { activeViewModel.handleIntent(MatchIntent.ShowSubstitutionDialog) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Değişiklik", modifier = Modifier.size(18.dp))
                    }

                    // Undo
                    FilledTonalIconButton(
                        onClick = { activeViewModel.handleIntent(MatchIntent.UndoLastAction) },
                        enabled = activeState.lastAction != null,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Geri Al", modifier = Modifier.size(18.dp))
                    }

                    // Daha Fazla (⋯): Oyuncu Ekle, Kadro & Roller, Saha İçi Yer Değiştir, Aksiyon Listesi
                    Box {
                        FilledTonalIconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (activeState.isPositionEditMode) Color(0xFFFFD54F)
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Icon(Icons.Default.MoreHoriz, contentDescription = "Diğer İşlemler", modifier = Modifier.size(18.dp))
                        }

                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            val activeTeamLabel = activeState.homeTeam?.name ?: "Aktif Takım"
                            DropdownMenuItem(
                                text = { Text("➕ Oyuncu Ekle ($activeTeamLabel)") },
                                onClick = {
                                    showMoreMenu = false
                                    activeViewModel.handleIntent(MatchIntent.ShowAddPlayerDialog)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("👥 Kadro, Roller ve Notlar ($activeTeamLabel)") },
                                onClick = {
                                    showMoreMenu = false
                                    activeViewModel.handleIntent(MatchIntent.ShowRosterEditDialog)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (activeState.isPositionEditMode) "✅ Saha İçi Yer Değiştirmeyi Kapat"
                                        else "⇄ Saha İçi Yer Değiştir ($activeTeamLabel)"
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    activeViewModel.handleIntent(MatchIntent.TogglePositionEditMode)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("📋 Aksiyon Listesi ($activeTeamLabel)") },
                                onClick = {
                                    showMoreMenu = false
                                    activeViewModel.handleIntent(MatchIntent.ShowRallyLog)
                                }
                            )
                        }
                    }
                }

            }

            // ─── Sağ: Deplasman Sahası ───
            TeamCourtPanel(
                state = awayState,
                isActive = activeTeam == ActiveTeam.AWAY,
                teamColor = MaterialTheme.colorScheme.error,
                onActivate = { activeTeam = ActiveTeam.AWAY },
                onPositionClick = { pos ->
                    activeTeam = ActiveTeam.AWAY
                    awayViewModel.handleIntent(MatchIntent.SelectPlayer(pos))
                },
                modifier = Modifier
                    .weight(0.30f)
                    .fillMaxHeight()
            )
        }
    }
}

/** Aktif takım seçimi */
enum class ActiveTeam { HOME, AWAY }

private data class ComplementaryPrompt(
    val targetTeam: ActiveTeam,
    val title: String,
    val actionType: ActionType,
    val result: ActionResult,
    val frontRowOnly: Boolean
)

@Composable
private fun ComplementaryActionDialog(
    title: String,
    teamName: String,
    courtPositions: Map<CourtPosition, Player>,
    frontRowOnly: Boolean,
    disallowLibero: Boolean,
    onPlayerPicked: (CourtPosition, Player) -> Unit,
    onSkip: () -> Unit
) {
    val frontRowOrder = listOf(CourtPosition.POSITION_4, CourtPosition.POSITION_3, CourtPosition.POSITION_2)
    val backRowOrder = listOf(CourtPosition.POSITION_5, CourtPosition.POSITION_6, CourtPosition.POSITION_1)

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onSkip,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 600.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Takım: $teamName • Saha Dizilişi (4-3-2${if (!frontRowOnly) " / 5-6-1" else ""}) • Skor tekrar değişmez",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onSkip) {
                        Text("Atla")
                    }
                }

                // File göstergesi
                HorizontalDivider(
                    thickness = 2.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                )

                // Üst Sıra: Ön Sıra (4 - 3 - 2)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    frontRowOrder.forEach { pos ->
                        val player = courtPositions[pos]
                        val enabled = player != null && !(disallowLibero && player.position == PlayerPosition.LIBERO)
                        val nm = player?.name?.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                        val posAccent = player?.position.courtTileAccent(MaterialTheme.colorScheme.onSurfaceVariant)
                        val tileColors = if (player != null) {
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = player.position.courtTileBackground(MaterialTheme.colorScheme.secondaryContainer),
                                contentColor = Color(0xFF1F1F1F)
                            )
                        } else {
                            ButtonDefaults.filledTonalButtonColors()
                        }
                        FilledTonalButton(
                            onClick = { if (player != null) onPlayerPicked(pos, player) },
                            enabled = enabled,
                            colors = tileColors,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (player != null) "#${player.number}$nm" else "Boş",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Poz ${pos.number}${player?.position?.shortName?.let { " • $it" } ?: ""}",
                                    fontSize = 10.sp,
                                    color = posAccent
                                )
                            }
                        }
                    }
                }

                // Alt Sıra: Arka Sıra (5 - 6 - 1) — Blok sorularında gösterilmez
                if (!frontRowOnly) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        backRowOrder.forEach { pos ->
                            val player = courtPositions[pos]
                            val enabled = player != null && !(disallowLibero && player.position == PlayerPosition.LIBERO)
                            val nm = player?.name?.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                            val posAccent = player?.position.courtTileAccent(MaterialTheme.colorScheme.onSurfaceVariant)
                            val tileColors = if (player != null) {
                                ButtonDefaults.filledTonalButtonColors(
                                    containerColor = player.position.courtTileBackground(MaterialTheme.colorScheme.secondaryContainer),
                                    contentColor = Color(0xFF1F1F1F)
                                )
                            } else {
                                ButtonDefaults.filledTonalButtonColors()
                            }
                            FilledTonalButton(
                                onClick = { if (player != null) onPlayerPicked(pos, player) },
                                enabled = enabled,
                                colors = tileColors,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (player != null) "#${player.number}$nm" else "Boş",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Poz ${pos.number}${player?.position?.shortName?.let { " • $it" } ?: ""}",
                                        fontSize = 10.sp,
                                        color = posAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Üst bar için tek satırlık skor tabelası:
 *   fsm [ 12 ] 🏐 – [ 10 ] kartal
 *   Set 2 • 1-0
 */
@Composable
private fun CompactScoreBar(
    homeName: String,
    awayName: String,
    homeScore: Int,
    awayScore: Int,
    homeServing: Boolean,
    setsWon: Pair<Int, Int>,
    currentSet: Int,
    onHomeScoreClick: () -> Unit,
    onAwayScoreClick: () -> Unit,
    onHomeScoreMinusClick: () -> Unit,
    onAwayScoreMinusClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = homeName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 110.dp)
        )
        CompactScoreMinusChip(
            enabled = homeScore > 0,
            color = MaterialTheme.colorScheme.primary,
            onClick = onHomeScoreMinusClick
        )
        CompactScoreChip(homeScore, MaterialTheme.colorScheme.primary, onHomeScoreClick)
        Text("🏐", fontSize = 14.sp, modifier = Modifier.alpha(if (homeServing) 1f else 0f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("–", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                text = "Set $currentSet • ${setsWon.first}-${setsWon.second}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text("🏐", fontSize = 14.sp, modifier = Modifier.alpha(if (!homeServing) 1f else 0f))
        CompactScoreChip(awayScore, MaterialTheme.colorScheme.error, onAwayScoreClick)
        CompactScoreMinusChip(
            enabled = awayScore > 0,
            color = MaterialTheme.colorScheme.error,
            onClick = onAwayScoreMinusClick
        )
        Text(
            text = awayName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 110.dp)
        )
    }
}

@Composable
private fun CompactScoreMinusChip(enabled: Boolean, color: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = if (enabled) 0.12f else 0.04f),
        modifier = Modifier.size(26.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "−",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = color.copy(alpha = if (enabled) 1f else 0.35f)
            )
        }
    }
}

@Composable
private fun CompactScoreChip(score: Int, color: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text = "$score",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun TeamCourtPanel(
    state: MatchState,
    isActive: Boolean,
    teamColor: androidx.compose.ui.graphics.Color,
    onActivate: () -> Unit,
    onPositionClick: (CourtPosition) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.then(
            if (isActive) Modifier.border(2.dp, teamColor, RoundedCornerShape(12.dp))
            else Modifier
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isActive) 4.dp else 1.dp),
        onClick = onActivate
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = state.homeTeam?.name ?: "Yükleniyor...",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = teamColor
            )

            if (state.isLoading) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            } else {
                VolleyballCourt(
                    courtPositions = state.courtPositions,
                    selectedPosition = state.selectedPosition,
                    onPositionClick = onPositionClick,
                    isPositionEditMode = state.isPositionEditMode,
                    positionEditFirstSelection = state.positionEditFirstSelection,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Set: ${state.setsWon.first}-${state.setsWon.second}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
