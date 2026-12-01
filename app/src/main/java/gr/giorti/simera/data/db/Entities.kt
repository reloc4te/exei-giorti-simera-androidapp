package gr.giorti.simera.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** How the app decides when a person celebrates. */
enum class NamedayMode {
    /** One or more eortologio entries (ids in [Person.namedayEntryIds]). */
    ENTRIES,

    /** A fixed day/month the user picked. */
    CUSTOM_DATE,

    /** Names without a saint celebrate on All Saints' Sunday. */
    ALL_SAINTS,

    /** No nameday: never shown or notified. */
    NONE,
}

@Entity(tableName = "people")
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val phone: String? = null,
    val messenger: String? = null,
    val instagram: String? = null,
    val email: String? = null,
    val isFavorite: Boolean = false,
    val namedayMode: NamedayMode = NamedayMode.ENTRIES,
    /** Comma separated eortologio entry ids, used when [namedayMode] is ENTRIES. */
    val namedayEntryIds: String = "",
    val customMonth: Int? = null,
    val customDay: Int? = null,
    /** Favorites only: use [ReminderRule]s instead of the default reminders. */
    val useCustomReminders: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Imported with a name that doesn't look like a real one ("Μαμά") — the user should fix it. */
    @ColumnInfo(defaultValue = "0") val needsReview: Boolean = false,
    /** Phone contact this person was imported from, so a re-import skips them. */
    val contactLookupKey: String? = null,
) {
    val entryIds: List<Int>
        get() = namedayEntryIds.split(',').mapNotNull { it.trim().toIntOrNull() }

    val firstName: String get() = fullName.trim().substringBefore(' ')
}

/** A custom reminder: [daysBefore] days before the nameday, at [hour]:[minute]. */
@Entity(
    tableName = "reminder_rules",
    foreignKeys = [ForeignKey(
        entity = Person::class,
        parentColumns = ["id"],
        childColumns = ["personId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("personId")],
)
data class ReminderRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val daysBefore: Int,
    val hour: Int,
    val minute: Int,
)

data class PersonWithRules(
    @Embedded val person: Person,
    @Relation(parentColumn = "id", entityColumn = "personId")
    val rules: List<ReminderRule>,
)
