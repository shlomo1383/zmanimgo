package com.zmanimapp.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import androidx.core.app.NotificationCompat;
import androidx.annotation.Nullable;

import java.util.Calendar;
import java.util.Date;
import java.util.Map;

public class ShabbosReminderService extends Service {

    private static final String TAG = "ShabbosReminderService";
    private static final String CHANNEL_ID = "zmanim_shabbos";
    private static final int NOTIF_ID = 9003;
    private static final String PREFS_NAME = "CapacitorStorage";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        createChannelIfNeeded();
        boolean testNow = intent != null && intent.getBooleanExtra("testNow", false);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        double lat = readDouble(prefs, "zgo_last_lat", Double.NaN);
        double lng = readDouble(prefs, "zgo_last_lng", Double.NaN);

        if (testNow) {
            postNotification();
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!Double.isNaN(lat) && !Double.isNaN(lng)) {
            postNotification();
        } else {
            Log.w(TAG, "No location available, skipping post");
        }

        scheduleNext(this);
        stopSelf();
        return START_NOT_STICKY;
    }

    private void postNotification() {
        Intent openApp = new Intent(this, MainActivity.class);
        openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, openApp, flags);

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clock)
            .setContentTitle("Hurry, Shabbos is coming!")
            .setContentText("18 minutes left!")
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build();

        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.notify(NOTIF_ID, notification);
        Log.d(TAG, "Shabbos reminder posted");
    }

    private void createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Shabbos Reminder", NotificationManager.IMPORTANCE_HIGH);
                channel.setDescription("Reminder before candle lighting");
                nm.createNotificationChannel(channel);
            }
        }
    }

    private double readDouble(SharedPreferences prefs, String key, double fallback) {
        String raw = prefs.getString(key, null);
        if (raw == null) return fallback;
        try {
            return Double.parseDouble(raw);
        } catch (Exception e) {
            return fallback;
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }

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
        if (reminderMillis < System.currentTimeMillis()) {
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderMillis, pendingIntent);
        } else {
            am.setExact(AlarmManager.RTC_WAKEUP, reminderMillis, pendingIntent);
        }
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