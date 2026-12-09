package com.arclife.app.data.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.arclife.app.ArcLifeApp
import com.arclife.app.data.db.ReminderEntity
import com.arclife.app.domain.BrandingRules
import com.arclife.app.domain.HealthCalculator
import com.arclife.app.domain.ReminderKind
import com.arclife.app.domain.WaterCalculator
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Fires a reminder or event notification, then schedules the next occurrence. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val uri = intent.data ?: return
        val kind = uri.host ?: return
        val id = uri.lastPathSegment ?: return
        val app = context.applicationContext as ArcLifeApp
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = app.container
                // The user's own app name (if any) is shown in the notification header.
                val brand = try {
                    container.appearanceRepository.current().branding.customName?.let { BrandingRules.displayName(it) }
                } catch (e: Exception) {
                    null
                }
                val logo = try {
                    container.brandingManager.loadLogo()
                } catch (e: Exception) {
                    null
                }
                when (kind) {
                    ReminderScheduler.KIND_REMINDER -> {
                        val r = container.database.reminderDao().get(id) ?: return@launch
                        if (!r.enabled) return@launch
                        if (!shouldSkip(app, r)) {
                            Notifier.show(app, id.hashCode(), r.title, r.message.ifBlank { ReminderKind.from(r.kind).label }, brand, logo)
                        }
                        if (r.onceEpochDay != null) {
                            // One-time reminders switch themselves off after firing.
                            container.database.reminderDao().upsert(r.copy(enabled = false))
                        } else {
                            container.reminderScheduler.schedule(r, LocalDateTime.now().plusMinutes(1))
                        }
                    }
                    ReminderScheduler.KIND_EVENT -> {
                        val e = container.database.calendarEventDao().get(id) ?: return@launch
                        val time = e.startMinutes?.let {
                            LocalTime.ofSecondOfDay(it * 60L).format(DateTimeFormatter.ofPattern("h:mm a"))
                        } ?: ""
                        Notifier.show(app, id.hashCode(), e.title, listOf(time, e.note).filter { it.isNotBlank() }.joinToString(" · "), brand, logo)
                    }
                }
            } catch (e: Exception) {
                // Never crash in the background; the next app start re-arms alarms anyway.
            } finally {
                pending.finish()
            }
        }
    }

    /** Water reminders stay quiet once today's water target is reached. */
    private suspend fun shouldSkip(app: ArcLifeApp, r: ReminderEntity): Boolean {
        if (ReminderKind.from(r.kind) != ReminderKind.WATER) return false
        val profile = app.container.database.profileDao().get() ?: return false
        val target = profile.waterTargetMl ?: HealthCalculator.waterTargetOrDefault(profile.currentWeightKg?.toDouble())
        val total = app.container.database.waterDao().totalForDay(LocalDate.now().toEpochDay())
        return WaterCalculator.remainingMl(total, target) == 0
    }

    companion object {
        const val ACTION_FIRE = "com.arclife.app.action.FIRE_REMINDER"
    }
}

/** Re-creates alarms after reboot, app update, clock/time-zone change or exact-alarm permission change. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as ArcLifeApp
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.container.reminderScheduler.rescheduleAll()
            } catch (e: Exception) {
                // Never crash in the background; the next app start re-arms alarms anyway.
            } finally {
                pending.finish()
            }
        }
    }
}
