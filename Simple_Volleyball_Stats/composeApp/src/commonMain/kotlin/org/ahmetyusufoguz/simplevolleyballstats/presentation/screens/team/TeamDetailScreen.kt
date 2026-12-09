package org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.team

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsVolleyball
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.Match
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.MatchStatus
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.Player
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.PlayerPosition
import org.ahmetyusufoguz.simplevolleyballstats.domain.usecase.team.JerseyNumberParser
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.MatchRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.PlayerRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.TeamRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.service.MatchReport
import org.ahmetyusufoguz.simplevolleyballstats.domain.service.MatchReportGenerator
import org.ahmetyusufoguz.simplevolleyballstats.domain.service.ShareManager
import org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.report.PdfExportOptionsDialog
import org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.report.PlayerScoutingTab
import org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.report.TeamAndMatchOverviewTab
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamDetailScreen(
    teamId: String,
    onBackClick: () -> Unit,
    onAddPlayerClick: () -> Unit,
    onStartMatchClick: () -> Unit,
    onContinueMatchClick: (Match) -> Unit,
    onMatchReportClick: (String) -> Unit = {}
) {
    val teamRepository: TeamRepository = koinInject()
    val playerRepository: PlayerRepository = koinInject()
    val matchRepository: MatchRepository = koinInject()
    val reportGenerator: MatchReportGenerator = koinInject()
    val shareManager: ShareManager = koinInject()

    val viewModel = remember(teamId) {
        TeamDetailViewModel(teamId, teamRepository, playerRepository, matchRepository, reportGenerator)
    }

    val state by viewModel.state.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showQuickNumbersDialog by remember { mutableStateOf(false) }
    var startMatchAfterQuickAdd by remember { mutableStateOf(false) }
    var matchPendingDelete by remember { mutableStateOf<Match?>(null) }
    var playerPendingDelete by remember { mutableStateOf<Player?>(null) }
    var showCumulativePdfOptions by remember { mutableStateOf(false) }

    if (showCumulativePdfOptions && state.cumulativeReport != null) {
        PdfExportOptionsDialog(
            title = "Genel PDF Rapor Seçenekleri",
            isDualTeam = false,
            homeTeamName = state.team?.name ?: "Takım",
            availableMatches = state.cumulativeReport!!.matchSummaries,
            onConfirm = { options, selectedMatchIds ->
                showCumulativePdfOptions = false
                val filtered = viewModel.buildFilteredCumulativeReport(selectedMatchIds)
                    ?: state.cumulativeReport!!
                shareManager.shareReportAsPdf(filtered, options)
            },
            onDismiss = { showCumulativePdfOptions = false }
        )
    }

    // Maç silme onay penceresi
    val mDel = matchPendingDelete
    if (mDel != null) {
        val statusLabel = if (mDel.status == MatchStatus.FINISHED) "tamamlanmış" else "devam eden"
        AlertDialog(
            onDismissRequest = { matchPendingDelete = null },
            title = { Text("Maçı Sil", fontWeight = FontWeight.Bold) },
            text = {
                Text("'${mDel.homeTeamName} vs ${mDel.awayTeamName}' ($statusLabel) maçı ve tüm aksiyon kayıtları kalıcı olarak silinecek. Emin misiniz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteMatch(mDel.id)
                        matchPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { matchPendingDelete = null }) {
                    Text("İptal")
                }
            }
        )
    }

    // Oyuncu silme onay penceresi
    val pDel = playerPendingDelete
    if (pDel != null) {
        AlertDialog(
            onDismissRequest = { playerPendingDelete = null },
            title = { Text("Oyuncuyu Sil", fontWeight = FontWeight.Bold) },
            text = {
                val pLabel = if (pDel.name.isNotBlank()) "#${pDel.number} ${pDel.name}" else "#${pDel.number}"
                Text("$pLabel takımdan kalıcı olarak silinecek. Emin misiniz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePlayer(pDel.id)
                        playerPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { playerPendingDelete = null }) {
                    Text("İptal")
                }
            }
        )
    }

    if (showQuickNumbersDialog) {
        var numbersText by remember { mutableStateOf("") }
        val existingNums = remember(state.players) { state.players.map { it.number }.toSet() }
        val parsedNew = remember(numbersText, existingNums) {
            JerseyNumberParser.parse(numbersText).filter { it !in existingNums }
        }
        val totalAfter = state.players.size + parsedNew.size
        val canConfirm = if (startMatchAfterQuickAdd) totalAfter >= 6 else parsedNew.isNotEmpty()

        Dialog(
            onDismissRequest = {
                showQuickNumbersDialog = false
                startMatchAfterQuickAdd = false
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .widthIn(max = 560.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (startMatchAfterQuickAdd) "⚡ Hızlı Kadro Tamamla ve Başlat"
                        else "⚡ Numaralarla Toplu Oyuncu Ekle",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Eklenecek oyuncuların forma numaralarını boşluk veya virgülle ayırarak yazın:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = numbersText,
                        onValueChange = { numbersText = it },
                        label = { Text("Forma Numaraları") },
                        placeholder = { Text("Örn: 4 7 10 12 15 18") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (parsedNew.isEmpty())
                            "Mevcut: ${state.players.size} oyuncu"
                        else
                            "Eklenecek (${parsedNew.size}): ${parsedNew.joinToString(", ") { "#$it" }} • Toplam: $totalAfter oyuncu",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (canConfirm) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                showQuickNumbersDialog = false
                                startMatchAfterQuickAdd = false
                            }
                        ) {
                            Text("İptal")
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val shouldStart = startMatchAfterQuickAdd
                                showQuickNumbersDialog = false
                                startMatchAfterQuickAdd = false
                                viewModel.bulkAddPlayersByNumbers(numbersText) {
                                    if (shouldStart) onStartMatchClick()
                                }
                            },
                            enabled = canConfirm
                        ) {
                            Text(if (startMatchAfterQuickAdd) "Ekle ve Maçı Başlat" else "Oyuncuları Ekle")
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
                    Column {
                        Text(
                            text = state.team?.name ?: "Takım",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${state.players.size} oyuncu • ${state.matches.size} maç",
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
                    if (selectedTab == 2 && state.cumulativeReport != null) {
                        FilledTonalButton(
                            onClick = { showCumulativePdfOptions = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF Paylaş", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Genel PDF Paylaş", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(
                        onClick = {
                            startMatchAfterQuickAdd = false
                            showQuickNumbersDialog = true
                        }
                    ) {
                        Text("⚡ Toplu No Ekle", fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onAddPlayerClick) {
                        Icon(Icons.Default.Add, contentDescription = "Oyuncu Ekle")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (state.players.size >= 6) {
                        onStartMatchClick()
                    } else {
                        startMatchAfterQuickAdd = true
                        showQuickNumbersDialog = true
                    }
                },
                icon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                text = {
                    Text(
                        if (state.players.size >= 6) "Maç Başlat"
                        else "⚡ Hızlı Kadro (${state.players.size}/6) & Başlat"
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Tab seçimi
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Oyuncular (${state.players.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Maçlar (${state.matches.size})") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("📈 Genel İstatistik (${state.teamActions.size})") }
                )
            }

            // İçerik
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                selectedTab == 0 -> {
                    // Oyuncular
                    if (state.players.isEmpty()) {
                        EmptyPlayersState(
                            modifier = Modifier
                                .fillMaxSize()
                                .wrapContentSize(Alignment.Center),
                            onAddClick = onAddPlayerClick
                        )
                    } else {
                        PlayersList(
                            players = state.players,
                            onDeleteClick = { playerId ->
                                playerPendingDelete = state.players.find { it.id == playerId }
                            },
                            onPositionChange = { player, pos -> viewModel.updatePlayerPosition(player, pos) },
                            onUpdateDetails = { player, name, pos, notes ->
                                viewModel.updatePlayerDetails(player, name, pos, notes)
                            }
                        )
                    }
                }

                selectedTab == 1 -> {
                    // Maçlar
                    if (state.matches.isEmpty()) {
                        EmptyMatchesState(
                            modifier = Modifier
                                .fillMaxSize()
                                .wrapContentSize(Alignment.Center)
                        )
                    } else {
                        MatchesList(
                            matches = state.matches,
                            onMatchClick = { match ->
                                if (match.status == MatchStatus.FINISHED) {
                                    onMatchReportClick(match.id)
                                } else {
                                    onContinueMatchClick(match)
                                }
                            },
                            onReportClick = { matchId -> onMatchReportClick(matchId) },
                            onDeleteClick = { matchId ->
                                matchPendingDelete = state.matches.find { it.id == matchId }
                            }
                        )
                    }
                }

                selectedTab == 2 -> {
                    CumulativeTeamStatsTab(
                        report = state.cumulativeReport
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPlayersState(
    modifier: Modifier = Modifier,
    onAddClick: () -> Unit
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "👥",
            style = MaterialTheme.typography.displayLarge
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Henüz Oyuncu Yok",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Maç başlatmak için en az\n6 oyuncu eklemelisiniz",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(24.dp))

        Button(onClick = onAddClick) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Oyuncu Ekle")
        }
    }
}

@Composable
private fun EmptyMatchesState(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "🏐",
            style = MaterialTheme.typography.displayLarge
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Henüz Maç Yok",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Oynanan maçlar burada\ngörünecek",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PlayersList(
    players: List<Player>,
    onDeleteClick: (String) -> Unit,
    onPositionChange: (Player, PlayerPosition?) -> Unit,
    onUpdateDetails: (Player, String, PlayerPosition?, String?) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(players, key = { it.id }) { player ->
            PlayerCard(
                player = player,
                onDeleteClick = { onDeleteClick(player.id) },
                onPositionChange = { pos -> onPositionChange(player, pos) },
                onUpdateDetails = { name, pos, notes -> onUpdateDetails(player, name, pos, notes) }
            )
        }
    }
}

@Composable
private fun CumulativeTeamStatsTab(
    report: MatchReport?
) {
    if (report == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    var subTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf(
        "👤 Oyuncu Analizi (Tüm Maçlar)",
        "📊 Takım Özeti"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        SecondaryTabRow(selectedTabIndex = subTab) {
            subTabs.forEachIndexed { idx, title ->
                Tab(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    text = { Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
            }
        }

        when (subTab) {
            0 -> PlayerScoutingTab(
                teamName = report.homeTeamName,
                playerStats = report.playerStats
            )
            1 -> TeamAndMatchOverviewTab(
                report = report,
                teamName = report.homeTeamName,
                teamStats = report.teamStats
            )
        }
    }
}

@Composable
private fun MatchesList(
    matches: List<Match>,
    onMatchClick: (Match) -> Unit,
    onReportClick: (String) -> Unit,
    onDeleteClick: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(matches, key = { it.id }) { match ->
            MatchCard(
                match = match,
                onClick = { onMatchClick(match) },
                onReportClick = { onReportClick(match.id) },
                onDeleteClick = { onDeleteClick(match.id) }
            )
        }
    }
}

@Composable
private fun MatchCard(
    match: Match,
    onClick: () -> Unit,
    onReportClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val statusColor = when (match.status) {
        MatchStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primary
        MatchStatus.PAUSED -> MaterialTheme.colorScheme.tertiary
        MatchStatus.FINISHED -> MaterialTheme.colorScheme.secondary
        MatchStatus.NOT_STARTED -> MaterialTheme.colorScheme.outline
    }

    val statusText = when (match.status) {
        MatchStatus.IN_PROGRESS -> "Devam Ediyor"
        MatchStatus.PAUSED -> "Duraklatıldı"
        MatchStatus.FINISHED -> "Tamamlandı"
        MatchStatus.NOT_STARTED -> "Başlamadı"
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Üst: Takımlar ve skor
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Sol: Voleybol ikonu
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.SportsVolleyball,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Spacer(Modifier.width(12.dp))

                // Orta: Takım isimleri ve skor
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${match.homeTeamName} vs ${match.awayTeamName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Set skoru
                        Text(
                            text = "Set: ${match.homeSetsWon}-${match.awaySetsWon}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.width(12.dp))

                        // Mevcut set skoru
                        Text(
                            text = "(${match.homeScore}-${match.awayScore})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Sağ: Sil butonu
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Sil",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Alt: Durum ve tarih
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Durum chip
                    Surface(
                        color = statusColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = statusText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Rapor veya maça devam et göstergesi
                    if (match.status == MatchStatus.FINISHED) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "📊 Rapor Görüntüle",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "▶️ Maça Devam Et",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            onClick = onReportClick,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "📊 Anlık Rapor",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Tarih
                Text(
                    text = formatDate(match.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatDate(timestamp: Long): String {
    // Çok basit: sadece "X gün önce" formatı
    val now = org.ahmetyusufoguz.simplevolleyballstats.utils.currentTimeMillis()
    val diffMs = now - timestamp
    val diffMinutes = diffMs / 60000
    val diffHours = diffMs / 3600000
    val diffDays = diffMs / 86400000

    return when {
        diffMinutes < 1 -> "Az önce"
        diffMinutes < 60 -> "$diffMinutes dk önce"
        diffHours < 24 -> "$diffHours saat önce"
        diffDays < 7 -> "$diffDays gün önce"
        else -> "${diffDays / 7} hafta önce"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerCard(
    player: Player,
    onDeleteClick: () -> Unit,
    onPositionChange: (PlayerPosition?) -> Unit,
    onUpdateDetails: (String, PlayerPosition?, String?) -> Unit
) {
    var showRolePicker by remember { mutableStateOf(false) }
    var showEditNotesDialog by remember { mutableStateOf(false) }

    if (showEditNotesDialog) {
        var nameInput by remember(player) { mutableStateOf(player.name) }
        var notesInput by remember(player) { mutableStateOf(player.notes ?: "") }
        var posInput by remember(player) { mutableStateOf(player.position) }

        Dialog(
            onDismissRequest = { showEditNotesDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .widthIn(max = 620.dp)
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
                        Text(
                            text = "#${player.number} Oyuncu Bilgisi ve Notu",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showEditNotesDialog = false }) {
                            Text("İptal")
                        }
                        Spacer(Modifier.width(4.dp))
                        Button(onClick = {
                            onUpdateDetails(nameInput, posInput, notesInput)
                            showEditNotesDialog = false
                        }) {
                            Text("Kaydet")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Oyuncu Adı (Opsiyonel)") },
                            singleLine = true,
                            modifier = Modifier.weight(0.45f)
                        )
                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { notesInput = it },
                            label = { Text("Oyuncu Notu (Raporlarda görünür)") },
                            placeholder = { Text("Örn: Kısa serviste zayıf...") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.weight(0.55f)
                        )
                    }

                    Text(
                        text = "Rol / Pozisyon:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = posInput == null,
                            onClick = { posInput = null },
                            label = { Text("? Bilinmiyor", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
                        )
                        PlayerPosition.entries.forEach { pos ->
                            FilterChip(
                                selected = posInput == pos,
                                onClick = { posInput = if (posInput == pos) null else pos },
                                label = {
                                    Text(
                                        text = "${pos.shortName} - ${pos.displayName}",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRolePicker) {
        Dialog(
            onDismissRequest = { showRolePicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .widthIn(max = 560.dp)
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
                        Text(
                            text = "#${player.number} ${player.name.ifBlank { "Oyuncu" }} • Rol Seç",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showRolePicker = false }) {
                            Text("Kapat")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = player.position == null,
                            onClick = {
                                onPositionChange(null)
                                showRolePicker = false
                            },
                            label = { Text("Bilinmiyor", maxLines = 1, softWrap = false) }
                        )
                        PlayerPosition.entries.forEach { pos ->
                            FilterChip(
                                selected = player.position == pos,
                                onClick = {
                                    onPositionChange(pos)
                                    showRolePicker = false
                                },
                                label = { Text("${pos.shortName} - ${pos.displayName}", maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
            }
        }
    }

    Card(
        onClick = { showEditNotesDialog = true },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${player.number}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = player.name.ifBlank { "#${player.number}" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(2.dp))
                Text(
                    text = player.position?.displayName ?: "Pozisyon belirtilmemiş",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!player.notes.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "📝 ${player.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            IconButton(onClick = { showEditNotesDialog = true }) {
                Icon(
                    Icons.Default.EditNote,
                    contentDescription = "Not ve Bilgi Düzenle",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Surface(
                onClick = { showRolePicker = true },
                color = if (player.position != null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = player.position?.shortName ?: "Rol Seç",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (player.position != null) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.width(8.dp))

            IconButton(onClick = onDeleteClick) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Sil",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}