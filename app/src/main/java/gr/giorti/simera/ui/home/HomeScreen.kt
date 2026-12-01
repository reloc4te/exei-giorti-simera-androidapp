package gr.giorti.simera.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import gr.giorti.simera.AppContainer
import gr.giorti.simera.data.Celebration
import gr.giorti.simera.data.settings.AppSettings
import gr.giorti.simera.ui.components.Avatar
import gr.giorti.simera.ui.components.CelebrationCard
import gr.giorti.simera.ui.components.EmptyNote
import gr.giorti.simera.ui.components.SectionTitle
import gr.giorti.simera.ui.components.formatDayMonth
import gr.giorti.simera.ui.components.formatFullDate
import gr.giorti.simera.ui.components.relativeDays
import gr.giorti.simera.ui.theme.FavoriteGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HomeState(
    val today: LocalDate = LocalDate.now(),
    val todayList: List<Celebration> = emptyList(),
    val tomorrowList: List<Celebration> = emptyList(),
    val upcoming: List<Celebration> = emptyList(),
    val todayNames: List<String> = emptyList(),
    val wishMessage: String = AppSettings.DEFAULT_WISH,
    val hasPeople: Boolean = true,
)

class HomeViewModel(private val c: AppContainer) : ViewModel() {
    private val today = MutableStateFlow(LocalDate.now())
    private val feedNames = MutableStateFlow<List<String>?>(null)

    val state: StateFlow<HomeState> = combine(
        c.db.people().observeAll(), c.settings.settings, today, feedNames,
    ) { people, settings, day, feed ->
        val persons = people.map { it.person }
        val window = c.celebrations.between(persons, day, day.plusDays(30))
        HomeState(
            today = day,
            todayList = window.filter { it.date == day },
            tomorrowList = window.filter { it.date == day.plusDays(1) },
            upcoming = window.filter { it.date.isAfter(day.plusDays(1)) },
            todayNames = feed ?: c.namedays.on(day).map { it.title }.distinct(),
            wishMessage = settings.wishMessage,
            hasPeople = persons.isNotEmpty(),
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    fun refresh() {
        val now = LocalDate.now()
        today.value = now
        viewModelScope.launch { feedNames.value = c.todayFeed.namesFor(now) }
    }

    fun toggleFavorite(id: Long, favorite: Boolean) = viewModelScope.launch {
        c.db.people().setFavorite(id, favorite)
        c.reschedule()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    contentPadding: PaddingValues,
    onOpenPerson: (Long) -> Unit,
) {
    val vm: HomeViewModel = viewModel { HomeViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                formatFullDate(state.today),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }

        item { SectionTitle("Γιορτάζουν σήμερα από τη λίστα σου") }
        if (state.todayList.isEmpty()) {
            item {
                EmptyNote(
                    if (state.hasPeople) "Κανείς από τη λίστα σου δεν γιορτάζει σήμερα."
                    else "Πρόσθεσε τους ανθρώπους σου από την καρτέλα «Λίστα» για να μη χάσεις καμία γιορτή."
                )
            }
        }
        items(state.todayList, key = { "t" + it.person.id + it.date }) { c ->
            CelebrationCard(
                person = c.person,
                subtitle = "Γιορτάζει: ${c.label}",
                wishMessage = state.wishMessage,
                onClick = { onOpenPerson(c.person.id) },
                onToggleFavorite = { vm.toggleFavorite(c.person.id, !c.person.isFavorite) },
            )
        }

        if (state.tomorrowList.isNotEmpty()) {
            item { SectionTitle("Αύριο") }
            items(state.tomorrowList, key = { "m" + it.person.id + it.date }) { c ->
                CompactRow(c, state.today, onOpenPerson)
            }
        }

        if (state.upcoming.isNotEmpty()) {
            item { SectionTitle("Τις επόμενες 30 ημέρες") }
            items(state.upcoming, key = { "u" + it.person.id + it.date }) { c ->
                CompactRow(c, state.today, onOpenPerson)
            }
        }

        if (state.todayNames.isNotEmpty()) {
            item { SectionTitle("Όλοι όσοι γιορτάζουν σήμερα") }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    FlowRow(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.todayNames.forEach { AssistChip(onClick = {}, label = { Text(it) }) }
                    }
                }
            }
            item {
                Text(
                    "Πηγή: eortologio.gr",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CompactRow(c: Celebration, today: LocalDate, onOpenPerson: (Long) -> Unit) {
    Card(onClick = { onOpenPerson(c.person.id) }) {
        ListItem(
            leadingContent = { Avatar(c.person.fullName, c.person.isFavorite, size = 40) },
            headlineContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.person.fullName)
                    if (c.person.isFavorite) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.Star, contentDescription = null, tint = FavoriteGold)
                    }
                }
            },
            supportingContent = { Text("${c.label} · ${formatDayMonth(c.date)}") },
            trailingContent = { Text(relativeDays(today, c.date), style = MaterialTheme.typography.labelLarge) },
        )
    }
}
