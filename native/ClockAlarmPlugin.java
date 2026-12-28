package com.suraj.liquidclock;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Calendar;

@CapacitorPlugin(name = "ClockAlarm")
public class ClockAlarmPlugin extends Plugin {
    public static final String PREFS = "liquid_clock_prefs";
    public static final String KEY_ALARMS_JSON = "alarms_json";
    public static final String KEY_THEME = "theme_id";
    public static final String KEY_SKY = "sky_val";
    public static final String KEY_IS24 = "is_24h";
    public static final String KEY_LAST_IDS = "scheduled_ids_csv";

    public static final String ACTION_FIRE = "com.suraj.liquidclock.ACTION_FIRE";
    public static final String ACTION_STOP = "com.suraj.liquidclock.ACTION_STOP";
    public static final String ACTION_SNOOZE = "com.suraj.liquidclock.ACTION_SNOOZE";

    @PluginMethod
    public void syncAlarms(PluginCall call) {
        String json = call.getString("alarmsJson", "[]");
        String theme = call.getString("theme", "slate");
        float sky = call.getFloat("sky", 20f);
        boolean is24 = call.getBoolean("is24", false);

        SharedPreferences sp = getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit()
            .putString(KEY_ALARMS_JSON, json != null ? json : "[]")
            .putString(KEY_THEME, theme != null ? theme : "slate")
            .putFloat(KEY_SKY, sky)
            .putBoolean(KEY_IS24, is24)
            .apply();

        int scheduledCount = rescheduleAllAlarms(getContext());
        JSObject ret = new JSObject();
        ret.put("scheduled", scheduledCount);
        ret.put("exactAllowed", canExactAlarm(getContext()));
        call.resolve(ret);
    }

    @PluginMethod
    public void getAlarmsJson(PluginCall call) {
        SharedPreferences sp = getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        JSObject ret = new JSObject();
        ret.put("alarmsJson", sp.getString(KEY_ALARMS_JSON, "[]"));
        call.resolve(ret);
    }

