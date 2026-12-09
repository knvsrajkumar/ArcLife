package com.arclife.app.data.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.arclife.app.data.db.ArcDatabase
import com.arclife.app.data.db.CalendarEventEntity
import com.arclife.app.data.db.ReminderEntity
import com.arclife.app.domain.ReminderRules
import com.arclife.app.domain.ReminderSpec
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

fun ReminderEntity.spec() = ReminderSpec(timeMinutes, daysMask, onceEpochDay, intervalMinutes, endMinutes)

/**
 * Schedules one alarm per reminder / event (the next occurrence only). When it fires,
 * [ReminderReceiver] shows the notification and schedules the following occurrence.
 */
class ReminderScheduler(context: Context, private val db: ArcDatabase) {
    private val appContext = context.applicationContext
    private val alarmManager: AlarmManager? = appContext.getSystemService(AlarmManager::class.java)

    /** Android 12+ may require the user to allow exact alarms; otherwise alarms may be a few minutes late. */
    fun canScheduleExact(): Boolean {
        val am = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
    }

    suspend fun rescheduleAll() {
        db.reminderDao().all().forEach { schedule(it) }
        db.calendarEventDao().upcomingWithNotify(LocalDate.now().toEpochDay()).forEach { scheduleEvent(it) }
    }

    /** [after] lets the receiver skip past the occurrence that has just fired. */
    fun schedule(r: ReminderEntity, after: LocalDateTime = LocalDateTime.now()) {
        cancel(KIND_REMINDER, r.id)
        if (!r.enabled) return
        val next = ReminderRules.nextTrigger(after, r.spec()) ?: return
        setAlarm(toMillis(next), pendingIntent(KIND_REMINDER, r.id))
    }

    fun scheduleEvent(e: CalendarEventEntity) {
        cancel(KIND_EVENT, e.id)
        val start = e.startMinutes
        if (!e.notify || start == null) return
        val at = LocalDate.ofEpochDay(e.epochDay).atStartOfDay().plusMinutes(start.toLong())
        if (!at.isAfter(LocalDateTime.now())) return
        setAlarm(toMillis(at), pendingIntent(KIND_EVENT, e.id))
    }

    fun cancelReminder(id: String) = cancel(KIND_REMINDER, id)
    fun cancelEvent(id: String) = cancel(KIND_EVENT, id)

    private fun toMillis(t: LocalDateTime): Long = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun intent(kind: String, id: String) = Intent(appContext, ReminderReceiver::class.java).apply {
        action = ReminderReceiver.ACTION_FIRE
        // A unique data URI makes each alarm's PendingIntent distinct.
        data = Uri.parse("arclife://$kind/$id")
    }

    private fun pendingIntent(kind: String, id: String): PendingIntent =
        PendingIntent.getBroadcast(
            appContext, 0, intent(kind, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun cancel(kind: String, id: String) {
        val existing = PendingIntent.getBroadcast(
            appContext, 0, intent(kind, id),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            alarmManager?.cancel(existing)
            existing.cancel()
        }
    }

    private fun setAlarm(atMillis: Long, pi: PendingIntent) {
        val am = alarmManager ?: return
        try {
            if (canScheduleExact()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }

    companion object {
        const val KIND_REMINDER = "reminder"
        const val KIND_EVENT = "event"
    }
}
