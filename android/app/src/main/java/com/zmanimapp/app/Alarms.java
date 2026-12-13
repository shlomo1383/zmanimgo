package com.zmanimapp.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.os.Build;

/** Sets an exact alarm where Android allows it, and an approximate one otherwise. */
final class Alarms {
    static void set(AlarmManager am, int type, long at, PendingIntent intent) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(type, at, intent);
        } else {
            am.setAndAllowWhileIdle(type, at, intent);
        }
    }
}
