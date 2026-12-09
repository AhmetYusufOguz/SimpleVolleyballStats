package org.ahmetyusufoguz.simplevolleyballstats.domain.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import org.ahmetyusufoguz.simplevolleyballstats.R
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.ActionResult
import org.ahmetyusufoguz.simplevolleyballstats.domain.model.PlayerPosition
import java.io.File
import java.io.FileOutputStream

actual class ShareManager(private val context: Context) {

    actual fun shareText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "SVS Maç Raporu")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val chooser = Intent.createChooser(intent, "Raporu Paylaş").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        context.startActivity(chooser)
    }

    actual fun shareReportAsPdf(report: MatchReport, options: PdfExportOptions) {
        try {
            val pdfFile = generatePdfFile(report, options)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_SUBJECT, "${report.homeTeamName} vs ${report.awayTeamName} - Maç Raporu")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val chooser = Intent.createChooser(intent, "PDF Raporunu Paylaş / Kaydet").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
            // Herhangi bir hata olursa metin paylaşımına düş
            shareText(ReportFormatter.formatToShareableText(report))
        }
    }

    private fun generatePdfFile(report: MatchReport, options: PdfExportOptions): File {
        val isLandscape = options.pageLayout == PdfPageLayout.LANDSCAPE
        val pageWidth = if (isLandscape) 842 else 595   // Yatay geniş (16:10) veya Dikey A4 (pt)
        val pageHeight = if (isLandscape) 520 else 842
        val margin = 24f
        val fullPageRect = Rect(0, 0, pageWidth, pageHeight)

        val pdf = PdfDocument()
        var pageNumber = 1
        var currentPage = pdf.startPage(
            PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber)
                .setContentRect(fullPageRect)
                .create()
        )
        var canvas = currentPage.canvas
        var y = margin

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 18f
            color = Color.rgb(27, 94, 32)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 11f
            color = Color.rgb(90, 90, 90)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 13f
            color = Color.rgb(33, 33, 33)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10f
            color = Color.rgb(33, 33, 33)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 9.5f
            color = Color.rgb(55, 55, 55)
        }
        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 8.5f
            color = Color.rgb(80, 80, 80)
        }
        val compactBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 8.2f
            color = Color.rgb(33, 33, 33)
        }
        val compactSmallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 7.4f
            color = Color.rgb(80, 80, 80)
        }
        val boxFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.rgb(245, 247, 245)
        }
        val boxStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = Color.rgb(215, 222, 215)
        }

        fun ensureSpace(requiredHeight: Float) {
            if (y + requiredHeight > pageHeight - margin) {
                pdf.finishPage(currentPage)
                pageNumber++
                currentPage = pdf.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber)
                        .setContentRect(fullPageRect)
                        .create()
                )
                canvas = currentPage.canvas
                y = margin
            }
        }

        // ─── Üst Başlık ───
        canvas.drawText(
            "${report.homeTeamName}  ${report.homeSetsWon} - ${report.awaySetsWon}  ${report.awayTeamName}",
            margin,
            y + 18f,
            titlePaint
        )
        y += 26f

        if (report.isCumulative) {
            if (report.matchSummaries.isEmpty()) {
                canvas.drawText("Maç Sonuçları: Kayıtlı maç yok", margin, y + 10f, subtitlePaint)
                y += 18f
            } else {
                // Her satırda en fazla 3 maç olacak şekilde tüm maç sonuçlarını yazdır
                val chunks = report.matchSummaries.mapIndexed { idx, m ->
                    val statusTag = if (!m.isFinished) "*" else ""
                    "Maç ${idx + 1} (${m.opponentName}): ${m.setsWon}-${m.setsLost}$statusTag"
                }.chunked(if (isLandscape) 4 else 3)
                chunks.forEachIndexed { lineIdx, lineItems ->
                    val prefix = if (lineIdx == 0) "Maç Sonuçları:  " else "                        "
                    canvas.drawText(prefix + lineItems.joinToString("   |   "), margin, y + 10f, subtitlePaint)
                    y += 15f
                }
                y += 4f
            }
        } else {
            val setsStr = report.setScores.mapIndexed { idx, (h, a) -> "Set ${idx + 1}: $h-$a" }.joinToString("   |   ")
            canvas.drawText("Set Skorları:  $setsStr", margin, y + 10f, subtitlePaint)
            y += 22f
        }

        // Çizgi
        canvas.drawLine(margin, y, pageWidth - margin, y, boxStrokePaint)
        y += 14f

        // Yardımcı fonksiyon: bir takımın (ev veya deplasman) tam rapor bölümünü çizer
        fun drawTeamSection(
            teamName: String,
            teamStats: TeamMatchStats,
            players: List<PlayerMatchStats>
        ) {
            ensureSpace(140f)
            canvas.drawText("TAKIM & OYUNCU ANALİZİ: $teamName", margin, y + 12f, sectionPaint)
            y += 20f

            val halfWidth = (pageWidth - margin * 2 - 12f) / 2f

            // 1) Tehdit vs Hedef Kutusu (opsiyonel)
            if (options.showThreatsAndTargets) {
                val threats = players.filter { it.totalPoints > 0 }
                    .sortedWith(compareByDescending<PlayerMatchStats> { it.totalPoints }.thenByDescending { it.attack.positivity })
                    .take(3)
                val targets = players.filter { it.totalVulnerabilities > 0 }
                    .sortedWith(
                        compareByDescending<PlayerMatchStats> { it.reception.error + it.reception.overpass + it.reception.negative }
                            .thenByDescending { it.totalErrors }
                    )
                    .take(3)

                val boxHeight = 68f
                val leftRect = RectF(margin, y, margin + halfWidth, y + boxHeight)
                val rightRect = RectF(margin + halfWidth + 12f, y, pageWidth - margin, y + boxHeight)

                boxFillPaint.color = Color.rgb(235, 247, 236)
                canvas.drawRoundRect(leftRect, 8f, 8f, boxFillPaint)
                boxFillPaint.color = Color.rgb(253, 237, 237)
                canvas.drawRoundRect(rightRect, 8f, 8f, boxFillPaint)
                boxFillPaint.color = Color.rgb(245, 247, 245)

                boldPaint.color = Color.rgb(27, 94, 32)
                canvas.drawText("Tehdit", leftRect.left + 8f, leftRect.top + 14f, boldPaint)
                boldPaint.color = Color.rgb(198, 40, 40)
                canvas.drawText("Hedef", rightRect.left + 8f, rightRect.top + 14f, boldPaint)
                boldPaint.color = Color.rgb(33, 33, 33)

                if (threats.isEmpty()) {
                    canvas.drawText("- Kayıtlı sayı yok", leftRect.left + 8f, leftRect.top + 30f, smallPaint)
                } else {
                    threats.forEachIndexed { idx, p ->
                        val pos = p.player.position?.shortName?.let { " [$it]" } ?: ""
                        val nm = p.player.name.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                        val line = "• #${p.player.number}$nm$pos: ${p.totalPoints} Sayı (Smaç:${p.attack.perfect} Blk:${p.block.perfect} Ace:${p.serve.perfect})"
                        canvas.drawText(line, leftRect.left + 8f, leftRect.top + 30f + idx * 13f, smallPaint)
                    }
                }

                if (targets.isEmpty()) {
                    canvas.drawText("- Belirgin hata yok", rightRect.left + 8f, rightRect.top + 30f, smallPaint)
                } else {
                    targets.forEachIndexed { idx, p ->
                        val pos = p.player.position?.shortName?.let { " [$it]" } ?: ""
                        val nm = p.player.name.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                        val recWeak = p.reception.error + p.reception.overpass + p.reception.negative
                        val recText = if (p.reception.total > 0) "Manşet aksama:$recWeak/${p.reception.total}" else ""
                        val line = "• #${p.player.number}$nm$pos: ${p.totalErrors} Hata $recText"
                        canvas.drawText(line, rightRect.left + 8f, rightRect.top + 30f + idx * 13f, smallPaint)
                    }
                }

                y += boxHeight + 12f
            }

            // 2) Takım Sayı & Hata Pasta Grafikleri
            ensureSpace(90f)
            val teamRect = RectF(margin, y, pageWidth - margin, y + 78f)
            canvas.drawRoundRect(teamRect, 8f, 8f, boxFillPaint)
            canvas.drawRoundRect(teamRect, 8f, 8f, boxStrokePaint)

            val pointSlices = listOf(
                Triple("Smaç", teamStats.attack.perfect, Color.rgb(30, 136, 229)),
                Triple("Blok", teamStats.block.perfect, Color.rgb(142, 36, 170)),
                Triple("Ace", teamStats.serve.perfect, Color.rgb(67, 160, 71)),
                Triple(
                    "Diğer",
                    (teamStats.totalPoints - teamStats.attack.perfect - teamStats.block.perfect - teamStats.serve.perfect).coerceAtLeast(0),
                    Color.rgb(251, 140, 0)
                )
            ).filter { it.second > 0 }

            val teamQualitySlices = listOf(
                Triple("# Sayı/Mük.", teamStats.attack.perfect + teamStats.serve.perfect + teamStats.block.perfect + teamStats.reception.perfect + teamStats.dig.perfect + teamStats.set.perfect, Color.rgb(27, 94, 32)),
                Triple("+ Pozitif", teamStats.attack.positive + teamStats.serve.positive + teamStats.block.positive + teamStats.reception.positive + teamStats.dig.positive + teamStats.set.positive, Color.rgb(67, 160, 71)),
                Triple("!/- Nötr/Neg", teamStats.attack.neutral + teamStats.attack.negative + teamStats.reception.neutral + teamStats.reception.negative + teamStats.serve.neutral + teamStats.serve.negative, Color.rgb(251, 140, 0)),
                Triple("=/ Hata/Blok", teamStats.totalErrors + teamStats.attack.overpass + teamStats.reception.overpass, Color.rgb(198, 40, 40))
            ).filter { it.second > 0 }

            drawPieWithLegendOnCanvas(
                canvas = canvas,
                title = "$teamName Sayı Dağılımı (${teamStats.totalPoints})",
                slices = pointSlices,
                startX = teamRect.left + 10f,
                startY = teamRect.top + 10f,
                diameter = 54f,
                boldPaint = boldPaint,
                smallPaint = smallPaint
            )

            drawPieWithLegendOnCanvas(
                canvas = canvas,
                title = "$teamName Genel Kalite (${teamStats.totalActions})",
                slices = teamQualitySlices,
                startX = teamRect.left + halfWidth + 10f,
                startY = teamRect.top + 10f,
                diameter = 54f,
                boldPaint = boldPaint,
                smallPaint = smallPaint
            )

            y += 90f

            if (teamStats.hasGeneralEvents) {
                val eventLines = mutableListOf<String>()
                if (teamStats.opponentErrorBreakdown.isNotEmpty()) {
                    val items = teamStats.opponentErrorBreakdown.entries.joinToString(", ") { "${it.key.displayName}: ${it.value}" }
                    eventLines.add("Rakip Hataları (+): $items")
                }
                if (teamStats.teamFaultBreakdown.isNotEmpty()) {
                    val items = teamStats.teamFaultBreakdown.entries.joinToString(", ") { "${it.key.displayName}: ${it.value}" }
                    eventLines.add("Kural Hataları (-): $items")
                }
                val allCards = teamStats.teamCards.entries + teamStats.opponentCards.entries
                if (allCards.isNotEmpty()) {
                    val items = allCards.joinToString(", ") { "${it.key.displayName}: ${it.value}" }
                    eventLines.add("Kartlar: $items")
                }
                if (eventLines.isNotEmpty()) {
                    val evBoxH = 14f + eventLines.size * 12.5f
                    ensureSpace(evBoxH + 10f)
                    val evRect = RectF(margin, y, pageWidth - margin, y + evBoxH)
                    canvas.drawRoundRect(evRect, 8f, 8f, boxFillPaint)
                    canvas.drawRoundRect(evRect, 8f, 8f, boxStrokePaint)
                    var evY = evRect.top + 14f
                    eventLines.forEach { line ->
                        canvas.drawText(line, evRect.left + 10f, evY, bodyPaint)
                        evY += 12.5f
                    }
                    y += evBoxH + 10f
                }
            }

            // 3) Oyuncu Kartları (opsiyonel)
            if (options.includePlayerDetails) {
                val filteredPlayers = if (options.hideZeroActionPlayers) {
                    players.filter { it.hasAnyActivity }
                } else {
                    players
                }

                val sortedPlayers = when (options.playerSortOrder) {
                    PdfPlayerSortOrder.JERSEY_NUMBER -> filteredPlayers.sortedBy { it.player.number }
                    PdfPlayerSortOrder.MOST_POINTS -> filteredPlayers.sortedWith(
                        compareByDescending<PlayerMatchStats> { it.totalPoints }.thenByDescending { it.totalTouches }
                    )
                    PdfPlayerSortOrder.MOST_ACTIONS -> filteredPlayers.sortedWith(
                        compareByDescending<PlayerMatchStats> { it.totalTouches }.thenByDescending { it.totalPoints }
                    )
                }

                sortedPlayers.forEach { p ->
                    val fixedSkills = listOf(
                        "Smaç" to p.attack,
                        "Karşılama" to p.reception,
                        "Servis" to p.serve,
                        "Blok" to p.block,
                        "Savunma" to p.dig,
                        "Pas" to p.set
                    )

                    val hasUserNote = options.includePlayerNotes && !p.player.notes.isNullOrBlank()
                    val faultCardParts = p.technicalFaults.entries.map { "${it.key.displayName} (${it.value})" } +
                        p.cards.entries.map { "${it.key.displayName} (${it.value})" }
                    val hasFaultsOrCards = faultCardParts.isNotEmpty()
                    val noteLines = p.scoutingNotes
                    val noteBlockHeight = noteLines.size * 11.5f
                    val faultCardHeight = if (hasFaultsOrCards) 13f else 0f
                    val userNoteHeight = if (hasUserNote) 14f else 0f
                    val headerHeight = 24f + noteBlockHeight + faultCardHeight + userNoteHeight + 4f
                    val skillsPerRow = if (isLandscape) 6 else 3
                    val rowsOfCharts = if (isLandscape) 1 else 2
                    val chartRowHeight = if (isLandscape) 56f else 64f
                    val cardHeight = headerHeight + rowsOfCharts * chartRowHeight
                    ensureSpace(cardHeight + 10f)

                    val cardRect = RectF(margin, y, pageWidth - margin, y + cardHeight)
                    canvas.drawRoundRect(cardRect, 8f, 8f, boxFillPaint)
                    canvas.drawRoundRect(cardRect, 8f, 8f, boxStrokePaint)

                    val posLabel = p.player.position?.let { " [${it.shortName} - ${it.displayName}]" } ?: ""
                    val playerName = p.player.name.ifBlank { "Oyuncu #${p.player.number}" }
                    val netStr = if (p.netContribution > 0) "+${p.netContribution}" else "${p.netContribution}"
                    val overallPosStr = if (p.totalTouches > 0) "%${p.overallPositivity.toInt()}" else "-"
                    val metricsSummary = when (options.playerMetricMode) {
                        PdfPlayerMetricMode.POINTS_AND_NET ->
                            "Sayı: ${p.totalPoints}  |  Hata: ${p.totalErrors}  |  Net: $netStr  |  Toplam: ${p.totalTouches}"
                        PdfPlayerMetricMode.GENERAL_POSITIVITY ->
                            "Poz: $overallPosStr (${p.overallPositiveCount}/${p.totalTouches})  |  Sayı: ${p.totalPoints}  |  Hata: ${p.totalErrors}"
                        PdfPlayerMetricMode.ROLE_BASED -> when (p.player.position) {
                            PlayerPosition.LIBERO -> {
                                val defTotal = p.reception.total + p.dig.total
                                val defPos = p.reception.perfect + p.reception.positive +
                                    p.dig.perfect + p.dig.positive
                                val defPct = if (defTotal > 0) "%${defPos * 100 / defTotal}" else "-"
                                "Manşet/Sav: $defPct  |  Poz: $overallPosStr  |  Hata: ${p.totalErrors}  |  Top: ${p.totalTouches}"
                            }
                            PlayerPosition.SETTER -> {
                                val setPct = if (p.set.total > 0) "%${p.set.positivity.toInt()}" else "-"
                                "Pas: $setPct  |  Poz: $overallPosStr  |  Sayı: ${p.totalPoints}  |  Hata: ${p.totalErrors}  |  Top: ${p.totalTouches}"
                            }
                            else ->
                                "Sayı: ${p.totalPoints}  |  Hata: ${p.totalErrors}  |  Net: $netStr  |  Poz: $overallPosStr  |  Top: ${p.totalTouches}"
                        }
                    }

                    canvas.drawText(
                        "#${p.player.number} $playerName$posLabel   •   $metricsSummary",
                        cardRect.left + 10f,
                        cardRect.top + 15f,
                        boldPaint
                    )
                    var lineY = cardRect.top + 27f
                    noteLines.forEach { line ->
                        canvas.drawText(line, cardRect.left + 10f, lineY, bodyPaint)
                        lineY += 11.5f
                    }
                    if (hasFaultsOrCards) {
                        boldPaint.color = Color.rgb(183, 28, 28)
                        canvas.drawText(
                            "Kural / Kart: ${faultCardParts.joinToString("  •  ")}",
                            cardRect.left + 10f,
                            lineY + 1f,
                            boldPaint
                        )
                        boldPaint.color = Color.rgb(33, 33, 33)
                        lineY += 13f
                    }
                    if (hasUserNote) {
                        boldPaint.color = Color.rgb(27, 94, 32)
                        canvas.drawText(
                            "Oyuncu Notu: ${p.player.notes}",
                            cardRect.left + 10f,
                            lineY + 2f,
                            boldPaint
                        )
                        boldPaint.color = Color.rgb(33, 33, 33)
                    }

                    val colWidth = (cardRect.width() - 20f) / skillsPerRow.toFloat()
                    fixedSkills.forEachIndexed { idx, (name, st) ->
                        val row = idx / skillsPerRow
                        val col = idx % skillsPerRow
                        val cx = cardRect.left + 10f + col * colWidth
                        val cy = cardRect.top + headerHeight - 2f + row * chartRowHeight

                        val label = if (st.total > 0) "$name (${st.total} • %${st.positivity.toInt()})" else "$name (0)"

                        val slices = listOf(
                            Triple("#", st.perfect, Color.rgb(27, 94, 32)),
                            Triple("+", st.positive, Color.rgb(67, 160, 71)),
                            Triple("!", st.neutral, Color.rgb(251, 192, 45)),
                            Triple("-", st.negative, Color.rgb(251, 140, 0)),
                            Triple("/", st.overpass, Color.rgb(229, 57, 53)),
                            Triple("=", st.error, Color.rgb(93, 64, 55))
                        ).filter { it.second > 0 }

                        drawPieWithLegendOnCanvas(
                            canvas = canvas,
                            title = label,
                            slices = slices,
                            startX = cx,
                            startY = cy,
                            diameter = if (isLandscape) 35f else 42f,
                            boldPaint = if (isLandscape) compactBoldPaint else boldPaint,
                            smallPaint = if (isLandscape) compactSmallPaint else smallPaint
                        )
                    }

                    y += cardHeight + 8f
                }
            }

            y += 10f
        }

        // Ev sahibi takım analizini çiz
        if (!report.isDualTeam || options.teamFilter != PdfTeamFilter.AWAY_ONLY) {
            drawTeamSection(report.homeTeamName, report.teamStats, report.playerStats)
        }

        // Çift takım maçıysa deplasman takım analizini de çiz
        if (report.isDualTeam && options.teamFilter != PdfTeamFilter.HOME_ONLY) {
            drawTeamSection(report.awayTeamName, report.awayTeamStats, report.awayPlayerStats)
        }

        // DataVolley Sembol Tablosu (opsiyonel, varsayılan açık)
        if (options.includeDataVolleyGuide) {
            ensureSpace(if (isLandscape) 208f else 268f)
            y = drawDataVolleyGuideOnCanvas(
                canvas = canvas,
                startX = margin,
                startY = y,
                contentWidth = pageWidth - margin * 2,
                sectionPaint = sectionPaint
            )
            y += 10f
        }

        // Son sayfanın sağ altına imza: [ikon] SVS-AYO月 vX.X.X
        ensureSpace(28f)
        val sigText = org.ahmetyusufoguz.simplevolleyballstats.domain.model.APP_SIGNATURE
        val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10f
            color = Color.rgb(55, 55, 55)
        }
        val sigTextWidth = sigPaint.measureText(sigText)
        val iconSize = 18f
        val footerY = (pageHeight - margin - 6f).coerceAtLeast(y + 14f)
        val textX = pageWidth - margin - sigTextWidth
        val iconX = textX - iconSize - 6f
        val iconBitmap: Bitmap? = try {
            BitmapFactory.decodeResource(context.resources, R.drawable.svs_report_icon)
                ?: androidx.core.content.ContextCompat.getDrawable(context, R.mipmap.ic_launcher)?.let { drawable ->
                    val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                    val c = Canvas(bmp)
                    drawable.setBounds(0, 0, c.width, c.height)
                    drawable.draw(c)
                    bmp
                }
        } catch (_: Exception) { null }
        if (iconBitmap != null) {
            val iconTop = footerY - 3.5f - iconSize / 2f
            val destRect = RectF(iconX, iconTop, iconX + iconSize, iconTop + iconSize)
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(iconBitmap, null, destRect, bitmapPaint)
            iconBitmap.recycle()
        }
        canvas.drawText(sigText, textX, footerY, sigPaint)

        pdf.finishPage(currentPage)

        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeHome = report.homeTeamName.replace(Regex("[^a-zA-Z0-9ğüşöçıİĞÜŞÖÇ]"), "_")
        val safeAway = report.awayTeamName.replace(Regex("[^a-zA-Z0-9ğüşöçıİĞÜŞÖÇ]"), "_")
        val outFile = File(reportsDir, "SVS_${safeHome}_vs_${safeAway}.pdf")
        FileOutputStream(outFile).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
        return outFile
    }

    private fun drawPieWithLegendOnCanvas(
        canvas: Canvas,
        title: String,
        slices: List<Triple<String, Int, Int>>,
        startX: Float,
        startY: Float,
        diameter: Float,
        boldPaint: Paint,
        smallPaint: Paint
    ) {
        canvas.drawText(title, startX, startY + 9f, boldPaint)
        val isCompact = diameter < 40f
        val pieTop = startY + if (isCompact) 12f else 14f
        val legendGap = if (isCompact) 4.5f else 6f
        val legendRowStep = if (isCompact) 9.2f else 10.5f
        val oval = RectF(startX, pieTop, startX + diameter, pieTop + diameter)
        val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        val total = slices.sumOf { it.second }
        if (total <= 0) {
            slicePaint.color = Color.rgb(210, 214, 210)
            canvas.drawArc(oval, 0f, 360f, true, slicePaint)
            slicePaint.color = Color.rgb(245, 247, 245)
            val holeMargin = diameter * 0.27f
            canvas.drawOval(
                RectF(
                    oval.left + holeMargin,
                    oval.top + holeMargin,
                    oval.right - holeMargin,
                    oval.bottom - holeMargin
                ),
                slicePaint
            )
            val legendX = startX + diameter + legendGap
            canvas.drawText("Veri yok", legendX, pieTop + diameter / 2f + 3f, smallPaint)
            return
        } else {
            var angle = -90f
            slices.forEach { (_, count, colorInt) ->
                val sweep = (count.toFloat() / total.toFloat()) * 360f
                slicePaint.color = colorInt
                canvas.drawArc(oval, angle, sweep, true, slicePaint)
                angle += sweep
            }
            // Ortasına küçük beyaz daire (Donut görünümü)
            slicePaint.color = Color.rgb(245, 247, 245)
            val holeMargin = diameter * 0.27f
            canvas.drawOval(
                RectF(
                    oval.left + holeMargin,
                    oval.top + holeMargin,
                    oval.right - holeMargin,
                    oval.bottom - holeMargin
                ),
                slicePaint
            )
        }

        // Yanına Legend
        val legendX = startX + diameter + legendGap
        slices.take(4).forEachIndexed { idx, (label, count, colorInt) ->
            val ly = pieTop + 9f + idx * legendRowStep
            slicePaint.color = colorInt
            canvas.drawCircle(legendX + 3f, ly - 3f, 3f, slicePaint)
            val pct = if (total > 0) (count * 100 / total) else 0
            canvas.drawText("$label: $count (%$pct)", legendX + 9f, ly, smallPaint)
        }
    }

    private fun drawDataVolleyGuideOnCanvas(
        canvas: Canvas,
        startX: Float,
        startY: Float,
        contentWidth: Float,
        sectionPaint: Paint
    ): Float {
        val wide = contentWidth >= 700f
        var y = startY
        canvas.drawText("DATAVOLLEY SEMBOL VE BAŞARI ORANLARI REHBERİ", startX, y + 12f, sectionPaint)
        y += 18f

        val actionColW = if (wide) 96f else 82f
        val symColW = (contentWidth - actionColW) / 6f

        data class PdfCol(
            val symbol: String,
            val title: String,
            val bgColor: Int,
            val textColor: Int = Color.WHITE,
            val tintColor: Int? = null
        )

        val cols = listOf(
            PdfCol("#", "Mükemmel", Color.rgb(27, 94, 32)),
            PdfCol("+", "Pozitif", Color.rgb(46, 125, 50)),
            PdfCol("!", "Nötr / Taktik", Color.rgb(251, 192, 45), textColor = Color.rgb(31, 31, 31)),
            PdfCol("-", "Negatif", Color.rgb(230, 81, 0)),
            PdfCol("/", "Blok / Overpass", Color.rgb(198, 40, 40), tintColor = Color.argb(28, 198, 40, 40)),
            PdfCol("=", "Doğrudan Hata", Color.rgb(78, 52, 46))
        )

        val rows = listOf(
            "1. Karşılama" to listOf(
                "Pasörün tam kafasına (A Manşet)",
                "Rahat pas, en az 3 opsiyon (B Manşet)",
                "Pasör yerinden çıktı, 2 opsiyon (C)",
                "3m dışından zor pas (Tek opsiyon)",
                "Manşet direkt rakibe kaçtı (Overpass)",
                "Servisten direkt sayı yendi (Ace)"
            ),
            "2. Servis" to listOf(
                "Doğrudan sayı olan servis (Ace)",
                "Rakip pasörü fileden uzaklaştıran",
                "Rakibi biraz zorlayan servis",
                "Çok kolay servis, A manşet geldi",
                "---------",
                "Fileye takılan veya auta çıkan servis"
            ),
            "3. Hücum / Smaç" to listOf(
                "Doğrudan sayı olan hücum (Kill)",
                "Sayı olmayan ama zor savunulan smaç",
                "Bloktan sekip bizde kalan (Re-attack)",
                "Rakibin kolay çıkarıp hücum ettiği",
                "Rakip bloka takılıp sayı kaybı",
                "Topun fileye veya auta vurulması"
            ),
            "4. Dig (Savunma)" to listOf(
                "Zor topu pasöre mükemmel çıkarma",
                "Güçlü smacı çıkarıp karşı hücum",
                "---------",
                "Top havada ama hücum kurulamadı",
                "Savunulan top rakibe hediye (Free)",
                "Gelen smacın çıkarılamaması"
            ),
            "5. Set / Pas" to listOf(
                "Bloksuz / net sayı şansı veren pas",
                "Bloka karşı avantajlı rahat pas",
                "---------",
                "Hücumcuyu çok kötü bırakan pas",
                "---------",
                "Taşıma, çift vuruş veya hatalı pas"
            ),
            "6. Block" to listOf(
                "Doğrudan blok sayısı (Stuff block)",
                "Bloktan rakip sahaya zor seken top",
                "Bloktan sekip devam (Rebound)",
                "Blok-out ile rakibe sayı verilmesi",
                "---------",
                "File teması veya orta çizgi ihlali"
            )
        )

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
            color = Color.rgb(195, 202, 195)
        }
        val headerSymPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10.5f
            textAlign = Paint.Align.CENTER
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 6.5f
            textAlign = Paint.Align.CENTER
        }
        val actionTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 7f
            color = Color.rgb(33, 33, 33)
        }
        val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = if (wide) 7f else 6.5f
            color = Color.rgb(48, 48, 48)
        }

        // Başlık satırı
        val headerH = if (wide) 24f else 26f
        fillPaint.color = Color.rgb(232, 236, 232)
        val actionHdrRect = RectF(startX, y, startX + actionColW, y + headerH)
        canvas.drawRect(actionHdrRect, fillPaint)
        canvas.drawRect(actionHdrRect, borderPaint)
        canvas.drawText("Aksiyon", startX + 6f, y + if (wide) 15f else 16f, actionTextPaint)

        cols.forEachIndexed { idx, col ->
            val cx = startX + actionColW + idx * symColW
            val rect = RectF(cx, y, cx + symColW, y + headerH)
            fillPaint.color = col.bgColor
            canvas.drawRect(rect, fillPaint)
            canvas.drawRect(rect, borderPaint)
            headerSymPaint.color = col.textColor
            headerSubPaint.color = col.textColor
            canvas.drawText(col.symbol, cx + symColW / 2f, y + 11.5f, headerSymPaint)
            canvas.drawText(col.title, cx + symColW / 2f, y + 20f, headerSubPaint)
        }
        y += headerH

        // 6 Veri satırı
        val rowH = if (wide) 24f else 30f
        val lineStep = if (wide) 8.5f else 8f
        rows.forEachIndexed { rIdx, (actTitle, cells) ->
            val rowBg = if (rIdx % 2 == 0) Color.WHITE else Color.rgb(246, 248, 246)
            val actRect = RectF(startX, y, startX + actionColW, y + rowH)
            fillPaint.color = rowBg
            canvas.drawRect(actRect, fillPaint)
            canvas.drawRect(actRect, borderPaint)
            drawWrappedText(canvas, actTitle, startX + 4f, y + 11f, actionColW - 8f, lineStep, actionTextPaint)

            cells.forEachIndexed { cIdx, cellText ->
                val cx = startX + actionColW + cIdx * symColW
                val cellRect = RectF(cx, y, cx + symColW, y + rowH)
                fillPaint.color = rowBg
                canvas.drawRect(cellRect, fillPaint)
                cols[cIdx].tintColor?.let { tint ->
                    fillPaint.color = tint
                    canvas.drawRect(cellRect, fillPaint)
                }
                canvas.drawRect(cellRect, borderPaint)
                drawWrappedText(canvas, cellText, cx + 3f, y + 9.5f, symColW - 6f, lineStep, cellTextPaint)
            }
            y += rowH
        }

        // Alt formül satırı
        y += 11f
        val formulaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 7.5f
            color = Color.rgb(85, 85, 85)
        }
        canvas.drawText(
            "Pozitiflik (Pos %): (# + +) ÷ Toplam Aksiyon     |     Verimlilik (Eff %): ((# + +) − (= + /)) ÷ Toplam Aksiyon",
            startX,
            y,
            formulaPaint
        )
        return y
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint
    ) {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = w
            }
        }
        if (current.isNotEmpty()) lines.add(current)

        var ly = startY
        lines.take(3).forEach { line ->
            canvas.drawText(line, x, ly, paint)
            ly += lineHeight
        }
    }
}
