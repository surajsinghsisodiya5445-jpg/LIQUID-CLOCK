package com.suraj.liquidclock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String act = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(act)
            || Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(act)
            || Intent.ACTION_TIME_CHANGED.equals(act)
            || Intent.ACTION_TIMEZONE_CHANGED.equals(act)) {
            try {
                ClockAlarmPlugin.rescheduleAllAlarms(context);
            } catch (Exception ignored) {}
        }
    }
}
