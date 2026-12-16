// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import org.prauga.assistant.R
import org.prauga.assistant.context.Reminder
import timber.log.Timber

/**
 * The phone side of a reminder call: an incoming-call notification that rings until answered,
 * declined or [RING_MILLIS] pass, and a missed-call notification after. Over the lock screen both
 * show only that Veya called; the reminder shows once the phone is unlocked or the call answered.
 */
class ReminderCalls(private val context: Context, private val text: ReminderCallText) {
    private val manager = NotificationManagerCompat.from(context)

    val allowed: Boolean
        get() =
            manager.areNotificationsEnabled() &&
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED)

    /** False when Android shows the call as a heads-up notification instead of over everything. */
    val fullScreen: Boolean
        get() =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
                context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun ring(reminder: Reminder): Boolean {
        if (!allowed) return false
        createChannels()
        val veya =
            Person.Builder()
                .setName(context.getString(R.string.app_name))
                .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                .setImportant(true)
                .build()
        val screen =
            ReminderCallActivity.pending(context, ReminderCallActivity.ACTION_RING, reminder.id)
        val answer =
            ReminderCallActivity.pending(context, ReminderCallActivity.ACTION_ANSWER, reminder.id)
        val decline =
            PendingIntent.getBroadcast(
                context,
                0,
                ReminderReceiver.intent(context, ReminderReceiver.ACTION_DECLINE, reminder.id),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val notification =
            NotificationCompat.Builder(context, CALLS)
                .setSmallIcon(R.drawable.ic_reminder_call)
                .setContentText(text.reason(reminder))
                .setStyle(NotificationCompat.CallStyle.forIncomingCall(veya, decline, answer))
                // Android shows this over the lock screen only when allowed; else as a heads-up.
                .setFullScreenIntent(screen, true)
                .setContentIntent(screen)
                // An alarm rather than a call: Do Not Disturb lets alarms through, and calls only
                // from contacts, which Veya is not.
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setOngoing(true)
                .setTimeoutAfter(RING_MILLIS)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(public(CALLS, R.string.reminder_call_public))
                .build()
        notification.flags = notification.flags or Notification.FLAG_INSISTENT
        return post(CALL_TAG, reminder.id, notification)
    }

    fun missed(reminder: Reminder): Boolean {
        if (!allowed) return false
        createChannels()
        val notification =
            NotificationCompat.Builder(context, MISSED)
                .setSmallIcon(R.drawable.ic_reminder_call)
                .setContentTitle(context.getString(R.string.reminder_missed_title))
                .setContentText(text.reason(reminder))
                .setWhen(reminder.at)
                .setShowWhen(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .setContentIntent(
                    ReminderCallActivity.pending(
                        context,
                        ReminderCallActivity.ACTION_OPEN,
                        reminder.id,
                    ),
                )
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(public(MISSED, R.string.reminder_missed_title))
                .build()
        return post(MISSED_TAG, reminder.id, notification)
    }

    fun stopRinging(id: Long) {
        manager.cancel(CALL_TAG, id.toInt())
    }

    fun dismiss(id: Long) {
        stopRinging(id)
        manager.cancel(MISSED_TAG, id.toInt())
    }

    private fun public(channel: String, @StringRes title: Int): Notification =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_reminder_call)
            .setContentTitle(context.getString(title))
            .build()

    private fun post(tag: String, id: Long, notification: Notification): Boolean =
        try {
            manager.notify(tag, id.toInt(), notification)
            true
        } catch (e: SecurityException) {
            Timber.w(e, "Reminder notification not shown")
            false
        }

    private fun createChannels() {
        val ringtone =
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        manager.createNotificationChannelsCompat(
            listOf(
                NotificationChannelCompat.Builder(CALLS, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName(context.getString(R.string.reminder_calls_channel))
                    .setDescription(context.getString(R.string.reminder_calls_channel_description))
                    .setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                        ringtone,
                    )
                    .setVibrationEnabled(true)
                    .setVibrationPattern(VIBRATION)
                    .build(),
                NotificationChannelCompat.Builder(
                        MISSED,
                        NotificationManagerCompat.IMPORTANCE_DEFAULT,
                    )
                    .setName(context.getString(R.string.reminder_missed_channel))
                    .setDescription(context.getString(R.string.reminder_missed_channel_description))
                    .build(),
            ),
        )
    }

    companion object {
        /** How long a call rings before it becomes a missed call. */
        const val RING_MILLIS = 30_000L

        private const val CALLS = "reminder_calls"
        private const val MISSED = "reminder_missed"
        private const val CALL_TAG = "reminder_call"
        private const val MISSED_TAG = "reminder_missed"
        private val VIBRATION = longArrayOf(0, 1_000, 1_000)
    }
}
