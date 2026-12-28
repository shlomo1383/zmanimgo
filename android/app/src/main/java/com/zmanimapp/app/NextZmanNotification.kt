package com.zmanimapp.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** The "Next Zman" status bar notification. */
object NextZmanNotification {

    private const val CHANNEL_ID = "zmanim_default"
    private const val NOTIF_ID = 9002

    /** Shows the next of the picked zmanim, and sets an alarm to move on when it passes. */
    @JvmStatic
    fun update(context: Context) {
        ZmanWidget.update(context)
        ZmanAlarms.scheduleAll(context)
        val settings = SettingsManager.load(context)
        if (!settings.nextZmanNotification) {
            cancel(context)
            return
        }

        val prefs = context.getSharedPreferences("CapacitorStorage", Context.MODE_PRIVATE)
        val lat = prefs.getString("zgo_last_lat", null)?.toDoubleOrNull() ?: return
        val lng = prefs.getString("zgo_last_lng", null)?.toDoubleOrNull() ?: return

        val now = Date()
        var next: Pair<String, Date>? = null
        var tomorrow = false
        for (daysAhead in 0..1) {
            val day = Calendar.getInstance().apply { add(Calendar.DATE, daysAhead) }.time
            val times = ZmanimCalculator.calculate(lat, lng, day, customDegrees = settings.customDegrees)
            next = settings.mainScreenZmanim
                .mapNotNull { key -> times[key]?.let { key to it } }
                .filter { it.second.after(now) }
                .minByOrNull { it.second.time }
            tomorrow = daysAhead == 1
            if (next != null) break
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val found = next
        if (found == null) {
            manager.cancel(NOTIF_ID)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Zmanim Updates", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        val time = SimpleDateFormat("h:mm a", Locale.US).format(found.second)
        val prefix = if (tomorrow) "Tomorrow: " else ""
        val openApp = Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

        manager.notify(
            NOTIF_ID,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_clock)
                .setContentTitle("Next Zman")
                .setContentText("$prefix${ZmanimConfig.labelFor(found.first, settings.customDegrees)} - $time")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(PendingIntent.getActivity(context, 0, openApp, flags()))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
        )

        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        Alarms.set(alarms, AlarmManager.RTC_WAKEUP, found.second.time + 1000, alarmIntent(context))
    }

    fun cancel(context: Context) {
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIF_ID)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(alarmIntent(context))
    }

    private fun flags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

    private fun alarmIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(context, 0, Intent(context, ZmanimAlarmReceiver::class.java), flags())
}
