package com.arclife.app.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arclife.app.ArcLifeApp
import com.arclife.app.data.alarm.Notifier
import com.arclife.app.domain.Briefing
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Morning briefing: ARC's 2-line plan for today, as a notification at the time the user picks. */
object MorningBriefing {
    private const val WORK = "morning_briefing"
    private const val PREFS = "briefing"

    fun timeMinutes(context: Context): Int? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("minutes", -1).takeIf { it >= 0 }

    /** [minutes] since midnight, or null to turn the briefing off. */
    fun schedule(context: Context, minutes: Int?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("minutes", minutes ?: -1).apply()
        val wm = WorkManager.getInstance(context)
        if (minutes == null) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atStartOfDay().plusMinutes(minutes.toLong())
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMinutes()
        val req = PeriodicWorkRequestBuilder<BriefingWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}

class BriefingWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as ArcLifeApp).container
        val today = LocalDate.now()
        val blocks = c.plannerRepository.timetable.first().filter { it.dayOfWeek == today.dayOfWeek.value }
            .sortedBy { it.startMinutes }.map { it.startMinutes to it.title }
        val profile = c.profileRepository.getProfile()
        val name = c.appearanceRepository.current().branding.displayName
        val (line1, line2) = Briefing.plan(blocks, waterTargetMl = 2500, firstName = profile?.name?.substringBefore(' '))
        Notifier.show(applicationContext, 4201, "ARC · your day", "$line1\n$line2", brandName = name)
        return Result.success()
    }
}
