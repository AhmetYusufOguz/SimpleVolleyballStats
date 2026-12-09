package org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.Match
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.Team
import org.ahmetyusufoguz.simplevolleyballstats.domain.usecase.team.JerseyNumberParser
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject
import simplevolleyballstats.composeapp.generated.resources.Res
import simplevolleyballstats.composeapp.generated.resources.svs_icon

/**
 * Ana Ekran — İki ana buton:
 * 1. 🏐 Maç Başlat → Tekli/Çiftli mod seçimi → Takım seçimi → Maç
 * 2. 📋 Takımlar → Takım listesi sayfası
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = koinInject(),
    onTeamClick: (String) -> Unit = {},
    onTeamsListClick: () -> Unit = {},
    onStartSingleMatch: (teamId: String) -> Unit = {},
    onStartDualMatch: (homeTeamId: String, awayTeamId: String) -> Unit = { _, _ -> },
    onContinueMatch: (Match) -> Unit = {},
    onSettingsClick: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()

    // Maç başlatma akışı state'leri
    var showMatchModeDialog by remember { mutableStateOf(false) }
    var showTeamSelectDialog by remember { mutableStateOf(false) }
    var showDualTeamSelectDialog by remember { mutableStateOf(false) }
    var selectedMatchMode by remember { mutableStateOf<MatchMode?>(null) }
    var selectedHomeTeamId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.handleIntent(HomeIntent.LoadTeams)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(Res.drawable.svs_icon),
                            contentDescription = "SVS İkonu",
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Column {
                            Text(
                                text = "Simple Volleyball Stats",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Voleybol istatistik takip sistemi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Default.Settings, contentDescription = "Ayarlar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        var showUnfinishedMatchesDialog by remember { mutableStateOf(false) }
        var unfinishedMatchPendingDelete by remember { mutableStateOf<Match?>(null) }

        val delMatch = unfinishedMatchPendingDelete
        if (delMatch != null) {
            AlertDialog(
                onDismissRequest = { unfinishedMatchPendingDelete = null },
                title = { Text("Devam Eden Maçı Sil", fontWeight = FontWeight.Bold) },
                text = {
                    Text("'${delMatch.homeTeamName} vs ${delMatch.awayTeamName}' (Set ${delMatch.currentSet}, Skor ${delMatch.homeScore}-${delMatch.awayScore}) maçı ve tüm kayıtları kalıcı olarak silinecek. Emin misiniz?")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.handleIntent(HomeIntent.DeleteUnfinishedMatch(delMatch.id))
                            unfinishedMatchPendingDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Sil")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { unfinishedMatchPendingDelete = null }) {
                        Text("İptal")
                    }
                }
            )
        }

        if (showUnfinishedMatchesDialog) {
            UnfinishedMatchesDialog(
                matches = state.unfinishedMatches,
                onContinueClick = { match ->
                    showUnfinishedMatchesDialog = false
                    onContinueMatch(match)
                },
                onDeleteClick = { match ->
                    unfinishedMatchPendingDelete = match
                },
                onDismiss = { showUnfinishedMatchesDialog = false }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Kompakt Logo / Başlık alanı (yatay ekranda butonlara bol yer bırakır)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(Res.drawable.svs_icon),
                    contentDescription = "SVS Logo",
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Column {
                    Text(
                        text = "SVS",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Simple Volleyball Stats",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Ana butonlar — yatay düzen (landscape)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 🏐 Maç Başlat butonu
                MainActionCard(
                    icon = "🏐",
                    title = "Maç Başlat",
                    subtitle = "Yeni tekli veya çiftli maç",
                    containerColor = MaterialTheme.colorScheme.primary,
                    onClick = { showMatchModeDialog = true },
                    modifier = Modifier.weight(1f)
                )

                // ▶️ Devam Eden Maçlar (yalnızca yarım kalan maç varsa görünür)
                if (state.unfinishedMatches.isNotEmpty()) {
                    MainActionCard(
                        icon = "▶️",
                        title = "Devam Et (${state.unfinishedMatches.size})",
                        subtitle = "Yarım kalan maçlar",
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        onClick = { showUnfinishedMatchesDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                // 📋 Takımlar butonu
                MainActionCard(
                    icon = "📋",
                    title = "Takımlar",
                    subtitle = "Kadro, maçlar & raporlar",
                    containerColor = MaterialTheme.colorScheme.secondary,
                    onClick = onTeamsListClick,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Alt bilgi
            if (state.teams.isNotEmpty()) {
                Text(
                    text = "${state.teams.size} takım kayıtlı",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // ─── Dialog 1: Tekli mi Çiftli mi? ───
    if (showMatchModeDialog) {
        MatchModeDialog(
            onSingleMode = {
                selectedMatchMode = MatchMode.SINGLE
                showMatchModeDialog = false
                showTeamSelectDialog = true
            },
            onDualMode = {
                selectedMatchMode = MatchMode.DUAL
                showMatchModeDialog = false
                showTeamSelectDialog = true
            },
            onDismiss = { showMatchModeDialog = false }
        )
    }

    // ─── Dialog 2: Takım Seçimi (veya Hızlı Takım & Kadro Kurulumu) ───
    if (showTeamSelectDialog) {
        TeamSelectDialog(
            teams = state.teams,
            title = when (selectedMatchMode) {
                MatchMode.SINGLE -> "Takımınızı Seçin"
                MatchMode.DUAL -> "Ev Sahibi Takımı Seçin"
                else -> "Takım Seçin"
            },
            defaultQuickName = if (selectedMatchMode == MatchMode.DUAL) "Ev Sahibi" else "Takım",
            onTeamSelected = { teamId ->
                showTeamSelectDialog = false
                when (selectedMatchMode) {
                    MatchMode.SINGLE -> {
                        onStartSingleMatch(teamId)
                    }
                    MatchMode.DUAL -> {
                        selectedHomeTeamId = teamId
                        showDualTeamSelectDialog = true
                    }
                    else -> {}
                }
            },
            onCreateQuickTeam = { name, numbersInput ->
                viewModel.createOrUpdateQuickTeam(
                    rawTeamName = name,
                    numbersInput = numbersInput,
                    defaultLabel = if (selectedMatchMode == MatchMode.DUAL) "Ev Sahibi" else "Takım"
                ) { newTeamId ->
                    showTeamSelectDialog = false
                    when (selectedMatchMode) {
                        MatchMode.SINGLE -> onStartSingleMatch(newTeamId)
                        MatchMode.DUAL -> {
                            selectedHomeTeamId = newTeamId
                            showDualTeamSelectDialog = true
                        }
                        else -> {}
                    }
                }
            },
            onDismiss = { showTeamSelectDialog = false }
        )
    }

    // ─── Dialog 3: Çift Takım — Deplasman Seçimi (veya Hızlı Rakip Kurulumu) ───
    if (showDualTeamSelectDialog && selectedHomeTeamId != null) {
        TeamSelectDialog(
            teams = state.teams.filter { it.team.id != selectedHomeTeamId },
            title = "Deplasman Takımını Seçin",
            defaultQuickName = "Rakip",
            onTeamSelected = { awayTeamId ->
                showDualTeamSelectDialog = false
                onStartDualMatch(selectedHomeTeamId!!, awayTeamId)
                selectedHomeTeamId = null
            },
            onCreateQuickTeam = { name, numbersInput ->
                val homeId = selectedHomeTeamId!!
                viewModel.createOrUpdateQuickTeam(
                    rawTeamName = name,
                    numbersInput = numbersInput,
                    defaultLabel = "Rakip"
                ) { newAwayId ->
                    showDualTeamSelectDialog = false
                    selectedHomeTeamId = null
                    onStartDualMatch(homeId, newAwayId)
                }
            },
            onDismiss = {
                showDualTeamSelectDialog = false
                selectedHomeTeamId = null
            }
        )
    }

    // Takım oluşturma dialog
    if (state.showCreateDialog) {
        CreateTeamDialog(
            onDismiss = { viewModel.handleIntent(HomeIntent.HideCreateDialog) },
            onConfirm = { name ->
                viewModel.handleIntent(HomeIntent.CreateTeam(name))
            }
        )
    }
}

/** Maç modu enum */
private enum class MatchMode { SINGLE, DUAL }

