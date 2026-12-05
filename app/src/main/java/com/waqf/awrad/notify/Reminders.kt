package com.waqf.awrad.notify

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.waqf.awrad.MainActivity
import com.waqf.awrad.R
import com.waqf.awrad.data.Reminder
import java.util.Calendar

/**
 * The morning and evening reminders.
 *
 * On the project's standing decision there is **no foreground service**: the reminder is a plain
 * alarm (`AlarmManager`) that posts a notification. The sound is the reader's own file when they
 * picked one, and because a notification's sound is fixed on its channel, each sound gets its own
 * channel, named after the uri — changing the file makes a new channel and retires the old one.
 */
object Reminders {

    private const val GROUP = "awrad_reminders"
    const val EXTRA_SESSION = "session"

    fun requestCode(morning: Boolean) = if (morning) 1001 else 1002

    /** Arms the alarm for [r], or cancels it when the reminder is off. Safe to call repeatedly. */
    fun schedule(context: Context, morning: Boolean, r: Reminder) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode(morning),
            Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_SESSION, if (morning) "morning" else "evening"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!r.enabled) {
            am.cancel(pending)
            return
        }
        // An inexact repeating alarm is enough for a daily reminder, and it asks no special
        // permission — unlike an exact alarm, which Android 12 and later gate behind a prompt.
        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            nextTrigger(r),
            AlarmManager.INTERVAL_DAY,
            pending,
        )
    }

    /** Re-arms both alarms; called after a reboot and when the app starts. */
    fun rescheduleAll(context: Context, morning: Reminder, evening: Reminder) {
        schedule(context, true, morning)
        schedule(context, false, evening)
    }

    private fun nextTrigger(r: Reminder): Long {
        val now = Calendar.getInstance()
        val at = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, r.hour)
            set(Calendar.MINUTE, r.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (at.timeInMillis <= now.timeInMillis) at.add(Calendar.DAY_OF_YEAR, 1)
        return at.timeInMillis
    }

    /**
     * The channel for one reminder with one sound. Its id carries the sound, so a reader who picks
     * a new file gets a new channel with that file instead of a channel stuck on the old one.
     */
    private fun channelId(morning: Boolean, r: Reminder): String {
        val slot = if (morning) "morning" else "evening"
        val tone = when {
            !r.sound -> "silent"
            r.soundUri == null -> "default"
            else -> r.soundUri.hashCode().toUInt().toString(16)
        }
        return "awrad_${slot}_$tone"
    }

    private fun ensureChannel(context: Context, morning: Boolean, r: Reminder): String {
        val id = channelId(morning, r)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return id
        val nm = context.getSystemService(NotificationManager::class.java) ?: return id
        if (nm.getNotificationChannel(id) != null) return id
        val name = if (morning) "أذكار الصباح" else "أذكار المساء"
        val channel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply {
            description = "تنبيهٌ في وقته لجلسة الأذكار"
            if (r.sound) {
                val uri: Uri? = r.soundUri?.let(Uri::parse)
                    ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
                setSound(
                    uri,
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .build(),
                )
            } else {
                setSound(null, null)
            }
        }
        nm.createNotificationChannel(channel)
        // Channels for this slot that are no longer in use just clutter the system settings.
        nm.notificationChannels
            .filter { it.id.startsWith("awrad_${if (morning) "morning" else "evening"}_") && it.id != id }
            .forEach { nm.deleteNotificationChannel(it.id) }
        return id
    }

    /** Posts the reminder. Returns false when the reader has not granted notifications. */
    fun post(context: Context, morning: Boolean, r: Reminder, count: Int, minutes: Int): Boolean {
        val id = ensureChannel(context, morning, r)
        val session = if (morning) "morning" else "evening"
        val open = PendingIntent.getActivity(
            context,
            requestCode(morning),
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .putExtra(EXTRA_SESSION, session)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (morning) "أذكار الصباح" else "أذكار المساء"
        val body = buildString {
            append("${count.arabic()} أذكار")
            if (minutes > 0) append(" · نحو ${minutes.arabic()} دقائق")
        }
        val n: Notification = androidx.core.app.NotificationCompat.Builder(context, id)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setGroup(GROUP)
            .setContentIntent(open)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
            .setSilent(!r.sound)
            .build()
        if (!allowed(context)) return false
        NotificationManagerCompat.from(context).notify(requestCode(morning), n)
        return true
    }

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun Int.arabic(): String =
        toString().map { if (it.isDigit()) "٠١٢٣٤٥٦٧٨٩"[it - '0'] else it }.joinToString("")
}
