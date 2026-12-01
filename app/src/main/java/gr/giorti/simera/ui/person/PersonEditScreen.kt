package gr.giorti.simera.ui.person

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import gr.giorti.simera.AppContainer
import gr.giorti.simera.data.db.NamedayMode
import gr.giorti.simera.data.nameday.NamedayEntry
import gr.giorti.simera.ui.components.SectionTitle
import gr.giorti.simera.ui.components.formatDayMonth
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonEditScreen(container: AppContainer, personId: Long, onDone: (Long) -> Unit, onBack: () -> Unit) {
    val vm: PersonEditViewModel = viewModel(key = "edit$personId") { PersonEditViewModel(container, personId) }
    var showSearch by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showAddRule by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (personId == 0L) "Νέο άτομο" else "Επεξεργασία") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Πίσω") }
                },
                actions = {
                    TextButton(onClick = { vm.save(onDone) }, enabled = vm.canSave) { Text("Αποθήκευση") }
                },
            )
        },
    ) { padding ->
        if (!vm.loaded) return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            vm.importedAs?.let { original ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Text(
                        "Η επαφή είναι αποθηκευμένη στο κινητό ως «$original». Γράψε το πραγματικό " +
                            "ονοματεπώνυμο για να βρεθεί η γιορτή.",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            OutlinedTextField(
                value = vm.fullName,
                onValueChange = vm::onNameChange,
                label = { Text("Ονοματεπώνυμο *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = vm.phone, onValueChange = { vm.phone = it },
                label = { Text("Τηλέφωνο") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = vm.messenger, onValueChange = { vm.messenger = it },
                label = { Text("Messenger (όνομα χρήστη)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = vm.instagram, onValueChange = { vm.instagram = it },
                label = { Text("Instagram (όνομα χρήστη)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = vm.email, onValueChange = { vm.email = it },
                label = { Text("Email") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )

            ListItem(
                headlineContent = { Text("Αγαπημένος/η") },
                supportingContent = { Text("Οι αγαπημένοι εμφανίζονται πρώτοι και μπορούν να έχουν δικές τους υπενθυμίσεις") },
                trailingContent = { Switch(checked = vm.isFavorite, onCheckedChange = { vm.isFavorite = it }) },
            )

            HorizontalDivider()
            SectionTitle("Πότε γιορτάζει")

            ModeOption(vm.mode == NamedayMode.ENTRIES, "Με βάση το όνομα") { vm.selectMode(NamedayMode.ENTRIES) }
            if (vm.mode == NamedayMode.ENTRIES) {
                Column(Modifier.padding(start = 16.dp)) {
                    if (vm.fullName.isNotBlank() && vm.suggestions.isEmpty()) {
                        Text(
                            if (vm.noNamedaySuggested) "Το όνομα δεν έχει γιορτή — συνήθως γιορτάζει των Αγίων Πάντων."
                            else "Δεν βρέθηκε γιορτή για αυτό το όνομα. Αναζήτησε το όνομα εορτής ή διάλεξε ημερομηνία.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (vm.suggestions.size > 1) {
                        Text(
                            "Το όνομα γιορτάζει σε περισσότερες από μία ημερομηνίες. Κράτησε επιλεγμένες αυτές που ισχύουν.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    (vm.suggestions + vm.extraSelected()).forEach { entry ->
                        EntryCheckRow(entry, vm.dateOf(entry), entry.id in vm.selectedIds) { vm.toggleEntry(entry) }
                    }
                    TextButton(onClick = { showSearch = true }) {
                        Icon(Icons.Filled.Search, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Αναζήτηση άλλου ονόματος εορτής")
                    }
                }
            }
            ModeOption(vm.mode == NamedayMode.CUSTOM_DATE, "Συγκεκριμένη ημερομηνία") { showDatePicker = true }
            if (vm.mode == NamedayMode.CUSTOM_DATE && vm.customMonth != null && vm.customDay != null) {
                Text(
                    "Κάθε χρόνο στις " + formatDayMonth(LocalDate.of(2024, vm.customMonth!!, vm.customDay!!)),
                    modifier = Modifier.padding(start = 56.dp),
                )
            }
            ModeOption(vm.mode == NamedayMode.ALL_SAINTS, "Αγίων Πάντων (για ονόματα χωρίς γιορτή)") {
                vm.selectMode(NamedayMode.ALL_SAINTS)
            }
            ModeOption(vm.mode == NamedayMode.NONE, "Δεν γιορτάζει") { vm.selectMode(NamedayMode.NONE) }

            if (vm.isFavorite) {
                HorizontalDivider()
                SectionTitle("Υπενθυμίσεις")
                ListItem(
                    headlineContent = { Text("Δικές μου υπενθυμίσεις") },
                    supportingContent = {
                        Text(
                            if (vm.useCustomReminders) "Αντί για τις προεπιλεγμένες (ρυθμίσεις)"
                            else "Χρησιμοποιούνται οι προεπιλεγμένες: την προηγούμενη και την ίδια μέρα"
                        )
                    },
                    trailingContent = {
                        Switch(checked = vm.useCustomReminders, onCheckedChange = { vm.useCustomReminders = it })
                    },
                )
                if (vm.useCustomReminders) {
                    if (vm.rules.isEmpty()) {
                        Text(
                            "Δεν υπάρχουν υπενθυμίσεις — πρόσθεσε τουλάχιστον μία.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    vm.rules.forEach { rule ->
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            ListItem(
                                headlineContent = { Text(describeRule(rule.daysBefore, rule.hour, rule.minute)) },
                                trailingContent = {
                                    IconButton(onClick = { vm.removeRule(rule) }) { Icon(Icons.Filled.Close, "Διαγραφή") }
                                },
                            )
                        }
                    }
                    OutlinedButton(onClick = { showAddRule = true }) {
                        Icon(Icons.Filled.Add, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Προσθήκη υπενθύμισης")
                    }
                }
            }
        }
    }

    if (showSearch) {
        EntrySearchDialog(
            search = vm::search,
            dateOf = vm::dateOf,
            isSelected = { it.id in vm.selectedIds },
            onToggle = vm::toggleEntry,
            onDismiss = { showSearch = false },
        )
    }
    if (showDatePicker) {
        val initial = if (vm.customMonth != null && vm.customDay != null)
            LocalDate.of(LocalDate.now().year, vm.customMonth!!, vm.customDay!!.coerceAtMost(28))
        else LocalDate.now()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val d = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        vm.setCustomDate(d.monthValue, d.dayOfMonth)
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Άκυρο") } },
        ) {
            DatePicker(state = state, title = { Text("Ημέρα γιορτής (το έτος δεν μετράει)", Modifier.padding(16.dp)) })
        }
    }
    if (showAddRule) {
        AddRuleDialog(
            onAdd = { days, h, m -> vm.addRule(days, h, m); showAddRule = false },
            onDismiss = { showAddRule = false },
        )
    }
}

fun describeRule(daysBefore: Int, hour: Int, minute: Int): String {
    val time = "%02d:%02d".format(hour, minute)
    return when (daysBefore) {
        0 -> "Την ίδια μέρα στις $time"
        1 -> "1 ημέρα πριν στις $time"
        else -> "$daysBefore ημέρες πριν στις $time"
    }
}

@Composable
private fun ModeOption(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(16.dp))
        Text(label)
    }
}

@Composable
private fun EntryCheckRow(entry: NamedayEntry, date: LocalDate, checked: Boolean, onToggle: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onToggle),
        leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
        headlineContent = { Text(entry.title) },
        supportingContent = {
            Text(
                formatDayMonth(date) + if (entry.isMovable) " (κινητή γιορτή)" else "",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

@Composable
private fun EntrySearchDialog(
    search: (String) -> List<NamedayEntry>,
    dateOf: (NamedayEntry) -> LocalDate,
    isSelected: (NamedayEntry) -> Boolean,
    onToggle: (NamedayEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query) { search(query) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Αναζήτηση γιορτής") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("π.χ. Γιώργος") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(results, key = { it.id }) { entry ->
                        EntryCheckRow(entry, dateOf(entry), isSelected(entry)) { onToggle(entry) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Τέλος") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRuleDialog(onAdd: (Int, Int, Int) -> Unit, onDismiss: () -> Unit) {
    var days by remember { mutableIntStateOf(1) }
    val time = rememberTimePickerState(initialHour = 10, initialMinute = 0, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Νέα υπενθύμιση") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (days > 0) days-- }) { Icon(Icons.Filled.Remove, "Λιγότερες") }
                    Text(
                        when (days) {
                            0 -> "Την ίδια μέρα"
                            1 -> "1 ημέρα πριν"
                            else -> "$days ημέρες πριν"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    IconButton(onClick = { if (days < 30) days++ }) { Icon(Icons.Filled.Add, "Περισσότερες") }
                }
                Spacer(Modifier.width(8.dp))
                TimeInput(state = time)
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(days, time.hour, time.minute) }) { Text("Προσθήκη") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Άκυρο") } },
    )
}
