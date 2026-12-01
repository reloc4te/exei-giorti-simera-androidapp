package gr.giorti.simera.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import gr.giorti.simera.AppContainer
import gr.giorti.simera.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId

/**
 * Keeps exactly one alarm set: the next reminder time across everyone.
 * When it fires, [ReminderReceiver] posts every reminder that became due since the last
 * check and schedules the following one. Rescheduled after boot, time changes and edits.
 */
class ReminderScheduler(private val context: Context, private val container: AppContainer) {
    private val mutex = Mutex()

    suspend fun scheduleNext() = mutex.withLock {
        val now = System.currentTimeMillis()
        if (container.settings.lastReminderCheck() == null) container.settings.setLastReminderCheck(now)
        val next = upcomingTriggers(now).firstOrNull()
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent()
        if (next == null) {
            alarmManager.cancel(pi)
            return@withLock
        }
        if (canExact(alarmManager)) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        }
    }

    /** Posts the reminders that became due since the last check (at most one day back). */
    suspend fun deliverDue() = mutex.withLock {
        val now = System.currentTimeMillis()
        val since = maxOf(container.settings.lastReminderCheck() ?: now, now - DAY_MS)
        val settings = container.settings.current()
        val people = container.db.people().getAll()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        container.celebrations.reminders(people, settings, today.minusDays(1), today)
            .filter { r ->
                val at = r.at.atZone(zone).toInstant().toEpochMilli()
                at > since && at <= now + GRACE_MS
            }
            .forEach { Notifications.post(context, it, settings.wishMessage) }
        container.settings.setLastReminderCheck(now + GRACE_MS)
    }

    private suspend fun upcomingTriggers(after: Long): List<Long> {
        val settings = container.settings.current()
        val people = container.db.people().getAll()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val last = maxOf(after, container.settings.lastReminderCheck() ?: after)
        return container.celebrations.reminders(people, settings, today, today.plusDays(400))
            .map { it.at.atZone(zone).toInstant().toEpochMilli() }
            .filter { it > last }
            .sorted()
    }

    private fun canExact(am: AlarmManager): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun canScheduleExact(): Boolean = canExact(context.getSystemService(AlarmManager::class.java))

    companion object {
        private const val DAY_MS = 24 * 60 * 60 * 1000L
        private const val GRACE_MS = 60 * 1000L
    }
}

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** Fired by the alarm: posts due reminders, then sets the next alarm. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        receiverScope.launch {
            try {
                val scheduler = context.container.scheduler
                scheduler.deliverDue()
                scheduler.scheduleNext()
            } finally {
                pending.finish()
            }
        }
    }
}

/** Boot, clock or timezone change, app update, exact-alarm permission change. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        receiverScope.launch {
            try {
                context.container.scheduler.scheduleNext()
            } finally {
                pending.finish()
            }
        }
    }
}
