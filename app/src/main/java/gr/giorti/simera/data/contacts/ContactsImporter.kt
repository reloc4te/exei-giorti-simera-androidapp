package gr.giorti.simera.data.contacts

import android.content.Context
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import gr.giorti.simera.AppContainer
import gr.giorti.simera.data.db.NamedayMode
import gr.giorti.simera.data.db.Person
import gr.giorti.simera.data.nameday.GreekText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PhoneContact(
    val lookupKey: String,
    val name: String,
    val phone: String?,
    val email: String?,
)

data class ImportResult(val added: Int, val flagged: Int, val skipped: Int)

/** Imports every phone contact into the list. Needs READ_CONTACTS (asked by the UI first). */
class ContactsImporter(private val context: Context, private val c: AppContainer) {

    suspend fun importAll(): ImportResult = withContext(Dispatchers.IO) {
        val contacts = readContacts()
        val existing = c.db.people().getAll().map { it.person }
        val knownKeys = existing.mapNotNullTo(HashSet()) { it.contactLookupKey }
        val knownNamePhones = existing.mapTo(HashSet()) { identity(it.fullName, it.phone) }
        val check = NameCheck(c.namedays)

        var skipped = 0
        val toAdd = mutableListOf<Person>()
        for (contact in contacts) {
            val id = identity(contact.name, contact.phone)
            if (contact.lookupKey in knownKeys || id in knownNamePhones) {
                skipped++
                continue
            }
            knownNamePhones += id
            toAdd += personFrom(contact, check)
        }
        if (toAdd.isNotEmpty()) c.db.people().insertAll(toAdd)
        c.reschedule()
        ImportResult(added = toAdd.size, flagged = toAdd.count { it.needsReview }, skipped = skipped)
    }

    private fun personFrom(contact: PhoneContact, check: NameCheck): Person {
        val flagged = check.needsReview(contact.name)
        val matches = if (NameCheck.isOnlyNicknames(contact.name)) emptyList() else c.namedays.matchesFor(contact.name)
        val mode = when {
            matches.isNotEmpty() -> NamedayMode.ENTRIES
            !flagged && c.namedays.hasNoNameday(contact.name) -> NamedayMode.ALL_SAINTS
            else -> NamedayMode.ENTRIES // no nameday until the user fixes the name
        }
        return Person(
            fullName = contact.name.trim().replace(Regex("\\s+"), " "),
            phone = contact.phone,
            email = contact.email,
            namedayMode = mode,
            namedayEntryIds = matches.map { it.id }.sorted().joinToString(","),
            needsReview = flagged,
            contactLookupKey = contact.lookupKey,
        )
    }

    /** Same person if same name and same last 10 phone digits (or no phone). */
    private fun identity(name: String, phone: String?): String =
        GreekText.plain(name).replace(Regex("\\s+"), " ") + "|" + phone.orEmpty().filter { it.isDigit() }.takeLast(10)

    private fun readContacts(): List<PhoneContact> {
        val resolver = context.contentResolver
        val names = LinkedHashMap<String, String>()
        resolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(ContactsContract.Contacts.LOOKUP_KEY, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY),
            null, null,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY + " ASC",
        )?.use { cur ->
            while (cur.moveToNext()) {
                val key = cur.getString(0) ?: continue
                val name = cur.getString(1)?.trim().orEmpty()
                if (name.isNotEmpty()) names[key] = name
            }
        }

        // Phones and emails in one pass; prefer mobile numbers and primary entries.
        val phones = HashMap<String, Pair<Int, String>>() // key -> (score, number)
        val emails = HashMap<String, Pair<Int, String>>()
        resolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(
                ContactsContract.Data.LOOKUP_KEY, ContactsContract.Data.MIMETYPE,
                ContactsContract.Data.DATA1, ContactsContract.Data.DATA2, ContactsContract.Data.IS_PRIMARY,
            ),
            ContactsContract.Data.MIMETYPE + " IN (?, ?)",
            arrayOf(Phone.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE),
            null,
        )?.use { cur ->
            while (cur.moveToNext()) {
                val key = cur.getString(0) ?: continue
                val value = cur.getString(2)?.trim().takeUnless { it.isNullOrEmpty() } ?: continue
                val type = cur.getInt(3)
                val primary = cur.getInt(4) != 0
                if (cur.getString(1) == Phone.CONTENT_ITEM_TYPE) {
                    val score = (if (primary) 2 else 0) + (if (type == Phone.TYPE_MOBILE) 1 else 0)
                    if ((phones[key]?.first ?: -1) < score) phones[key] = score to value
                } else {
                    val score = if (primary) 1 else 0
                    if ((emails[key]?.first ?: -1) < score) emails[key] = score to value
                }
            }
        }

        return names.map { (key, name) -> PhoneContact(key, name, phones[key]?.second, emails[key]?.second) }
    }
}
