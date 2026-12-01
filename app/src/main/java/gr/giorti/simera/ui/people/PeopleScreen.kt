package gr.giorti.simera.ui.people

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import gr.giorti.simera.AppContainer
import gr.giorti.simera.data.Celebration
import gr.giorti.simera.data.contacts.ImportResult
import gr.giorti.simera.data.db.Person
import gr.giorti.simera.data.nameday.GreekText
import gr.giorti.simera.ui.components.Avatar
import gr.giorti.simera.ui.components.EmptyNote
import gr.giorti.simera.ui.components.FavoriteToggle
import gr.giorti.simera.ui.components.GREEK
import gr.giorti.simera.ui.components.formatDayMonth
import gr.giorti.simera.ui.components.relativeDays
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Collator
import java.time.LocalDate

data class PersonRow(val person: Person, val next: Celebration?)

sealed interface ImportState {
    data object Idle : ImportState
    data object Running : ImportState
    data class Done(val result: ImportResult) : ImportState
    data class Failed(val message: String) : ImportState
}

class PeopleViewModel(private val c: AppContainer) : ViewModel() {
    private val collator = Collator.getInstance(GREEK)

    val rows: StateFlow<List<PersonRow>?> = c.db.people().observeAll().map { list ->
        val today = LocalDate.now()
        list.map { PersonRow(it.person, c.celebrations.next(it.person, today)) }
            .sortedWith { a, b -> collator.compare(a.person.fullName, b.person.fullName) }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var importState by mutableStateOf<ImportState>(ImportState.Idle)
        private set

    fun toggleFavorite(p: Person) = viewModelScope.launch {
        c.db.people().setFavorite(p.id, !p.isFavorite)
        c.reschedule()
    }

    fun importContacts() {
        if (importState == ImportState.Running) return
        importState = ImportState.Running
        viewModelScope.launch {
            importState = runCatching { c.contactsImporter.importAll() }.fold(
                onSuccess = { ImportState.Done(it) },
                onFailure = { ImportState.Failed(it.message ?: it.javaClass.simpleName) },
            )
        }
    }

    fun dismissImport() {
        importState = ImportState.Idle
    }
}

private enum class Filter(val label: String) { ALL("Όλοι"), FAVORITES("Αγαπημένοι"), OTHERS("Υπόλοιποι") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleScreen(
    container: AppContainer,
    contentPadding: PaddingValues,
    showAddOptions: Boolean,
    onAddOptionsDismissed: () -> Unit,
    onAddManually: () -> Unit,
    onOpenPerson: (Long) -> Unit,
    onReview: () -> Unit,
) {
    val vm: PeopleViewModel = viewModel { PeopleViewModel(container) }
    val rows by vm.rows.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var confirmImport by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    val today = LocalDate.now()

    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.importContacts() else permissionDenied = true
    }
    fun startImport() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) vm.importContacts() else askContacts.launch(Manifest.permission.READ_CONTACTS)
    }

    val all = rows.orEmpty()
    val flaggedCount = all.count { it.person.needsReview }
    val visible = all.filter {
        when (filter) {
            Filter.ALL -> true
            Filter.FAVORITES -> it.person.isFavorite
            Filter.OTHERS -> !it.person.isFavorite
        }
    }.filter { query.isBlank() || GreekText.plain(it.person.fullName).contains(GreekText.plain(query)) }

    Column(
        Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Αναζήτηση") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        SingleChoiceSegmentedButtonRow(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Filter.entries.forEachIndexed { i, f ->
                SegmentedButton(
                    selected = filter == f,
                    onClick = { filter = f },
                    shape = SegmentedButtonDefaults.itemShape(i, Filter.entries.size),
                ) { Text(f.label) }
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (flaggedCount > 0) {
                item(key = "review-banner") { ReviewBanner(flaggedCount, onReview) }
            }
            if (rows != null && all.isEmpty()) {
                item(key = "empty") {
                    Column {
                        EmptyNote("Η λίστα σου είναι άδεια. Πρόσθεσε κάποιον με το «+» ή φέρε όλες τις επαφές του κινητού σου.")
                        FilledTonalButton(onClick = { confirmImport = true }) {
                            Icon(Icons.Filled.Contacts, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Εισαγωγή επαφών κινητού")
                        }
                    }
                }
            } else if (rows != null && visible.isEmpty()) {
                item(key = "none") {
                    EmptyNote(
                        if (filter == Filter.FAVORITES && query.isBlank())
                            "Δεν έχεις αγαπημένους ακόμα. Πάτησε το αστέρι δίπλα σε ένα όνομα."
                        else "Δεν βρέθηκε κανείς."
                    )
                }
            }
            items(visible, key = { it.person.id }) { row ->
                Card(onClick = { onOpenPerson(row.person.id) }) {
                    ListItem(
                        leadingContent = { Avatar(row.person.fullName, row.person.isFavorite, size = 40) },
                        headlineContent = { Text(row.person.fullName) },
                        supportingContent = {
                            if (row.person.needsReview) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.Warning, null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Χρειάζεται το πραγματικό όνομα", color = MaterialTheme.colorScheme.error)
                                }
                            } else {
                                val next = row.next
                                Text(
                                    if (next == null) "Χωρίς γιορτή"
                                    else "${next.label} · ${formatDayMonth(next.date)} (${relativeDays(today, next.date).lowercase()})",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        trailingContent = { FavoriteToggle(row.person.isFavorite) { vm.toggleFavorite(row.person) } },
                    )
                }
            }
        }
    }

    if (showAddOptions) {
        ModalBottomSheet(onDismissRequest = onAddOptionsDismissed) {
            ListItem(
                headlineContent = { Text("Νέο άτομο") },
                supportingContent = { Text("Συμπλήρωσε τα στοιχεία με το χέρι") },
                leadingContent = { Icon(Icons.Filled.PersonAdd, null) },
                modifier = Modifier.clickable { onAddOptionsDismissed(); onAddManually() },
            )
            ListItem(
                headlineContent = { Text("Εισαγωγή από τις επαφές του κινητού") },
                supportingContent = { Text("Πρόσθεσε όλες τις επαφές σου με μία κίνηση") },
                leadingContent = { Icon(Icons.Filled.Contacts, null) },
                modifier = Modifier.clickable { onAddOptionsDismissed(); confirmImport = true },
            )
            Spacer(Modifier.size(24.dp))
        }
    }

    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            icon = { Icon(Icons.Filled.Contacts, null) },
            title = { Text("Εισαγωγή επαφών") },
            text = {
                Text(
                    "Θα προστεθούν στη λίστα όλες οι επαφές του κινητού σου (όνομα, τηλέφωνο, email). " +
                        "Όσες υπάρχουν ήδη θα παραλειφθούν. Στο τέλος θα σου δείξουμε ποιες δεν έχουν καθαρό όνομα " +
                        "(π.χ. «Μαμά») για να γράψεις το πραγματικό."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmImport = false; startImport() }) { Text("Εισαγωγή") }
            },
            dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("Άκυρο") } },
        )
    }

    when (val s = vm.importState) {
        ImportState.Idle -> Unit
        ImportState.Running -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Εισαγωγή επαφών…") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(32.dp))
                    Spacer(Modifier.width(16.dp))
                    Text("Ψάχνουμε τη γιορτή του καθενός")
                }
            },
            confirmButton = {},
        )
        is ImportState.Done -> ImportResultDialog(
            result = s.result,
            onReview = { vm.dismissImport(); onReview() },
            onDismiss = vm::dismissImport,
        )
        is ImportState.Failed -> AlertDialog(
            onDismissRequest = vm::dismissImport,
            title = { Text("Η εισαγωγή απέτυχε") },
            text = { Text(s.message) },
            confirmButton = { TextButton(onClick = vm::dismissImport) { Text("OK") } },
        )
    }

    if (permissionDenied) {
        AlertDialog(
            onDismissRequest = { permissionDenied = false },
            title = { Text("Χρειάζεται πρόσβαση στις επαφές") },
            text = { Text("Για να φέρουμε τις επαφές σου, επίτρεψε την πρόσβαση στις Επαφές από τις ρυθμίσεις της εφαρμογής.") },
            confirmButton = {
                TextButton(onClick = {
                    permissionDenied = false
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
                    )
                }) { Text("Ρυθμίσεις") }
            },
            dismissButton = { TextButton(onClick = { permissionDenied = false }) { Text("Άκυρο") } },
        )
    }
}

