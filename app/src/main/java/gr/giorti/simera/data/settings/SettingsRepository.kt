package gr.giorti.simera.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

/** App appearance: follow the phone, or force light/dark. */
enum class ThemeMode(val label: String) { SYSTEM("Συστήματος"), LIGHT("Φωτεινό"), DARK("Σκοτεινό") }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dayBeforeEnabled: Boolean = true,
    /** Minutes after midnight. */
    val dayBeforeTime: Int = 19 * 60,
    val sameDayEnabled: Boolean = true,
    val sameDayTime: Int = 9 * 60,
    /** Default reminders for people that are not favorites. */
    val notifyNonFavorites: Boolean = true,
    val wishMessage: String = DEFAULT_WISH,
) {
    companion object {
        const val DEFAULT_WISH = "Χρόνια πολλά! Να είσαι πάντα καλά και χαρούμενος/η! 🎉"
    }
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val dayBeforeEnabled = booleanPreferencesKey("day_before_enabled")
        val dayBeforeTime = intPreferencesKey("day_before_time")
        val sameDayEnabled = booleanPreferencesKey("same_day_enabled")
        val sameDayTime = intPreferencesKey("same_day_time")
        val notifyNonFavorites = booleanPreferencesKey("notify_non_favorites")
        val wishMessage = stringPreferencesKey("wish_message")
        val lastReminderCheck = longPreferencesKey("last_reminder_check")
        val todayFeed = stringPreferencesKey("today_feed")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    private fun Preferences.toSettings() = AppSettings(
        themeMode = this[Keys.themeMode]
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        dayBeforeEnabled = this[Keys.dayBeforeEnabled] ?: true,
        dayBeforeTime = this[Keys.dayBeforeTime] ?: (19 * 60),
        sameDayEnabled = this[Keys.sameDayEnabled] ?: true,
        sameDayTime = this[Keys.sameDayTime] ?: (9 * 60),
        notifyNonFavorites = this[Keys.notifyNonFavorites] ?: true,
        wishMessage = this[Keys.wishMessage] ?: AppSettings.DEFAULT_WISH,
    )

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val s = transform(prefs.toSettings())
            prefs[Keys.themeMode] = s.themeMode.name
            prefs[Keys.dayBeforeEnabled] = s.dayBeforeEnabled
            prefs[Keys.dayBeforeTime] = s.dayBeforeTime
            prefs[Keys.sameDayEnabled] = s.sameDayEnabled
            prefs[Keys.sameDayTime] = s.sameDayTime
            prefs[Keys.notifyNonFavorites] = s.notifyNonFavorites
            prefs[Keys.wishMessage] = s.wishMessage
        }
    }

    suspend fun lastReminderCheck(): Long? = context.dataStore.data.first()[Keys.lastReminderCheck]

    suspend fun setLastReminderCheck(millis: Long) {
        context.dataStore.edit { it[Keys.lastReminderCheck] = millis }
    }

    /** Cached "who celebrates today" feed: "yyyy-MM-dd|name1,name2". */
    suspend fun cachedTodayFeed(): String? = context.dataStore.data.first()[Keys.todayFeed]

    suspend fun setCachedTodayFeed(value: String) {
        context.dataStore.edit { it[Keys.todayFeed] = value }
    }
}
