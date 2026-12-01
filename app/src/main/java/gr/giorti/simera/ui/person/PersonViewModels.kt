package gr.giorti.simera.ui.person

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import gr.giorti.simera.AppContainer
import gr.giorti.simera.data.Celebration
import gr.giorti.simera.data.db.NamedayMode
import gr.giorti.simera.data.db.Person
import gr.giorti.simera.data.db.PersonWithRules
import gr.giorti.simera.data.db.ReminderRule
import gr.giorti.simera.data.nameday.NamedayEntry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class PersonDetailState(
    val data: PersonWithRules,
    val upcoming: List<Celebration>,
    val wishMessage: String,
)

class PersonDetailViewModel(private val c: AppContainer, id: Long) : ViewModel() {
    val state: StateFlow<PersonDetailState?> = combine(c.db.people().observe(id), c.settings.settings) { p, s ->
        p?.let {
            val today = LocalDate.now()
            PersonDetailState(
                data = it,
                upcoming = c.celebrations.between(listOf(it.person), today, today.plusYears(1).minusDays(1)),
                wishMessage = s.wishMessage,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggleFavorite(p: Person) = viewModelScope.launch {
        c.db.people().setFavorite(p.id, !p.isFavorite)
        c.reschedule()
    }

    fun delete(p: Person, done: () -> Unit) = viewModelScope.launch {
        c.db.people().delete(p)
        c.reschedule()
        done()
    }
}

/** Form state for adding or editing a person. */
class PersonEditViewModel(private val c: AppContainer, private val id: Long) : ViewModel() {
    var loaded by mutableStateOf(id == 0L)
        private set

    var fullName by mutableStateOf("")
        private set
    var phone by mutableStateOf("")
    var messenger by mutableStateOf("")
    var instagram by mutableStateOf("")
    var email by mutableStateOf("")
    var isFavorite by mutableStateOf(false)

    var mode by mutableStateOf(NamedayMode.ENTRIES)
        private set
    var selectedIds by mutableStateOf<Set<Int>>(emptySet())
        private set
    var suggestions by mutableStateOf<List<NamedayEntry>>(emptyList())
        private set
    var customMonth by mutableStateOf<Int?>(null)
        private set
    var customDay by mutableStateOf<Int?>(null)
        private set
    var noNamedaySuggested by mutableStateOf(false)
        private set

    var useCustomReminders by mutableStateOf(false)
    var rules by mutableStateOf<List<ReminderRule>>(emptyList())
        private set

    /** Name as it came from the phone ("Μαμά") when the contact was flagged for review. */
    var importedAs by mutableStateOf<String?>(null)
        private set

    /** Once the user picks a nameday by hand we stop auto-matching on name changes. */
    private var namedayTouched = id != 0L
    private var createdAt = System.currentTimeMillis()
    private var contactLookupKey: String? = null

    init {
        if (id != 0L) viewModelScope.launch {
            c.db.people().get(id)?.let { (p, r) ->
                fullName = p.fullName
                phone = p.phone.orEmpty()
                messenger = p.messenger.orEmpty()
                instagram = p.instagram.orEmpty()
                email = p.email.orEmpty()
                isFavorite = p.isFavorite
                mode = p.namedayMode
                selectedIds = p.entryIds.toSet()
                customMonth = p.customMonth
                customDay = p.customDay
                useCustomReminders = p.useCustomReminders
                rules = r.sortedWith(compareByDescending<ReminderRule> { it.daysBefore }.thenBy { it.hour * 60 + it.minute })
                createdAt = p.createdAt
                contactLookupKey = p.contactLookupKey
                if (p.needsReview) importedAs = p.fullName
                // Flagged contacts, or people with no nameday yet: keep matching as the name is typed.
                namedayTouched = !(p.needsReview || (p.namedayMode == NamedayMode.ENTRIES && p.entryIds.isEmpty()))
                refreshSuggestions()
            }
            loaded = true
        }
    }

    fun onNameChange(value: String) {
        fullName = value
        refreshSuggestions()
        if (!namedayTouched) {
            selectedIds = suggestions.map { it.id }.toSet()
            mode = when {
                suggestions.isNotEmpty() -> NamedayMode.ENTRIES
                noNamedaySuggested -> NamedayMode.ALL_SAINTS
                else -> NamedayMode.ENTRIES
            }
        }
    }

    private fun refreshSuggestions() {
        suggestions = c.namedays.matchesFor(fullName)
        noNamedaySuggested = suggestions.isEmpty() && c.namedays.hasNoNameday(fullName)
    }

    fun selectMode(m: NamedayMode) {
        namedayTouched = true
        mode = m
    }

    fun toggleEntry(entry: NamedayEntry) {
        namedayTouched = true
        mode = NamedayMode.ENTRIES
        selectedIds = if (entry.id in selectedIds) selectedIds - entry.id else selectedIds + entry.id
    }

    fun setCustomDate(month: Int, day: Int) {
        namedayTouched = true
        mode = NamedayMode.CUSTOM_DATE
        customMonth = month
        customDay = day
    }

    /** Entries chosen by search that are not among the name's suggestions. */
    fun extraSelected(): List<NamedayEntry> =
        selectedIds.filter { id -> suggestions.none { it.id == id } }.mapNotNull { c.namedays.entry(it) }

    fun search(query: String): List<NamedayEntry> = c.namedays.search(query)

    fun dateOf(entry: NamedayEntry): LocalDate {
        val today = LocalDate.now()
        val thisYear = entry.rule.dateIn(today.year)
        return if (thisYear.isBefore(today)) entry.rule.dateIn(today.year + 1) else thisYear
    }

    fun addRule(daysBefore: Int, hour: Int, minute: Int) {
        val rule = ReminderRule(personId = id, daysBefore = daysBefore, hour = hour, minute = minute)
        if (rules.none { it.daysBefore == daysBefore && it.hour == hour && it.minute == minute }) {
            rules = (rules + rule).sortedWith(
                compareByDescending<ReminderRule> { it.daysBefore }.thenBy { it.hour * 60 + it.minute }
            )
        }
    }

    fun removeRule(rule: ReminderRule) {
        rules = rules - rule
    }

    val canSave: Boolean get() = fullName.isNotBlank()

    fun save(done: (Long) -> Unit) {
        if (!canSave) return
        val person = Person(
            id = id,
            fullName = fullName.trim().replace(Regex("\\s+"), " "),
            phone = phone.trim().ifBlank { null },
            messenger = messenger.trim().ifBlank { null },
            instagram = instagram.trim().ifBlank { null },
            email = email.trim().ifBlank { null },
            isFavorite = isFavorite,
            namedayMode = if (mode == NamedayMode.CUSTOM_DATE && (customMonth == null || customDay == null))
                NamedayMode.NONE else mode,
            namedayEntryIds = selectedIds.sorted().joinToString(","),
            customMonth = customMonth,
            customDay = customDay,
            useCustomReminders = isFavorite && useCustomReminders,
            createdAt = createdAt,
            needsReview = false, // saving from the editor means the user has checked the name
            contactLookupKey = contactLookupKey,
        )
        viewModelScope.launch {
            val savedId = c.db.people().save(person, if (person.useCustomReminders) rules else emptyList())
            c.reschedule()
            done(savedId)
        }
    }
}
