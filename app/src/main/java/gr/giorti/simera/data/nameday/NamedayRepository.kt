package gr.giorti.simera.data.nameday

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

/**
 * Offline nameday calendar built from www.eortologio.gr (see tools/build_namedays.py).
 * Movable feasts are computed from Orthodox Easter, so the data works for any year.
 */
class NamedayRepository private constructor(
    val entries: List<NamedayEntry>,
    private val noNamedayKeys: Set<String>,
) {
    private val byId = entries.associateBy { it.id }
    private val byKey: Map<String, List<NamedayEntry>> = run {
        val map = HashMap<String, MutableList<NamedayEntry>>()
        for (e in entries) for (n in e.names) {
            val list = map.getOrPut(GreekText.key(n)) { mutableListOf() }
            if (e !in list) list += e
        }
        map
    }
    private val byYear = HashMap<Int, Map<LocalDate, List<NamedayEntry>>>()

    fun entry(id: Int): NamedayEntry? = byId[id]

    /** Entries whose names match a token of the person's full name (first matching token wins). */
    fun matchesFor(fullName: String): List<NamedayEntry> {
        for (token in GreekText.nameTokens(fullName)) {
            val found = byKey[GreekText.key(token)]
            if (!found.isNullOrEmpty()) return found
        }
        return emptyList()
    }

    /** True when eortologio lists the first name as one without a nameday (→ All Saints). */
    fun hasNoNameday(fullName: String): Boolean =
        GreekText.nameTokens(fullName).any { GreekText.key(it) in noNamedayKeys }

    fun search(query: String, limit: Int = 30): List<NamedayEntry> {
        val q = GreekText.key(query)
        if (q.isEmpty()) return emptyList()
        return entries.asSequence()
            .filter { e -> e.names.any { GreekText.key(it).startsWith(q) } }
            .sortedBy { e -> if (GreekText.key(e.title).startsWith(q)) 0 else 1 }
            .take(limit)
            .toList()
    }

    /** All entries celebrated on the given date. */
    fun on(date: LocalDate): List<NamedayEntry> = calendar(date.year)[date].orEmpty()

    private fun calendar(year: Int): Map<LocalDate, List<NamedayEntry>> = synchronized(byYear) {
        byYear.getOrPut(year) { entries.groupBy { it.rule.dateIn(year) } }
    }

    companion object {
        @Volatile private var instance: NamedayRepository? = null

        fun get(context: Context): NamedayRepository = instance ?: synchronized(this) {
            instance ?: load(
                context.assets.open("namedays.json").bufferedReader().use { it.readText() }
            ).also { instance = it }
        }

        fun load(json: String): NamedayRepository {
            val root = JSONObject(json)
            val arr = root.getJSONArray("entries")
            val entries = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val n = o.getJSONArray("n")
                val names = (0 until n.length()).map { n.getString(it) }
                val rule = when (val r = o.getString("r")) {
                    "f" -> NamedayRule.Fixed(o.getInt("m"), o.getInt("d"))
                    "e" -> NamedayRule.EasterOffset(o.getInt("o"))
                    "g" -> NamedayRule.George
                    "k" -> NamedayRule.Mark
                    "c" -> NamedayRule.Chloe
                    "p" -> NamedayRule.Forefathers
                    else -> error("Unknown rule in namedays.json: $r")
                }
                NamedayEntry(o.getInt("id"), o.getString("t"), names, rule)
            }
            val none = root.optJSONArray("noNameday")
            val noKeys = HashSet<String>()
            if (none != null) for (i in 0 until none.length()) noKeys += GreekText.key(none.getString(i))
            return NamedayRepository(entries, noKeys)
        }
    }
}
