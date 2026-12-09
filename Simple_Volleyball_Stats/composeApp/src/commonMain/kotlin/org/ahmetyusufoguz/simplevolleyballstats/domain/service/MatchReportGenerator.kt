package org.ahmetyusufoguz.simplevolleyballstats.domain.service

import org.ahmetyusufoguz.simplevolleyballstats.domain.model.*

/**
 * DataVolley standardına uygun maç istatistik raporu oluşturur.
 *
 * Rapor içeriği:
 * - Oyuncu bazlı istatistikler (her aksiyon tipi × kalite)
 * - Takım toplam istatistikleri
 * - Set skorları
 * - Etkinlik ve verimlilik hesaplamaları
 */
class MatchReportGenerator {

    /**
     * Verilen aksiyonlardan tam bir maç raporu üretir.
     * Çift takım maçlarında både ev sahibi hem deplasman oyuncuları birlikte veya ayrı ayrı hesaplanır.
     */
    fun generateReport(
        match: Match,
        actions: List<Action>,
        players: List<Player>,
        setScores: List<Pair<Int, Int>>,
        awayPlayers: List<Player> = emptyList()
    ): MatchReport {
        val homeActions = if (!match.awayTeamId.isNullOrBlank()) {
            actions.filter { it.teamId == match.homeTeamId }
        } else {
            actions
        }
        val awayActions = if (!match.awayTeamId.isNullOrBlank()) {
            actions.filter { it.teamId == match.awayTeamId }
        } else {
            emptyList()
        }

        val homePlayerStats = generatePlayerStats(homeActions, players)
        val awayPlayerStats = if (awayPlayers.isNotEmpty()) {
            generatePlayerStats(awayActions, awayPlayers)
        } else {
            emptyList()
        }

        val homeTeamStats = generateTeamStats(homeActions)
        val awayTeamStats = if (awayActions.isNotEmpty()) generateTeamStats(awayActions) else TeamMatchStats()

        return MatchReport(
            matchId = match.id,
            homeTeamId = match.homeTeamId,
            awayTeamId = match.awayTeamId,
            homeTeamName = match.homeTeamName,
            awayTeamName = match.awayTeamName,
            homeSetsWon = match.homeSetsWon,
            awaySetsWon = match.awaySetsWon,
            setScores = setScores,
            playerStats = homePlayerStats,
            awayPlayerStats = awayPlayerStats,
            teamStats = homeTeamStats,
            awayTeamStats = awayTeamStats,
            totalActions = actions.size,
            matchDurationMs = (match.endedAt ?: 0L) - match.createdAt
        )
    }

    /**
     * Bir takımın oynadığı (bitmiş + yarım kalmış/kaydedilmiş) tüm maçların toplamından
     * kümülatif (genel) oyuncu, takım ve pasör dağılım raporu üretir.
     * Üretilen [MatchReport] doğrudan aynı rapor bileşenleriyle görüntülenebilir ve PDF olarak dışa aktarılabilir.
     */
    fun generateCumulativeTeamReport(
        team: Team,
        players: List<Player>,
        teamActions: List<Action>,
        matches: List<Match>
    ): MatchReport {
        val playerStats = generatePlayerStats(teamActions, players)
        val teamStats = generateTeamStats(teamActions)

        val finishedCount = matches.count { it.status == MatchStatus.FINISHED }
        val unfinishedCount = matches.size - finishedCount

        var totalSetsWon = 0
        var totalSetsLost = 0
        matches.forEach { m ->
            if (m.homeTeamId == team.id) {
                totalSetsWon += m.homeSetsWon
                totalSetsLost += m.awaySetsWon
            } else if (m.awayTeamId == team.id) {
                totalSetsWon += m.awaySetsWon
                totalSetsLost += m.homeSetsWon
            }
        }

        val matchSummaries = matches.map { m ->
            val isHome = m.homeTeamId == team.id
            CumulativeMatchSummary(
                matchId = m.id,
                opponentName = if (isHome) m.awayTeamName else m.homeTeamName,
                setsWon = if (isHome) m.homeSetsWon else m.awaySetsWon,
                setsLost = if (isHome) m.awaySetsWon else m.homeSetsWon,
                isFinished = m.status == MatchStatus.FINISHED
            )
        }

        val summarySetScores = matchSummaries.map { it.setsWon to it.setsLost }

        val subtitle = buildString {
            append("Tüm Maçlar (${matches.size} Maç")
            if (unfinishedCount > 0) append(": $finishedCount Tamamlanan, $unfinishedCount Devam Eden")
            append(")")
        }

        return MatchReport(
            matchId = "cumulative_${team.id}",
            homeTeamId = team.id,
            awayTeamId = null,
            homeTeamName = team.name,
            awayTeamName = subtitle,
            homeSetsWon = totalSetsWon,
            awaySetsWon = totalSetsLost,
            setScores = summarySetScores,
            playerStats = playerStats,
            awayPlayerStats = emptyList(),
            teamStats = teamStats,
            awayTeamStats = TeamMatchStats(),
            totalActions = teamActions.size,
            matchDurationMs = 0L,
            isCumulative = true,
            matchSummaries = matchSummaries
        )
    }

