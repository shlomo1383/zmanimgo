package com.zmanimapp.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Home screen widget: the next zman, its time and the location. */
object ZmanWidget {
    private const val TICK = "com.zmanimapp.app.WIDGET_TICK"
    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun update(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(context, ZmanWidgetProvider::class.java))
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val tick = PendingIntent.getBroadcast(context, 1,
            Intent(context, ZmanWidgetProvider::class.java).setAction(TICK), FLAGS)
        if (ids.isEmpty()) {
            alarms.cancel(tick)
            return
        }

        val style = context.getSharedPreferences("widget", Context.MODE_PRIVATE)
        val layout = when (style.getInt("size", 1)) {
            0 -> R.layout.widget_zman_small
            2 -> R.layout.widget_zman_large
            else -> R.layout.widget_zman
        }
        val views = RemoteViews(context.packageName, layout)
        val open = Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 2, open, FLAGS))

        val prefs = context.getSharedPreferences("CapacitorStorage", Context.MODE_PRIVATE)
        val lat = prefs.getString("zgo_last_lat", null)?.toDoubleOrNull()
        val lng = prefs.getString("zgo_last_lng", null)?.toDoubleOrNull()

        var name = "Next Zman"
        var time = "--"
        var place = "Open app to set location"

        if (lat != null && lng != null) {
            place = prefs.getString("zgo_last_name", null) ?: "Saved location"
            val settings = SettingsManager.load(context)
            val picked = settings.mainScreenZmanim
            val now = Date()
            for (daysAhead in 0..1) {
                val day = Calendar.getInstance().apply { add(Calendar.DATE, daysAhead) }.time
                val times = ZmanimCalculator.calculate(lat, lng, day, customDegrees = settings.customDegrees)
                val next = picked
                    .mapNotNull { key -> times[key]?.let { key to it } }
                    .filter { it.second.after(now) }
                    .minByOrNull { it.second.time } ?: continue
                name = ZmanimConfig.labelFor(next.first, settings.customDegrees)
                    .replace(Regex(" \\([\\d.]+\u00B0\\)"), "")
                time = SimpleDateFormat("h:mm a", Locale.US).format(next.second)
                if (daysAhead == 1) name = "Tomorrow: $name"
                Alarms.set(alarms, AlarmManager.RTC_WAKEUP, next.second.time + 1000, tick)
                break
            }
        }

        val textColor = when (style.getInt("color", 0)) {
            1 -> 0xFF000000.toInt()
            2 -> 0xFFFFD27F.toInt()
            else -> 0xFFFFFFFF.toInt()
        }
        for (id in listOf(R.id.widget_name, R.id.widget_time, R.id.widget_place)) views.setTextColor(id, textColor)
        views.setTextViewText(R.id.widget_name, name)
        views.setTextViewText(R.id.widget_time, time)
        views.setTextViewText(R.id.widget_place, place)
        manager.updateAppWidget(ids, views)
    }
}

class ZmanWidgetProvider : AppWidgetProvider() {
    // runs for widget updates, our alarm, and clock or time zone changes
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        ZmanWidget.update(context)
    }
}