package gr.giorti.simera.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import gr.giorti.simera.AppContainer
import gr.giorti.simera.data.Celebration
import gr.giorti.simera.ui.components.Avatar
import gr.giorti.simera.ui.components.EmptyNote
import gr.giorti.simera.ui.components.SectionTitle
import gr.giorti.simera.ui.components.formatFullDate
import gr.giorti.simera.ui.components.formatMonthYear
import gr.giorti.simera.ui.theme.FavoriteGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth

data class CalendarState(
    val month: YearMonth = YearMonth.now(),
    val selected: LocalDate = LocalDate.now(),
    val favoritesOnly: Boolean = false,
    /** My list's celebrations in the visible month, by date. */
    val byDate: Map<LocalDate, List<Celebration>> = emptyMap(),
    /** Every name celebrated on the selected day (eortologio). */
    val namesOnSelected: List<String> = emptyList(),
)

class CalendarViewModel(private val c: AppContainer) : ViewModel() {
    private data class Ui(val month: YearMonth, val selected: LocalDate, val favoritesOnly: Boolean)

    private val ui = MutableStateFlow(Ui(YearMonth.now(), LocalDate.now(), false))

    val state: StateFlow<CalendarState> = combine(c.db.people().observeAll(), ui) { people, u ->
        val persons = people.map { it.person }.filter { !u.favoritesOnly || it.isFavorite }
        val list = c.celebrations.between(persons, u.month.atDay(1), u.month.atEndOfMonth())
        CalendarState(
            month = u.month,
            selected = u.selected,
            favoritesOnly = u.favoritesOnly,
            byDate = list.groupBy { it.date },
            namesOnSelected = c.namedays.on(u.selected).map { it.title }.distinct(),
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarState())

    fun shiftMonth(delta: Long) = ui.update {
        val m = it.month.plusMonths(delta)
        val today = LocalDate.now()
        it.copy(month = m, selected = if (YearMonth.from(today) == m) today else m.atDay(1))
    }

    fun goToday() = ui.update { it.copy(month = YearMonth.now(), selected = LocalDate.now()) }
    fun select(date: LocalDate) = ui.update { it.copy(selected = date) }
    fun setFavoritesOnly(value: Boolean) = ui.update { it.copy(favoritesOnly = value) }
}

private val WEEKDAYS = listOf("Δε", "Τρ", "Τε", "Πε", "Πα", "Σα", "Κυ")

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(container: AppContainer, contentPadding: PaddingValues, onOpenPerson: (Long) -> Unit) {
    val vm: CalendarViewModel = viewModel { CalendarViewModel(container) }
    val s by vm.state.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val selectedList = s.byDate[s.selected].orEmpty()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.shiftMonth(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Προηγούμενος μήνας")
                }
                Text(
                    formatMonthYear(s.month.atDay(1)),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { vm.shiftMonth(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Επόμενος μήνας")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = !s.favoritesOnly, onClick = { vm.setFavoritesOnly(false) },
                    label = { Text("Όλη η λίστα") },
                )
                FilterChip(
                    selected = s.favoritesOnly, onClick = { vm.setFavoritesOnly(true) },
                    label = { Text("Αγαπημένοι") },
                )
                if (YearMonth.from(today) != s.month || s.selected != today) {
                    TextButton(onClick = vm::goToday) { Text("Σήμερα") }
                }
            }
        }

        item {
            MonthGrid(s.month, s.selected, today, s.byDate, vm::select)
        }

        item { SectionTitle(formatFullDate(s.selected)) }
        if (selectedList.isEmpty()) {
            item { EmptyNote("Κανείς από τη λίστα σου δεν γιορτάζει αυτή τη μέρα.") }
        }
        items(selectedList, key = { it.person.id }) { c ->
            Card(onClick = { onOpenPerson(c.person.id) }, modifier = Modifier.padding(bottom = 8.dp)) {
                ListItem(
                    leadingContent = { Avatar(c.person.fullName, c.person.isFavorite, size = 40) },
                    headlineContent = { Text(c.person.fullName) },
                    supportingContent = { Text(c.label) },
                )
            }
        }
        if (s.namesOnSelected.isNotEmpty()) {
            item { SectionTitle("Γιορτάζουν επίσης") }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.namesOnSelected.forEach { SuggestionChip(onClick = {}, label = { Text(it) }) }
                }
            }
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    byDate: Map<LocalDate, List<Celebration>>,
    onSelect: (LocalDate) -> Unit,
) {
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - 1 // Monday first
    val cells = leading + month.lengthOfMonth()
    val rows = (cells + 6) / 7
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            WEEKDAYS.forEach {
                Text(
                    it,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val dayNumber = r * 7 + col - leading + 1
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp)
                    ) {
                        if (dayNumber in 1..month.lengthOfMonth()) {
                            val date = month.atDay(dayNumber)
                            DayCell(date, date == selected, date == today, byDate[date].orEmpty()) { onSelect(date) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    celebrations: List<Celebration>,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    var modifier = Modifier
        .fillMaxSize()
        .clickable(onClick = onClick)
    modifier = when {
        isSelected -> modifier.background(colors.primary, shape)
        celebrations.isNotEmpty() -> modifier.background(colors.secondaryContainer, shape)
        else -> modifier
    }
    if (isToday && !isSelected) modifier = modifier.border(2.dp, colors.primary, shape)

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            date.dayOfMonth.toString(),
            fontWeight = if (isToday || celebrations.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
            color = when {
                isSelected -> colors.onPrimary
                celebrations.isNotEmpty() -> colors.onSecondaryContainer
                else -> colors.onSurface
            },
        )
        if (celebrations.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                celebrations.take(3).forEach { c ->
                    Box(
                        Modifier
                            .size(5.dp)
                            .background(
                                when {
                                    c.person.isFavorite -> FavoriteGold
                                    isSelected -> colors.onPrimary
                                    else -> colors.secondary
                                },
                                CircleShape,
                            )
                    )
                }
            }
        }
    }
}
