package org.ahmetyusufoguz.simplevolleyballstats.domain.service

enum class PdfPlayerSortOrder(val label: String) {
    JERSEY_NUMBER("Forma No"),
    MOST_POINTS("En Çok Sayı"),
    MOST_ACTIONS("En Çok Aksiyon")
}

enum class PdfTeamFilter(val label: String) {
    BOTH("Her İki Takım"),
    HOME_ONLY("Sadece Ev Sahibi"),
    AWAY_ONLY("Sadece Deplasman")
}

enum class PdfPlayerMetricMode(val label: String) {
    ROLE_BASED("Mevkiye Göre"),
    GENERAL_POSITIVITY("Genel Pozitif %"),
    POINTS_AND_NET("Klasik (Sayı/Net)")
}

enum class PdfPageLayout(val label: String) {
    LANDSCAPE("Yatay (Geniş)"),
    PORTRAIT("Dikey (A4)")
}

data class PdfExportOptions(
    val showThreatsAndTargets: Boolean = true,
    val includePlayerNotes: Boolean = true,
    val playerSortOrder: PdfPlayerSortOrder = PdfPlayerSortOrder.MOST_POINTS,
    val hideZeroActionPlayers: Boolean = false,
    val includePlayerDetails: Boolean = true,
    val includeDataVolleyGuide: Boolean = true,
    val teamFilter: PdfTeamFilter = PdfTeamFilter.BOTH,
    val playerMetricMode: PdfPlayerMetricMode = PdfPlayerMetricMode.ROLE_BASED,
    val pageLayout: PdfPageLayout = PdfPageLayout.LANDSCAPE
)

expect class ShareManager {
    fun shareText(text: String)
    fun shareReportAsPdf(report: MatchReport, options: PdfExportOptions = PdfExportOptions())
}
