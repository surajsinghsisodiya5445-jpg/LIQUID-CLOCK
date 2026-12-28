package com.suraj.liquidclock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();

        if (ClockAlarmPlugin.ACTION_STOP.equals(action)) {
            context.stopService(new Intent(context, AlarmService.class));
            AlarmActivity.finishIfOpen();
            return;
        }

        if (ClockAlarmPlugin.ACTION_SNOOZE.equals(action)) {
            int id = intent.getIntExtra("id", 100);
            String label = intent.getStringExtra("label");
            int snoozeMin = Math.max(1, intent.getIntExtra("snoozeMin", 5));
            boolean vibrate = intent.getBooleanExtra("vibrate", true);

            long snoozeAt = System.currentTimeMillis() + (snoozeMin * 60_000L);
            ClockAlarmPlugin.scheduleOneExact(
                context,
                (id % 40000) + 70000,
                snoozeAt,
                (label != null && !label.isEmpty() ? label : "Alarm") + " (Snooze)",
                snoozeMin,
                vibrate,
                false
            );
            context.stopService(new Intent(context, AlarmService.class));
            AlarmActivity.finishIfOpen();
            return;
        }

        if (ClockAlarmPlugin.ACTION_FIRE.equals(action)) {
            int id = intent.getIntExtra("id", 1);
            String label = intent.getStringExtra("label");
            int snoozeMin = intent.getIntExtra("snoozeMin", 5);
            boolean vibrate = intent.getBooleanExtra("vibrate", true);
            boolean repeating = intent.getBooleanExtra("repeating", false);

            // Briefly wake CPU so foreground service & lockscreen UI launch instantly
            try {
                PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    PowerManager.WakeLock wl = pm.newWakeLock(
                        PowerManager.PARTIAL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                        "liquidclock:alarm"
                    );
                    wl.acquire(10_000L);
                }
            } catch (Exception ignored) {}

            // Update persisted state: disable one-shot or queue next occurrence for repeating alarm
            if (id < 70000) {
                if (repeating) {
                    ClockAlarmPlugin.rescheduleAllAlarms(context);
                } else {
                    ClockAlarmPlugin.markOneShotDisabled(context, id);
                }
            }

            Intent svc = new Intent(context, AlarmService.class);
            svc.putExtra("id", id);
            svc.putExtra("label", label != null ? label : "Alarm");
            svc.putExtra("snoozeMin", snoozeMin);
            svc.putExtra("vibrate", vibrate);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(svc);
            } else {
                context.startService(svc);
            }

            Intent ui = new Intent(context, AlarmActivity.class);
            ui.putExtra("id", id);
            ui.putExtra("label", label != null ? label : "Alarm");
            ui.putExtra("snoozeMin", snoozeMin);
            ui.putExtra("vibrate", vibrate);
            ui.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            try {
                context.startActivity(ui);
            } catch (Exception ignored) {}
        }
    }
}
