package org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.report

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.ActionResult
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.PlayerPosition
import org.ahmetyusufoguz.simplevolleyballstats.domain.service.*
import org.ahmetyusufoguz.simplevolleyballstats.presentation.components.charts.DataVolleyColors
import org.ahmetyusufoguz.simplevolleyballstats.presentation.components.charts.PieChartWithLegend
import org.ahmetyusufoguz.simplevolleyballstats.presentation.components.charts.PieSlice
import org.ahmetyusufoguz.simplevolleyballstats.presentation.components.charts.toQualitySlices
import org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.settings.DataVolleyMatrixTable
import org.ahmetyusufoguz.simplevolleyballstats.presentation.screens.settings.DataVolleyTableFullDialog
import org.jetbrains.compose.resources.painterResource
import simplevolleyballstats.composeapp.generated.resources.Res
import simplevolleyballstats.composeapp.generated.resources.svs_icon

/**
 * Yenilenmiş Maç Raporu Ekranı — Oyuncu Analizi (Scouting) ve Pasta Grafikleri odaklı.
 *
 * Sekmeler:
 * 1. Oyuncu Analizi (varsayılan sekme: dikkat edilmesi gerekenler, üzerine oynanacak hedefler, oyuncu bazlı pasta grafikleri)
 * 2. Takım & Genel Özet (set skorları, sayı kaynakları ve aksiyon pasta grafikleri)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchReportScreen(
    report: MatchReport,
    onBackClick: () -> Unit,
    onExportPdf: (PdfExportOptions) -> Unit = {}
) {
    // 0 = Oyuncu Analizi, 1 = Takım & Genel Özet
    var selectedTab by remember { mutableIntStateOf(0) }
    var showPdfOptionsDialog by remember { mutableStateOf(false) }

    if (showPdfOptionsDialog) {
        PdfExportOptionsDialog(
            title = "PDF Rapor Seçenekleri",
            isDualTeam = report.isDualTeam,
            homeTeamName = report.homeTeamName,
            awayTeamName = report.awayTeamName,
            availableMatches = emptyList(),
            onConfirm = { options, _ ->
                showPdfOptionsDialog = false
                onExportPdf(options)
            },
            onDismiss = { showPdfOptionsDialog = false }
        )
    }
    val tabs = listOf(
        "👤 Oyuncu Analizi",
        "📊 Takım & Maç Özeti"
    )

    // Çift takımlı maçsa hangi takımın oyuncularına/istatistiklerine bakıyoruz?
    // 0 = Ev Sahibi, 1 = Deplasman
    var selectedTeamIndex by remember { mutableIntStateOf(0) }

    val activeTeamName = if (selectedTeamIndex == 0) report.homeTeamName else report.awayTeamName
    val activePlayers = if (selectedTeamIndex == 0) report.playerStats else report.awayPlayerStats
    val activeTeamStats = if (selectedTeamIndex == 0) report.teamStats else report.awayTeamStats

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column {
                            Text(
                                text = "${report.homeTeamName}  ${report.homeSetsWon} - ${report.awaySetsWon}  ${report.awayTeamName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            val setsText = report.setScores.mapIndexed { idx, (h, a) ->
                                "S${idx + 1}: $h-$a"
                            }.joinToString(" • ")
                            Text(
                                text = setsText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { showPdfOptionsDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(
                            Icons.Default.PictureAsPdf,
                            contentDescription = "PDF İndir / Paylaş",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("PDF Paylaş", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Çift takım maçıysa Ev Sahibi / Deplasman geçiş seçicisi
            if (report.isDualTeam) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "İncelenen Takım:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChip(
                        selected = selectedTeamIndex == 0,
                        onClick = { selectedTeamIndex = 0 },
                        label = {
                            Text(
                                "${report.homeTeamName} (${report.playerStats.size} oyuncu)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                    FilterChip(
                        selected = selectedTeamIndex == 1,
                        onClick = { selectedTeamIndex = 1 },
                        label = {
                            Text(
                                "${report.awayTeamName} (${report.awayPlayerStats.size} oyuncu)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                }
            }

            // Ana sekmeler
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, maxLines = 1, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            when (selectedTab) {
                0 -> PlayerScoutingTab(
                    teamName = activeTeamName,
                    playerStats = activePlayers
                )
                1 -> TeamAndMatchOverviewTab(
                    report = report,
                    teamName = activeTeamName,
                    teamStats = activeTeamStats
                )
            }
        }
    }
}

// ─── SEKME 1: Oyuncu Analizi & Scouting (En Kritik Bölüm) ───

private enum class PlayerSortOption(val label: String) {
    JERSEY_NUMBER("Forma No"),
    MOST_POINTS("En Çok Sayı (Tehdit)"),
    MOST_ERRORS("En Çok Hata (Hedefc)"),
    WEAK_RECEPTION("Zayıf Karşılama"),
    MOST_ACTIVE("En Çok Aksiyon")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlayerScoutingTab(
    teamName: String,
    playerStats: List<PlayerMatchStats>
) {
    if (playerStats.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("$teamName için kaydedilmiş oyuncu istatistiği bulunamadı.")
        }
        return
    }

    var sortOption by remember { mutableStateOf(PlayerSortOption.MOST_POINTS) }

    val sortedPlayers = remember(playerStats, sortOption) {
        when (sortOption) {
            PlayerSortOption.JERSEY_NUMBER ->
                playerStats.sortedBy { it.player.number }
            PlayerSortOption.MOST_POINTS ->
                playerStats.sortedWith(compareByDescending<PlayerMatchStats> { it.totalPoints }.thenByDescending { it.netContribution })
            PlayerSortOption.MOST_ERRORS ->
                playerStats.sortedWith(compareByDescending<PlayerMatchStats> { it.totalVulnerabilities }.thenByDescending { it.totalErrors })
            PlayerSortOption.WEAK_RECEPTION ->
                playerStats.sortedWith(
                    compareByDescending<PlayerMatchStats> { it.reception.error + it.reception.overpass + it.reception.negative }
                        .thenBy { if (it.reception.total > 0) it.reception.positivity else 999f }
                )
            PlayerSortOption.MOST_ACTIVE ->
                playerStats.sortedByDescending { it.totalTouches }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1) Taktiksel Özet Panosu: Dikkat Edilecekler vs Üzerine Oynanacaklar
        item {
            ScoutingHighlightsBanner(teamName = teamName, playerStats = playerStats)
        }

        // 2) Sıralama filtresi
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Sırala:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerSortOption.entries.forEach { option ->
                        FilterChip(
                            selected = sortOption == option,
                            onClick = { sortOption = option },
                            label = { Text(option.label, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        // 3) Her oyuncunun bireysel pasta grafikli kartı
        items(sortedPlayers, key = { it.player.id }) { stats ->
            PlayerIndividualReportCard(stats = stats)
        }

        // 4) DataVolley Sembol Rehberi
        item {
            ReportDataVolleyGuideCard()
        }

        // 5) Sağ alt imza
        item {
            ReportSignatureFooter()
        }
    }
}

/**
 * Taktiksel Özet Kartı:
 * - ⚠️ Dikkat Edilmesi Gereken Oyuncular (En skorer / en yüksek hücum ve blok tehdidi)
 * - 🎯 Üzerine Oynanması Gereken Oyuncular (Servis hedefi / en çok manşet ve hücum hatası yapanlar)
 */
