package com.zmanimapp.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "ZmanimService")
public class ZmanimServicePlugin extends Plugin {

    @PluginMethod
    public void refreshNow(PluginCall call) {
        Context ctx = getContext();
        Intent serviceIntent = new Intent(ctx, ZmanimNotificationService.class);
        serviceIntent.putExtra("forceEnabled", true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(serviceIntent);
        } else {
            ctx.startService(serviceIntent);
        }
        call.resolve();
    }

    @PluginMethod
    public void cancelNow(PluginCall call) {
        Context ctx = getContext();

        // Cancel the visible notification immediately
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.cancel(9001);
        ctx.stopService(new Intent(ctx, ZmanimNotificationService.class));

        // Cancel the pending 30-min alarm so the service can't re-post it later
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(ctx, ZmanimAlarmReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getBroadcast(ctx, 0, intent, flags);
        am.cancel(pendingIntent);

        call.resolve();
    }
}