// ─── Yarım Kalan Maçlar Pop-up Penceresi ───

@Composable
private fun UnfinishedMatchesDialog(
    matches: List<Match>,
    onContinueClick: (Match) -> Unit,
    onDeleteClick: (Match) -> Unit,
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
                .fillMaxHeight(0.84f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "▶️ Devam Eden Maçlar (${matches.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Kapat")
                    }
                }

                HorizontalDivider()

                if (matches.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Devam eden maç bulunmuyor.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(matches, key = { it.id }) { match ->
                            val isDual = !match.awayTeamId.isNullOrBlank()
                            Surface(
                                onClick = { onContinueClick(match) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = "Devam Et",
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${match.homeTeamName} vs ${match.awayTeamName}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${if (isDual) "Çift Takım" else "Tek Takım"} • Set ${match.currentSet} (${match.homeSetsWon}-${match.awaySetsWon}) • Skor: ${match.homeScore}-${match.awayScore}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteClick(match) }
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Sil",
                                            tint = MaterialTheme.colorScheme.error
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
}

// ─── Ana Aksiyon Kartı ───

@Composable
private fun MainActionCard(
    icon: String,
    title: String,
    subtitle: String,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp, horizontal = 12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = icon, fontSize = 36.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ─── Maç Modu Seçim Dialog ───

@Composable
private fun MatchModeDialog(
    onSingleMode: () -> Unit,
    onDualMode: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Maç Modu", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Hangi modda maç takip etmek istiyorsunuz?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(8.dp))

                // Tekli ve Çiftli mod yan yana
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Tekli mod
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onSingleMode),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("👤", fontSize = 28.sp)
                            Text(
                                text = "Tek Takım",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Sadece kendi takımınız",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Çiftli mod
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onDualMode),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("👥", fontSize = 28.sp)
                            Text(
                                text = "Çift Takım",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Her iki takım ayrı ayrı",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

// ─── Takım Seçim Dialog ───

@Composable
private fun TeamSelectDialog(
    teams: List<TeamWithStats>,
    title: String,
    defaultQuickName: String = "Rakip",
    onTeamSelected: (String) -> Unit,
    onCreateQuickTeam: (teamName: String, numbersInput: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    var showQuickCreateMode by remember { mutableStateOf(teams.isEmpty()) }
    var quickTeamName by remember { mutableStateOf("") }
    var existingPlayerCountForQuick by remember { mutableIntStateOf(0) }
    var quickNumbersText by remember { mutableStateOf("") }
    val parsedNumbers = remember(quickNumbersText) { JerseyNumberParser.parse(quickNumbersText) }
    val totalAfterAdd = existingPlayerCountForQuick + parsedNumbers.size
    val neededMore = (6 - existingPlayerCountForQuick).coerceAtLeast(1)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .widthIn(max = 620.dp)
                .fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Üst Başlık Satırı
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showQuickCreateMode) "⚡ Hızlı Takım & Kadro Kur" else title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (teams.isNotEmpty()) {
                        FilledTonalButton(
                            onClick = { showQuickCreateMode = !showQuickCreateMode },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = if (showQuickCreateMode) "📋 Kayıtlı Takımlar" else "⚡ Hızlı Oluştur",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    TextButton(onClick = onDismiss) {
                        Text("İptal")
                    }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                // Orta İçerik Alanı (weight(1f) ile kalan yüksekliği alır, taşmaz)
                if (showQuickCreateMode) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Sahada gördüğünüz forma numaralarını boşluk veya virgülle yazın. İsim boş bırakılırsa maçtan çıkarken de sorulur.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = quickTeamName,
                                onValueChange = {
                                    quickTeamName = it
                                    existingPlayerCountForQuick = 0
                                },
                                label = { Text("Takım Adı (Opsiyonel)") },
                                placeholder = { Text("Boşsa '$defaultQuickName'") },
                                singleLine = true,
                                modifier = Modifier.weight(0.42f)
                            )
                            OutlinedTextField(
                                value = quickNumbersText,
                                onValueChange = { quickNumbersText = it },
                                label = {
                                    Text(
                                        if (existingPlayerCountForQuick > 0)
                                            "Eksik Forma No ($neededMore+ no) *"
                                        else
                                            "Forma Numaraları (En az 6) *"
                                    )
                                },
                                placeholder = { Text("Örn: 4 7 10 12 15 18 2") },
                                singleLine = true,
                                modifier = Modifier.weight(0.58f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (parsedNumbers.isEmpty())
                                    if (existingPlayerCountForQuick > 0)
                                        "Mevcut $existingPlayerCountForQuick oyuncu — en az $neededMore numara daha ekleyin"
                                    else
                                        "Algılanan numara yok (en az 6 numara girin)"
                                else
                                    "Algılanan (${parsedNumbers.size} yeni, toplam $totalAfterAdd): ${parsedNumbers.joinToString(", ") { "#$it" }}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (totalAfterAdd >= 6 && parsedNumbers.isNotEmpty())
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onCreateQuickTeam(quickTeamName, quickNumbersText) },
                                enabled = totalAfterAdd >= 6 && parsedNumbers.isNotEmpty()
                            ) {
                                Text(
                                    if (existingPlayerCountForQuick > 0) "Ekle ve Başla ($totalAfterAdd)"
                                    else "Oluştur ve Başla (${parsedNumbers.size})"
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        items(teams, key = { it.team.id }) { teamWithStats ->
                            val team = teamWithStats.team
                            val hasEnough = teamWithStats.playerCount >= 6
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (hasEnough) {
                                            onTeamSelected(team.id)
                                        } else {
                                            quickTeamName = team.name
                                            existingPlayerCountForQuick = teamWithStats.playerCount
                                            quickNumbersText = ""
                                            showQuickCreateMode = true
                                        }
                                    },
                                shape = RoundedCornerShape(10.dp),
                                colors = if (!hasEnough) CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                                ) else CardDefaults.cardColors()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(
                                                if (hasEnough) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.errorContainer,
                                                RoundedCornerShape(8.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("🏐", fontSize = 18.sp)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = team.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (hasEnough)
                                                "${teamWithStats.playerCount} oyuncu"
                                            else
                                                "${teamWithStats.playerCount}/6 oyuncu • Dokunup eksik numara ekleyin",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (hasEnough) MaterialTheme.colorScheme.onSurfaceVariant
                                            else MaterialTheme.colorScheme.error,
                                            fontWeight = if (hasEnough) FontWeight.Normal else FontWeight.SemiBold
                                        )
                                    }
                                    if (!hasEnough) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.errorContainer
                                        ) {
                                            Text(
                                                text = "⚡ Oyuncu Ekle",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
    }
}

// ─── Takım Oluşturma Dialog ───

@Composable
private fun CreateTeamDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var teamName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Yeni Takım Oluştur")
        },
        text = {
            OutlinedTextField(
                value = teamName,
                onValueChange = { teamName = it },
                label = { Text("Takım Adı") },
                placeholder = { Text("Örn: Galatasaray") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (teamName.isNotBlank()) {
                        onConfirm(teamName)
                    }
                },
                enabled = teamName.isNotBlank()
            ) {
                Text("Oluştur")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}