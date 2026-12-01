package gr.giorti.simera.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PersonDao {
    @Transaction
    @Query("SELECT * FROM people")
    abstract fun observeAll(): Flow<List<PersonWithRules>>

    @Transaction
    @Query("SELECT * FROM people")
    abstract suspend fun getAll(): List<PersonWithRules>

    @Transaction
    @Query("SELECT * FROM people WHERE id = :id")
    abstract fun observe(id: Long): Flow<PersonWithRules?>

    @Transaction
    @Query("SELECT * FROM people WHERE id = :id")
    abstract suspend fun get(id: Long): PersonWithRules?

    @Insert
    abstract suspend fun insert(person: Person): Long

    @Update
    abstract suspend fun update(person: Person)

    @Delete
    abstract suspend fun delete(person: Person)

    @Query("UPDATE people SET isFavorite = :favorite WHERE id = :id")
    abstract suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM reminder_rules WHERE personId = :personId")
    abstract suspend fun deleteRules(personId: Long)

    @Insert
    abstract suspend fun insertRules(rules: List<ReminderRule>)

    @Insert
    abstract suspend fun insertAll(people: List<Person>)

    @Query("UPDATE people SET needsReview = 0 WHERE id = :id")
    abstract suspend fun clearReview(id: Long)

    @Query("DELETE FROM people WHERE id IN (:ids)")
    abstract suspend fun deleteAll(ids: List<Long>)

    /** Saves the person and replaces their custom reminders. Returns the person id. */
    @Transaction
    open suspend fun save(person: Person, rules: List<ReminderRule>): Long {
        val id = if (person.id == 0L) insert(person) else person.id.also { update(person) }
        deleteRules(id)
        if (rules.isNotEmpty()) insertRules(rules.map { it.copy(id = 0, personId = id) })
        return id
    }
}

class Converters {
    @TypeConverter
    fun modeToString(mode: NamedayMode): String = mode.name

    @TypeConverter
    fun stringToMode(value: String): NamedayMode =
        runCatching { NamedayMode.valueOf(value) }.getOrDefault(NamedayMode.ENTRIES)
}

@Database(entities = [Person::class, ReminderRule::class], version = 2, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun people(): PersonDao

    companion object {
        /** v2: phone-contacts import (review flag + contact lookup key). */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE people ADD COLUMN needsReview INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE people ADD COLUMN contactLookupKey TEXT")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "giorti.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
