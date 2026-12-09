package com.arclife.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.ArcApp
import com.arclife.app.ui.MainViewModel
import com.arclife.app.ui.security.LockViewModel
import kotlinx.coroutines.launch

class ArcActivity : ComponentActivity() {
    private val mainVm: MainViewModel by viewModels { AppViewModelProvider.Factory }
    private val lockVm: LockViewModel by viewModels { AppViewModelProvider.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // "Hide content in recent apps": FLAG_SECURE also blocks screenshots.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                lockVm.security.collect { s ->
                    if (s?.secureWindow == true) {
                        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            }
        }

        setContent { ArcApp(mainVm, lockVm) }
    }

    override fun onStart() {
        super.onStart()
        lockVm.onForeground()
    }

    override fun onStop() {
        super.onStop()
        // Rotation also stops the activity; that must not lock the app.
        if (!isChangingConfigurations) {
            lockVm.onBackground()
            // Upload today's changes when the user leaves the app.
            val app = application as ArcLifeApp
            app.appScope.launch {
                try { app.container.cloudSync.syncIfDue(minGapMs = 30_000L) } catch (e: Exception) { /* retried next time */ }
            }
        }
    }
}