@Composable
private fun ReviewBanner(count: Int, onReview: () -> Unit) {
    Card(
        onClick = onReview,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (count == 1) "1 επαφή δεν έχει καθαρό όνομα" else "$count επαφές δεν έχουν καθαρό όνομα",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    "π.χ. «Μαμά» ή «Μπαμπάς». Γράψε το πραγματικό όνομα για να βρεθεί η γιορτή.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = onReview) { Text("Έλεγχος") }
        }
    }
}

@Composable
private fun ImportResultDialog(result: ImportResult, onReview: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Η εισαγωγή ολοκληρώθηκε") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when (result.added) {
                        0 -> "Δεν προστέθηκε καμία νέα επαφή."
                        1 -> "Προστέθηκε 1 επαφή."
                        else -> "Προστέθηκαν ${result.added} επαφές."
                    }
                )
                if (result.skipped > 0) Text("${result.skipped} υπήρχαν ήδη στη λίστα και παραλείφθηκαν.")
                if (result.flagged > 0) {
                    Text(
                        "${result.flagged} δεν έχουν καθαρό όνομα (π.χ. «Μαμά», «Μπαμπάς») και τις σημειώσαμε. " +
                            "Γράψε το πραγματικό τους όνομα για να βρεθεί η γιορτή τους.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            if (result.flagged > 0) TextButton(onClick = onReview) { Text("Έλεγχος τώρα") }
            else TextButton(onClick = onDismiss) { Text("OK") }
        },
        dismissButton = {
            if (result.flagged > 0) TextButton(onClick = onDismiss) { Text("Αργότερα") }
        },
    )
}
