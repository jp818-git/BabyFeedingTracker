package com.babyfeedingtracker.alarm

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.babyfeedingtracker.Fmt
import com.babyfeedingtracker.MainActivity
import com.babyfeedingtracker.R
import com.babyfeedingtracker.data.CustomEntry
import com.babyfeedingtracker.data.FeedingSlot
import com.babyfeedingtracker.data.SOUND_SILENT

object Notifier {
    private const val CHANNEL_PREFIX = "feeding_alerts_"

    fun resolveSound(soundUri: String?): Uri? = when (soundUri) {
        null -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        SOUND_SILENT -> null
        else -> Uri.parse(soundUri)
    }

    @SuppressLint("MissingPermission")
    fun show(context: Context, slot: FeedingSlot, soundUri: String?) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val channelId = ensureChannel(context, resolveSound(soundUri))
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        fun actionIntent(code: Int, action: String) = PendingIntent.getBroadcast(
            context, (slot.id * 10 + code).toInt(),
            Intent(context, AlarmReceiver::class.java)
                .setAction(action)
                .putExtra(AlarmActions.EXTRA_SLOT_ID, slot.id),
            flags
        )

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            flags
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Feeding time")
            .setContentText("Scheduled for ${Fmt.time(slot.scheduledTime)}")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000) // sound stops after 60 seconds
            .addAction(0, "Mark done", actionIntent(1, AlarmActions.DONE))
            .addAction(0, "Snooze 10 min", actionIntent(2, AlarmActions.SNOOZE))
            .build()

        // Repeat the sound until the user reacts or the notification times out.
        notification.flags = notification.flags or Notification.FLAG_INSISTENT

        NotificationManagerCompat.from(context).notify(slot.id.toInt(), notification)
    }

    /** Daily reminder from a custom entry: shows the note; no action buttons needed. */
    @SuppressLint("MissingPermission")
    fun showReminder(context: Context, entry: CustomEntry, soundUri: String?) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val channelId = ensureChannel(context, resolveSound(soundUri))
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = entry.note.ifBlank { "Reminder" }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Reminder")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .build()
        notification.flags = notification.flags or Notification.FLAG_INSISTENT

        // Offset keeps reminder notification ids apart from feeding-slot ids.
        NotificationManagerCompat.from(context).notify(REMINDER_ID_OFFSET + entry.id.toInt(), notification)
    }

    private const val REMINDER_ID_OFFSET = 1_000_000

    fun cancel(context: Context, slotId: Long) {
        NotificationManagerCompat.from(context).cancel(slotId.toInt())
    }

    /**
     * A channel's sound can't change after creation, so each sound gets its own channel id.
     * Channels for sounds that are no longer selected are removed.
     * Audio usage is NOTIFICATION, so the alert follows notification volume / DND.
     */
    private fun ensureChannel(context: Context, sound: Uri?): String {
        val id = CHANNEL_PREFIX + (sound?.toString()?.hashCode() ?: "silent")
        val nm = context.getSystemService(NotificationManager::class.java)

        if (nm.getNotificationChannel(id) == null) {
            val channel = NotificationChannel(id, "Feeding alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Rings when a feeding is due"
                enableVibration(true)
                setSound(
                    sound,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            nm.createNotificationChannel(channel)
        }
        nm.notificationChannels
            .filter { it.id.startsWith(CHANNEL_PREFIX) && it.id != id }
            .forEach { nm.deleteNotificationChannel(it.id) }
        return id
    }
}
