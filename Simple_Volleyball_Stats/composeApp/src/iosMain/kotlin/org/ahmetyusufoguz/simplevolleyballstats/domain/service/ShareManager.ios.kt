package org.ahmetyusufoguz.simplevolleyballstats.domain.service

actual class ShareManager {
    actual fun shareText(text: String) {}
    actual fun shareReportAsPdf(report: MatchReport, options: PdfExportOptions) {}
}
