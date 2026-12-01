package gr.giorti.simera

import android.app.Application
import android.content.Context
import gr.giorti.simera.data.Celebrations
import gr.giorti.simera.data.contacts.ContactsImporter
import gr.giorti.simera.data.db.AppDatabase
import gr.giorti.simera.data.nameday.NamedayRepository
import gr.giorti.simera.data.settings.SettingsRepository
import gr.giorti.simera.data.today.TodayFeed
import gr.giorti.simera.notify.Notifications
import gr.giorti.simera.notify.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Simple manual dependency container. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val db: AppDatabase by lazy { AppDatabase.create(appContext) }
    val namedays: NamedayRepository by lazy { NamedayRepository.get(appContext) }
    val celebrations: Celebrations by lazy { Celebrations(namedays) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }
    val todayFeed: TodayFeed by lazy { TodayFeed(settings) }
    val scheduler: ReminderScheduler by lazy { ReminderScheduler(appContext, this) }
    val contactsImporter: ContactsImporter by lazy { ContactsImporter(appContext, this) }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Recomputes the next reminder alarm in the background (after any data change). */
    fun reschedule() {
        appScope.launch { scheduler.scheduleNext() }
    }
}

class GiortiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannel(this)
        container.reschedule()
    }
}

val Context.container: AppContainer get() = (applicationContext as GiortiApp).container
