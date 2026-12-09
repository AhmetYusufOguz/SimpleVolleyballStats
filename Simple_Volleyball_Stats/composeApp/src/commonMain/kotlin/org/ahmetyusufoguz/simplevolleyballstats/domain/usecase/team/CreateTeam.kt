package org.ahmetyusufoguz.simplevolleyballstats.domain.usecase.team

/**
 * Kullanıcının "4 7 10 12 15 18" veya "4,7,10,12,15,18" şeklinde girdiği metinden
 * geçerli (1..99) ve tekrarsız forma numaralarını sırasıyla ayıklar.
 */
object JerseyNumberParser {
    fun parse(input: String): List<Int> {
        if (input.isBlank()) return emptyList()
        return input
            .split(Regex("[^0-9]+"))
            .mapNotNull { token -> token.toIntOrNull()?.takeIf { it in 1..99 } }
            .distinct()
    }
}
