package com.arclife.app.data.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import com.arclife.app.R
import com.arclife.app.domain.BuiltInTone
import com.arclife.app.domain.SoundChoice
import com.arclife.app.domain.SoundRules

/**
 * Reminder / alarm sound and vibration. Kept in SharedPreferences because the notification code
 * (a BroadcastReceiver) needs the channel id synchronously.
 */
object SoundSettings {
    private const val PREFS = "sounds"
    private const val KEY_CHOICE = "choice"
    private const val KEY_VIBRATE = "vibrate"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun choice(context: Context): SoundChoice = SoundRules.decode(prefs(context).getString(KEY_CHOICE, null))
    fun vibrate(context: Context): Boolean = prefs(context).getBoolean(KEY_VIBRATE, true)

    fun save(context: Context, choice: SoundChoice, vibrate: Boolean) {
        prefs(context).edit().putString(KEY_CHOICE, SoundRules.encode(choice)).putBoolean(KEY_VIBRATE, vibrate).apply()
        ensureChannel(context)
    }

    fun channelId(context: Context): String = SoundRules.channelId(choice(context), vibrate(context))

    fun toneRes(t: BuiltInTone): Int = when (t) {
        BuiltInTone.CHIME -> R.raw.arc_chime
        BuiltInTone.BEEP -> R.raw.arc_beep
        BuiltInTone.RISING -> R.raw.arc_rising
        BuiltInTone.DIGITAL -> R.raw.arc_digital
        BuiltInTone.SOFT_BELL -> R.raw.arc_soft_bell
    }

    /** The uri that plays for [c], or null for silent. */
    fun uri(context: Context, c: SoundChoice): Uri? = when (c) {
        SoundChoice.Silent -> null
        SoundChoice.PhoneDefault -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        is SoundChoice.BuiltIn -> Uri.parse(ContentResolver.SCHEME_ANDROID_RESOURCE + "://" + context.packageName + "/" + toneRes(c.tone))
        is SoundChoice.Phone -> Uri.parse(c.uri)
    }

    /** Creates the channel for the current choice and removes reminder channels for old choices. */
    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val c = choice(context)
        val vib = vibrate(context)
        val id = SoundRules.channelId(c, vib)
        nm.notificationChannels.filter { it.id.startsWith(SoundRules.CHANNEL_PREFIX) && it.id != id }.forEach {
            try { nm.deleteNotificationChannel(it.id) } catch (e: Exception) { }
        }
        if (nm.getNotificationChannel(id) != null) return
        val channel = NotificationChannel(id, "Reminders & alarms", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Your reminders and event alerts. Sound: " + SoundRules.label(c)
            enableVibration(vib)
            if (vib) vibrationPattern = longArrayOf(0, 400, 250, 400)
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            setSound(uri(context, c), attrs)
        }
        nm.createNotificationChannel(channel)
    }
}
