package org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.match

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.compose.BackHandler
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.*
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.MatchRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.PlayerRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.SettingsRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.TeamRepository
import org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.match.components.InMatchAddPlayerDialog
import org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.match.components.InMatchRosterEditDialog
import org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.match.components.QuickPlayerNoteDialog
import org.koin.compose.koinInject
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchScreen(
    teamId: String,
    matchId: String? = null,
    onBackClick: () -> Unit
) {
    val teamRepository: TeamRepository = koinInject()
    val playerRepository: PlayerRepository = koinInject()
    val matchRepository: MatchRepository = koinInject()
    val settingsRepository: SettingsRepository = koinInject()

    val viewModel: MatchViewModel = viewModel(key = "${teamId}_${matchId ?: "new"}") {
        MatchViewModel(teamId, matchId, teamRepository, playerRepository, matchRepository, false)
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val smartSelectionEnabled by settingsRepository.getSmartSelection().collectAsState(initial = true)
    val maxSets by settingsRepository.getMaxSets().collectAsState(initial = 5)
    val setTargetScore by settingsRepository.getSetTargetScore().collectAsState(initial = 25)

    LaunchedEffect(smartSelectionEnabled) {
        viewModel.handleIntent(MatchIntent.SetSmartSelectionEnabled(smartSelectionEnabled))
    }

    LaunchedEffect(maxSets, setTargetScore) {
        viewModel.handleIntent(MatchIntent.SetMatchRules(maxSets, setTargetScore))
    }

    val coroutineScope = rememberCoroutineScope()

    // Çıkış yalnızca bir kez tetiklenmeli (çift popBackStack → boş yığın → beyaz ekran)
    var hasExited by remember { mutableStateOf(false) }

    val handleExit = {
        if (!hasExited) {
            hasExited = true
            onBackClick()
        }
    }

    // Android'in fiziksel geri tuşunu ele alıyoruz — doğrudan çıkmak yerine onay penceresi açılır
    BackHandler(enabled = true) {
        viewModel.handleIntent(MatchIntent.ShowExitConfirm)
    }

    // shouldExit kontrolü - state'den sonra olmalı
    LaunchedEffect(state.shouldExit) {
        if (state.shouldExit) {
            handleExit()
        }
    }

    var showOpponentDialog by remember(matchId) { mutableStateOf(matchId == null) }
    var opponentName by remember { mutableStateOf("") }

    if (state.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // Rakip ismi dialog (ilk açılış)
    if (showOpponentDialog) {
        OpponentNameDialog(
            initialName = "",
            onConfirm = { name ->
                opponentName = name.ifBlank { "Rakip" }
                viewModel.handleIntent(MatchIntent.SetOpponentName(opponentName))
                showOpponentDialog = false
            },
            onDismiss = {
                opponentName = "Rakip"
                viewModel.handleIntent(MatchIntent.SetOpponentName(opponentName))
                showOpponentDialog = false
            }
        )
    }

    // Servis seçim dialog
    if (state.showServeChoiceDialog && !showOpponentDialog) {
        ServeChoiceDialog(
            homeName = state.homeTeam?.name ?: "Biz",
            awayName = state.opponentName,
            onChoice = { homeServes ->
                viewModel.handleIntent(MatchIntent.SetInitialServe(homeServes))
            }
        )
    }

    // Rakip ismi düzenleme dialog
    if (state.showEditOpponentDialog) {
        OpponentNameDialog(
            initialName = state.opponentName,
            onConfirm = { name ->
                viewModel.handleIntent(MatchIntent.SetOpponentName(name.ifBlank { "Rakip" }))
            },
            onDismiss = {
                viewModel.handleIntent(MatchIntent.HideEditOpponentDialog)
            }
        )
    }

    // Başlangıç dizilişi dialog
    if (state.showStartingLineupDialog && !showOpponentDialog && !state.showServeChoiceDialog) {
        StartingLineupDialog(
            teamName = state.homeTeam?.name ?: "Takım",
            players = state.players,
            homeServing = state.homeServing,
            onBulkAddNumbers = { nums ->
                viewModel.handleIntent(MatchIntent.BulkAddNumbers(nums))
            },
            onConfirm = { positions, libero ->
                viewModel.handleIntent(MatchIntent.SetStartingLineup(positions, libero))
            },
            onDismiss = {
                // İptal edilirse varsayılan diziliş
                val defaultPositions = CourtPosition.entries.take(6)
                    .zip(state.players.take(6)).toMap()
                viewModel.handleIntent(MatchIntent.SetStartingLineup(defaultPositions, null))
            }
        )
    }

    // Rally Log dialog
    if (state.showRallyLogDialog) {
        val playersMap = state.players.associateBy { it.id }
        RallyLogDialog(
            currentSet = state.currentSet,
            homeScore = state.homeScore,
            awayScore = state.awayScore,
            homeName = state.homeTeam?.name ?: "Biz",
            awayName = state.opponentName,
            rallies = viewModel.getRallies(),
            players = playersMap,
            onDismiss = { viewModel.handleIntent(MatchIntent.HideRallyLog) }
        )
    }

    // Genel sayı dialog
    if (state.showGeneralPointDialog) {
        GeneralPointDialog(
            ballState = state.ballState,
            isReasonEnabled = { viewModel.isGeneralPointReasonEnabled(it) },
            onReasonSelected = { reason, player ->
                viewModel.handleIntent(MatchIntent.RecordGeneralPoint(reason, player))
            },
            onDismiss = { viewModel.handleIntent(MatchIntent.HideGeneralPointDialog) },
            courtPositions = state.courtPositions,
            allPlayers = state.players,
            teamName = state.homeTeam?.name ?: "Biz",
            opponentName = state.opponentName
        )
    }

    Scaffold(
        topBar = {
            MatchTopBar(
                teamName = state.homeTeam?.name ?: "",
                opponentName = state.opponentName,
                currentSet = state.currentSet,
                setsWon = state.setsWon,
                onBackClick = { viewModel.handleIntent(MatchIntent.ShowExitConfirm) },
                onPauseClick = {
                    if (state.isPaused) viewModel.handleIntent(MatchIntent.ResumeMatch)
                    else viewModel.handleIntent(MatchIntent.PauseMatch)
                },
                onEditOpponentClick = { viewModel.handleIntent(MatchIntent.ShowEditOpponentDialog) },
                isPaused = state.isPaused
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            ) {
                // Sol: Saha görünümü + alt kontroller (tam yükseklik)
                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                ) {
                    // Voleybol Sahası
                    VolleyballCourt(
                        courtPositions = state.courtPositions,
                        selectedPosition = state.selectedPosition,
                        onPositionClick = { position ->
                            viewModel.handleIntent(MatchIntent.SelectPlayer(position))
                        },
                        isPositionEditMode = state.isPositionEditMode,
                        positionEditFirstSelection = state.positionEditFirstSelection,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(Modifier.height(6.dp))

                    // Alt kontroller
                    val teamLiberos = remember(state.players, state.libero) {
                        (state.players.filter { it.position == PlayerPosition.LIBERO } + listOfNotNull(state.libero))
                            .distinctBy { it.id }
                            .sortedBy { it.number }
                    }
                    BottomControls(
                        lastAction = state.lastAction,
                        liberos = teamLiberos,
                        courtPositions = state.courtPositions,
                        liberoOnCourt = state.isLiberoActuallyOnCourt,
                        liberoReplacedPlayer = state.liberoReplacedPlayer,
                        isPositionEditMode = state.isPositionEditMode,
                        onRotateClick = { viewModel.handleIntent(MatchIntent.Rotate) },
                        onSwapServeClick = { viewModel.handleIntent(MatchIntent.SwapServe) },
                        onUndoClick = { viewModel.handleIntent(MatchIntent.UndoLastAction) },
                        onSubClick = { viewModel.handleIntent(MatchIntent.ShowSubstitutionDialog) },
                        onLiberoClick = { viewModel.handleIntent(MatchIntent.ToggleLibero) },
                        onSwitchToLibero = { lib -> viewModel.handleIntent(MatchIntent.SwitchToLibero(lib)) },
                        onRemoveLibero = { viewModel.handleIntent(MatchIntent.RemoveLiberoFromCourt) },
                        onRallyLogClick = { viewModel.handleIntent(MatchIntent.ShowRallyLog) },
                        onGeneralPointClick = { viewModel.handleIntent(MatchIntent.ShowGeneralPointDialog) },
                        onAddPlayerClick = { viewModel.handleIntent(MatchIntent.ShowAddPlayerDialog) },
                        onRosterEditClick = { viewModel.handleIntent(MatchIntent.ShowRosterEditDialog) },
                        onTogglePositionEditClick = { viewModel.handleIntent(MatchIntent.TogglePositionEditMode) }
                    )
                }

                Spacer(Modifier.width(8.dp))

                // Sağ: Skorboard üstte + 3x2 Aksiyon butonları altta (çift takım ekranıyla standart)
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ScoreBoard(
                        homeScore = state.homeScore,
                        awayScore = state.awayScore,
                        homeServing = state.homeServing,
                        homeName = state.homeTeam?.name ?: "BİZ",
                        awayName = state.opponentName,
                        onHomeScoreClick = { viewModel.handleIntent(MatchIntent.AddHomePoint) },
                        onAwayScoreClick = { viewModel.handleIntent(MatchIntent.AddAwayPoint) },
                        onHomeScoreMinusClick = { viewModel.handleIntent(MatchIntent.SubtractHomePoint) },
                        onAwayScoreMinusClick = { viewModel.handleIntent(MatchIntent.SubtractAwayPoint) }
                    )

                    ActionPanel(
                        selectedPlayer = state.selectedPlayer,
                        ballState = state.ballState,
                        isActionEnabled = { viewModel.isActionEnabledForSelected(it) },
                        onActionClick = { actionType ->
                            viewModel.handleIntent(MatchIntent.StartAction(actionType))
                        },
                        onClearSelection = { viewModel.handleIntent(MatchIntent.ClearSelection) },
                        onUpdatePlayerNote = { player, newName, newNotes ->
                            viewModel.handleIntent(MatchIntent.UpdatePlayerInfo(player, newName, player.position, newNotes))
                        },
                        columns = 3,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }

    // Aksiyon sonucu dialog
    if (state.showActionResultDialog && state.pendingActionType != null) {
        ActionResultDialog(
            actionType = state.pendingActionType!!,
            playerName = state.selectedPlayer?.name ?: "",
            onResultSelected = { result ->
                viewModel.handleIntent(MatchIntent.RecordAction(result))
            },
            onDismiss = { viewModel.handleIntent(MatchIntent.CancelAction) }
        )
    }

    // Set Bitti / Maç Bitti dialog
    if (state.showMatchEndDialog) {
        val isMatchOver = state.isMatchFinished
        val homeWon = state.setsWon.first > state.setsWon.second
        var endHomeName by remember(state.homeTeam?.name) { mutableStateOf(state.homeTeam?.name ?: "") }
        var endAwayName by remember(state.opponentName) { mutableStateOf(state.opponentName) }
        val winnerName = if (homeWon) endHomeName.ifBlank { "Ev Sahibi" } else endAwayName.ifBlank { "Rakip" }

        val applyEndTeamNames = {
            if (endHomeName.isNotBlank() && endHomeName.trim() != state.homeTeam?.name) {
                viewModel.handleIntent(MatchIntent.SetHomeTeamName(endHomeName.trim()))
            }
            if (endAwayName.isNotBlank() && endAwayName.trim() != state.opponentName) {
                viewModel.handleIntent(MatchIntent.SetOpponentName(endAwayName.trim()))
            }
        }
        
        AlertDialog(
            onDismissRequest = {
                applyEndTeamNames()
                viewModel.handleIntent(MatchIntent.DismissMatchEndDialog)
            },
            icon = {
                Text(
                    text = if (isMatchOver) "🏆" else "🏐",
                    style = MaterialTheme.typography.displayMedium
                )
            },
            title = {
                Text(
                    text = if (isMatchOver) "Maç Bitti!" else "Set Bitti!",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isMatchOver) {
                        Text(
                            text = "$winnerName kazandı!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Set: ${state.setsWon.first}-${state.setsWon.second}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        // Set detayları
                        state.setScores.forEachIndexed { index, (home, away) ->
                            Text(
                                text = "  Set ${index + 1}: $home-$away",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Takım isimlerini kaydetmeden önce düzenleyebilirsiniz:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = endHomeName,
                                onValueChange = { endHomeName = it },
                                label = { Text("Takımımız") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endAwayName,
                                onValueChange = { endAwayName = it },
                                label = { Text("Rakip Takım") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        val lastSet = state.setScores.lastOrNull()
                        Text(
                            text = "Set ${state.currentSet - 1}: ${lastSet?.first ?: 0}-${lastSet?.second ?: 0}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Genel Durum: ${state.setsWon.first}-${state.setsWon.second}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Sonraki set başlıyor...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                if (isMatchOver) {
                    Button(
                        onClick = {
                            applyEndTeamNames()
                            viewModel.handleIntent(MatchIntent.DismissMatchEndDialog)
                            handleExit()
                        }
                    ) {
                        Text("Kaydet ve Bitir")
                    }
                } else {
                    Button(
                        onClick = {
                            viewModel.handleIntent(MatchIntent.DismissMatchEndDialog)
                        }
                    ) {
                        Text("Devam Et")
                    }
                }
            },
            dismissButton = {
                if (isMatchOver) {
                    TextButton(
                        onClick = {
                            applyEndTeamNames()
                            viewModel.handleIntent(MatchIntent.DismissMatchEndDialog)
                            handleExit()
                        }
                    ) {
                        Text("Kapat")
                    }
                }
            }
        )
    }

    // Çıkış onay dialog
    if (state.showExitConfirmDialog) {
        var editedHomeName by remember(state.homeTeam?.name) { mutableStateOf(state.homeTeam?.name ?: "") }
        var editedAwayName by remember(state.opponentName) { mutableStateOf(state.opponentName) }

        val applyNamesIfChanged = {
            if (editedHomeName.isNotBlank() && editedHomeName.trim() != state.homeTeam?.name) {
                viewModel.handleIntent(MatchIntent.SetHomeTeamName(editedHomeName.trim()))
            }
            if (editedAwayName.isNotBlank() && editedAwayName.trim() != state.opponentName) {
                viewModel.handleIntent(MatchIntent.SetOpponentName(editedAwayName.trim()))
            }
        }

        AlertDialog(
            onDismissRequest = { viewModel.handleIntent(MatchIntent.HideExitConfirm) },
            title = { Text("Maçtan Çık", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Kaydetmeden önce takım isimlerini kontrol edebilir veya güncelleyebilirsiniz:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editedHomeName,
                            onValueChange = { editedHomeName = it },
                            label = { Text("Takımımız") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editedAwayName,
                            onValueChange = { editedAwayName = it },
                            label = { Text("Rakip Takım") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        "• Duraklat ve Çık: Maç ve takım kaydedilir, sonra kaldığınız yerden devam edebilirsiniz.\n" +
                        "• Maçı Bitir: Maç tamamlanmış sayılır ve raporu oluşturulur.\n" +
                        "• Kaydetmeden Çık: Bu maç ve girilen tüm istatistikler tamamen silinir.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.handleIntent(MatchIntent.DiscardAndExit)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Kaydetmeden Çık")
                    }
                    FilledTonalButton(
                        onClick = {
                            applyNamesIfChanged()
                            viewModel.handleIntent(MatchIntent.SaveAndPauseExit)
                        }
                    ) {
                        Text("Duraklat ve Çık")
                    }
                    Button(
                        onClick = {
                            applyNamesIfChanged()
                            viewModel.handleIntent(MatchIntent.ConfirmExit)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Maçı Bitir")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.handleIntent(MatchIntent.HideExitConfirm) }) {
                    Text("İptal")
                }
            }
        )
    }

    // Oyuncu değişikliği dialog
    if (state.showSubstitutionDialog) {
        val courtIds = state.courtPositions.values.map { it.id }.toSet()
        val availableBench = state.players.filter { it.id !in courtIds }
        SubstitutionDialog(
            courtPositions = state.courtPositions,
            benchPlayers = availableBench,
            onSubstitute = { out, inPlayer, updatePos ->
                viewModel.handleIntent(MatchIntent.SubstitutePlayer(out, inPlayer, updatePos))
            },
            onDismiss = { viewModel.handleIntent(MatchIntent.HideSubstitutionDialog) },
            onAddPlayerClick = {
                viewModel.handleIntent(MatchIntent.HideSubstitutionDialog)
                viewModel.handleIntent(MatchIntent.ShowAddPlayerDialog)
            }
        )
    }

    // Boş saha pozisyonuna (+) tıklayarak oyuncu yerleştirme dialog
    val emptySlotPos = state.emptySlotPositionToAssign
    if (emptySlotPos != null) {
        val onCourtIds = state.courtPositions.values.map { it.id }.toSet()
        val availablePlayers = state.players.filter { it.id !in onCourtIds }.sortedBy { it.number }
        AssignEmptySlotDialog(
            position = emptySlotPos,
            teamName = state.homeTeam?.name ?: "Takım",
            availablePlayers = availablePlayers,
            onPlayerSelected = { player ->
                viewModel.handleIntent(MatchIntent.AssignPlayerToEmptySlot(emptySlotPos, player))
            },
            onQuickAddNumber = { number ->
                viewModel.handleIntent(MatchIntent.QuickAddAndAssignToSlot(emptySlotPos, number))
            },
            onDismiss = { viewModel.handleIntent(MatchIntent.DismissEmptySlotPicker) }
        )
    }

    // Maç anında oyuncu ekleme dialog
    if (state.showAddPlayerDialog) {
        InMatchAddPlayerDialog(
            teamName = state.homeTeam?.name ?: "Takım",
            existingNumbers = state.players.map { it.number }.toSet(),
            errorMessage = state.error,
            onAddPlayer = { number, name, pos, notes ->
                viewModel.handleIntent(MatchIntent.AddPlayerDuringMatch(number, name, pos, notes))
            },
            onDismiss = { viewModel.handleIntent(MatchIntent.HideAddPlayerDialog) }
        )
    }

    // Maç anında kadro ve rol düzenleme dialog
    if (state.showRosterEditDialog) {
        InMatchRosterEditDialog(
            teamName = state.homeTeam?.name ?: "Takım",
            players = state.players,
            courtPositions = state.courtPositions,
            onUpdatePlayer = { player, newName, newPos, newNotes ->
                viewModel.handleIntent(MatchIntent.UpdatePlayerInfo(player, newName, newPos, newNotes))
            },
            onOpenAddPlayer = {
                viewModel.handleIntent(MatchIntent.HideRosterEditDialog)
                viewModel.handleIntent(MatchIntent.ShowAddPlayerDialog)
            },
            onDismiss = { viewModel.handleIntent(MatchIntent.HideRosterEditDialog) }
        )
    }

    // Duraklama overlay
    if (state.isPaused) {
        PauseOverlay(
            onResume = { viewModel.handleIntent(MatchIntent.ResumeMatch) }
        )
    }
}

@Composable
private fun ServeChoiceDialog(
    homeName: String,
    awayName: String,
    onChoice: (Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = { },
        title = { Text("İlk Servis") },
        text = { Text("İlk servisi kim atacak?") },
        confirmButton = {
            Button(onClick = { onChoice(true) }) {
                Text(homeName)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = { onChoice(false) }) {
                Text(awayName)
            }
        }
    )
}

@Composable
private fun OpponentNameDialog(
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rakip Takım") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Rakip Takım Adı") },
                placeholder = { Text("Örn: Fenerbahçe") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(name) }) {
                Text("Tamam")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Atla")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatchTopBar(
    teamName: String,
    opponentName: String,
    currentSet: Int,
    setsWon: Pair<Int, Int>,
    onBackClick: () -> Unit,
    onPauseClick: () -> Unit,
    onEditOpponentClick: () -> Unit,
    isPaused: Boolean
) {
    TopAppBar(
        title = {
            Column(
                modifier = Modifier.clickable(onClick = onEditOpponentClick)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$teamName vs $opponentName",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Düzenle",
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Set $currentSet • ${setsWon.first}-${setsWon.second}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
            }
        },
        actions = {
            IconButton(onClick = onPauseClick) {
                Icon(
                    if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = if (isPaused) "Devam" else "Duraklat"
                )
            }
        }
    )
}

@Composable
private fun PauseOverlay(onResume: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f))
            .clickable(onClick = onResume),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Pause,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "DURAKLATILDI",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Devam etmek için dokun",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
internal fun ScoreBoard(
    homeScore: Int,
    awayScore: Int,
    homeServing: Boolean,
    homeName: String,
    awayName: String,
    onHomeScoreClick: () -> Unit,
    onAwayScoreClick: () -> Unit,
    onHomeScoreMinusClick: () -> Unit = {},
    onAwayScoreMinusClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onHomeScoreMinusClick,
            enabled = homeScore > 0,
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = if (homeScore > 0) 0.14f else 0.05f),
            modifier = Modifier.size(width = 28.dp, height = 40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "−",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (homeScore > 0) 1f else 0.35f)
                )
            }
        }

        ScoreButton(
            score = homeScore,
            label = homeName,
            onClick = onHomeScoreClick,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )

        // Ortada servis göstergesi - top tire'nin yanında
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "🏐",
                fontSize = 13.sp,
                modifier = Modifier.alpha(if (homeServing) 1f else 0f)
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = "-",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = "🏐",
                fontSize = 13.sp,
                modifier = Modifier.alpha(if (!homeServing) 1f else 0f)
            )
        }

        ScoreButton(
            score = awayScore,
            label = awayName,
            onClick = onAwayScoreClick,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f)
        )

        Surface(
            onClick = onAwayScoreMinusClick,
            enabled = awayScore > 0,
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.error.copy(alpha = if (awayScore > 0) 0.14f else 0.05f),
            modifier = Modifier.size(width = 28.dp, height = 40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "−",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.error.copy(alpha = if (awayScore > 0) 1f else 0.35f)
                )
            }
        }
    }
}

@Composable
internal fun ScoreButton(
    score: Int,
    label: String,
    onClick: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .background(color.copy(alpha = 0.1f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$score",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
internal fun VolleyballCourt(
    courtPositions: Map<CourtPosition, Player>,
    selectedPosition: CourtPosition?,
    onPositionClick: (CourtPosition) -> Unit,
    modifier: Modifier = Modifier,
    isPositionEditMode: Boolean = false,
    positionEditFirstSelection: CourtPosition? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isPositionEditMode) Color(0xFF1B5E20) else Color(0xFF2E7D32))
            .then(
                if (isPositionEditMode) Modifier.border(2.dp, Color(0xFFFFD54F), RoundedCornerShape(12.dp))
                else Modifier
            )
            .padding(8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // File - EN ÜSTTE (yer değiştirme modunda ipucu yazısı)
            if (isPositionEditMode) {
                Surface(
                    color = Color(0xFFFFD54F),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (positionEditFirstSelection == null)
                            "⇄ Yer Değiştir: 1. oyuncuya dokunun"
                        else
                            "⇄ Yer Değiştir: 2. oyuncuya dokunun",
                        color = Color(0xFF1B5E20),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 2.dp, horizontal = 4.dp)
                    )
                }
            } else {
                FileIndicator()
            }

            // Ön sıra (4, 3, 2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    CourtPosition.POSITION_4,
                    CourtPosition.POSITION_3,
                    CourtPosition.POSITION_2
                ).forEach { position ->
                    PlayerSlot(
                        player = courtPositions[position],
                        isSelected = selectedPosition == position || positionEditFirstSelection == position,
                        isEditTarget = isPositionEditMode,
                        onClick = { onPositionClick(position) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Arka sıra (5, 6, 1)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    CourtPosition.POSITION_5,
                    CourtPosition.POSITION_6,
                    CourtPosition.POSITION_1
                ).forEach { position ->
                    PlayerSlot(
                        player = courtPositions[position],
                        isSelected = selectedPosition == position || positionEditFirstSelection == position,
                        isEditTarget = isPositionEditMode,
                        onClick = { onPositionClick(position) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun FileIndicator() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "── FİLE ──",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .padding(horizontal = 16.dp)
                .background(Color.White)
        )
    }
}

/** Pozisyona göre düşük doygunluklu (pastel) oyuncu kutusu arka plan rengi */
internal fun PlayerPosition?.courtTileBackground(
    defaultColor: Color = Color.White.copy(alpha = 0.95f)
): Color = when (this) {
    PlayerPosition.SETTER -> Color(0xFFDAEBFD)          // Pastel mavi (P)
    PlayerPosition.OPPOSITE -> Color(0xFFFADCE4)        // Pastel gül/kırmızı (PÇ)
    PlayerPosition.OUTSIDE_HITTER -> Color(0xFFD8F3DC)  // Pastel adaçayı yeşili (KS)
    PlayerPosition.MIDDLE_BLOCKER -> Color(0xFFEAE0FA)  // Pastel lavanta/mor (OO)
    PlayerPosition.LIBERO -> Color(0xFFFFECB3)          // Yumuşak altın sarısı (L)
    null -> defaultColor
}

/** Pozisyon rozeti ve numara dairesi için uyumlu koyu vurgu rengi */
internal fun PlayerPosition?.courtTileAccent(
    defaultColor: Color = Color(0xFF455A64)
): Color = when (this) {
    PlayerPosition.SETTER -> Color(0xFF1565C0)
    PlayerPosition.OPPOSITE -> Color(0xFFC62828)
    PlayerPosition.OUTSIDE_HITTER -> Color(0xFF2E7D32)
    PlayerPosition.MIDDLE_BLOCKER -> Color(0xFF6A1B9A)
    PlayerPosition.LIBERO -> Color(0xFFB8860B)
    null -> defaultColor
}

@Composable
internal fun PlayerSlot(
    player: Player?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEditTarget: Boolean = false
) {
    val positionAccent = player?.position.courtTileAccent(MaterialTheme.colorScheme.primary)
    val backgroundColor = if (isSelected) {
        Color.Yellow.copy(alpha = 0.9f)
    } else {
        player?.position.courtTileBackground()
    }

    Box(
        modifier = modifier.padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .then(
                    when {
                        isSelected -> Modifier.border(2.dp, Color.Yellow, RoundedCornerShape(8.dp))
                        isEditTarget -> Modifier.border(1.5.dp, Color(0xFFFFD54F), RoundedCornerShape(8.dp))
                        player?.position != null -> Modifier.border(1.dp, positionAccent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        else -> Modifier
                    }
                )
                .clickable(onClick = onClick)
                .background(backgroundColor)
                .padding(6.dp)
                .widthIn(min = 50.dp, max = 70.dp)
        ) {
            // Oyuncu numarası (boşsa + simgesi)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(
                        when {
                            player == null -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f)
                            else -> positionAccent
                        },
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = player?.number?.toString() ?: "+",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (player == null) 18.sp else 14.sp
                )
            }

            Spacer(Modifier.height(2.dp))

            // Oyuncu adı (boşsa "Seç")
            val firstName = player?.name?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() }
            if (player == null) {
                Text(
                    text = "Seç",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 10.sp
                )
            } else if (firstName != null) {
                Text(
                    text = firstName,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF1F1F1F),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }

            // Pozisyon kısaltması
            Text(
                text = player?.position?.shortName ?: "?",
                fontSize = 8.sp,
                fontWeight = if (player?.position != null) FontWeight.SemiBold else FontWeight.Normal,
                color = if (player?.position != null) positionAccent else Color.Gray
            )
        }
    }
}

