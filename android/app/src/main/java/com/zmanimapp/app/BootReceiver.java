package com.zmanimapp.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;
import org.json.JSONObject;

public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        Log.d(TAG, "onReceive fired, action=" + intent.getAction());
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        ShabbosReminder.scheduleNext(context);

        SharedPreferences prefs = context.getSharedPreferences("CapacitorStorage", Context.MODE_PRIVATE);
        String raw = prefs.getString("zmanim_settings", null);
        Log.d(TAG, "zmanim_settings raw = " + raw);
        boolean enabled = false;
        if (raw != null) {
            try {
                enabled = new JSONObject(raw).optBoolean("nextZmanNotification", false);
            } catch (Exception e) {
                Log.e(TAG, "failed to parse zmanim_settings", e);
            }
        }
        Log.d(TAG, "enabled = " + enabled);
        if (!enabled) return;

        Intent serviceIntent = new Intent(context, ZmanimNotificationService.class);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
            Log.d(TAG, "startForegroundService called successfully");
        } catch (Exception e) {
            Log.e(TAG, "failed to start service", e);
        }
    }
}