package gr.giorti.simera

import gr.giorti.simera.data.Celebrations
import gr.giorti.simera.data.db.NamedayMode
import gr.giorti.simera.data.db.Person
import gr.giorti.simera.data.db.PersonWithRules
import gr.giorti.simera.data.db.ReminderRule
import gr.giorti.simera.data.nameday.GreekText
import gr.giorti.simera.data.nameday.NamedayRepository
import gr.giorti.simera.data.nameday.NamedayRule
import gr.giorti.simera.data.nameday.OrthodoxEaster
import gr.giorti.simera.data.settings.AppSettings
import gr.giorti.simera.data.today.TodayFeed
import gr.giorti.simera.data.contacts.NameCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class NamedayTest {
    private val repo by lazy { NamedayRepository.load(File("src/main/assets/namedays.json").readText()) }

    @Test
    fun orthodoxEaster() {
        assertEquals(LocalDate.of(2024, 5, 5), OrthodoxEaster.of(2024))
        assertEquals(LocalDate.of(2025, 4, 20), OrthodoxEaster.of(2025))
        assertEquals(LocalDate.of(2026, 4, 12), OrthodoxEaster.of(2026))
        assertEquals(LocalDate.of(2027, 5, 2), OrthodoxEaster.of(2027))
        assertEquals(LocalDate.of(2028, 4, 16), OrthodoxEaster.of(2028))
    }

    @Test
    fun movableRules() {
        assertEquals(LocalDate.of(2024, 5, 6), NamedayRule.George.dateIn(2024)) // Easter after 23/4
        assertEquals(LocalDate.of(2026, 4, 23), NamedayRule.George.dateIn(2026))
        assertEquals(LocalDate.of(2024, 5, 7), NamedayRule.Mark.dateIn(2024))
        assertEquals(LocalDate.of(2026, 2, 15), NamedayRule.Chloe.dateIn(2026))
        assertEquals(LocalDate.of(2026, 12, 13), NamedayRule.Forefathers.dateIn(2026))
        assertEquals(LocalDate.of(2026, 6, 7), NamedayRule.AllSaints.dateIn(2026))
        assertEquals(LocalDate.of(2027, 2, 28), NamedayRule.Fixed(2, 29).dateIn(2027))
    }

    @Test
    fun greeklishAndSpellingVariantsMatch() {
        assertEquals(GreekText.key("Γιώργος"), GreekText.key("Giorgos"))
        assertEquals(GreekText.key("Ευαγγελία"), GreekText.key("Evangelia"))
        assertEquals(GreekText.key("Δημήτρης"), GreekText.key("Dimitris"))
        assertEquals(GreekText.key("Κωνσταντίνος"), GreekText.key("Konstantinos"))
        assertEquals(GreekText.key("Χριστίνα"), GreekText.key("Christina"))
    }

    @Test
    fun matchesNames() {
        val george = repo.matchesFor("Γιώργος Παπαδόπουλος")
        assertTrue(george.any { it.rule == NamedayRule.George })
        assertTrue(repo.matchesFor("Maria Papadopoulou").isNotEmpty())
        // surname first still works
        assertTrue(repo.matchesFor("Παπαδοπούλου Ελένη").any { it.rule == NamedayRule.Fixed(5, 21) })
    }

    @Test
    fun calendarLookup() {
        assertTrue(repo.on(LocalDate.of(2026, 11, 30)).any { it.title == "Ανδρέας" })
        assertTrue(repo.on(LocalDate.of(2027, 5, 2)).any { it.title == "Αναστάσιος" }) // Easter 2027
    }

    @Test
    fun remindersUseDefaultsOrCustomRules() {
        val c = Celebrations(repo)
        val andreas = repo.matchesFor("Ανδρέας").first { it.rule == NamedayRule.Fixed(11, 30) }
        val plain = Person(id = 1, fullName = "Ανδρέας Α", namedayEntryIds = andreas.id.toString())
        val fav = plain.copy(id = 2, isFavorite = true, useCustomReminders = true)
        val people = listOf(
            PersonWithRules(plain, emptyList()),
            PersonWithRules(fav, listOf(ReminderRule(personId = 2, daysBefore = 3, hour = 10, minute = 30))),
        )
        val list = c.reminders(people, AppSettings(), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))
        assertEquals(
            listOf(
                LocalDateTime.of(2026, 11, 27, 10, 30), // favorite: 3 days before
                LocalDateTime.of(2026, 11, 29, 19, 0), // default: day before
                LocalDateTime.of(2026, 11, 30, 9, 0), // default: same day
            ),
            list.map { it.at },
        )
        val none = c.reminders(
            listOf(PersonWithRules(plain, emptyList())),
            AppSettings(notifyNonFavorites = false),
            LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
        )
        assertTrue(none.isEmpty())
        assertEquals(emptyList<Any>(), c.rulesFor(plain.copy(namedayMode = NamedayMode.NONE)))
    }

    @Test
    fun flagsContactsWithoutARealName() {
        val check = NameCheck(repo)
        listOf("Μαμά", "Μπαμπάς", "ΓΙΑΓΙΑ", "Θείος", "Αγάπη μου ❤️", "Ζωή μου", "Mom", "Ταξί", "123", "😀")
            .forEach { assertTrue("$it should be flagged", check.needsReview(it)) }
        listOf("Γιώργος Παπαδόπουλος", "Θεία Μαρία", "Αγάπη", "Ζωή Νικολάου", "Eleni K.")
            .forEach { assertFalse("$it should not be flagged", check.needsReview(it)) }
    }

    @Test
    fun parsesFeed() {
        val xml = """<rss><channel><title>x</title><item><title>&#9658;&#9658;γιορτάζουν σήμερα Δευ 30 Νοε 2026: Ανδρέας, Αντρέας, Ανδρίκος</title></item></channel></rss>"""
        assertEquals(listOf("Ανδρέας", "Αντρέας", "Ανδρίκος"), TodayFeed.parse(xml))
    }
}
