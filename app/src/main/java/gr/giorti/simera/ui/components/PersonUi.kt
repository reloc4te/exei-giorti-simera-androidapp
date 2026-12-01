package gr.giorti.simera.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gr.giorti.simera.data.db.Person
import gr.giorti.simera.ui.theme.FavoriteGold

@Composable
fun Avatar(name: String, favorite: Boolean, size: Int = 44) {
    val initials = name.split(' ').filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.first().uppercase() }
    Box(
        modifier = Modifier
            .size(size.dp)
            .background(
                if (favorite) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.primaryContainer,
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials,
            style = MaterialTheme.typography.titleMedium,
            color = if (favorite) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
fun FavoriteToggle(favorite: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        Icon(
            if (favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
            contentDescription = if (favorite) "Αφαίρεση από αγαπημένους" else "Προσθήκη στους αγαπημένους",
            tint = if (favorite) FavoriteGold else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Opens a chooser: phone call, SMS, Viber or WhatsApp. */
@Composable
fun PhoneChooserDialog(phone: String, wishMessage: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    fun go(intent: android.content.Intent, app: String) {
        ContactIntents.launch(context, intent, app)
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(phone) },
        text = {
            Column {
                ChooserRow(Icons.Filled.Call, "Κλήση") { go(ContactIntents.dial(phone), "τηλεφώνου") }
                ChooserRow(Icons.Filled.Sms, "Μήνυμα (SMS)") { go(ContactIntents.sms(phone, wishMessage), "μηνυμάτων") }
                ChooserRow(Icons.Filled.PhoneInTalk, "Viber") { go(ContactIntents.viber(phone), "Viber") }
                ChooserRow(Icons.Filled.Chat, "WhatsApp") { go(ContactIntents.whatsApp(phone, wishMessage), "WhatsApp") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Άκυρο") } },
    )
}

@Composable
private fun ChooserRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** Quick contact buttons for whatever details the person has. */
@Composable
fun ContactButtons(person: Person, wishMessage: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var showPhone by remember { mutableStateOf(false) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        person.phone?.takeIf { it.isNotBlank() }?.let {
            FilledTonalIconButton(onClick = { showPhone = true }) {
                Icon(Icons.Filled.Phone, contentDescription = "Τηλέφωνο")
            }
        }
        person.messenger?.takeIf { it.isNotBlank() }?.let { handle ->
            FilledTonalIconButton(onClick = {
                ContactIntents.launch(context, ContactIntents.messenger(handle), "Messenger")
            }) { Icon(Icons.Filled.Forum, contentDescription = "Messenger") }
        }
        person.instagram?.takeIf { it.isNotBlank() }?.let { handle ->
            FilledTonalIconButton(onClick = {
                ContactIntents.launch(context, ContactIntents.instagram(handle), "Instagram")
            }) { Icon(Icons.Filled.CameraAlt, contentDescription = "Instagram") }
        }
        person.email?.takeIf { it.isNotBlank() }?.let { address ->
            FilledTonalIconButton(onClick = {
                ContactIntents.launch(context, ContactIntents.email(address, wishMessage), "email")
            }) { Icon(Icons.Filled.Email, contentDescription = "Email") }
        }
    }
    if (showPhone) {
        PhoneChooserDialog(person.phone.orEmpty(), wishMessage) { showPhone = false }
    }
}

/** Card for someone who celebrates: name, what they celebrate, and contact buttons. */
@Composable
fun CelebrationCard(
    person: Person,
    subtitle: String,
    wishMessage: String,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(person.fullName, person.isFavorite)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        person.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FavoriteToggle(person.isFavorite, onToggleFavorite)
            }
            val hasContacts = listOf(person.phone, person.messenger, person.instagram, person.email)
                .any { !it.isNullOrBlank() }
            if (hasContacts) {
                ContactButtons(person, wishMessage, Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = 16.dp, bottom = 8.dp),
    )
}

@Composable
fun EmptyNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}