    @PluginMethod
    public void getPermissionStatus(PluginCall call) {
        Context ctx = getContext();
        boolean exact = canExactAlarm(ctx);
        boolean notif = true;
        if (Build.VERSION.SDK_INT >= 33) {
            notif = ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        boolean fullScreen = true;
        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) fullScreen = nm.canUseFullScreenIntent();
        }
        boolean batteryFree = true;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm != null) batteryFree = pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
        }

        JSObject ret = new JSObject();
        ret.put("exactAlarm", exact);
        ret.put("notifications", notif);
        ret.put("fullScreenIntent", fullScreen);
        ret.put("batteryUnrestricted", batteryFree);
        ret.put("sdk", Build.VERSION.SDK_INT);
        call.resolve(ret);
    }

    @PluginMethod
    public void requestAlarmPermissions(PluginCall call) {
        Context ctx = getContext();
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(getActivity(), new String[]{Manifest.permission.POST_NOTIFICATIONS}, 5101);
            }
        }
        JSObject ret = new JSObject();
        ret.put("requested", true);
        call.resolve(ret);
    }

    @PluginMethod
    public void openExactAlarmSettings(PluginCall call) {
        try {
            Intent i;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getContext().getPackageName()));
            } else {
                i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getContext().getPackageName(), null));
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve(new JSObject().put("opened", true));
        } catch (Exception e) {
            call.reject("Could not open exact alarm settings: " + e.getMessage());
        }
    }

    @PluginMethod
    public void openFullScreenSettings(PluginCall call) {
        try {
            Intent i;
            if (Build.VERSION.SDK_INT >= 34) {
                i = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getContext().getPackageName()));
            } else {
                i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getContext().getPackageName(), null));
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve(new JSObject().put("opened", true));
        } catch (Exception e) {
            openAppDetailsFallback();
            call.resolve(new JSObject().put("opened", true));
        }
    }

    @PluginMethod
    public void openBatterySettings(PluginCall call) {
        try {
            Intent i;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getContext().getPackageName()));
            } else {
                i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getContext().getPackageName(), null));
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve(new JSObject().put("opened", true));
        } catch (Exception e) {
            openAppDetailsFallback();
            call.resolve(new JSObject().put("opened", true));
        }
    }

    @PluginMethod
    public void triggerTestAlarm(PluginCall call) {
        Context ctx = getContext();
        int delaySec = Math.max(1, call.getInt("delaySec", 3));
        long triggerAt = System.currentTimeMillis() + (delaySec * 1000L);
        scheduleOneExact(ctx, 99999, triggerAt, "Test Alarm", 5, true, false);
        call.resolve(new JSObject().put("scheduledIn", delaySec));
    }

    private void openAppDetailsFallback() {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getContext().getPackageName(), null));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Exception ignored) {}
    }

    public static boolean canExactAlarm(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            return am != null && am.canScheduleExactAlarms();
        }
        return true;
    }

    public static int rescheduleAllAlarms(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return 0;

        // Cancel previously scheduled alarms cleanly
        String prevCsv = sp.getString(KEY_LAST_IDS, "");
        if (prevCsv != null && !prevCsv.isEmpty()) {
            for (String s : prevCsv.split(",")) {
                try {
                    int oldId = Integer.parseInt(s.trim());
                    PendingIntent oldPi = makeAlarmPendingIntent(ctx, oldId, "", 5, true, false, PendingIntent.FLAG_NO_CREATE);
                    if (oldPi != null) {
                        am.cancel(oldPi);
                        oldPi.cancel();
                    }
                } catch (Exception ignored) {}
            }
        }

        String raw = sp.getString(KEY_ALARMS_JSON, "[]");
        StringBuilder newIds = new StringBuilder();
        int count = 0;

        try {
            JSONArray arr = new JSONArray(raw != null ? raw : "[]");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || !o.optBoolean("enabled", false)) continue;

                int id = o.optInt("id", i + 1);
                int hour = o.optInt("hour", 7);
                int minute = o.optInt("minute", 0);
                String label = o.optString("label", "Alarm");
                int snoozeMin = o.optInt("snoozeMin", 5);
                boolean vibrate = o.optBoolean("vibrate", true);
                JSONArray daysArr = o.optJSONArray("days");

                long nextMs = computeNextTriggerMs(hour, minute, daysArr);
                boolean repeating = (daysArr != null && daysArr.length() > 0);
                scheduleOneExact(ctx, id, nextMs, label, snoozeMin, vibrate, repeating);

                if (newIds.length() > 0) newIds.append(',');
                newIds.append(id);
                count++;
            }
        } catch (Exception ignored) {}

        sp.edit().putString(KEY_LAST_IDS, newIds.toString()).apply();
        return count;
    }

    public static long computeNextTriggerMs(int hour, int minute, JSONArray daysJs) {
        Calendar now = Calendar.getInstance();
        Calendar target = Calendar.getInstance();
        target.set(Calendar.HOUR_OF_DAY, hour);
        target.set(Calendar.MINUTE, minute);
        target.set(Calendar.SECOND, 0);
        target.set(Calendar.MILLISECOND, 0);

        if (daysJs == null || daysJs.length() == 0) {
            if (target.getTimeInMillis() <= now.getTimeInMillis() + 1000L) {
                target.add(Calendar.DAY_OF_YEAR, 1);
            }
            return target.getTimeInMillis();
        }

        // Convert JS day (0=Sun..6=Sat) to Java Calendar day (1=Sun..7=Sat)
        boolean[] allowed = new boolean[8];
        for (int i = 0; i < daysJs.length(); i++) {
            int jsDay = daysJs.optInt(i, -1);
            if (jsDay >= 0 && jsDay <= 6) {
                allowed[jsDay + 1] = true;
            }
        }

        for (int add = 0; add <= 7; add++) {
            Calendar cand = (Calendar) target.clone();
            cand.add(Calendar.DAY_OF_YEAR, add);
            int dow = cand.get(Calendar.DAY_OF_WEEK);
            if (allowed[dow] && cand.getTimeInMillis() > now.getTimeInMillis() + 1000L) {
                return cand.getTimeInMillis();
            }
        }
        target.add(Calendar.DAY_OF_YEAR, 1);
        return target.getTimeInMillis();
    }

    public static void scheduleOneExact(
        Context ctx, int id, long triggerAtMs, String label, int snoozeMin, boolean vibrate, boolean repeating
    ) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        PendingIntent firePi = makeAlarmPendingIntent(ctx, id, label, snoozeMin, vibrate, repeating, PendingIntent.FLAG_UPDATE_CURRENT);
        Intent showIntent = new Intent(ctx, MainActivity.class);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent showPi = PendingIntent.getActivity(ctx, id + 50000, showIntent, piFlags);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                AlarmManager.AlarmClockInfo info = new AlarmManager.AlarmClockInfo(triggerAtMs, showPi);
                am.setAlarmClock(info, firePi);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, firePi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, triggerAtMs, firePi);
            }
        } catch (SecurityException se) {
            // Fallback in case exact alarm permission was revoked
            am.set(AlarmManager.RTC_WAKEUP, triggerAtMs, firePi);
        }
    }

    private static PendingIntent makeAlarmPendingIntent(
        Context ctx, int id, String label, int snoozeMin, boolean vibrate, boolean repeating, int baseFlags
    ) {
        Intent i = new Intent(ctx, AlarmReceiver.class);
        i.setAction(ACTION_FIRE);
        i.putExtra("id", id);
        i.putExtra("label", label != null ? label : "Alarm");
        i.putExtra("snoozeMin", snoozeMin);
        i.putExtra("vibrate", vibrate);
        i.putExtra("repeating", repeating);
        int flags = baseFlags | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getBroadcast(ctx, id, i, flags);
    }

    public static void markOneShotDisabled(Context ctx, int targetId) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            JSONArray arr = new JSONArray(sp.getString(KEY_ALARMS_JSON, "[]"));
            boolean changed = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && o.optInt("id", -1) == targetId) {
                    o.put("enabled", false);
                    changed = true;
                    break;
                }
            }
            if (changed) sp.edit().putString(KEY_ALARMS_JSON, arr.toString()).apply();
        } catch (Exception ignored) {}
    }
}
