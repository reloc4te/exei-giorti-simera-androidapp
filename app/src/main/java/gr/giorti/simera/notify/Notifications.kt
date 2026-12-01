package gr.giorti.simera.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import gr.giorti.simera.MainActivity
import gr.giorti.simera.R
import gr.giorti.simera.data.Reminder
import gr.giorti.simera.ui.components.ContactIntents
import gr.giorti.simera.ui.components.formatDayMonth

object Notifications {
    const val CHANNEL_ID = "namedays"
    const val EXTRA_PERSON_ID = "person_id"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = context.getString(R.string.channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun title(reminder: Reminder): String {
        val name = reminder.person.fullName
        return when (reminder.daysBefore) {
            0 -> "🎉 Σήμερα γιορτάζει: $name"
            1 -> "Αύριο γιορτάζει: $name"
            else -> "Σε ${reminder.daysBefore} ημέρες γιορτάζει: $name"
        }
    }

    @SuppressLint("MissingPermission") // checked by canPost()
    fun post(context: Context, reminder: Reminder, wishMessage: String) {
        if (!canPost(context)) return
        val person = reminder.person
        val notificationId = (person.id * 31 + reminder.daysBefore).toInt()

        val open = PendingIntent.getActivity(
            context,
            notificationId,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_PERSON_ID, person.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = "${reminder.celebration.label} · ${formatDayMonth(reminder.celebration.date)}" +
            if (reminder.daysBefore == 0) " — στείλε τις ευχές σου!" else ""

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title(reminder))
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)

        val phone = person.phone
        if (!phone.isNullOrBlank()) {
            fun action(requestOffset: Int, label: String, intent: Intent) = builder.addAction(
                0, label,
                PendingIntent.getActivity(
                    context, notificationId * 10 + requestOffset,
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            action(1, "Κλήση", ContactIntents.dial(phone))
            action(2, "Μήνυμα", ContactIntents.sms(phone, wishMessage))
            action(3, "WhatsApp", ContactIntents.whatsApp(phone, wishMessage))
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }
}
