package com.arclife.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.arclife.app.ArcActivity
import com.arclife.app.ArcLifeApp
import com.arclife.app.R
import com.arclife.app.domain.ColorMath
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Home-screen widget: today's water and calories (steps are shown when a step source exists;
 * ARC LIFE does not count steps yet), with "+250 ml" and "Log food". Styled from the current theme.
 */
class TodayWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refreshAsync(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_ADD_WATER) {
            val app = context.applicationContext as ArcLifeApp
            val pending = goAsync()
            app.appScope.launch {
                try {
                    app.container.trackingRepository.addWater(LocalDate.now().toEpochDay(), 250)
                    render(context)
                } catch (e: Exception) {
                    // Never crash the launcher's broadcast.
                } finally {
                    pending.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_ADD_WATER = "com.arclife.app.widget.ADD_WATER"
        const val EXTRA_OPEN = "open_route"

        /** Call after any log change so the widget stays current. */
        fun refreshAsync(context: Context) {
            val app = context.applicationContext as ArcLifeApp
            app.appScope.launch { try { render(context) } catch (e: Exception) { } }
        }

        suspend fun render(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isEmpty()) return
            val c = (context.applicationContext as ArcLifeApp).container
            val day = LocalDate.now().toEpochDay()
            val water = c.trackingRepository.waterTotal(day)
            val kcal = c.trackingRepository.foodForDay(day).first().sumOf { it.kcal }
            val look = c.appearanceRepository.current()
            val theme = look.theme
            val bg = theme.bgDark.toInt()
            val fg = ColorMath.onColor(theme.bgDark).toInt()
            val views = RemoteViews(context.packageName, R.layout.widget_today).apply {
                setInt(R.id.widget_root, "setBackgroundColor", bg)
                setTextViewText(R.id.widget_title, look.branding.displayName + " · today")
                setTextColor(R.id.widget_title, theme.primary.toInt().takeIf { ColorMath.contrast(theme.primary, theme.bgDark) >= 3.0 } ?: fg)
                setTextViewText(R.id.widget_stats, "Water $water ml · $kcal kcal")
                setTextColor(R.id.widget_stats, fg)
                setTextViewText(R.id.widget_steps, "Steps: not tracked yet")
                setTextColor(R.id.widget_steps, fg)
                val add = Intent(context, TodayWidget::class.java).setAction(ACTION_ADD_WATER)
                setOnClickPendingIntent(
                    R.id.widget_add_water,
                    PendingIntent.getBroadcast(context, 1, add, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                )
                val open = Intent(context, ArcActivity::class.java).putExtra(EXTRA_OPEN, "diet")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                setOnClickPendingIntent(
                    R.id.widget_log_food,
                    PendingIntent.getActivity(context, 2, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                )
            }
            manager.updateAppWidget(ids, views)
        }
    }
}