@Composable
internal fun ActionPanel(
    selectedPlayer: Player?,
    ballState: BallState,
    isActionEnabled: (ActionType) -> Boolean,
    onActionClick: (ActionType) -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 2,
    onUpdatePlayerNote: ((Player, String, String?) -> Unit)? = null
) {
    var showNoteDialogFor by remember { mutableStateOf<Player?>(null) }

    if (showNoteDialogFor != null && onUpdatePlayerNote != null) {
        val target = showNoteDialogFor!!
        QuickPlayerNoteDialog(
            player = target,
            onSave = { newName, newNotes ->
                onUpdatePlayerNote(target, newName, newNotes)
                showNoteDialogFor = null
            },
            onDismiss = { showNoteDialogFor = null }
        )
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Seçili oyuncu
            if (selectedPlayer != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${selectedPlayer.number}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = selectedPlayer.name.ifBlank { "Oyuncu #${selectedPlayer.number}" },
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 13.sp
                            )
                            if (selectedPlayer.position != null) {
                                Text(
                                    text = selectedPlayer.position.shortName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                            if (onUpdatePlayerNote != null) {
                                IconButton(
                                    onClick = { showNoteDialogFor = selectedPlayer },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(
                                        Icons.Default.EditNote,
                                        contentDescription = "Oyuncu Notu Ekle/Düzenle",
                                        tint = if (!selectedPlayer.notes.isNullOrBlank())
                                            MaterialTheme.colorScheme.primary
                                        else
                                            MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.width(2.dp))
                            }
                            IconButton(
                                onClick = onClearSelection,
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Temizle",
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        if (!selectedPlayer.notes.isNullOrBlank()) {
                            Text(
                                text = "📝 ${selectedPlayer.notes}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text(
                        text = "👆 Sahadan oyuncu seçin",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            // Top durumu göstergesi
            val ballStateText = when (ballState) {
                BallState.HOME_SERVE -> "🏐 Servis Bizde"
                BallState.AWAY_SERVE -> "⏳ Rakip Servisi"
                BallState.HOME_RECEIVING, BallState.IN_PLAY_HOME -> "🔥 Top Bizde"
                BallState.AWAY_RECEIVING, BallState.IN_PLAY_AWAY -> "🛡️ Top Rakipte"
            }
            Text(
                text = ballStateText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(Modifier.height(2.dp))

            // Aksiyon butonları - kaydırmasız grid: 6 oyuncu aksiyonu (GENERAL_POINT alt bardaki ± butonundadır).
            // Çift takımda 3×2 (2 satır), tek takımda 2×3 (3 satır) olarak mevcut yüksekliği eşit paylaşır.
            val playerActionTypes = remember {
                ActionType.entries.filter { it != ActionType.GENERAL_POINT }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                playerActionTypes.chunked(columns).forEach { rowItems ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowItems.forEach { actionType ->
                            val enabled = selectedPlayer != null && isActionEnabled(actionType)
                            ActionButton(
                                actionType = actionType,
                                enabled = enabled,
                                onClick = { onActionClick(actionType) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        // Son satır eksikse hizayı korumak için boşluk
                        repeat(columns - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ActionButton(
    actionType: ActionType,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = actionType.emoji,
                fontSize = 14.sp
            )
            Text(
                text = actionType.displayName,
                fontSize = 9.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BottomControls(
    lastAction: Action?,
    liberos: List<Player>,
    courtPositions: Map<CourtPosition, Player>,
    liberoOnCourt: Boolean,
    liberoReplacedPlayer: Player?,
    isPositionEditMode: Boolean,
    onRotateClick: () -> Unit,
    onSwapServeClick: () -> Unit,
    onUndoClick: () -> Unit,
    onSubClick: () -> Unit,
    onLiberoClick: () -> Unit,
    onSwitchToLibero: (Player) -> Unit,
    onRemoveLibero: () -> Unit,
    onRallyLogClick: () -> Unit,
    onGeneralPointClick: () -> Unit,
    onAddPlayerClick: () -> Unit,
    onRosterEditClick: () -> Unit,
    onTogglePositionEditClick: () -> Unit
) {
    var showMoreMenu by remember { mutableStateOf(false) }
    var showLiberoMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Son aksiyon
        Card(
            modifier = Modifier.weight(1f),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Text(
                text = if (lastAction != null) {
                    "Son: ${lastAction.actionType.emoji} ${lastAction.result.displayName}"
                } else {
                    "Henüz aksiyon yok"
                },
                modifier = Modifier.padding(8.dp),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Genel Sayı (±) butonu
        FilledTonalIconButton(
            onClick = onGeneralPointClick,
            modifier = Modifier.size(36.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer
            )
        ) {
            Text("±", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        // Servis El Değiştir (🏐↔)
        FilledTonalIconButton(
            onClick = onSwapServeClick,
            modifier = Modifier.size(36.dp)
        ) {
            Text("🏐↔", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        // Libero butonu (2+ libero varsa seçim menüsü açar, tek libero varsa direkt değiştirir)
        Box {
            FilledTonalIconButton(
                onClick = {
                    if (liberos.size >= 2) {
                        showLiberoMenu = true
                    } else {
                        onLiberoClick()
                    }
                },
                modifier = Modifier.size(36.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = if (liberoOnCourt) Color(0xFFFFD700)
                    else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text("L", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }

            DropdownMenu(
                expanded = showLiberoMenu,
                onDismissRequest = { showLiberoMenu = false }
            ) {
                val onCourtIds = courtPositions.values.map { it.id }.toSet()
                liberos.forEach { lib ->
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
                            onSwitchToLibero(lib)
                        }
                    )
                }
                if (liberoOnCourt) {
                    HorizontalDivider()
                    val repTag = liberoReplacedPlayer?.let { " (#${it.number} dönsün)" } ?: ""
                    DropdownMenuItem(
                        text = {
                            Text(
                                "⬅️ Liberoyu Sahadan Çıkar$repTag",
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            showLiberoMenu = false
                            onRemoveLibero()
                        }
                    )
                }
            }
        }

        // Rotasyon
        FilledTonalIconButton(onClick = onRotateClick, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Refresh, contentDescription = "Rotasyon", modifier = Modifier.size(18.dp))
        }

        // Oyuncu değişikliği (saha ↔ yedek)
        FilledTonalIconButton(onClick = onSubClick, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.SwapHoriz, contentDescription = "Değişiklik", modifier = Modifier.size(18.dp))
        }

        // Geri Al
        FilledTonalIconButton(
            onClick = onUndoClick,
            enabled = lastAction != null,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(Icons.Default.Undo, contentDescription = "Geri Al", modifier = Modifier.size(18.dp))
        }

        // Daha Fazla (⋯) menüsü: Kadro & Roller, Oyuncu Ekle, Saha İçi Yer Değiştir, Aksiyon Listesi
        Box {
            FilledTonalIconButton(
                onClick = { showMoreMenu = true },
                modifier = Modifier.size(36.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = if (isPositionEditMode) Color(0xFFFFD54F)
                    else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Icon(Icons.Default.MoreHoriz, contentDescription = "Diğer İşlemler", modifier = Modifier.size(18.dp))
            }

            DropdownMenu(
                expanded = showMoreMenu,
                onDismissRequest = { showMoreMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text("➕ Oyuncu Ekle") },
                    onClick = {
                        showMoreMenu = false
                        onAddPlayerClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text("👥 Kadro, Roller ve Notlar") },
                    onClick = {
                        showMoreMenu = false
                        onRosterEditClick()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            if (isPositionEditMode) "✅ Saha İçi Yer Değiştirmeyi Kapat"
                            else "⇄ Saha İçi Yer Değiştir"
                        )
                    },
                    onClick = {
                        showMoreMenu = false
                        onTogglePositionEditClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text("📋 Aksiyon Listesi (Rally Log)") },
                    onClick = {
                        showMoreMenu = false
                        onRallyLogClick()
                    }
                )
            }
        }
    }
}

@Composable
internal fun ActionResultDialog(
    actionType: ActionType,
    playerName: String,
    onResultSelected: (ActionResult) -> Unit,
    onDismiss: () -> Unit
) {
    val results = actionType.getAvailableResults()
    // Yatay ekranda hepsi kaydırmadan görünsün: her zaman 3 sütun (≤6 sonuç = en fazla 2 satır)
    val columns = 3

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .widthIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Başlık + İptal tek satırda (dikey alan kazanmak için)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${actionType.emoji} ${actionType.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (playerName.isNotBlank()) {
                        Text(
                            text = "  •  $playerName",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text("İptal")
                    }
                }

                results.chunked(columns).forEach { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { result ->
                            DataVolleyResultChip(
                                result = result,
                                onClick = { onResultSelected(result) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DataVolleyResultChip(
    result: ActionResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Renge göre arka plan — DataVolley sembolüne göre
    val (bgColor, textColor) = when (result.dataVolleySymbol) {
        "#" -> Color(0xFF1B5E20) to Color.White            // Mükemmel — koyu yeşil
        "+" -> Color(0xFF2E7D32) to Color.White            // Pozitif — yeşil
        "!" -> Color(0xFFF57F17) to Color.White            // Nötr — amber
        "-" -> Color(0xFFE65100) to Color.White            // Negatif — turuncu
        "/" -> Color(0xFFC62828) to Color.White            // Overpass — kırmızı
        "=" -> Color(0xFF4E342E) to Color.White            // Hata — koyu kahve
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Sembol — büyük ve belirgin
            Text(
                text = result.dataVolleySymbol,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textColor
            )
            Spacer(Modifier.height(2.dp))
            // Açıklama
            Text(
                text = result.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.9f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                fontSize = 9.sp
            )
            // Puan etkisi
            if (result.pointValue != 0) {
                Text(
                    text = if (result.pointValue > 0) "🏆 Sayı" else "❌ Kayıp",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SubstitutionDialog(
    courtPositions: Map<CourtPosition, Player>,
    benchPlayers: List<Player>,
    onSubstitute: (Player, Player, Boolean) -> Unit,
    onDismiss: () -> Unit,
    onAddPlayerClick: (() -> Unit)? = null
) {
    var selectedOut by remember { mutableStateOf<Player?>(null) }
    var selectedIn by remember { mutableStateOf<Player?>(null) }
    var showPositionChangeConfirm by remember { mutableStateOf(false) }

    val frontRowOrder = listOf(CourtPosition.POSITION_4, CourtPosition.POSITION_3, CourtPosition.POSITION_2)
    val backRowOrder = listOf(CourtPosition.POSITION_5, CourtPosition.POSITION_6, CourtPosition.POSITION_1)

    if (showPositionChangeConfirm && selectedOut != null && selectedIn != null) {
        val outP = selectedOut!!
        val inP = selectedIn!!
        val outRole = outP.position?.displayName ?: "Belirtilmemiş"
        val inRole = inP.position?.displayName ?: "Belirtilmemiş"
        Dialog(
            onDismissRequest = { showPositionChangeConfirm = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(0.74f)
                    .widthIn(max = 580.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Pozisyon Değişikliği",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "#${inP.number} ($inRole), #${outP.number} ($outRole) yerine oyuna girecek.\n\n" +
                            "Giren oyuncunun pozisyonunu '$outRole' olarak güncellemek mi istersiniz, yoksa mevcut pozisyonunu ($inRole) koruyarak mı devam edelim?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showPositionChangeConfirm = false }) {
                            Text("İptal")
                        }
                        Spacer(Modifier.weight(1f))
                        FilledTonalButton(
                            onClick = {
                                showPositionChangeConfirm = false
                                onSubstitute(outP, inP, false)
                            }
                        ) {
                            Text("Pozisyonu Koru", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                showPositionChangeConfirm = false
                                onSubstitute(outP, inP, true)
                            }
                        ) {
                            Text("Pozisyonu Değiştir", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.80f)
                .widthIn(max = 640.dp)
                .fillMaxHeight(0.86f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Üst Başlık + Butonlar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Oyuncu Değişikliği",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (onAddPlayerClick != null) {
                        FilledTonalButton(
                            onClick = onAddPlayerClick,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Yeni Oyuncu", fontSize = 12.sp)
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    TextButton(onClick = onDismiss) {
                        Text("İptal")
                    }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        onClick = {
                            val outP = selectedOut
                            val inP = selectedIn
                            if (outP != null && inP != null) {
                                if (outP.position != null && inP.position != outP.position) {
                                    showPositionChangeConfirm = true
                                } else {
                                    onSubstitute(outP, inP, false)
                                }
                            }
                        },
                        enabled = selectedOut != null && selectedIn != null
                    ) {
                        Text("Değiştir")
                    }
                }

                HorizontalDivider()

                // İki sütunlu yatay düzen: Sol = Çıkacak (Sahadaki), Sağ = Girecek (Yedek)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.05f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Çıkacak oyuncu (Sahadaki • Üst: 4-3-2 | Alt: 5-6-1):",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        // File çizgisi
                        HorizontalDivider(
                            thickness = 2.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        )
                        // Üst Sıra (Ön: 4 - 3 - 2) ve Alt Sıra (Arka: 5 - 6 - 1)
                        listOf(frontRowOrder, backRowOrder).forEach { rowPositions ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowPositions.forEach { pos ->
                                    val player = courtPositions[pos]
                                    val isLibero = player?.position == PlayerPosition.LIBERO
                                    val isSelected = player != null && selectedOut?.id == player.id
                                    val enabled = player != null && !isLibero
                                    val posShort = player?.position?.shortName?.let { " ($it)" } ?: ""
                                    val posAccent = player?.position.courtTileAccent(MaterialTheme.colorScheme.onSurfaceVariant)
                                    val bgColor = when {
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                                        player == null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        else -> player.position.courtTileBackground(MaterialTheme.colorScheme.surfaceVariant)
                                    }
                                    Surface(
                                        onClick = { if (enabled) selectedOut = player },
                                        enabled = enabled,
                                        shape = RoundedCornerShape(10.dp),
                                        color = bgColor,
                                        modifier = Modifier
                                            .weight(1f)
                                            .then(
                                                if (isSelected) Modifier.border(
                                                    2.dp,
                                                    MaterialTheme.colorScheme.primary,
                                                    RoundedCornerShape(10.dp)
                                                ) else Modifier
                                            )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = if (player != null) "#${player.number}$posShort" else "Boş",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                color = when {
                                                    player == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                    !isSelected && player.position != null -> Color(0xFF1F1F1F)
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            if (!player?.name.isNullOrBlank()) {
                                                Text(
                                                    text = player!!.name,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = if (!isSelected && player.position != null) Color(0xFF1F1F1F) else LocalContentColor.current
                                                )
                                            }
                                            Text(
                                                text = "Poz ${pos.number}",
                                                fontSize = 9.sp,
                                                color = if (!isSelected && player?.position != null) posAccent
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    VerticalDivider()

                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Girecek oyuncu (Yedek):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        if (benchPlayers.isEmpty()) {
                            Text(
                                "Yedek oyuncu yok. Üstten '+ Yeni Oyuncu' ekleyebilirsiniz.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                benchPlayers.forEach { player ->
                                    val isLibero = player.position == PlayerPosition.LIBERO
                                    val labelText = buildString {
                                        append("#${player.number}")
                                        if (player.name.isNotBlank()) append(" ${player.name}")
                                        if (player.position != null) append(" (${player.position.shortName})")
                                    }
                                    FilterChip(
                                        selected = selectedIn == player,
                                        enabled = !isLibero,
                                        onClick = { if (!isLibero) selectedIn = player },
                                        colors = if (isLibero) FilterChipDefaults.filterChipColors(
                                            disabledContainerColor = Color(0xFFFFD700).copy(alpha = 0.85f),
                                            disabledLabelColor = Color(0xFF1F1F1F)
                                        ) else FilterChipDefaults.filterChipColors(),
                                        label = { Text(labelText, fontSize = 12.sp, maxLines = 1, softWrap = false) }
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

@Composable
internal fun RallyLogDialog(
    currentSet: Int,
    homeScore: Int,
    awayScore: Int,
    homeName: String,
    awayName: String,
    rallies: List<MatchViewModel.Rally>,
    players: Map<String, Player>,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 600.dp)
                .fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Set $currentSet Aksiyonları",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$homeName $homeScore - $awayScore $awayName",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Kapat")
                    }
                }

                HorizontalDivider()

                if (rallies.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Henüz aksiyon yok",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        reverseLayout = true
                    ) {
                        items(rallies) { rally ->
                            RallyCard(
                                rally = rally,
                                players = players
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RallyCard(
    rally: MatchViewModel.Rally,
    players: Map<String, Player>
) {
    val bgColor = when (rally.weScored) {
        true -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        false -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
        null -> MaterialTheme.colorScheme.surfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = bgColor),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Rally başlığı
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rally #${rally.number}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${rally.startScore.first}-${rally.startScore.second}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        Icons.Default.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${rally.endScore.first}-${rally.endScore.second}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = when (rally.weScored) {
                            true -> MaterialTheme.colorScheme.primary
                            false -> MaterialTheme.colorScheme.error
                            null -> MaterialTheme.colorScheme.onSurface
                        }
                    )

                    if (rally.weScored != null) {
                        Text(
                            text = if (rally.weScored) " ✓" else " ✗",
                            fontWeight = FontWeight.Bold,
                            color = if (rally.weScored) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (rally.actions.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                // Aksiyonlar
                rally.actions.forEach { action ->
                    val player = players[action.playerId]
                    ActionLogItem(action = action, player = player)
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun ActionLogItem(
    action: Action,
    player: Player?
) {
    val resultColor = when {
        action.result.pointValue > 0 -> MaterialTheme.colorScheme.primary
        action.result.pointValue < 0 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val isTeamAction = action.playerId == "TEAM"

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Oyuncu veya Takım
        Text(
            text = if (isTeamAction) "⚑" else "#${player?.number ?: "?"}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(32.dp)
        )

        // Aksiyon tipi
        Text(
            text = action.actionType.emoji,
            fontSize = 14.sp
        )

        Spacer(Modifier.width(4.dp))

        // Aksiyon adı
        Text(
            text = if (isTeamAction) "Genel" else action.actionType.displayName,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )

        // Sonuç
        Text(
            text = action.result.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = resultColor,
            fontWeight = if (action.result.pointValue != 0) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StartingLineupDialog(
    players: List<Player>,
    homeServing: Boolean,
    onConfirm: (Map<CourtPosition, Player>, Player?) -> Unit,
    onDismiss: () -> Unit,
    teamName: String = "Takım",
    onBulkAddNumbers: ((String) -> Unit)? = null
) {
    val setters = players.filter { it.position == PlayerPosition.SETTER }
    val opposites = players.filter { it.position == PlayerPosition.OPPOSITE }
    val outsideHitters = players.filter { it.position == PlayerPosition.OUTSIDE_HITTER }
    val middleBlockers = players.filter { it.position == PlayerPosition.MIDDLE_BLOCKER }
    val liberos = players.filter { it.position == PlayerPosition.LIBERO }
    val unassigned = players.filter { it.position == null }

    var selectedPositions by remember { mutableStateOf<Map<CourtPosition, Player>>(emptyMap()) }
    var selectedLibero by remember { mutableStateOf<Player?>(null) }
    var quickNumbersText by remember { mutableStateOf("") }

    val suggestedLineup = remember(players, homeServing) {
        buildSuggestedLineup(setters, opposites, outsideHitters, middleBlockers, unassigned, homeServing)
    }

    LaunchedEffect(suggestedLineup) {
        selectedPositions = suggestedLineup
        selectedLibero = liberos.firstOrNull()
    }

    // Çapraz değiştirme fonksiyonu
    fun swapDiagonals(pos1: CourtPosition, pos2: CourtPosition) {
        val player1 = selectedPositions[pos1]
        val player2 = selectedPositions[pos2]
        if (player1 != null && player2 != null) {
            selectedPositions = selectedPositions + (pos1 to player2) + (pos2 to player1)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .fillMaxHeight(0.90f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                // Üst Başlık + Başla / İptal butonları (her zaman sabit ve görünür)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$teamName • Başlangıç Dizilişi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (homeServing) "5-1 Sistemi • Servis Bizde (P→1)"
                            else "5-1 Sistemi • Servis Rakipte (P→2)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("İptal")
                    }
                    Spacer(Modifier.width(4.dp))
                    FilledTonalButton(
                        onClick = { onConfirm(emptyMap(), selectedLibero) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("⚡ Boş Başla (Sahada Diz)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { onConfirm(selectedPositions, selectedLibero) }
                    ) {
                        Text("Başla (${selectedPositions.size}/6)")
                    }
                }

                Spacer(Modifier.height(6.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                // İki sütunlu yatay içerik (Sol: Saha Önizleme + Hızlı Numara + Libero | Sağ: 6 Pozisyon Seçici)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Sol Sütun
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniCourtPreview(selectedPositions)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (homeServing) {
                                        swapDiagonals(CourtPosition.POSITION_2, CourtPosition.POSITION_5)
                                    } else {
                                        swapDiagonals(CourtPosition.POSITION_3, CourtPosition.POSITION_6)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("KS ↔ KS", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (homeServing) {
                                        swapDiagonals(CourtPosition.POSITION_3, CourtPosition.POSITION_6)
                                    } else {
                                        swapDiagonals(CourtPosition.POSITION_4, CourtPosition.POSITION_1)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("OO ↔ OO", fontSize = 11.sp)
                            }
                        }

                        if (onBulkAddNumbers != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = quickNumbersText,
                                    onValueChange = { quickNumbersText = it },
                                    label = { Text("⚡ Eksik No Ekle", fontSize = 11.sp) },
                                    placeholder = { Text("4 7 10...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = {
                                        onBulkAddNumbers(quickNumbersText)
                                        quickNumbersText = ""
                                    },
                                    enabled = quickNumbersText.isNotBlank()
                                ) {
                                    Text("Ekle", fontSize = 11.sp)
                                }
                            }
                        }

                        Text("Libero:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedLibero == null,
                                onClick = { selectedLibero = null },
                                label = { Text("Yok", fontSize = 11.sp) }
                            )
                            liberos.forEach { player ->
                                FilterChip(
                                    selected = selectedLibero == player,
                                    onClick = { selectedLibero = player },
                                    label = { Text("#${player.number} ${player.name}", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFFFD700)
                                    )
                                )
                            }
                        }
                    }

                    // Sağ Sütun: 6 Pozisyon Seçici
                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val positionLabels = mapOf(
                            CourtPosition.POSITION_4 to "4 (Ön Sol)",
                            CourtPosition.POSITION_3 to "3 (Ön Orta)",
                            CourtPosition.POSITION_2 to "2 (Ön Sağ)",
                            CourtPosition.POSITION_5 to "5 (Arka Sol)",
                            CourtPosition.POSITION_6 to "6 (Arka Orta)",
                            CourtPosition.POSITION_1 to "1 (Arka Sağ)"
                        )
                        val positionOrder = listOf(
                            CourtPosition.POSITION_4,
                            CourtPosition.POSITION_3,
                            CourtPosition.POSITION_2,
                            CourtPosition.POSITION_5,
                            CourtPosition.POSITION_6,
                            CourtPosition.POSITION_1
                        )
                        val nonLiberoPlayers = players.filter {
                            it != selectedLibero && it.position != PlayerPosition.LIBERO
                        }
                        positionOrder.forEach { position ->
                            val currentAtPos = selectedPositions[position]
                            val otherAssignments = selectedPositions
                                .filter { (pos, _) -> pos != position }
                                .entries
                                .associate { (pos, pl) -> pl.id to pos }
                            PositionSelector(
                                label = positionLabels[position] ?: "",
                                selectedPlayer = currentAtPos,
                                availablePlayers = nonLiberoPlayers.filter { it.id != currentAtPos?.id },
                                assignedPositions = otherAssignments,
                                onPlayerSelected = { player ->
                                    selectedPositions = if (player != null) {
                                        val previousPosOfPicked = otherAssignments[player.id]
                                        val mutable = selectedPositions.toMutableMap()
                                        if (previousPosOfPicked != null) {
                                            if (currentAtPos != null) {
                                                mutable[previousPosOfPicked] = currentAtPos
                                            } else {
                                                mutable.remove(previousPosOfPicked)
                                            }
                                        }
                                        mutable[position] = player
                                        mutable
                                    } else {
                                        selectedPositions - position
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildSuggestedLineup(
    setters: List<Player>,
    opposites: List<Player>,
    outsideHitters: List<Player>,
    middleBlockers: List<Player>,
    unassigned: List<Player>,
    homeServing: Boolean
): Map<CourtPosition, Player> {
    val lineup = mutableMapOf<CourtPosition, Player>()
    val used = mutableSetOf<Player>()

    /**
     * 5-1 Sistemi Çapraz Eşleşmeler:
     * - Pozisyon 1 ↔ 4: KS - KS (Köşe Smaçörleri)
     * - Pozisyon 2 ↔ 5: OO - OO (Orta Oyuncular)
     * - Pozisyon 3 ↔ 6: PÇ - P  (Pasör Çaprazı - Pasör)
     *
     * Servis durumuna göre pasör pozisyonu:
     * - Servis bizde: Pasör 1'de başlar
     * - Servis rakipte: Pasör 2'de başlar
     */

    val setter = setters.firstOrNull()
    val opposite = opposites.firstOrNull()
    val oh1 = outsideHitters.getOrNull(0)
    val oh2 = outsideHitters.getOrNull(1)
    val mb1 = middleBlockers.getOrNull(0)
    val mb2 = middleBlockers.getOrNull(1)

    if (homeServing) {
        // Servis bizde - Pasör 1'de
        // Diziliş: 4-KS, 3-PÇ, 2-OO, 5-OO, 6-P, 1-KS (servis atan)
        setter?.let { lineup[CourtPosition.POSITION_1] = it; used.add(it) }
        opposite?.let { lineup[CourtPosition.POSITION_4] = it; used.add(it) } // P çaprazı = 4
        oh1?.let { lineup[CourtPosition.POSITION_2] = it; used.add(it) }
        oh2?.let { lineup[CourtPosition.POSITION_5] = it; used.add(it) } // KS çaprazları
        mb1?.let { lineup[CourtPosition.POSITION_3] = it; used.add(it) }
        mb2?.let { lineup[CourtPosition.POSITION_6] = it; used.add(it) } // OO çaprazları
    } else {
        // Servis rakipte - Pasör 2'de (ön sağ)
        // Diziliş: 4-OO, 3-KS, 2-P, 5-KS, 6-OO, 1-PÇ
        setter?.let { lineup[CourtPosition.POSITION_2] = it; used.add(it) }
        opposite?.let { lineup[CourtPosition.POSITION_5] = it; used.add(it) } // P çaprazı = 5
        oh1?.let { lineup[CourtPosition.POSITION_3] = it; used.add(it) }
        oh2?.let { lineup[CourtPosition.POSITION_6] = it; used.add(it) } // KS çaprazları = 3-6
        mb1?.let { lineup[CourtPosition.POSITION_4] = it; used.add(it) }
        mb2?.let { lineup[CourtPosition.POSITION_1] = it; used.add(it) } // OO çaprazları = 4-1
    }

    // Kalan pozisyonları doldur
    val remainingPositions = CourtPosition.entries.filter { it !in lineup.keys }
    val remainingPlayers = (setters + opposites + outsideHitters + middleBlockers + unassigned)
        .filter { it !in used }

    remainingPositions.zip(remainingPlayers).forEach { (pos, player) ->
        lineup[pos] = player
    }

    return lineup
}

@Composable
private fun MiniCourtPreview(positions: Map<CourtPosition, Player>) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF2E7D32))
            .padding(8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // File
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(Color.White)
            )

            // Ön sıra
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(CourtPosition.POSITION_4, CourtPosition.POSITION_3, CourtPosition.POSITION_2)
                    .forEach { pos ->
                        MiniPlayerSlot(positions[pos])
                    }
            }

            // Arka sıra
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(CourtPosition.POSITION_5, CourtPosition.POSITION_6, CourtPosition.POSITION_1)
                    .forEach { pos ->
                        MiniPlayerSlot(positions[pos])
                    }
            }
        }
    }
}

@Composable
private fun MiniPlayerSlot(player: Player?) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .background(Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = player?.number?.toString() ?: "?",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssignEmptySlotDialog(
    position: CourtPosition,
    teamName: String,
    availablePlayers: List<Player>,
    onPlayerSelected: (Player) -> Unit,
    onQuickAddNumber: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var quickNumberInput by remember { mutableStateOf("") }
    val parsedNumber = remember(quickNumberInput) {
        quickNumberInput.trim().toIntOrNull()?.takeIf { it in 1..99 }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 580.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pozisyon ${position.number} • Oyuncu Yerleştir",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$teamName • Dokunduğunuz oyuncu bu pozisyona yerleşir ve seçilir",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("İptal")
                    }
                }

                HorizontalDivider()

                if (availablePlayers.isEmpty()) {
                    Text(
                        text = "Yedekte bekleyen oyuncu yok. Aşağıdan yeni forma numarası yazıp doğrudan bu pozisyona yerleştirebilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Kadrodaki Boşta Oyuncular:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        availablePlayers.forEach { player ->
                            val nm = player.name.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                            val role = player.position?.shortName?.let { " [$it]" } ?: ""
                            FilledTonalButton(
                                onClick = { onPlayerSelected(player) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "#${player.number}$nm$role",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quickNumberInput,
                        onValueChange = { quickNumberInput = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("⚡ Yeni Forma No Yaz (1-99)") },
                        placeholder = { Text("Örn: 14") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (parsedNumber != null) {
                                onQuickAddNumber(parsedNumber)
                            }
                        },
                        enabled = parsedNumber != null
                    ) {
                        Text("Ekle & Koy")
                    }
                }
            }
        }
    }
}

@Composable
private fun PositionSelector(
    label: String,
    selectedPlayer: Player?,
    availablePlayers: List<Player>,
    assignedPositions: Map<String, CourtPosition> = emptyMap(),
    onPlayerSelected: (Player?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(0.4f)
        )

        Box(modifier = Modifier.weight(0.6f)) {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = selectedPlayer?.let {
                        val nm = it.name.takeIf { n -> n.isNotBlank() }?.let { n -> " $n" } ?: ""
                        "#${it.number}$nm"
                    } ?: "Seç",
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                if (selectedPlayer != null) {
                    DropdownMenuItem(
                        text = { Text("Sahadan Çıkar", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            onPlayerSelected(null)
                            expanded = false
                        }
                    )
                    HorizontalDivider()
                }

                // Yedekler üstte, sahadaki diğer pozisyondakiler altta (yer değiştirme etiketiyle)
                val benchCandidates = availablePlayers.filter { it.id !in assignedPositions }
                val courtCandidates = availablePlayers.filter { it.id in assignedPositions }

                (benchCandidates + courtCandidates).forEach { player ->
                    val assignedPos = assignedPositions[player.id]
                    val swapTag = assignedPos?.let { " ↔ Poz ${it.number}" } ?: ""
                    val namePart = player.name.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                    val rolePart = player.position?.shortName?.let { " [$it]" } ?: ""
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "#${player.number}$namePart$rolePart$swapTag",
                                fontSize = 13.sp,
                                color = if (assignedPos != null) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            onPlayerSelected(player)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun GeneralPointDialog(
    ballState: BallState,
    isReasonEnabled: (GeneralPointReason) -> Boolean,
    onReasonSelected: (GeneralPointReason, Player?) -> Unit,
    onDismiss: () -> Unit,
    courtPositions: Map<CourtPosition, Player> = emptyMap(),
    allPlayers: List<Player> = emptyList(),
    teamName: String = "Biz",
    opponentName: String = "Rakip"
) {
    var selectedTab by remember { mutableStateOf(0) }
    var isOpponentCardTab by remember { mutableStateOf(false) }
    var selectedFaultPlayer by remember { mutableStateOf<Player?>(null) }

    val opponentErrors = remember { GeneralPointReason.entries.filter { !it.isCard && it.forUs } }
    val teamErrors = remember { GeneralPointReason.entries.filter { !it.isCard && !it.forUs } }
    val orderedPlayers = remember(courtPositions, allPlayers) {
        val courtOrder = listOf(
            CourtPosition.POSITION_4,
            CourtPosition.POSITION_3,
            CourtPosition.POSITION_2,
            CourtPosition.POSITION_5,
            CourtPosition.POSITION_6,
            CourtPosition.POSITION_1
        )
        val onCourt = courtOrder.mapNotNull { courtPositions[it] }
        val onCourtIds = onCourt.map { it.id }.toSet()
        val offCourt = allPlayers.filter { it.id !in onCourtIds }.sortedBy { it.number }
        onCourt + offCourt
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "± Genel Sayı & Kartlar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onDismiss) {
                        Text("İptal")
                    }
                }

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Rakip Hatası (+1)", fontSize = 12.sp) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Bizim Hata (-1)", fontSize = 12.sp) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Kartlar 🟨🟥🟩", fontSize = 12.sp) }
                    )
                }

                if (selectedTab == 2) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !isOpponentCardTab,
                            onClick = { isOpponentCardTab = false },
                            label = { Text(teamName, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        )
                        FilterChip(
                            selected = isOpponentCardTab,
                            onClick = { isOpponentCardTab = true },
                            label = { Text(opponentName, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                val showPlayerSelector = (selectedTab == 1 || (selectedTab == 2 && !isOpponentCardTab)) && orderedPlayers.isNotEmpty()
                if (showPlayerSelector) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = selectedFaultPlayer == null,
                                onClick = { selectedFaultPlayer = null },
                                label = {
                                    Text(
                                        text = if (selectedTab == 2) "Takım / Antrenör" else "Takım (Genel)",
                                        fontSize = 11.sp
                                    )
                                }
                            )
                        }
                        items(orderedPlayers, key = { it.id }) { player ->
                            val posTag = player.position?.shortName?.let { " $it" } ?: ""
                            FilterChip(
                                selected = selectedFaultPlayer?.id == player.id,
                                onClick = { selectedFaultPlayer = player },
                                label = { Text("#${player.number}$posTag", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                val reasons = when (selectedTab) {
                    0 -> opponentErrors
                    1 -> teamErrors
                    else -> GeneralPointReason.entries.filter { it.isCard && it.forUs == isOpponentCardTab }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(reasons) { reason ->
                        val enabled = isReasonEnabled(reason)
                        val playerForReason = if (reason.supportsPlayer && showPlayerSelector) selectedFaultPlayer else null
                        GeneralPointChip(
                            reason = reason,
                            enabled = enabled,
                            attributedPlayer = playerForReason,
                            onClick = { if (enabled) onReasonSelected(reason, playerForReason) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneralPointChip(
    reason: GeneralPointReason,
    enabled: Boolean,
    attributedPlayer: Player? = null,
    onClick: () -> Unit
) {
    val bgColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        reason == GeneralPointReason.TEAM_YELLOW_CARD || reason == GeneralPointReason.OPPONENT_YELLOW_CARD -> Color(0xFFFFF8E1)
        reason == GeneralPointReason.TEAM_RED_CARD || reason == GeneralPointReason.OPPONENT_RED_CARD -> Color(0xFFFFEBEE)
        reason == GeneralPointReason.TEAM_EXPULSION_CARD || reason == GeneralPointReason.OPPONENT_EXPULSION_CARD -> Color(0xFFFBE9E7)
        reason == GeneralPointReason.TEAM_DISQUALIFICATION_CARD || reason == GeneralPointReason.OPPONENT_DISQUALIFICATION_CARD -> Color(0xFFFCE4EC)
        reason == GeneralPointReason.TEAM_GREEN_CARD || reason == GeneralPointReason.OPPONENT_GREEN_CARD -> Color(0xFFE8F5E9)
        reason.forUs -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }

    val textColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        reason.isCard -> Color(0xFF1F1F1F)
        reason.forUs -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = reason.emoji,
                fontSize = 20.sp,
                modifier = Modifier.alpha(if (enabled) 1f else 0.5f)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = reason.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                fontSize = 10.sp
            )
            if (attributedPlayer != null) {
                Text(
                    text = "→ #${attributedPlayer.number}",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor.copy(alpha = 0.8f)
                )
            }
        }
    }
}
