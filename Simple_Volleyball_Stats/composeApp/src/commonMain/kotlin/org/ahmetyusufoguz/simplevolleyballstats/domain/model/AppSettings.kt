package org.ahmetyusufoguz.simplevolleyballstats.domain.model

const val APP_VERSION = "1.10.0"
const val APP_SIGNATURE = "SVS-AYO月 v$APP_VERSION"

enum class AppLanguage(val code: String, val displayName: String) {
    TURKISH("tr", "Türkçe"),
    ENGLISH("en", "English");

    companion object {
        fun fromCode(code: String): AppLanguage {
            return entries.find { it.code == code } ?: TURKISH
        }
    }
}


data class AppSettings(
    val theme: org.ahmetyusufoguz.simplevolleyballstats.presentation.theme.AppTheme =
        org.ahmetyusufoguz.simplevolleyballstats.presentation.theme.AppTheme.LIGHT,
    val language: AppLanguage = AppLanguage.TURKISH,
    /** Akıllı otomatik oyuncu/takım seçimi (manşet sonrası pasör, servis sonrası rakip vb.) */
    val smartSelection: Boolean = true,
    /** Maç formatı: 3 set (2 set kazanan) veya 5 set (3 set kazanan) */
    val maxSets: Int = 5,
    /** Normal setlerin bitiş sayısı (25, 21 veya 15; final/tie-break seti her zaman 15 sayıdır) */
    val setTargetScore: Int = 25
)