    /**
     * Her oyuncu için DataVolley formatında istatistik hesaplar.
     * Oyuncunun aksiyonu olmasa bile veya sadece kullanıcı notu olsa bile raporda yer alır.
     */
    private fun generatePlayerStats(
        actions: List<Action>,
        players: List<Player>
    ): List<PlayerMatchStats> {
        return players.map { player ->
            val playerActions = actions.filter { it.playerId == player.id }
            val generalActions = playerActions.filter { it.actionType == ActionType.GENERAL_POINT }
            val technicalFaults = generalActions
                .filter { !it.result.isCard && it.result.pointValue < 0 }
                .groupingBy { it.result }
                .eachCount()
            val cards = generalActions
                .filter { it.result.isCard }
                .groupingBy { it.result }
                .eachCount()

            PlayerMatchStats(
                player = player,
                serve = calculateActionStats(playerActions, ActionType.SERVE),
                reception = calculateActionStats(playerActions, ActionType.RECEIVE),
                attack = calculateActionStats(playerActions, ActionType.SPIKE),
                block = calculateActionStats(playerActions, ActionType.BLOCK),
                dig = calculateActionStats(playerActions, ActionType.DIG),
                set = calculateActionStats(playerActions, ActionType.SET),
                totalPoints = playerActions.count { it.result.pointValue > 0 },
                totalErrors = playerActions.count { it.result.pointValue < 0 },
                technicalFaults = technicalFaults,
                cards = cards
            )
        }
    }

    /**
     * Takım toplamı istatistik hesaplar.
     */
    private fun generateTeamStats(actions: List<Action>): TeamMatchStats {
        val playerActions = actions.filter { it.actionType != ActionType.GENERAL_POINT }
        val generalActions = actions.filter { it.actionType == ActionType.GENERAL_POINT }

        return TeamMatchStats(
            serve = calculateActionStats(playerActions, ActionType.SERVE),
            reception = calculateActionStats(playerActions, ActionType.RECEIVE),
            attack = calculateActionStats(playerActions, ActionType.SPIKE),
            block = calculateActionStats(playerActions, ActionType.BLOCK),
            dig = calculateActionStats(playerActions, ActionType.DIG),
            set = calculateActionStats(playerActions, ActionType.SET),
            totalPoints = actions.count { it.result.pointValue > 0 },
            totalErrors = actions.count { it.result.pointValue < 0 },
            opponentErrorBreakdown = generalActions
                .filter { !it.result.isCard && it.result.pointValue > 0 }
                .groupingBy { it.result }
                .eachCount(),
            teamFaultBreakdown = generalActions
                .filter { !it.result.isCard && it.result.pointValue < 0 }
                .groupingBy { it.result }
                .eachCount(),
            teamCards = generalActions
                .filter { it.result.isTeamCard }
                .groupingBy { it.result }
                .eachCount(),
            opponentCards = generalActions
                .filter { it.result.isOpponentCard }
                .groupingBy { it.result }
                .eachCount()
        )
    }

