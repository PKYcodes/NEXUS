package com.nexus.attendance.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.nexus.attendance.MainActivity
import com.nexus.attendance.R
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.data.local.db.NexusDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class NexusPunchWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val todayRec = runCatching {
                    NexusDatabase.getInstance(context)
                        .attendanceDao()
                        .getByDate(LocalDate.now().toString())
                        ?.toDomain()
                }.getOrNull()

                val statusText = todayRec?.status?.label ?: "Not Punched Yet"
                val timesText = if (todayRec != null) {
                    "In: ${DateTimeUtils.formatEpochTime(todayRec.checkInMillis)} • Out: ${DateTimeUtils.formatEpochTime(todayRec.checkOutMillis)}"
                } else {
                    "Tap PUNCH to start today's duty"
                }
                val btnText = when {
                    todayRec == null -> "CHECK IN"
                    todayRec.checkOutMillis == null -> "CHECK OUT"
                    else -> "DONE"
                }

                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (widgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_nexus_punch).apply {
                        setTextViewText(R.id.widget_status, statusText)
                        setTextViewText(R.id.widget_times, timesText)
                        setTextViewText(R.id.widget_punch_btn, btnText)
                        setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                        setOnClickPendingIntent(R.id.widget_punch_btn, pendingIntent)
                    }
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun requestRefresh(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, NexusPunchWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, NexusPunchWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        }
    }
}
