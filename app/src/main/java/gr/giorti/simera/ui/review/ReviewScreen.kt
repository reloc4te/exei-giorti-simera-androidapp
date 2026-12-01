package gr.giorti.simera.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import gr.giorti.simera.AppContainer
import gr.giorti.simera.data.contacts.NameCheck
import gr.giorti.simera.data.db.NamedayMode
import gr.giorti.simera.data.db.Person
import gr.giorti.simera.ui.components.Avatar
import gr.giorti.simera.ui.components.formatDayMonth
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class ReviewViewModel(private val c: AppContainer) : ViewModel() {
    val flagged: StateFlow<List<Person>?> = c.db.people().observeAll()
        .map { list -> list.map { it.person }.filter { it.needsReview }.sortedBy { it.fullName.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "Γεώργιος · 23 Απριλίου" for the typed name, or null if no nameday is found. */
    fun preview(name: String): String? {
        if (NameCheck.isOnlyNicknames(name)) return null
        val matches = c.namedays.matchesFor(name)
        if (matches.isEmpty()) return if (c.namedays.hasNoNameday(name)) "Αγίων Πάντων" else null
        val today = LocalDate.now()
        return matches.joinToString(", ") { e ->
            val d = e.rule.dateIn(today.year).let { if (it.isBefore(today)) e.rule.dateIn(today.year + 1) else it }
            "${e.title} · ${formatDayMonth(d)}"
        }
    }

    /** Saves the real name, finds its nameday and clears the flag. */
    fun rename(p: Person, newName: String) = viewModelScope.launch {
        val name = newName.trim().replace(Regex("\\s+"), " ")
        val matches = if (NameCheck.isOnlyNicknames(name)) emptyList() else c.namedays.matchesFor(name)
        val updated = p.copy(
            fullName = name,
            namedayMode = when {
                matches.isNotEmpty() -> NamedayMode.ENTRIES
                c.namedays.hasNoNameday(name) -> NamedayMode.ALL_SAINTS
                else -> NamedayMode.ENTRIES
            },
            namedayEntryIds = matches.map { it.id }.sorted().joinToString(","),
            needsReview = false,
        )
        c.db.people().update(updated)
        c.reschedule()
    }

    fun keep(p: Person) = viewModelScope.launch { c.db.people().clearReview(p.id) }

    fun delete(p: Person) = viewModelScope.launch {
        c.db.people().delete(p)
        c.reschedule()
    }

    fun deleteAll(people: List<Person>) = viewModelScope.launch {
        c.db.people().deleteAll(people.map { it.id })
        c.reschedule()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(container: AppContainer, onEdit: (Long) -> Unit, onBack: () -> Unit) {
    val vm: ReviewViewModel = viewModel { ReviewViewModel(container) }
    val flagged by vm.flagged.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<Person?>(null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Έλεγχος ονομάτων") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Πίσω") } },
                actions = {
                    if (!flagged.isNullOrEmpty()) {
                        IconButton(onClick = { confirmDeleteAll = true }) {
                            Icon(Icons.Filled.DeleteSweep, "Διαγραφή όλων")
                        }
                    }
                },
            )
        },
    ) { padding ->
        val list = flagged ?: return@Scaffold
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    if (list.isEmpty()) "Όλα εντάξει! Δεν υπάρχουν επαφές για έλεγχο."
                    else "Αυτές οι επαφές είναι αποθηκευμένες στο κινητό με παρατσούκλι ή περιγραφή " +
                        "(π.χ. «Μαμά», «Μπαμπάς») και δεν μπορούμε να βρούμε τη γιορτή τους. " +
                        "Γράψε το πραγματικό τους όνομα, κράτησέ τες όπως είναι ή διέγραψέ τες.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(list, key = { it.id }) { p ->
                ElevatedCard(onClick = { onEdit(p.id) }) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(p.fullName, p.isFavorite, size = 40)
                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp)
                            ) {
                                Text("«${p.fullName}»", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                p.phone?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                            IconButton(onClick = { vm.delete(p) }) { Icon(Icons.Filled.Delete, "Διαγραφή") }
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            TextButton(onClick = { vm.keep(p) }) {
                                Icon(Icons.Filled.CheckCircle, null)
                                Text(" Είναι σωστό")
                            }
                            FilledTonalButton(onClick = { renaming = p }) { Text("Γράψε το όνομα") }
                        }
                    }
                }
            }
        }
    }

    renaming?.let { p ->
        RenameDialog(
            original = p.fullName,
            preview = vm::preview,
            onSave = { vm.rename(p, it); renaming = null },
            onDismiss = { renaming = null },
        )
    }
    if (confirmDeleteAll) {
        val list = flagged.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Διαγραφή όλων") },
            text = { Text("Να αφαιρεθούν από τη λίστα και οι ${list.size} επαφές; Οι επαφές του κινητού σου δεν επηρεάζονται.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteAll(list); confirmDeleteAll = false }) { Text("Διαγραφή") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Άκυρο") } },
        )
    }
}

@Composable
private fun RenameDialog(
    original: String,
    preview: (String) -> String?,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    val found = remember(name) { if (name.isBlank()) null else preview(name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ποιο είναι το όνομα του/της «$original»;") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ονοματεπώνυμο") },
                    placeholder = { Text("π.χ. Ελένη Παπαδοπούλου") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (name.isNotBlank()) {
                    Text(
                        if (found != null) "Γιορτάζει: $found" else "Δεν βρέθηκε γιορτή για αυτό το όνομα",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (found != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text("Αποθήκευση") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Άκυρο") } },
    )
}