    /**
     * Tek bir aksiyon tipi için DataVolley sembol bazlı istatistik hesaplar.
     */
    private fun calculateActionStats(
        actions: List<Action>,
        actionType: ActionType
    ): ActionStats {
        val filtered = actions.filter { it.actionType == actionType }
        if (filtered.isEmpty()) return ActionStats()

        val perfect = filtered.count { it.result.dataVolleySymbol == "#" }  // Mükemmel
        val positive = filtered.count { it.result.dataVolleySymbol == "+" } // Pozitif
        val neutral = filtered.count { it.result.dataVolleySymbol == "!" }  // Nötr
        val negative = filtered.count { it.result.dataVolleySymbol == "-" } // Negatif
        val overpass = filtered.count { it.result.dataVolleySymbol == "/" } // Overpass
        val error = filtered.count { it.result.dataVolleySymbol == "=" }    // Hata

        val total = filtered.size

        // Etkinlik (Efficiency): (# + + - = - /) / Total * 100
        // Verimlilik (Positivity): (# + +) / Total * 100
        val efficiency = if (total > 0) {
            ((perfect + positive - error - overpass).toFloat() / total * 100)
        } else 0f

        val positivity = if (total > 0) {
            ((perfect + positive).toFloat() / total * 100)
        } else 0f

        return ActionStats(
            total = total,
            perfect = perfect,
            positive = positive,
            neutral = neutral,
            negative = negative,
            overpass = overpass,
            error = error,
            efficiency = efficiency,
            positivity = positivity
        )
    }
}

// ─── Veri Modelleri ───

data class CumulativeMatchSummary(
    val matchId: String,
    val opponentName: String,
    val setsWon: Int,
    val setsLost: Int,
    val isFinished: Boolean
)

/**
 * Tam maç raporu.
 */
data class MatchReport(
    val matchId: String,
    val homeTeamId: String = "",
    val awayTeamId: String? = null,
    val homeTeamName: String,
    val awayTeamName: String,
    val homeSetsWon: Int,
    val awaySetsWon: Int,
    val setScores: List<Pair<Int, Int>>,
    val playerStats: List<PlayerMatchStats>,
    val awayPlayerStats: List<PlayerMatchStats> = emptyList(),
    val teamStats: TeamMatchStats,
    val awayTeamStats: TeamMatchStats = TeamMatchStats(),
    val totalActions: Int,
    val matchDurationMs: Long,
    val isCumulative: Boolean = false,
    val matchSummaries: List<CumulativeMatchSummary> = emptyList()
) {
    val isDualTeam: Boolean get() = !awayTeamId.isNullOrBlank() && (awayPlayerStats.isNotEmpty() || awayTeamStats.totalActions > 0)
}

/**
 * Oyuncu bazlı maç istatistikleri.
 */
data class PlayerMatchStats(
    val player: Player,
    val serve: ActionStats,
    val reception: ActionStats,
    val attack: ActionStats,
    val block: ActionStats,
    val dig: ActionStats,
    val set: ActionStats,
    val totalPoints: Int,
    val totalErrors: Int,
    val technicalFaults: Map<ActionResult, Int> = emptyMap(),
    val cards: Map<ActionResult, Int> = emptyMap()
) {
    val totalTouches: Int
        get() = serve.total + reception.total + attack.total + block.total + dig.total + set.total

    val totalTechnicalFaults: Int
        get() = technicalFaults.values.sum()

    val totalCards: Int
        get() = cards.values.sum()

    val hasAnyActivity: Boolean
        get() = totalTouches > 0 || totalTechnicalFaults > 0 || totalCards > 0

    val netContribution: Int
        get() = totalPoints - totalErrors

    val overallPositiveCount: Int
        get() = listOf(serve, reception, attack, block, dig, set).sumOf { it.perfect + it.positive }

    val overallErrorCount: Int
        get() = listOf(serve, reception, attack, block, dig, set).sumOf { it.error + it.overpass }

    val overallPositivity: Float
        get() = if (totalTouches > 0) overallPositiveCount * 100f / totalTouches else 0f

    val overallEfficiency: Float
        get() = if (totalTouches > 0) (overallPositiveCount - overallErrorCount) * 100f / totalTouches else 0f

    /** Hata + Overpass/Bloklanma toplamı (üzerine oynanabilirlik göstergesi) */
    val totalVulnerabilities: Int
        get() = totalErrors + reception.overpass + reception.negative + attack.overpass

    /**
     * Oyuncunun öne çıkan analiz cümleleri — aksiyon sırasıyla alt alta listelenir:
     * Smaç → Karşılama → Servis → Blok → Savunma → Pas.
     */
    val scoutingNotes: List<String>
        get() {
            val notes = mutableListOf<String>()
            // 1. Smaç
            if (attack.total >= 2 && attack.positivity >= 50f) {
                notes.add("🔥 Smaç: Etkili Hücumcu (%${attack.positivity.toInt()} pozitif)")
            }
            if (attack.total >= 2 && (attack.error + attack.overpass) * 100 / attack.total >= 35) {
                notes.add("⚠️ Smaç: Hata Yatkın (${attack.error} hata, ${attack.overpass} bloklanma)")
            }
            // 2. Karşılama
            if (reception.total >= 2 && (reception.error + reception.overpass + reception.negative) * 100 / reception.total >= 40) {
                notes.add("🎯 Karşılama: Hedef (%${reception.positivity.toInt()} pozitif, ${reception.error} hata)")
            }
            // 3. Servis
            if (serve.perfect >= 2) {
                notes.add("🏐 Servis: Tehlikeli Servis (${serve.perfect} Ace)")
            }
            // 4. Blok
            if (block.perfect >= 2) {
                notes.add("🛡️ Blok: Güçlü Blok (${block.perfect} blok sayısı)")
            }
            // 5. Savunma
            if (dig.total >= 3 && dig.positivity >= 60f) {
                notes.add("💪 Savunma: Etkili Defans (%${dig.positivity.toInt()} pozitif)")
            }
            // 6. Pas
            if (set.total >= 5 && set.positivity >= 65f) {
                notes.add("🎯 Pas: Verimli Pas Dağıtımı (%${set.positivity.toInt()} pozitif)")
            }
            if (notes.isEmpty()) {
                val pos = player.position
                return listOf(
                    when {
                        pos == PlayerPosition.LIBERO || pos == PlayerPosition.SETTER -> when {
                            totalTouches == 0 -> "Standart performans"
                            overallPositivity >= 60f -> "İstikrarlı oyun (%${overallPositivity.toInt()} pozitif)"
                            overallPositivity < 35f -> "Gelişime açık (%${overallPositivity.toInt()} pozitif)"
                            else -> "Standart performans (%${overallPositivity.toInt()} pozitif)"
                        }
                        netContribution > 0 -> "Dengeli katkı (+$netContribution net)"
                        netContribution < 0 -> "Hata oranı yüksek ($netContribution net)"
                        else -> "Standart performans"
                    }
                )
            }
            return notes
        }

    val scoutingNote: String
        get() = scoutingNotes.joinToString("\n")
}

