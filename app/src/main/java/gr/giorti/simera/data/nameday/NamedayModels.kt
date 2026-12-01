package gr.giorti.simera.data.nameday

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.TemporalAdjusters

/** How a nameday's date is found in a given year. */
sealed interface NamedayRule {
    fun dateIn(year: Int): LocalDate

    data class Fixed(val month: Int, val day: Int) : NamedayRule {
        // MonthDay.atYear maps 29 Feb to 28 Feb in non-leap years, as is customary.
        override fun dateIn(year: Int): LocalDate = MonthDay.of(month, day).atYear(year)
    }

    data class EasterOffset(val days: Int) : NamedayRule {
        override fun dateIn(year: Int): LocalDate = OrthodoxEaster.of(year).plusDays(days.toLong())
    }

    /** St George: 23 April, moved to Easter Monday when Easter falls after 23 April. */
    data object George : NamedayRule {
        override fun dateIn(year: Int): LocalDate {
            val easter = OrthodoxEaster.of(year)
            val fixed = LocalDate.of(year, 4, 23)
            return if (easter.isAfter(fixed)) easter.plusDays(1) else fixed
        }
    }

    /** St Mark: 25 April, moved to Easter Tuesday when Easter falls after 23 April. */
    data object Mark : NamedayRule {
        override fun dateIn(year: Int): LocalDate {
            val easter = OrthodoxEaster.of(year)
            return if (easter.isAfter(LocalDate.of(year, 4, 23))) easter.plusDays(2)
            else LocalDate.of(year, 4, 25)
        }
    }

    /** Chloe: first Sunday on or after 13 February. */
    data object Chloe : NamedayRule {
        override fun dateIn(year: Int): LocalDate =
            LocalDate.of(year, 2, 13).with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    }

    /** Sunday of the Forefathers: first Sunday on or after 11 December. */
    data object Forefathers : NamedayRule {
        override fun dateIn(year: Int): LocalDate =
            LocalDate.of(year, 12, 11).with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    }

    /** All Saints' Sunday (Easter + 56): customary nameday for names without a saint. */
    data object AllSaints : NamedayRule {
        override fun dateIn(year: Int): LocalDate = OrthodoxEaster.of(year).plusDays(56)
    }
}

data class NamedayEntry(
    val id: Int,
    val title: String,
    val names: List<String>,
    val rule: NamedayRule,
) {
    val isMovable: Boolean get() = rule !is NamedayRule.Fixed
}