@Composable
private fun ScoutingHighlightsBanner(
    teamName: String,
    playerStats: List<PlayerMatchStats>
) {
    val topThreats = remember(playerStats) {
        playerStats
            .filter { it.totalPoints > 0 }
            .sortedWith(compareByDescending<PlayerMatchStats> { it.totalPoints }.thenByDescending { it.attack.positivity })
            .take(3)
    }

    val topTargets = remember(playerStats) {
        playerStats
            .filter { it.totalVulnerabilities > 0 }
            .sortedWith(
                compareByDescending<PlayerMatchStats> { it.reception.error + it.reception.overpass + it.reception.negative }
                    .thenByDescending { it.totalErrors }
            )
            .take(3)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Sol: Dikkat Edilmesi Gerekenler (Tehditler)
        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF1B5E20).copy(alpha = 0.10f)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "🔥 Tehdit ($teamName)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1B5E20)
                )
                if (topThreats.isEmpty()) {
                    Text(
                        text = "Henüz sayı üreten oyuncu yok.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    topThreats.forEach { p ->
                        val posTag = p.player.position?.shortName?.let { " [$it]" } ?: ""
                        val nameTag = p.player.name.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                        Text(
                            text = "• #${p.player.number}$nameTag$posTag → ${p.totalPoints} Sayı " +
                                "(Smaç:${p.attack.perfect} Blok:${p.block.perfect} Ace:${p.serve.perfect})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Sağ: Üzerine Oynanacaklar (Zayıf Halkalar / Servis Hedefleri)
        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFFC62828).copy(alpha = 0.10f)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "🎯 Hedef ($teamName)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFC62828)
                )
                if (topTargets.isEmpty()) {
                    Text(
                        text = "Henüz belirgin hata/zayıflık kaydı yok.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    topTargets.forEach { p ->
                        val posTag = p.player.position?.shortName?.let { " [$it]" } ?: ""
                        val nameTag = p.player.name.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                        val recWeak = p.reception.error + p.reception.overpass + p.reception.negative
                        Text(
                            text = "• #${p.player.number}$nameTag$posTag → ${p.totalErrors} Hata" +
                                (if (p.reception.total > 0) ", Manşet Aksama: $recWeak/${p.reception.total} (%${p.reception.positivity.toInt()} pozitif)" else "") +
                                (if (p.attack.overpass > 0) ", ${p.attack.overpass} kez bloklandı" else ""),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

/**
 * Her oyuncunun kendi bireysel kartı:
 * - Üstte forma numarası, adı, rolü, Toplam Sayı, Toplam Hata, Net Katkı ve otomatik Scouting Notu
 * - Altında oyuncunun genel kalite dağılımı pasta grafiği + yaptığı her aksiyon tipi (Smaç, Karşılama, Servis, Blok, Savunma, Pas) için kendi pasta grafiği!
 */
@Composable
private fun PlayerIndividualReportCard(stats: PlayerMatchStats) {
    var expanded by remember { mutableStateOf(true) }

    // Her oyuncu için SABİT sırada tüm 6 aksiyon türü (aksiyonu yoksa da gri halkayla aynı yerde gösterilir)
    val fixedSkillList = remember(stats) {
        listOf(
            "🔥 Smaç" to stats.attack,
            "🙌 Karşılama" to stats.reception,
            "🏐 Servis" to stats.serve,
            "🛡️ Blok" to stats.block,
            "💪 Savunma" to stats.dig,
            "🎯 Pas" to stats.set
        )
    }

    // Oyuncunun tüm aksiyonlarının genel kalite toplamı
    val overallSlices = remember(stats) {
        val all = listOf(stats.serve, stats.reception, stats.attack, stats.block, stats.dig, stats.set)
        listOf(
            PieSlice("# Sayı/Mük.", all.sumOf { it.perfect }, DataVolleyColors.Perfect),
            PieSlice("+ Pozitif", all.sumOf { it.positive }, DataVolleyColors.Positive),
            PieSlice("! Nötr", all.sumOf { it.neutral }, DataVolleyColors.Neutral),
            PieSlice("- Negatif", all.sumOf { it.negative }, DataVolleyColors.Negative),
            PieSlice("/ Blok/Karşıya", all.sumOf { it.overpass }, DataVolleyColors.Overpass),
            PieSlice("= Hata", all.sumOf { it.error }, DataVolleyColors.Error)
        ).filter { it.value > 0 }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Üst Başlık Satırı
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Numara Dairesi
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#${stats.player.number}",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stats.player.name.ifBlank { "Oyuncu #${stats.player.number}" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (stats.player.position != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${stats.player.position.shortName} • ${stats.player.position.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(3.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        stats.scoutingNotes.forEach { noteLine ->
                            Text(
                                text = noteLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (stats.technicalFaults.isNotEmpty() || stats.cards.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            stats.technicalFaults.entries.forEach { (fault, count) ->
                                Surface(
                                    color = Color(0xFFFFEBEE),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "⚠️ ${fault.displayName}: $count",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFC62828),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            stats.cards.entries.forEach { (card, count) ->
                                val (emoji, bg, fg) = cardEmojiAndColors(card)
                                val countSuffix = if (count > 1) " ×$count" else ""
                                Surface(
                                    color = bg,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "$emoji ${card.displayName}$countSuffix",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = fg,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (!stats.player.notes.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "📝 Not: ${stats.player.notes}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Sağdaki Özet Rozetleri (Mevkiye Göre Akıllı Özet)
                val overallPosValue = if (stats.totalTouches > 0) "%${stats.overallPositivity.toInt()}" else "-"
                val overallPosColor = when {
                    stats.totalTouches == 0 -> MaterialTheme.colorScheme.outline
                    stats.overallPositivity >= 50f -> Color(0xFF2E7D32)
                    stats.overallPositivity >= 35f -> MaterialTheme.colorScheme.primary
                    else -> Color(0xFFE65100)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (stats.player.position) {
                        PlayerPosition.LIBERO -> {
                            val defTotal = stats.reception.total + stats.dig.total
                            val defPos = stats.reception.perfect + stats.reception.positive +
                                stats.dig.perfect + stats.dig.positive
                            val defPct = if (defTotal > 0) "%${defPos * 100 / defTotal}" else "-"
                            PlayerMetricBadge(
                                label = "Manşet/Sav.",
                                value = defPct,
                                color = Color(0xFF00695C)
                            )
                            PlayerMetricBadge(
                                label = "Pozitif %",
                                value = overallPosValue,
                                color = overallPosColor
                            )
                            PlayerMetricBadge(
                                label = "Hata",
                                value = "${stats.totalErrors}",
                                color = Color(0xFFC62828)
                            )
                        }
                        PlayerPosition.SETTER -> {
                            val setPct = if (stats.set.total > 0) "%${stats.set.positivity.toInt()}" else "-"
                            PlayerMetricBadge(
                                label = "Pas %",
                                value = setPct,
                                color = Color(0xFF1565C0)
                            )
                            PlayerMetricBadge(
                                label = "Pozitif %",
                                value = overallPosValue,
                                color = overallPosColor
                            )
                            PlayerMetricBadge(
                                label = "Sayı",
                                value = "${stats.totalPoints}",
                                color = Color(0xFF2E7D32)
                            )
                            PlayerMetricBadge(
                                label = "Hata",
                                value = "${stats.totalErrors}",
                                color = Color(0xFFC62828)
                            )
                        }
                        else -> {
                            PlayerMetricBadge(
                                label = "Sayı",
                                value = "${stats.totalPoints}",
                                color = Color(0xFF2E7D32)
                            )
                            PlayerMetricBadge(
                                label = "Hata",
                                value = "${stats.totalErrors}",
                                color = Color(0xFFC62828)
                            )
                            val netSign = if (stats.netContribution > 0) "+${stats.netContribution}" else "${stats.netContribution}"
                            PlayerMetricBadge(
                                label = "Net",
                                value = netSign,
                                color = if (stats.netContribution >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                            PlayerMetricBadge(
                                label = "Poz %",
                                value = overallPosValue,
                                color = overallPosColor
                            )
                        }
                    }
                }

                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Detay"
                    )
                }
            }

            if (expanded) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(Modifier.height(10.dp))

                // Üstte Genel Dağılım, altında 3x2 sabit sırada tüm 6 aksiyonun pasta grafiği (0 olanlar gri)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // 1) Genel Dağılım bandı
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "📊 Genel Dağılım\n(${stats.totalTouches} aksiyon)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(120.dp)
                            )
                            PieChartWithLegend(
                                slices = overallSlices,
                                chartSize = 84.dp,
                                strokeWidth = 16.dp,
                                centerTitle = "${stats.totalTouches}",
                                centerSubtitle = "Toplam",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 2) Sabit 3 sütun × 2 satır: Smaç | Karşılama | Servis / Blok | Savunma | Pas
                    fixedSkillList.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { (skillTitle, actionStats) ->
                                val hasData = actionStats.total > 0
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (hasData)
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    else
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.20f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "$skillTitle (${actionStats.total})",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (hasData)
                                                    MaterialTheme.colorScheme.onSurface
                                                else
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                            )
                                            if (hasData) {
                                                Text(
                                                    text = "Etk %${actionStats.efficiency.toInt()}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        PieChartWithLegend(
                                            slices = actionStats.toQualitySlices(),
                                            chartSize = 82.dp,
                                            strokeWidth = 16.dp,
                                            centerTitle = if (hasData) "%${actionStats.positivity.toInt()}" else "—",
                                            centerSubtitle = if (hasData) "Pozitif" else "Yok"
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

@Composable
private fun PlayerMetricBadge(
    label: String,
    value: String,
    color: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = color
            )
        }
    }
}

// ─── SEKME 2: Takım & Maç Özeti (Pasta Grafikleriyle) ───

@Composable
internal fun TeamAndMatchOverviewTab(
    report: MatchReport,
    teamName: String,
    teamStats: TeamMatchStats
) {
    var showMatchesPopup by remember { mutableStateOf(false) }

    if (showMatchesPopup && report.isCumulative) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showMatchesPopup = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.84f)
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
                        Text(
                            text = "📋 $teamName • Maç Sonuçları (${report.matchSummaries.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showMatchesPopup = false }) {
                            Text("Kapat")
                        }
                    }

                    HorizontalDivider()

                    if (report.matchSummaries.isEmpty()) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Kayıtlı maç bulunamadı.")
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            items(report.matchSummaries.size) { index ->
                                val m = report.matchSummaries[index]
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Maç ${index + 1} • vs ${m.opponentName}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (!m.isFinished) {
                                                Text(
                                                    text = "Devam ediyor / Yarım kaldı",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFFE65100)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${m.setsWon} - ${m.setsLost}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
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
    val pointSourceSlices = remember(teamStats) {
        listOf(
            PieSlice("🔥 Smaç Sayısı", teamStats.attack.perfect, Color(0xFF1E88E5)),
            PieSlice("🛡️ Blok Sayısı", teamStats.block.perfect, Color(0xFF8E24AA)),
            PieSlice("🏐 Servis (Ace)", teamStats.serve.perfect, Color(0xFF43A047)),
            PieSlice(
                "🎁 Rakip Hatası / Genel",
                (teamStats.totalPoints - teamStats.attack.perfect - teamStats.block.perfect - teamStats.serve.perfect).coerceAtLeast(0),
                Color(0xFFFB8C00)
            )
        ).filter { it.value > 0 }
    }

    val errorSourceSlices = remember(teamStats) {
        listOf(
            PieSlice("🔥 Smaç Hatası/Bloklanma", teamStats.attack.error + teamStats.attack.overpass, Color(0xFFE53935)),
            PieSlice("🙌 Karşılama Hatası (Ace Yendi)", teamStats.reception.error, Color(0xFFD81B60)),
            PieSlice("🏐 Servis Hatası", teamStats.serve.error, Color(0xFFFB8C00)),
            PieSlice("🛡️ Blok / Savunma / Pas Hatası", teamStats.block.error + teamStats.dig.error + teamStats.set.error, Color(0xFF6D4C41)),
            PieSlice("⚠️ Kural / Genel Hata", teamStats.teamFaultErrorCount, Color(0xFF795548))
        ).filter { it.value > 0 }
    }

    val teamSkills = remember(teamStats) {
        listOf(
            "🔥 Takım Hücum (Smaç)" to teamStats.attack,
            "🙌 Takım Servis Karşılama" to teamStats.reception,
            "🏐 Takım Servis" to teamStats.serve,
            "🛡️ Takım Blok" to teamStats.block,
            "💪 Takım Savunma" to teamStats.dig,
            "🎯 Takım Pas" to teamStats.set
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Set Skorları (Tek maç) veya Toplam Set + Maç Sonuçları Pop-up (Genel istatistik)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (report.isCumulative) {
                        StatBox("Setler (K-M)", "${report.homeSetsWon} - ${report.awaySetsWon}")
                        FilledTonalButton(
                            onClick = { showMatchesPopup = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "📋 Maçlar (${report.matchSummaries.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        report.setScores.forEachIndexed { index, (home, away) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Set ${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$home - $away",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    StatBox("Toplam Sayı", "${teamStats.totalPoints}")
                    StatBox("Toplam Hata", "${teamStats.totalErrors}")
                    StatBox("Aksiyon", "${teamStats.totalActions}")
                }
            }
        }

        // Sayı Kaynakları & Hata Dağılımı Pasta Grafikleri Yan Yana
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "🏆 $teamName • Sayı Kaynakları",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        PieChartWithLegend(
                            slices = pointSourceSlices,
                            chartSize = 105.dp,
                            strokeWidth = 20.dp,
                            centerTitle = "${teamStats.totalPoints}",
                            centerSubtitle = "Sayı"
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "❌ $teamName • Hata Dağılımı",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        PieChartWithLegend(
                            slices = errorSourceSlices,
                            chartSize = 105.dp,
                            strokeWidth = 20.dp,
                            centerTitle = "${teamStats.totalErrors}",
                            centerSubtitle = "Hata"
                        )
                    }
                }
            }
        }

        // Aksiyon Türlerine Göre Takım Pasta Grafikleri (2 sütun)
        if (teamStats.hasGeneralEvents) {
            item {
                TeamGeneralEventsCard(teamName = teamName, teamStats = teamStats)
            }
        }

        items(teamSkills.chunked(2)) { rowPair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowPair.forEach { (title, stats) ->
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Pozitif: %${stats.positivity.toInt()} • Etk: %${stats.efficiency.toInt()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            PieChartWithLegend(
                                slices = stats.toQualitySlices(),
                                chartSize = 95.dp,
                                strokeWidth = 18.dp,
                                centerTitle = "${stats.total}",
                                centerSubtitle = "Toplam"
                            )
                        }
                    }
                }
                if (rowPair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // DataVolley Sembol Rehberi
        item {
            ReportDataVolleyGuideCard()
        }

        // Sağ alt imza
        item {
            ReportSignatureFooter()
        }
    }
}

@Composable
private fun ReportDataVolleyGuideCard() {
    var showFullTableDialog by remember { mutableStateOf(false) }

    if (showFullTableDialog) {
        DataVolleyTableFullDialog(onDismiss = { showFullTableDialog = false })
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📖 DataVolley Sembol Rehberi",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = { showFullTableDialog = true },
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                DataVolleyMatrixTable(
                    modifier = Modifier.width(740.dp)
                )
            }

            Text(
                text = "Pozitiflik (Pos %): (# + +) ÷ Toplam Aksiyon   •   Verimlilik (Eff %): ((# + +) − (= + /)) ÷ Toplam Aksiyon",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun cardEmojiAndColors(result: ActionResult): Triple<String, Color, Color> = when (result) {
    ActionResult.TEAM_YELLOW_CARD, ActionResult.OPPONENT_YELLOW_CARD ->
        Triple("🟨", Color(0xFFFFF8E1), Color(0xFF795548))
    ActionResult.TEAM_RED_CARD, ActionResult.OPPONENT_RED_CARD ->
        Triple("🟥", Color(0xFFFFEBEE), Color(0xFFC62828))
    ActionResult.TEAM_EXPULSION_CARD, ActionResult.OPPONENT_EXPULSION_CARD ->
        Triple("🟨🟥", Color(0xFFFBE9E7), Color(0xFFBF360C))
    ActionResult.TEAM_DISQUALIFICATION_CARD, ActionResult.OPPONENT_DISQUALIFICATION_CARD ->
        Triple("🟨➕🟥", Color(0xFFFCE4EC), Color(0xFF880E4F))
    ActionResult.TEAM_GREEN_CARD, ActionResult.OPPONENT_GREEN_CARD ->
        Triple("🟩", Color(0xFFE8F5E9), Color(0xFF2E7D32))
    else -> Triple("⚠️", Color(0xFFF5F5F5), Color(0xFF424242))
}

@Composable
private fun TeamGeneralEventsCard(
    teamName: String,
    teamStats: TeamMatchStats
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "± $teamName • Kural Hataları, Genel Sayılar & Kartlar",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (teamStats.opponentErrorBreakdown.isNotEmpty()) {
                Text(
                    text = "Rakip Hatalarından Kazanılan Sayılar (+1)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2E7D32)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    teamStats.opponentErrorBreakdown.entries.forEach { (res, count) ->
                        Surface(color = Color(0xFFE8F5E9), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "${res.displayName}: $count",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1B5E20),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (teamStats.teamFaultBreakdown.isNotEmpty()) {
                Text(
                    text = "Takım / Oyuncu Kural Hataları (-1)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFC62828)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    teamStats.teamFaultBreakdown.entries.forEach { (res, count) ->
                        Surface(color = Color(0xFFFFEBEE), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "${res.displayName}: $count",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFB71C1C),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            val allCards = teamStats.teamCards.entries + teamStats.opponentCards.entries
            if (allCards.isNotEmpty()) {
                Text(
                    text = "Kartlar",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    allCards.forEach { (card, count) ->
                        val (emoji, bg, fg) = cardEmojiAndColors(card)
                        val countSuffix = if (count > 1) " ×$count" else ""
                        Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "$emoji ${card.displayName}$countSuffix",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = fg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportSignatureFooter() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(Res.drawable.svs_icon),
            contentDescription = "SVS-AYO月",
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(5.dp))
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = org.ahmetyusufoguz.simplevolleyballstats.domain.model.APP_SIGNATURE,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatBox(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * PDF Dışa Aktarma Seçenekleri Penceresi (hem tek maç hem genel kümülatif takım raporlarında ortak kullanılır).
 * Kümülatif raporlarda `availableMatches` doluysa, ayrı bir alt pencerede maç bazlı tik atma filtresi sunar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PdfExportOptionsDialog(
    title: String,
    isDualTeam: Boolean = false,
    homeTeamName: String = "Ev Sahibi",
    awayTeamName: String = "Deplasman",
    availableMatches: List<CumulativeMatchSummary> = emptyList(),
    onConfirm: (options: PdfExportOptions, selectedMatchIds: Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var showThreatsAndTargets by remember { mutableStateOf(true) }
    var includePlayerNotes by remember { mutableStateOf(true) }
    var hideZeroActionPlayers by remember { mutableStateOf(false) }
    var includePlayerDetails by remember { mutableStateOf(true) }
    var includeDataVolleyGuide by remember { mutableStateOf(true) }
    var playerSortOrder by remember { mutableStateOf(PdfPlayerSortOrder.MOST_POINTS) }
    var playerMetricMode by remember { mutableStateOf(PdfPlayerMetricMode.ROLE_BASED) }
    var pageLayout by remember { mutableStateOf(PdfPageLayout.LANDSCAPE) }
    var teamFilter by remember { mutableStateOf(PdfTeamFilter.BOTH) }

    var selectedMatchIds by remember(availableMatches) {
        mutableStateOf(availableMatches.map { it.matchId }.toSet())
    }
    var showMatchFilterSubDialog by remember { mutableStateOf(false) }

    if (showMatchFilterSubDialog && availableMatches.isNotEmpty()) {
        val allSelected = selectedMatchIds.size == availableMatches.size
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showMatchFilterSubDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.84f)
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
                        Text(
                            text = "📋 Rapora Dahil Edilecek Maçlar (${selectedMatchIds.size}/${availableMatches.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { showMatchFilterSubDialog = false }) {
                            Text("Tamam")
                        }
                    }

                    // En tepede Hepsini Seç / Kaldır
                    Surface(
                        onClick = {
                            selectedMatchIds = if (allSelected) emptySet()
                            else availableMatches.map { it.matchId }.toSet()
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = allSelected,
                                onCheckedChange = { checked ->
                                    selectedMatchIds = if (checked) availableMatches.map { it.matchId }.toSet()
                                    else emptySet()
                                }
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Hepsini Seç",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    HorizontalDivider()

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(availableMatches.size) { idx ->
                            val m = availableMatches[idx]
                            val checked = m.matchId in selectedMatchIds
                            Surface(
                                onClick = {
                                    selectedMatchIds = if (checked) selectedMatchIds - m.matchId
                                    else selectedMatchIds + m.matchId
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selectedMatchIds = if (isChecked) selectedMatchIds + m.matchId
                                            else selectedMatchIds - m.matchId
                                        }
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Maç ${idx + 1} • vs ${m.opponentName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (!m.isFinished) {
                                            Text(
                                                text = "Devam ediyor / Yarım kaldı",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFE65100)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${m.setsWon} - ${m.setsLost}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val canExport = availableMatches.isEmpty() || selectedMatchIds.isNotEmpty()

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.80f)
                .widthIn(max = 640.dp)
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
                    Text(
                        text = "📄 $title",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text("İptal")
                    }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        onClick = {
                            onConfirm(
                                PdfExportOptions(
                                    showThreatsAndTargets = showThreatsAndTargets,
                                    includePlayerNotes = includePlayerNotes,
                                    playerSortOrder = playerSortOrder,
                                    hideZeroActionPlayers = hideZeroActionPlayers,
                                    includePlayerDetails = includePlayerDetails,
                                    includeDataVolleyGuide = includeDataVolleyGuide,
                                    teamFilter = teamFilter,
                                    playerMetricMode = playerMetricMode,
                                    pageLayout = pageLayout
                                ),
                                selectedMatchIds
                            )
                        },
                        enabled = canExport
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF Paylaş")
                    }
                }

                HorizontalDivider()

                // İki sütunlu yatay düzen: Sol = Anahtarlar, Sağ = Sıralama + Maç/Takım Filtresi
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PdfOptionToggleRow(
                            title = "Tehdit / Hedef Kutusu",
                            subtitle = "Takım içi paylaşımda kapatılabilir",
                            checked = showThreatsAndTargets,
                            onCheckedChange = { showThreatsAndTargets = it }
                        )
                        PdfOptionToggleRow(
                            title = "Oyuncu Notları",
                            subtitle = "Özel scouting notlarını dahil et",
                            checked = includePlayerNotes,
                            onCheckedChange = { includePlayerNotes = it }
                        )
                        PdfOptionToggleRow(
                            title = "Bireysel Oyuncu Kartları",
                            subtitle = "Kapalıysa sadece takım özeti çıkar",
                            checked = includePlayerDetails,
                            onCheckedChange = { includePlayerDetails = it }
                        )
                        PdfOptionToggleRow(
                            title = "Oynamayanları Gizle",
                            subtitle = "0 aksiyonlu oyuncuları hariç tut",
                            checked = hideZeroActionPlayers,
                            onCheckedChange = { hideZeroActionPlayers = it }
                        )
                        PdfOptionToggleRow(
                            title = "DataVolley Sembol Tablosu",
                            subtitle = "Rapor sonuna sembol rehberi ekle",
                            checked = includeDataVolleyGuide,
                            onCheckedChange = { includeDataVolleyGuide = it }
                        )
                    }

                    VerticalDivider()

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Oyuncu Sıralaması",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PdfPlayerSortOrder.entries.forEach { order ->
                                FilterChip(
                                    selected = playerSortOrder == order,
                                    onClick = { playerSortOrder = order },
                                    label = { Text(order.label, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                )
                            }
                        }

                        HorizontalDivider()
                        Text(
                            text = "Oyuncu Özet Metriği",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PdfPlayerMetricMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = playerMetricMode == mode,
                                    onClick = { playerMetricMode = mode },
                                    label = { Text(mode.label, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                )
                            }
                        }

                        HorizontalDivider()
                        Text(
                            text = "Sayfa Düzeni",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PdfPageLayout.entries.forEach { layout ->
                                FilterChip(
                                    selected = pageLayout == layout,
                                    onClick = { pageLayout = layout },
                                    label = { Text(layout.label, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                )
                            }
                        }

                        if (availableMatches.isNotEmpty()) {
                            HorizontalDivider()
                            Text(
                                text = "Maç Filtresi",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(
                                onClick = { showMatchFilterSubDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "📋 Maçları Seç (${selectedMatchIds.size} / ${availableMatches.size})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                            if (selectedMatchIds.isEmpty()) {
                                Text(
                                    text = "En az 1 maç seçmelisiniz.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        if (isDualTeam) {
                            HorizontalDivider()
                            Text(
                                text = "Dahil Edilecek Takım",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    PdfTeamFilter.BOTH to "Her İki Takım",
                                    PdfTeamFilter.HOME_ONLY to homeTeamName,
                                    PdfTeamFilter.AWAY_ONLY to awayTeamName
                                ).forEach { (filter, label) ->
                                    FilterChip(
                                        selected = teamFilter == filter,
                                        onClick = { teamFilter = filter },
                                        label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) }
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
private fun PdfOptionToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}
