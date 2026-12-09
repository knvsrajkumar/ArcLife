package com.arclife.app.data.alarm

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.arclife.app.ArcActivity
import com.arclife.app.R

/** Posts local notifications. Nothing is sent off the phone. */
object Notifier {
    const val CHANNEL_REMINDERS = "reminders"

    /** The reminder channel for the chosen sound (Settings > Alarm & notification sounds). */
    fun createChannels(context: Context) {
        SoundSettings.ensureChannel(context)
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * [brandName] is the user's own app name (shown next to the system app label), or null
     * for the default name.
     */
    @SuppressLint("MissingPermission") // checked in canPost()
    fun show(context: Context, notificationId: Int, title: String, text: String, brandName: String? = null, largeIcon: android.graphics.Bitmap? = null) {
        if (!canPost(context)) return
        val open = Intent(context, ArcActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        SoundSettings.ensureChannel(context)
        val notification = NotificationCompat.Builder(context, SoundSettings.channelId(context))
            .setSmallIcon(R.drawable.ic_stat_arc)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .apply { if (brandName != null) setSubText(brandName) }
            // The user's own logo (Settings > Branding) as the large icon.
            .apply { if (largeIcon != null) setLargeIcon(largeIcon) }
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (e: SecurityException) {
            // Permission was withdrawn between the check and the call; nothing else to do.
        }
    }
}
