package com.zmanimapp.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Alarms a chosen number of minutes before a zman, moved to the new time every day. */
object ZmanAlarms {
    private const val CHANNEL_ID = "zman_alarms"
    private const val NOTIF_ID = 9004
    private const val FIRE = "com.zmanimapp.app.ZMAN_ALARM"
    const val STOP = "com.zmanimapp.app.ZMAN_ALARM_STOP"
    const val KEY = "key"
    const val AT = "at"
    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    /** One pending alarm per zman; the data address keeps them apart. */
    private fun fireIntent(context: Context, key: String, at: Long): PendingIntent =
        PendingIntent.getBroadcast(context, 0,
            Intent(context, ZmanAlarmFireReceiver::class.java).setAction(FIRE)
                .setData(Uri.parse("zman:$key")).putExtra(KEY, key).putExtra(AT, at), FLAGS)

    fun scheduleAll(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val settings = SettingsManager.load(context)
        for (zman in ZmanimConfig.ALL_ZMANIM) manager.cancel(fireIntent(context, zman.key, 0))
        if (settings.zmanAlarms.isEmpty()) return

        val prefs = context.getSharedPreferences("CapacitorStorage", Context.MODE_PRIVATE)
        val lat = prefs.getString("zgo_last_lat", null)?.toDoubleOrNull() ?: return
        val lng = prefs.getString("zgo_last_lng", null)?.toDoubleOrNull() ?: return

        val now = System.currentTimeMillis()
        val waiting = settings.zmanAlarms.toMutableMap()
        // Starts at yesterday because chatzos at night can fall after 12 AM.
        for (daysAhead in -1..14) {
            if (waiting.isEmpty()) break
            val day = Calendar.getInstance().apply { add(Calendar.DATE, daysAhead) }.time
            val times = ZmanimCalculator.calculate(lat, lng, day, customDegrees = settings.customDegrees)
            for ((key, minutes) in waiting.toMap()) {
                val zman = times[key] ?: continue
                val at = zman.time - minutes * 60_000L
                if (at <= now) continue
                if (settings.alarmsSkipShabbos && isShabbosOrYomTov(lat, lng, at)) continue
                waiting.remove(key)
                val fire = fireIntent(context, key, zman.time)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
                    val show = PendingIntent.getActivity(context, 3, Intent(context, MainActivity::class.java), FLAGS)
                    manager.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), fire)
                } else {
                    Alarms.set(manager, AlarmManager.RTC_WAKEUP, at, fire)
                }
            }
        }
    }

    private fun isShabbosOrYomTov(lat: Double, lng: Double, at: Long): Boolean {
        val day = Calendar.getInstance().apply { timeInMillis = at }
        val times = ZmanimCalculator.calculate(lat, lng, day.time)
        fun assur(c: Calendar) =
            c.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY || JewishCalendar(c).isYomTovAssurBemelacha

        val nightfall = times["tzeit85deg"]?.time
        if (assur(day) && (nightfall == null || at < nightfall)) return true

        val tomorrow = (day.clone() as Calendar).apply { add(Calendar.DATE, 1) }
        val sunset = times["sunset"]?.time ?: return false
        return assur(tomorrow) && at > sunset - 18 * 60_000L
    }

    fun ring(context: Context, key: String, zmanTime: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Zman Alarms", NotificationManager.IMPORTANCE_HIGH)
            channel.setSound(sound, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            channel.enableVibration(true)
            manager.createNotificationChannel(channel)
        }

        val settings = SettingsManager.load(context)
        val title = ZmanimConfig.labelFor(key, settings.customDegrees)
        val text = "at " + SimpleDateFormat("h:mm a", Locale.US).format(Date(zmanTime))
        val screen = PendingIntent.getActivity(context, 4,
            Intent(context, AlarmRingActivity::class.java)
                .putExtra("title", title).putExtra("text", text)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS)
        val stop = PendingIntent.getBroadcast(context, 5,
            Intent(context, ZmanAlarmFireReceiver::class.java).setAction(STOP), FLAGS)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clock)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setSound(sound, AudioManager.STREAM_ALARM)
            .setVibrate(longArrayOf(0, 800, 600))
            .setContentIntent(screen)
            .setFullScreenIntent(screen, true)
            .addAction(R.drawable.ic_check, "Stop", stop)
            .setTimeoutAfter(2 * 60_000L)
            .setAutoCancel(true)
            .build()
        // Keeps ringing until stopped.
        notification.flags = notification.flags or Notification.FLAG_INSISTENT
        manager.notify(NOTIF_ID, notification)
    }

    fun stop(context: Context) {
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIF_ID)
    }
}

class ZmanAlarmFireReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ZmanAlarms.STOP) {
            ZmanAlarms.stop(context)
            return
        }
        val key = intent.getStringExtra(ZmanAlarms.KEY) ?: return
        ZmanAlarms.ring(context, key, intent.getLongExtra(ZmanAlarms.AT, 0))
        ZmanAlarms.scheduleAll(context)
    }
}
