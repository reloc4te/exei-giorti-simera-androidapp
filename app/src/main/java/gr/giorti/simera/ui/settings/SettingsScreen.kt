package gr.giorti.simera.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.giorti.simera.AppContainer
import gr.giorti.simera.data.Celebration
import gr.giorti.simera.data.Reminder
import gr.giorti.simera.data.db.Person
import gr.giorti.simera.data.settings.AppSettings
import gr.giorti.simera.data.settings.ThemeMode
import gr.giorti.simera.notify.Notifications
import gr.giorti.simera.ui.components.SectionTitle
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle(AppSettings())
    var editingTime by remember { mutableStateOf<String?>(null) } // "before" | "same"
    var wish by remember { mutableStateOf<String?>(null) }
    var notificationsAllowed by remember { mutableStateOf(Notifications.canPost(context)) }
    var exactAllowed by remember { mutableStateOf(container.scheduler.canScheduleExact()) }

    LifecycleResumeEffect(Unit) {
        notificationsAllowed = Notifications.canPost(context)
        exactAllowed = container.scheduler.canScheduleExact()
        onPauseOrDispose { }
    }

    fun update(transform: (AppSettings) -> AppSettings) = scope.launch {
        container.settings.update(transform)
        container.scheduler.scheduleNext()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ρυθμίσεις") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Πίσω") } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!notificationsAllowed) {
                ListItem(
                    headlineContent = { Text("Οι ειδοποιήσεις είναι απενεργοποιημένες") },
                    supportingContent = { Text("Πάτησε για να τις ενεργοποιήσεις από τις ρυθμίσεις του κινητού") },
                    modifier = Modifier.clickable {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    },
                )
            }
            if (!exactAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ListItem(
                    headlineContent = { Text("Ακριβής ώρα ειδοποιήσεων") },
                    supportingContent = {
                        Text("Χωρίς αυτή την άδεια οι ειδοποιήσεις μπορεί να έρχονται με λίγα λεπτά καθυστέρηση. Πάτησε για να την επιτρέψεις.")
                    },
                    modifier = Modifier.clickable {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                        )
                    },
                )
            }

            SectionTitle("Εμφάνιση")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { i, mode ->
                    SegmentedButton(
                        selected = settings.themeMode == mode,
                        onClick = { update { it.copy(themeMode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                        icon = {
                            Icon(
                                when (mode) {
                                    ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                                    ThemeMode.LIGHT -> Icons.Filled.LightMode
                                    ThemeMode.DARK -> Icons.Filled.DarkMode
                                },
                                contentDescription = null,
                                modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                            )
                        },
                    ) { Text(mode.label) }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle("Προεπιλεγμένες υπενθυμίσεις")
            ListItem(
                headlineContent = { Text("Την προηγούμενη μέρα") },
                supportingContent = { Text("στις " + hhmm(settings.dayBeforeTime) + " · πάτησε για αλλαγή ώρας") },
                trailingContent = {
                    Switch(settings.dayBeforeEnabled, onCheckedChange = { v -> update { it.copy(dayBeforeEnabled = v) } })
                },
                modifier = Modifier.clickable { editingTime = "before" },
            )
            ListItem(
                headlineContent = { Text("Την ημέρα της γιορτής") },
                supportingContent = { Text("στις " + hhmm(settings.sameDayTime) + " · πάτησε για αλλαγή ώρας") },
                trailingContent = {
                    Switch(settings.sameDayEnabled, onCheckedChange = { v -> update { it.copy(sameDayEnabled = v) } })
                },
                modifier = Modifier.clickable { editingTime = "same" },
            )
            ListItem(
                headlineContent = { Text("Και για όσους δεν είναι αγαπημένοι") },
                supportingContent = { Text("Αν το κλείσεις, θα ειδοποιείσαι μόνο για τους αγαπημένους") },
                trailingContent = {
                    Switch(settings.notifyNonFavorites, onCheckedChange = { v -> update { it.copy(notifyNonFavorites = v) } })
                },
            )
            Text(
                "Για τους αγαπημένους μπορείς να ορίσεις δικές σου υπενθυμίσεις από την επεξεργασία του ατόμου.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = {
                val sample = Person(id = -1, fullName = "Δοκιμή Ειδοποίησης", isFavorite = true)
                val today = LocalDate.now()
                Notifications.post(
                    context,
                    Reminder(sample, Celebration(sample, today, "Δοκιμή"), LocalDateTime.now(), 0),
                    settings.wishMessage,
                )
            }) { Text("Δοκιμαστική ειδοποίηση") }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle("Μήνυμα ευχών")
            Text(
                "Συμπληρώνεται αυτόματα σε SMS, WhatsApp και email.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = wish ?: settings.wishMessage,
                onValueChange = { wish = it },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                onClick = { val w = wish ?: return@TextButton; update { it.copy(wishMessage = w.ifBlank { AppSettings.DEFAULT_WISH }) } },
                enabled = wish != null && wish != settings.wishMessage,
            ) { Text("Αποθήκευση μηνύματος") }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle("Σχετικά")
            Text(
                "Τα δεδομένα εορτολογίου προέρχονται από το www.eortologio.gr. Οι κινητές γιορτές " +
                    "(π.χ. του Αγίου Γεωργίου, του Πάσχα) υπολογίζονται αυτόματα κάθε χρόνο.",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.eortologio.gr")))
            }) { Text("www.eortologio.gr") }
        }
    }

    editingTime?.let { which ->
        val minutes = if (which == "before") settings.dayBeforeTime else settings.sameDayTime
        val state = rememberTimePickerState(initialHour = minutes / 60, initialMinute = minutes % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { editingTime = null },
            title = { Text(if (which == "before") "Την προηγούμενη μέρα" else "Την ημέρα της γιορτής") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val value = state.hour * 60 + state.minute
                    update { if (which == "before") it.copy(dayBeforeTime = value) else it.copy(sameDayTime = value) }
                    editingTime = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { editingTime = null }) { Text("Άκυρο") } },
        )
    }
}

private fun hhmm(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)
