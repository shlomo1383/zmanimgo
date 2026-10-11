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
import android.os.SystemClock;
import android.util.Log;
import androidx.core.app.NotificationCompat;
import androidx.annotation.Nullable;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

import org.json.JSONObject;
public class ZmanimNotificationService extends Service {

    private static final String TAG = "ZmanimNotifService";
    private static final String CHANNEL_ID = "zmanim_default";
    private static final String CHANNEL_SILENT_ID = "zmanim_silent";
    private static final int NOTIF_ID = 9001;
    private static final int REAL_NOTIF_ID = 9002;
    private static final String PREFS_NAME = "CapacitorStorage";

    private static final String[] ZMAN_KEYS = {
        "alosBaalHatanya",
        "sunrise",
        "sofZmanShmaBaalHatanya",
        "sofZmanTfilaBaalHatanya",
        "chatzot",
        "minchaGedolaBaalHatanya",
        "minchaKetanaBaalHatanya",
        "plagHaminchaBaalHatanya",
        "sunset",
        "tzeit85deg"
    };

    private static final java.util.Map<String, String> LABELS = new java.util.HashMap<>();
    static {
        LABELS.put("alosBaalHatanya", "Dawn");
        LABELS.put("sunrise", "Sunrise");
        LABELS.put("sofZmanShmaBaalHatanya", "Latest Shema");
        LABELS.put("sofZmanTfilaBaalHatanya", "Latest Shacharis");
        LABELS.put("chatzot", "Midday");
        LABELS.put("minchaGedolaBaalHatanya", "Earliest Mincha");
        LABELS.put("minchaKetanaBaalHatanya", "Mincha Ketana");
        LABELS.put("plagHaminchaBaalHatanya", "Plag HaMincha");
        LABELS.put("sunset", "Sunset");
        LABELS.put("tzeit85deg", "Nightfall");
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "onCreate");
        createChannelIfNeeded();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "onStartCommand fired");
        startForeground(REAL_NOTIF_ID, buildPlaceholderForegroundNotification());

        boolean forceEnabled = intent != null && intent.getBooleanExtra("forceEnabled", false);
        new Thread(() -> {
            try {
                refreshNotification(forceEnabled);
            } catch (Exception e) {
                Log.e(TAG, "refreshNotification threw: " + e.getMessage(), e);
            } finally {
                scheduleNextAlarm();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    stopForeground(Service.STOP_FOREGROUND_DETACH);
                } else {
                    stopForeground(false);
                }
                stopSelf();
            }
        }).start();

        return START_NOT_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Zmanim Updates", NotificationManager.IMPORTANCE_HIGH);
                channel.setDescription("Next zman countdown notifications");
                nm.createNotificationChannel(channel);
            }
            if (nm.getNotificationChannel(CHANNEL_SILENT_ID) == null) {
                NotificationChannel silent = new NotificationChannel(
                    CHANNEL_SILENT_ID, "Zmanim Service", NotificationManager.IMPORTANCE_MIN);
                silent.setDescription("Silent foreground service placeholder");
                silent.setShowBadge(false);
                nm.createNotificationChannel(silent);
            }
        }
    }

    private Notification buildPlaceholderForegroundNotification() {
        return new NotificationCompat.Builder(this, CHANNEL_SILENT_ID)
            .setSmallIcon(R.drawable.ic_stat_clock)
            .setContentTitle("ZmanimGo")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build();
    }

    private void refreshNotification(boolean forceEnabled) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        boolean notifEnabled = forceEnabled || readBoolSetting(prefs, "nextZmanNotification");
        Log.d(TAG, "notifEnabled=" + notifEnabled);
        if (!notifEnabled) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.cancel(NOTIF_ID);
            nm.cancel(REAL_NOTIF_ID);
            return;
        }

        double lat = readDouble(prefs, "zgo_last_lat", Double.NaN);
        double lng = readDouble(prefs, "zgo_last_lng", Double.NaN);
        Log.d(TAG, "lat=" + lat + " lng=" + lng);
        if (Double.isNaN(lat) || Double.isNaN(lng)) {
            Log.w(TAG, "No location available, aborting");
            return;
        }

        try {
            java.util.Map<String, Date> todayTimes = fetchZmanimAsDates(lat, lng, new Date());
            String[] zmanKeys = readZmanKeys(prefs);
            Result result = findSoonest(todayTimes, new Date(), zmanKeys);

            String prefix = "";
            if (result == null) {
                Calendar cal = Calendar.getInstance();
                cal.add(Calendar.DATE, 1);
                java.util.Map<String, Date> tomorrowTimes = fetchZmanimAsDates(lat, lng, cal.getTime());
                result = findSoonest(tomorrowTimes, new Date(), zmanKeys);
                prefix = "Tomorrow: ";
            }

            if (result != null) {
                Log.d(TAG, "Posting: " + prefix + result.label + " at " + result.time);
                postNotification(prefix, result.label, result.time);
            } else {
                Log.w(TAG, "No soonest zman found");
            }
        } catch (Exception e) {
            Log.e(TAG, "fetch/post failed: " + e.getMessage(), e);
        }
    }

    private static class Result {
        String label;
        Date time;
        Result(String label, Date time) { this.label = label; this.time = time; }
    }

    private Result findSoonest(java.util.Map<String, Date> times, Date now, String[] zmanKeys) {
        Date soonest = null;
        String soonestKey = null;

        for (String key : zmanKeys) {
            Date d = times.get(key);
            if (d == null) continue;
            if (d.after(now)) {
                if (soonest == null || d.before(soonest)) {
                    soonest = d;
                    soonestKey = key;
                }
            }
        }

        if (soonest == null) return null;
        String label = ZmanimConfig.INSTANCE.labelFor(soonestKey);
        return new Result(label, soonest);
    }

    private JSONObject fetchZmanim(double lat, double lng, Date date) throws Exception {
        SimpleDateFormat dateFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        String dateStr = dateFmt.format(date);
        String tzid = java.net.URLEncoder.encode(java.util.TimeZone.getDefault().getID(), "UTF-8");
        String urlStr = "https://www.hebcal.com/zmanim?cfg=json&latitude=" + lat
            + "&longitude=" + lng + "&date=" + dateStr + "&b=18&M=on&tzid=" + tzid;

        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        conn.setRequestMethod("GET");

        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) sb.append(line);
        reader.close();
        conn.disconnect();

        JSONObject root = new JSONObject(sb.toString());
        return root.getJSONObject("times");
    }

    private java.util.Map<String, Date> fetchZmanimAsDates(double lat, double lng, Date date) throws Exception {
        java.util.Map<String, Date> raw = ZmanimCalculator.INSTANCE.calculate(lat, lng, date, java.util.TimeZone.getDefault());
        java.util.Map<String, Date> result = new java.util.HashMap<>();
        for (java.util.Map.Entry<String, Date> entry : raw.entrySet()) {
            if (entry.getValue() != null) {
                result.put(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    private void postNotification(String prefix, String label, Date time) {
        SimpleDateFormat timeFmt = new SimpleDateFormat("h:mm a", Locale.US);
        String timeStr = timeFmt.format(time);
        String body = prefix + label + " - " + timeStr;

        Intent openApp = new Intent(this, MainActivity.class);
        openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, openApp, flags);

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clock)
            .setContentTitle("Next Zman")
            .setContentText(body)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build();

        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.cancel(NOTIF_ID);
        nm.notify(REAL_NOTIF_ID, notification);
        Log.d(TAG, "Notification posted successfully: " + body);
    }

    private void scheduleNextAlarm() {
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, ZmanimAlarmReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getBroadcast(this, 0, intent, flags);

        long intervalMs = 30 * 60 * 1000L;
        long triggerAt = SystemClock.elapsedRealtime() + intervalMs;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pendingIntent);
        } else {
            am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pendingIntent);
        }
        Log.d(TAG, "Next alarm scheduled in 30 min");
    }

    private String[] readZmanKeys(SharedPreferences prefs) {
        String raw = prefs.getString("zmanim_settings", null);
        if (raw == null) return ZMAN_KEYS;
        try {
            JSONObject obj = new JSONObject(raw);
            org.json.JSONArray arr = obj.optJSONArray("mainScreenZmanim");
            if (arr == null || arr.length() == 0) return ZMAN_KEYS;
            String[] result = new String[arr.length()];
            for (int i = 0; i < arr.length(); i++) result[i] = arr.getString(i);
            return result;
        } catch (Exception e) {
            return ZMAN_KEYS;
        }
    }

    private boolean readBoolSetting(SharedPreferences prefs, String jsKeyInsideSettingsObject) {
        String raw = prefs.getString("zmanim_settings", null);
        if (raw == null) return false;
        try {
            JSONObject obj = new JSONObject(raw);
            return obj.optBoolean(jsKeyInsideSettingsObject, false);
        } catch (Exception e) {
            return false;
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
}
