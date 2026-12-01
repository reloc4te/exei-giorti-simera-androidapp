package gr.giorti.simera.data.today

import gr.giorti.simera.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/**
 * Live "who celebrates today" list from the eortologio.gr RSS feed. The offline calendar
 * is the source of truth for the app; this feed only enriches the home screen with the
 * site's own list for today, and is cached for the day.
 */
class TodayFeed(private val settings: SettingsRepository) {

    suspend fun namesFor(today: LocalDate): List<String>? {
        settings.cachedTodayFeed()?.let { cached ->
            val (date, names) = cached.split('|', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            if (date == today.toString() && names.isNotBlank()) return names.split(',')
        }
        val fetched = runCatching { fetch() }.getOrNull() ?: return null
        if (fetched.isNotEmpty()) settings.setCachedTodayFeed("$today|${fetched.joinToString(",")}")
        return fetched
    }

    private suspend fun fetch(): List<String> = withContext(Dispatchers.IO) {
        val conn = URL(FEED_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 8_000
        conn.readTimeout = 8_000
        conn.setRequestProperty("User-Agent", "ExeiGiortiSimera-Android")
        try {
            val xml = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parse(xml)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val FEED_URL = "https://www.eortologio.gr/rss/si_el.xml"

        /** Extracts names from "<title>►►γιορτάζουν σήμερα Δευ 30 Νοε 2026: Ανδρέας, Αντρέας</title>". */
        fun parse(xml: String): List<String> {
            val item = xml.substringAfter("<item>", "")
            val title = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL)
                .find(item)?.groupValues?.get(1) ?: return emptyList()
            val list = title.substringAfter(':', "")
            return list.split(',').map { it.trim() }.filter { it.isNotEmpty() && !it.contains('<') }
        }
    }
}
