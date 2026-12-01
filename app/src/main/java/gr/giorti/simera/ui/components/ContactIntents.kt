package gr.giorti.simera.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val GREEK: Locale = Locale.forLanguageTag("el-GR")

private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", GREEK)
private val fullDate = DateTimeFormatter.ofPattern("EEEE d MMMM", GREEK)

/** "23 Απριλίου" (genitive month, as Greeks write dates). */
fun formatDayMonth(date: LocalDate): String = dayMonth.format(date)

/** "Δευτέρα 30 Νοεμβρίου" */
fun formatFullDate(date: LocalDate): String = fullDate.format(date).replaceFirstChar { it.uppercase(GREEK) }

/** "Νοέμβριος 2026" */
fun formatMonthYear(date: LocalDate): String =
    date.month.getDisplayName(TextStyle.FULL_STANDALONE, GREEK).replaceFirstChar { it.uppercase(GREEK) } +
        " " + date.year

fun relativeDays(today: LocalDate, date: LocalDate): String {
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
    return when (days) {
        0L -> "Σήμερα"
        1L -> "Αύριο"
        2L -> "Μεθαύριο"
        else -> "σε $days ημέρες"
    }
}

object ContactIntents {

    /** Greek mobiles/landlines without a country code get +30. */
    fun international(phone: String): String {
        val cleaned = phone.filter { it.isDigit() || it == '+' }
        return when {
            cleaned.startsWith("+") -> cleaned
            cleaned.startsWith("00") -> "+" + cleaned.drop(2)
            cleaned.length == 10 && (cleaned.startsWith("69") || cleaned.startsWith("2")) -> "+30$cleaned"
            else -> cleaned
        }
    }

    fun dial(phone: String) = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone.trim())))

    fun sms(phone: String, body: String) =
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(phone.trim()))).putExtra("sms_body", body)

    fun viber(phone: String) =
        Intent(Intent.ACTION_VIEW, Uri.parse("viber://chat?number=" + Uri.encode(international(phone))))

    fun whatsApp(phone: String, body: String) = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://wa.me/" + international(phone).trimStart('+') + "?text=" + Uri.encode(body)),
    )

    fun messenger(username: String) =
        Intent(Intent.ACTION_VIEW, Uri.parse("https://m.me/" + Uri.encode(cleanHandle(username))))

    fun instagram(username: String) =
        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/" + Uri.encode(cleanHandle(username)) + "/"))

    fun email(address: String, body: String) = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(address.trim()))
        putExtra(Intent.EXTRA_SUBJECT, "Χρόνια πολλά!")
        putExtra(Intent.EXTRA_TEXT, body)
    }

    /** Accepts "@name", "name" or a full profile URL. */
    fun cleanHandle(value: String): String =
        value.trim().trimEnd('/').substringAfterLast('/').removePrefix("@")

    fun launch(context: Context, intent: Intent, appName: String) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Δεν βρέθηκε η εφαρμογή $appName", Toast.LENGTH_SHORT).show()
        }
    }
}
