package org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.OpenInFull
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
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.APP_VERSION
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.AppLanguage
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.PlayerPosition
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.MatchRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.PlayerRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.SettingsRepository
import org.ahmetyusufoguz.simplevolleyballstats.domain.repository.TeamRepository
import org.ahmetyusufoguz.simplevolleyballstats.presentation.theme.AppTheme
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onThemeChanged: (AppTheme) -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit = {}
) {
    val settingsRepository: SettingsRepository = koinInject()
    val teamRepository: TeamRepository = koinInject()
    val playerRepository: PlayerRepository = koinInject()
    val matchRepository: MatchRepository = koinInject()

    val viewModel = remember {
        SettingsViewModel(
            settingsRepository = settingsRepository,
            teamRepository = teamRepository,
            playerRepository = playerRepository,
            matchRepository = matchRepository
        )
    }
    val state by viewModel.state.collectAsState()

    var showClearUnfinishedDialog by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var showFullTableDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    if (showFullTableDialog) {
        DataVolleyTableFullDialog(onDismiss = { showFullTableDialog = false })
    }

    if (showClearUnfinishedDialog) {
        AlertDialog(
            onDismissRequest = { showClearUnfinishedDialog = false },
            title = { Text("Yarım Kalan Maçları Temizle", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Tamamlanmamış ${state.unfinishedMatchCount} adet yarım kalan maç ve bu maçlardaki aksiyon kayıtları kalıcı olarak silinecek. Devam etmek istiyor musunuz?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearUnfinishedMatches()
                        showClearUnfinishedDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Temizle")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearUnfinishedDialog = false }) {
                    Text("İptal")
                }
            }
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Tüm Verileri Sıfırla", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Kayıtlı tüm takımlar (${state.teamCount}), oyuncular (${state.playerCount}) ve maç geçmişi (${state.finishedMatchCount + state.unfinishedMatchCount}) kalıcı olarak silinecek.\n\nBu işlem geri alınamaz!"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllData()
                        showClearAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Tümünü Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text("İptal")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Ayarlar & Rehber", fontWeight = FontWeight.Bold)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "v$APP_VERSION",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                }
            )
        }
    ) { padding ->
        // Yatay ekranlar için 2 sütunlu, her sütunu bağımsız kaydırılabilen esnek düzen
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ─── SOL SÜTUN: Maç Formatı & Kurallar + Görünüm (Tema) + Veri Yönetimi ───
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Maç Formatı & Kurallar
                SettingsSection(title = "🏐 Maç Formatı & Kurallar") {
                    MatchRulesCard(
                        maxSets = state.maxSets,
                        setTargetScore = state.setTargetScore,
                        smartSelection = state.smartSelection,
                        onMaxSetsSelected = { viewModel.setMaxSets(it) },
                        onSetTargetScoreSelected = { viewModel.setSetTargetScore(it) },
                        onSmartSelectionChanged = { viewModel.setSmartSelection(it) }
                    )
                }

                // 2. Görünüm (Tema) - Kompakt 2x2 Izgara
                SettingsSection(title = "🎨 Görünüm & Tema") {
                    CompactThemeGrid(
                        currentTheme = state.currentTheme,
                        onThemeSelected = { theme ->
                            viewModel.setTheme(theme)
                            onThemeChanged(theme)
                        }
                    )
                }

                // 3. Veri Özeti & Yönetimi
                SettingsSection(title = "🗄️ Veri Özeti & Yönetimi") {
                    DataManagementCard(
                        teamCount = state.teamCount,
                        playerCount = state.playerCount,
                        finishedMatchCount = state.finishedMatchCount,
                        unfinishedMatchCount = state.unfinishedMatchCount,
                        onClearUnfinishedClick = { showClearUnfinishedDialog = true },
                        onClearAllClick = { showClearAllDialog = true }
                    )
                }

                Spacer(Modifier.height(8.dp))
            }

            // ─── SAĞ SÜTUN: DataVolley Sembol & Rol Rehberi + Hakkında ───
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. DataVolley Sembol & Rol Rehberi
                SettingsSection(title = "📖 DataVolley Sembol & Rol Rehberi") {
                    DataVolleyReferenceCard(
                        onExpandTableClick = { showFullTableDialog = true }
                    )
                }

                // 2. Hakkında
                SettingsSection(title = "ℹ️ Hakkında") {
                    AboutCard()
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchRulesCard(
    maxSets: Int,
    setTargetScore: Int,
    smartSelection: Boolean,
    onMaxSetsSelected: (Int) -> Unit,
    onSetTargetScoreSelected: (Int) -> Unit,
    onSmartSelectionChanged: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Maç Uzunluğu (3 Set vs 5 Set)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Maç Uzunluğu (Kazanılan Set)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val options = listOf(
                        5 to "5 Set (3 Kazanan)",
                        3 to "3 Set (2 Kazanan)"
                    )
                    options.forEach { (sets, label) ->
                        val selected = maxSets == sets
                        FilterChip(
                            selected = selected,
                            onClick = { onMaxSetsSelected(sets) },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider()

            // Normal Set Hedef Sayısı (25, 21, 15)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Normal Set Bitiş Sayısı",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(25, 21, 15).forEach { score ->
                        val selected = setTargetScore == score
                        FilterChip(
                            selected = selected,
                            onClick = { onSetTargetScoreSelected(score) },
                            label = {
                                Text(
                                    text = "$score Sayı",
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    text = "Not: Final (tie-break) seti (${if (maxSets == 5) "5." else "3."} set) her zaman 15 sayı üzerinden (en az 2 sayı farkla) oynanır.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            // Akıllı Otomatik Seçim
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSmartSelectionChanged(!smartSelection) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "⚡ Akıllı Otomatik Seçim",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Servis sonrası karşı takıma geçer; manşet/defans sonrası Pasörü (P), pas sonrası öndeki Köşe Smaçörünü (KS) ve sayı sonrası servisçiyi (Poz 1) otomatik seçer.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = smartSelection,
                    onCheckedChange = onSmartSelectionChanged
                )
            }
        }
    }
}

@Composable
private fun CompactThemeGrid(
    currentTheme: AppTheme,
    onThemeSelected: (AppTheme) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppTheme.entries.chunked(2).forEach { rowThemes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowThemes.forEach { theme ->
                        val isSelected = currentTheme == theme
                        val (emoji, name) = when (theme) {
                            AppTheme.LIGHT -> "☀️" to "Açık"
                            AppTheme.DARK -> "🌙" to "Koyu"
                            AppTheme.COURT_GREEN -> "🏐" to "Saha Yeşili"
                            AppTheme.OCEAN_BLUE -> "🌊" to "Okyanus"
                            AppTheme.SVS_SIGNATURE -> "月" to "SVS İmza"
                        }
                        Surface(
                            onClick = { onThemeSelected(theme) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (isSelected) Modifier.border(
                                        1.5.dp,
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(10.dp)
                                    ) else Modifier
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = emoji, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (theme == AppTheme.SVS_SIGNATURE) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        listOf(Color(0xFF15375F), Color(0xFFC11F2B), Color(0xFFF28820)).forEach { dotColor ->
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(dotColor)
                                            )
                                        }
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Seçili",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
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
private fun DataManagementCard(
    teamCount: Int,
    playerCount: Int,
    finishedMatchCount: Int,
    unfinishedMatchCount: Int,
    onClearUnfinishedClick: () -> Unit,
    onClearAllClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Sayısal Özet Rozetleri (4'lü satır)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatCountBadge(
                    label = "Takım",
                    count = teamCount,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatCountBadge(
                    label = "Oyuncu",
                    count = playerCount,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                StatCountBadge(
                    label = "Biten Maç",
                    count = finishedMatchCount,
                    color = Color(0xFF2E7D32),
                    modifier = Modifier.weight(1f)
                )
                StatCountBadge(
                    label = "Yarım Maç",
                    count = unfinishedMatchCount,
                    color = Color(0xFFE65100),
                    modifier = Modifier.weight(1f)
                )
            }

            // Temizleme Butonları
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onClearUnfinishedClick,
                    enabled = unfinishedMatchCount > 0,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Default.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Yarım Maçları Sil",
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onClearAllClick,
                    enabled = (teamCount + finishedMatchCount + unfinishedMatchCount) > 0,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Default.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Tüm Veriyi Sıfırla",
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCountBadge(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataVolleyReferenceCard(
    onExpandTableClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Aksiyon & Başarı Oranları Tablosu",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = onExpandTableClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    Icon(
                        Icons.Default.OpenInFull,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Tam Ekran", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Yatay kaydırılabilir matris tablo (tam ekranda kaydırmasız görünür)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                DataVolleyMatrixTable(
                    modifier = Modifier.width(740.dp)
                )
            }

            HorizontalDivider()

            // Formüller
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Rapor Metrik Formülleri",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "• Pozitiflik (Pos %): (# + +) ÷ Toplam Aksiyon",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "• Verimlilik (Eff %): ((# + +) − (= + /)) ÷ Toplam Aksiyon",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            // Oyuncu Rol Kısaltmaları
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Mevki / Rol Kısaltmaları",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlayerPosition.entries.forEach { pos ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = pos.shortName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = pos.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DataVolleyTableFullDialog(
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "📊 DataVolley Sembolleri: Aksiyon ve Başarı Oranları Tablosu",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat")
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    DataVolleyMatrixTable(
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private data class DataVolleyColHeader(
    val symbol: String,
    val title: String,
    val subtitle: String,
    val bgColor: Color,
    val textColor: Color = Color.White,
    val cellTint: Color = Color.Transparent
)

private data class DataVolleyMatrixRow(
    val actionTitle: String,
    val actionSub: String,
    val cells: List<String>
)

@Composable
internal fun DataVolleyMatrixTable(
    modifier: Modifier = Modifier
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    val headers = remember {
        listOf(
            DataVolleyColHeader("#", "Mükemmel", "(Sayı getiren)", Color(0xFF1B5E20)),
            DataVolleyColHeader("+", "Pozitif", "(İyi, avantajlı)", Color(0xFF2E7D32)),
            DataVolleyColHeader("!", "Nötr / Taktiksel", "(Ne iyi ne kötü)", Color(0xFFFBC02D), textColor = Color(0xFF1F1F1F)),
            DataVolleyColHeader("-", "Negatif", "(Kötü, avantaj rakibe)", Color(0xFFE65100)),
            DataVolleyColHeader("/", "Çok Kötü / Overpass", "(Bloklandı)", Color(0xFFC62828), cellTint = Color(0xFFC62828).copy(alpha = 0.12f)),
            DataVolleyColHeader("=", "Hata", "(Doğrudan sayı kaybı)", Color(0xFF4E342E))
        )
    }

    val rows = remember {
        listOf(
            DataVolleyMatrixRow(
                "1. Karşılama / Manşet", "(Reception)",
                listOf(
                    "Topun pasörün tam kafasına gitmesi (\"A Manşet\")",
                    "Pasörün oldukça rahat olması ve en az 3 opsiyon (\"B Manşet\")",
                    "Pasörün yerinden çıkması ancak 2 opsiyon (C Manşet)",
                    "Pasörün 3m çizgisi dışından pas atmak zorunda kalması",
                    "Manşetin doğrudan rakip sahaya gitmesi (Overpass)",
                    "Servisten doğrudan sayı yenmesi (Ace)"
                )
            ),
            DataVolleyMatrixRow(
                "2. Servis", "(Serve)",
                listOf(
                    "Doğrudan sayı olan servis (Ace)",
                    "Rakip pasörü ağdan uzaklaştıran ve opsiyonlarını kısıtlayan",
                    "Rakibi biraz zorlaması ama oyun kurmalarına tam engel olamaması",
                    "Çok kolay bir servis, rakibin mükemmel manşet alması",
                    "---------",
                    "Servisin fileye takılması veya dışarı atılması"
                )
            ),
            DataVolleyMatrixRow(
                "3. Hücum / Smaç", "(Attack)",
                listOf(
                    "Doğrudan sayı olan hücum (Kill)",
                    "Sayı olmayan ama rakibi çok zor savunduran smaç",
                    "Hücumun rakip bloktan sekip kendi sahamızda kalması (re-attack)",
                    "Rakibin çok kolay savunup kendi hücumunu organize ettiği zayıf hücum",
                    "Hücumun rakip blok tarafından kesilip doğrudan sayıya dönüşmesi",
                    "Topun fileye takılması veya dışarı atılması"
                )
            ),
            DataVolleyMatrixRow(
                "4. Dig", "(Defense / Dig)",
                listOf(
                    "İmkansız bir topun çıkarılarak pasöre mükemmel ulaştırılması",
                    "Zor bir smacın çıkarılarak etkili karşı hücum yaratılması",
                    "---------",
                    "Topun havaya dikilmesi ancak hücum organize edilememesi",
                    "Savunulan topun rakip sahaya hediye edilmesi (Free ball)",
                    "Gelen smacın çıkarılamaması, topun yere düşmesi"
                )
            ),
            DataVolleyMatrixRow(
                "5. Set / Pas", "(Set)",
                listOf(
                    "Hücumcuyu bloksuz bırakan veya net sayı şansı veren pas",
                    "Hücumcuya blok karşısında avantaj sağlayan rahat pas",
                    "---------",
                    "Hücumcuyu blok karşısında çok kötü pozisyonda bırakan pas",
                    "---------",
                    "Taşıma, çift vuruş veya doğrudan hatalı pas"
                )
            ),
            DataVolleyMatrixRow(
                "6. Block", "(Block)",
                listOf(
                    "Doğrudan blokla sayı alınması (Stuff block)",
                    "Topun bloktan rakip sahaya sekip onları zor durumda bırakması",
                    "Topun bloktan sekerek oyunun devam etmesi (Rebound)",
                    "Rakibin bloktan faydalanarak (Block-out) sayı alması",
                    "---------",
                    "Fileye temas veya rakip sahaya geçme ihlali"
                )
            )
        )
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
    ) {
        // Başlık Satırı
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(0.5.dp, borderColor)
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Aksiyon",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            headers.forEach { col ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(col.bgColor)
                        .border(0.5.dp, borderColor)
                        .padding(horizontal = 3.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = col.symbol,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = col.textColor
                    )
                    Text(
                        text = col.title,
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = col.textColor,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = col.subtitle,
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        color = col.textColor.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Veri Satırları
        rows.forEachIndexed { rowIdx, row ->
            val rowBg = if (rowIdx % 2 == 0) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .background(rowBg)
            ) {
                // İlk Sütun: Aksiyon Adı
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .border(0.5.dp, borderColor)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = row.actionTitle,
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = row.actionSub,
                        fontSize = 8.5.sp,
                        lineHeight = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 6 Değerlendirme Hücresi
                row.cells.forEachIndexed { colIdx, text ->
                    val tint = headers[colIdx].cellTint
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(if (tint != Color.Transparent) Modifier.background(tint) else Modifier)
                            .border(0.5.dp, borderColor)
                            .padding(horizontal = 4.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = text,
                            fontSize = 8.5.sp,
                            lineHeight = 10.5.sp,
                            textAlign = TextAlign.Center,
                            color = if (text == "---------") MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Simple Volleyball Stats",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = "Versiyon $APP_VERSION",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "Turnuva & Oyuncu Analiz (Scouting) Sürümü",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Hızlı saha içi veri girişi, oyuncu bazlı pasta grafikler, karşılıklı aksiyon kaydı ve çoklu maç kümülatif PDF raporlama sistemi.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
