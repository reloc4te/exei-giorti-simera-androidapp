package gr.giorti.simera.ui.person

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import gr.giorti.simera.AppContainer
import gr.giorti.simera.data.db.NamedayMode
import gr.giorti.simera.ui.components.Avatar
import gr.giorti.simera.ui.components.ContactIntents
import gr.giorti.simera.ui.components.EmptyNote
import gr.giorti.simera.ui.components.FavoriteToggle
import gr.giorti.simera.ui.components.PhoneChooserDialog
import gr.giorti.simera.ui.components.SectionTitle
import gr.giorti.simera.ui.components.formatFullDate
import gr.giorti.simera.ui.components.relativeDays
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonDetailScreen(
    container: AppContainer,
    personId: Long,
    onEdit: () -> Unit,
    onBack: () -> Unit,
) {
    val vm: PersonDetailViewModel = viewModel(key = "detail$personId") { PersonDetailViewModel(container, personId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    var showPhone by remember { mutableStateOf(false) }
    val today = LocalDate.now()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Πίσω") }
                },
                actions = {
                    state?.let { s -> FavoriteToggle(s.data.person.isFavorite) { vm.toggleFavorite(s.data.person) } }
                    IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Επεξεργασία") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Διαγραφή") }
                },
            )
        },
    ) { padding ->
        val s = state ?: return@Scaffold
        val p = s.data.person
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(p.fullName, p.isFavorite, size = 64)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(p.fullName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (p.isFavorite) "Αγαπημένος/η" else "Στη λίστα ευχών",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (p.needsReview) {
                Card(
                    onClick = onEdit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(
                            containerColor = Color.Transparent,
                            headlineColor = MaterialTheme.colorScheme.onErrorContainer,
                            supportingColor = MaterialTheme.colorScheme.onErrorContainer,
                            leadingIconColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        leadingContent = { Icon(Icons.Filled.Warning, null) },
                        headlineContent = { Text("Χρειάζεται το πραγματικό όνομα") },
                        supportingContent = {
                            Text("«${p.fullName}» δεν μοιάζει με όνομα, οπότε δεν βρίσκουμε τη γιορτή. Πάτησε για διόρθωση.")
                        },
                    )
                }
            }

            SectionTitle("Γιορτή")
            if (s.upcoming.isEmpty()) {
                EmptyNote(
                    if (p.namedayMode == NamedayMode.NONE) "Δεν γιορτάζει."
                    else "Δεν έχει οριστεί γιορτή. Πάτησε επεξεργασία για να επιλέξεις."
                )
            }
            s.upcoming.forEach { c ->
                Card(Modifier.fillMaxWidth()) {
                    ListItem(
                        leadingContent = { Icon(Icons.Filled.Event, null) },
                        headlineContent = { Text(formatFullDate(c.date)) },
                        supportingContent = { Text(c.label) },
                        trailingContent = { Text(relativeDays(today, c.date)) },
                    )
                }
            }

            SectionTitle("Επικοινωνία")
            val noContacts = listOf(p.phone, p.messenger, p.instagram, p.email).all { it.isNullOrBlank() }
            if (noContacts) EmptyNote("Δεν υπάρχουν στοιχεία επικοινωνίας.")
            p.phone?.takeIf { it.isNotBlank() }?.let {
                ContactRow(Icons.Filled.Phone, "Τηλέφωνο", it) { showPhone = true }
            }
            p.messenger?.takeIf { it.isNotBlank() }?.let {
                ContactRow(Icons.Filled.Forum, "Messenger", it) {
                    ContactIntents.launch(context, ContactIntents.messenger(it), "Messenger")
                }
            }
            p.instagram?.takeIf { it.isNotBlank() }?.let {
                ContactRow(Icons.Filled.CameraAlt, "Instagram", "@" + ContactIntents.cleanHandle(it)) {
                    ContactIntents.launch(context, ContactIntents.instagram(it), "Instagram")
                }
            }
            p.email?.takeIf { it.isNotBlank() }?.let {
                ContactRow(Icons.Filled.Email, "Email", it) {
                    ContactIntents.launch(context, ContactIntents.email(it, s.wishMessage), "email")
                }
            }

            SectionTitle("Υπενθυμίσεις")
            val reminderText = when {
                p.isFavorite && p.useCustomReminders && s.data.rules.isEmpty() -> listOf("Καμία υπενθύμιση")
                p.isFavorite && p.useCustomReminders -> s.data.rules
                    .sortedWith(compareByDescending<gr.giorti.simera.data.db.ReminderRule> { it.daysBefore }
                        .thenBy { it.hour * 60 + it.minute })
                    .map { describeRule(it.daysBefore, it.hour, it.minute) }
                else -> listOf("Προεπιλεγμένες υπενθυμίσεις (δες Ρυθμίσεις)")
            }
            reminderText.forEach {
                ListItem(leadingContent = { Icon(Icons.Filled.Notifications, null) }, headlineContent = { Text(it) })
            }
        }
    }

    val s = state
    if (showPhone && s != null) {
        PhoneChooserDialog(s.data.person.phone.orEmpty(), s.wishMessage) { showPhone = false }
    }
    if (confirmDelete && s != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Διαγραφή") },
            text = { Text("Να διαγραφεί ο/η ${s.data.person.fullName} από τη λίστα σου;") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(s.data.person, onBack)
                }) { Text("Διαγραφή") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Άκυρο") } },
        )
    }
}

@Composable
private fun ContactRow(icon: ImageVector, label: String, value: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        ListItem(
            modifier = Modifier.clickable(onClick = onClick),
            leadingContent = { Icon(icon, null) },
            overlineContent = { Text(label) },
            headlineContent = { Text(value) },
        )
    }
}
