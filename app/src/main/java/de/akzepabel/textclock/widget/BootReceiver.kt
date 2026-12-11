package de.akzepabel.textclock.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, TextClockWidget::class.java))
        if (ids.isNotEmpty()) {
            TextClockWidget.scheduleUpdates(context)
            ids.forEach { TextClockWidget.updateWidget(context, manager, it) }
        }
    }
}
