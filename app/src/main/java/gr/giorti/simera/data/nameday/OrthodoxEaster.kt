package gr.giorti.simera.data.nameday

import java.time.LocalDate

object OrthodoxEaster {
    private val cache = HashMap<Int, LocalDate>()

    /** Orthodox Easter as a Gregorian date (Meeus' Julian algorithm + 13 days). Valid 1900–2099. */
    fun of(year: Int): LocalDate = synchronized(cache) {
        cache.getOrPut(year) {
            val a = year % 4
            val b = year % 7
            val c = year % 19
            val d = (19 * c + 15) % 30
            val e = (2 * a + 4 * b - d + 34) % 7
            val month = (d + e + 114) / 31
            val day = (d + e + 114) % 31 + 1
            LocalDate.of(year, month, day).plusDays(13)
        }
    }
}
