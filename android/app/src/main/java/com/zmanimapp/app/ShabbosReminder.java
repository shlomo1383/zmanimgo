package com.zmanimapp.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;
import androidx.core.app.NotificationCompat;

import java.util.Calendar;
import java.util.Date;
import java.util.Map;

/** Schedules and shows the reminder at candle lighting, 18 minutes before Shabbos. */
public class ShabbosReminder {

    private static final String TAG = "ShabbosReminder";
    private static final String CHANNEL_ID = "zmanim_shabbos";
    private static final int NOTIF_ID = 9003;
    private static final String PREFS_NAME = "CapacitorStorage";

    public static void post(Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Shabbos Reminder", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Reminder before Shabbos starts");
            nm.createNotificationChannel(channel);
        }

        Intent openApp = new Intent(context, MainActivity.class);
        openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_IMMUTABLE;

        Notification notification = new NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clock)
            .setContentTitle("Hurry, Shabbos is coming!")
            .setContentText("18 minutes left!")
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, 0, openApp, flags))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build();
        nm.notify(NOTIF_ID, notification);
    }

    public static void scheduleNext(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String raw = prefs.getString("zmanim_settings", null);
        boolean enabled = false;
        if (raw != null) {
            try {
                enabled = new org.json.JSONObject(raw).optInt("shabbatReminderMinutes", 0) == 18;
            } catch (Exception ignored) {}
        }
        if (!enabled) return;

        double latRaw = Double.NaN, lngRaw = Double.NaN;
        try {
            latRaw = Double.parseDouble(prefs.getString("zgo_last_lat", "NaN"));
            lngRaw = Double.parseDouble(prefs.getString("zgo_last_lng", "NaN"));
        } catch (Exception ignored) {}
        if (Double.isNaN(latRaw) || Double.isNaN(lngRaw)) return;

        Calendar cal = Calendar.getInstance();
        while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY) {
            cal.add(Calendar.DATE, 1);
        }

        Map<String, Date> times = ZmanimCalculator.INSTANCE.calculate(latRaw, lngRaw, cal.getTime(), java.util.TimeZone.getDefault());
        Date candleLighting = times.get("candleLighting");
        if (candleLighting == null) return;

        long reminderMillis = candleLighting.getTime();
        if (reminderMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DATE, 7);
            times = ZmanimCalculator.INSTANCE.calculate(latRaw, lngRaw, cal.getTime(), java.util.TimeZone.getDefault());
            candleLighting = times.get("candleLighting");
            if (candleLighting == null) return;
            reminderMillis = candleLighting.getTime();
        }

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, ShabbosAlarmReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getBroadcast(context, 1, intent, flags);
        Alarms.set(am, AlarmManager.RTC_WAKEUP, reminderMillis, pendingIntent);
        Log.d(TAG, "Scheduled Shabbos reminder for " + new Date(reminderMillis));
    }

    public static void cancel(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, ShabbosAlarmReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getBroadcast(context, 1, intent, flags);
        am.cancel(pendingIntent);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.cancel(9003);
    }
}
