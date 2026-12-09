package com.arclife.app

import android.app.Application
import com.arclife.app.data.AppContainer
import com.arclife.app.data.alarm.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ArcLifeApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    /** Lives as long as the app process; used for small background jobs. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Notifier.createChannels(this)
        // Alarms can be lost (force-stop, some OEM battery savers); re-arm them on every start.
        appScope.launch {
            try {
                container.reminderScheduler.rescheduleAll()
            } catch (e: Exception) {
                // Never crash app start because of alarm scheduling.
            }
            try {
                // Pull changes made on other phones and push anything not yet uploaded.
                container.cloudSync.syncIfDue()
                container.premiumRepository.refresh()
            } catch (e: Exception) {
                // Never crash app start because of sync.
            }
            try {
                // The old launcher-name presets are gone: make sure the one launcher entry is on.
                container.brandingManager.ensureDefaultLauncher()
            } catch (e: Exception) {
                // Never crash app start because of alarm scheduling.
            }
        }
    }
}