/**
 * Takım toplamı istatistikleri.
 */
data class TeamMatchStats(
    val serve: ActionStats = ActionStats(),
    val reception: ActionStats = ActionStats(),
    val attack: ActionStats = ActionStats(),
    val block: ActionStats = ActionStats(),
    val dig: ActionStats = ActionStats(),
    val set: ActionStats = ActionStats(),
    val totalPoints: Int = 0,
    val totalErrors: Int = 0,
    val opponentErrorBreakdown: Map<ActionResult, Int> = emptyMap(),
    val teamFaultBreakdown: Map<ActionResult, Int> = emptyMap(),
    val teamCards: Map<ActionResult, Int> = emptyMap(),
    val opponentCards: Map<ActionResult, Int> = emptyMap()
) {
    val totalActions: Int
        get() = serve.total + reception.total + attack.total + block.total + dig.total + set.total

    val teamFaultErrorCount: Int
        get() = teamFaultBreakdown.values.sum() + (teamCards[ActionResult.TEAM_RED_CARD] ?: 0)

    val hasGeneralEvents: Boolean
        get() = opponentErrorBreakdown.isNotEmpty() ||
            teamFaultBreakdown.isNotEmpty() ||
            teamCards.isNotEmpty() ||
            opponentCards.isNotEmpty()
}

/**
 * DataVolley sembol bazlı aksiyon istatistikleri.
 *
 * Her aksiyon tipi için (#, +, !, -, /, =) dağılımı ve
 * etkinlik/verimlilik yüzdeleri.
 */
data class ActionStats(
    val total: Int = 0,
    /** # — Mükemmel (Ace, Kill, Stuff Block, vb.) */
    val perfect: Int = 0,
    /** + — Pozitif */
    val positive: Int = 0,
    /** ! — Nötr */
    val neutral: Int = 0,
    /** - — Negatif */
    val negative: Int = 0,
    /** / — Overpass / Bloklanma */
    val overpass: Int = 0,
    /** = — Hata */
    val error: Int = 0,
    /** Etkinlik: (# + + - = - /) / Total × 100 */
    val efficiency: Float = 0f,
    /** Verimlilik: (# + +) / Total × 100 */
    val positivity: Float = 0f
)
