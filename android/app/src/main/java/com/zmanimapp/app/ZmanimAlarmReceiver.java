package com.zmanimapp.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ZmanimAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        NextZmanNotification.update(context);
    }
}
