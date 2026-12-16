package chinendar

import java.time.*

data class Eclipse(val peak: Instant, val code: String)

object Eclipses {
    private val catalog by lazy {
        requireNotNull(Eclipses::class.java.getResourceAsStream("/eclipses.csv"))
            .bufferedReader().useLines { lines ->
                lines.map { Eclipse(Instant.ofEpochSecond(it.substringBefore(',').toLong()), it.substringAfter(',')) }.toList()
            }
    }

    // Include the entire selected civil day, even after the maximum.
    fun from(day: LocalDate, zone: ZoneId): List<Eclipse> {
        val start = day.atStartOfDay(zone).toInstant()
        val index = catalog.binarySearchBy(start) { it.peak }
        return catalog.asSequence().drop(if (index < 0) -index-1 else index)
            .distinctBy { it.code.first() }.take(2).toList()
    }
}
