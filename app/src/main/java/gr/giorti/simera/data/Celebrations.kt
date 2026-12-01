package gr.giorti.simera.data

import gr.giorti.simera.data.db.NamedayMode
import gr.giorti.simera.data.db.Person
import gr.giorti.simera.data.db.PersonWithRules
import gr.giorti.simera.data.nameday.NamedayRepository
import gr.giorti.simera.data.nameday.NamedayRule
import gr.giorti.simera.data.settings.AppSettings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.MonthDay

/** One person celebrating on one date. */
data class Celebration(
    val person: Person,
    val date: LocalDate,
    /** What is celebrated, e.g. "Γεώργιος" or "Αγίων Πάντων". */
    val label: String,
)

data class Reminder(
    val person: Person,
    val celebration: Celebration,
    val at: LocalDateTime,
    val daysBefore: Int,
)

class Celebrations(private val namedays: NamedayRepository) {

    /** The rules (with a label) that give this person's nameday(s). */
    fun rulesFor(person: Person): List<Pair<NamedayRule, String>> = when (person.namedayMode) {
        NamedayMode.ENTRIES -> person.entryIds.mapNotNull { namedays.entry(it) }.map { it.rule to it.title }
        NamedayMode.CUSTOM_DATE -> {
            val m = person.customMonth
            val d = person.customDay
            if (m != null && d != null) listOf(NamedayRule.Fixed(m, d) to "Προσωπική ημερομηνία") else emptyList()
        }
        NamedayMode.ALL_SAINTS -> listOf(NamedayRule.AllSaints to "Αγίων Πάντων")
        NamedayMode.NONE -> emptyList()
    }

    fun datesIn(person: Person, year: Int): List<Celebration> =
        rulesFor(person).map { (rule, label) -> Celebration(person, rule.dateIn(year), label) }
            .distinctBy { it.date }

    /** Celebrations in [from, to] inclusive, ordered by date then favorites first, then name. */
    fun between(people: List<Person>, from: LocalDate, to: LocalDate): List<Celebration> =
        people.flatMap { p -> (from.year..to.year).flatMap { y -> datesIn(p, y) } }
            .filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
            .sortedWith(
                compareBy<Celebration> { it.date }
                    .thenBy { !it.person.isFavorite }
                    .thenBy { it.person.fullName.lowercase() }
            )

    fun on(people: List<Person>, date: LocalDate) = between(people, date, date)

    /** Next celebration on or after [from], looking ahead a little over a year. */
    fun next(person: Person, from: LocalDate): Celebration? =
        (from.year..from.year + 1).flatMap { datesIn(person, it) }
            .filter { !it.date.isBefore(from) }
            .minByOrNull { it.date }

    /** All reminders (custom or default) for celebrations between [from] and [to]. */
    fun reminders(
        people: List<PersonWithRules>,
        settings: AppSettings,
        from: LocalDate,
        to: LocalDate,
    ): List<Reminder> {
        val result = mutableListOf<Reminder>()
        for ((person, rules) in people) {
            val schedule: List<Pair<Int, LocalTime>> = when {
                person.isFavorite && person.useCustomReminders ->
                    rules.map { it.daysBefore to LocalTime.of(it.hour, it.minute) }
                !person.isFavorite && !settings.notifyNonFavorites -> emptyList()
                else -> buildList {
                    if (settings.dayBeforeEnabled) add(1 to settings.dayBeforeTime.toLocalTime())
                    if (settings.sameDayEnabled) add(0 to settings.sameDayTime.toLocalTime())
                }
            }
            if (schedule.isEmpty()) continue
            val maxBefore = schedule.maxOf { it.first }.toLong()
            for (c in between(listOf(person), from, to.plusDays(maxBefore))) {
                for ((daysBefore, time) in schedule) {
                    val day = c.date.minusDays(daysBefore.toLong())
                    if (day.isBefore(from) || day.isAfter(to)) continue
                    result += Reminder(person, c, day.atTime(time), daysBefore)
                }
            }
        }
        return result.sortedBy { it.at }
    }

    companion object {
        fun Int.toLocalTime(): LocalTime = LocalTime.of(this / 60, this % 60)

        fun isValidDay(month: Int, day: Int): Boolean =
            runCatching { MonthDay.of(month, day) }.isSuccess
    }
}
