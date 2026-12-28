package com.suraj.liquidclock;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.VibrationEffect;
import android.os.Vibrator;
import androidx.core.app.NotificationCompat;

public class AlarmService extends Service {
    private static final String CH_ID = "liquid_clock_alarm_ch";
    private static final int NOTIF_ID = 9201;

    private MediaPlayer player;
    private Vibrator vibrator;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CH_ID, "Alarms", NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(null, null); // MediaPlayer handles USAGE_ALARM playback
        ch.enableVibration(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        int id = intent != null ? intent.getIntExtra("id", 1) : 1;
        String label = intent != null ? intent.getStringExtra("label") : "Alarm";
        int snoozeMin = intent != null ? intent.getIntExtra("snoozeMin", 5) : 5;
        boolean doVibrate = intent == null || intent.getBooleanExtra("vibrate", true);

        Intent fullIntent = new Intent(this, AlarmActivity.class);
        fullIntent.putExtra("id", id);
        fullIntent.putExtra("label", label);
        fullIntent.putExtra("snoozeMin", snoozeMin);
        fullIntent.putExtra("vibrate", doVibrate);
        fullIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent fullPi = PendingIntent.getActivity(this, 10, fullIntent, piFlags);

        Intent stopI = new Intent(this, AlarmReceiver.class).setAction(ClockAlarmPlugin.ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getBroadcast(this, 11, stopI, piFlags);

        Intent snoozeI = new Intent(this, AlarmReceiver.class)
            .setAction(ClockAlarmPlugin.ACTION_SNOOZE)
            .putExtra("id", id)
            .putExtra("label", label)
            .putExtra("snoozeMin", snoozeMin)
            .putExtra("vibrate", doVibrate);
        PendingIntent snoozePi = PendingIntent.getBroadcast(this, 12, snoozeI, piFlags);

        Notification notif = new NotificationCompat.Builder(this, CH_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(label != null && !label.isEmpty() ? label : "Alarm")
            .setContentText("Tap to stop or snooze")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setFullScreenIntent(fullPi, true)
            .setContentIntent(fullPi)
            .addAction(0, "Snooze " + snoozeMin + "m", snoozePi)
            .addAction(0, "Stop", stopPi)
            .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIF_ID, notif);
        }

        startAudio();
        if (doVibrate) startVibe();
        return START_NOT_STICKY;
    }

    private void startAudio() {
        stopAudio();
        try {
            Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alarmUri == null) alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            if (alarmUri == null) alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);

            player = new MediaPlayer();
            player.setDataSource(this, alarmUri);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            }
            player.setLooping(true);
            player.prepare();
            player.start();
        } catch (Exception ignored) {}
    }

    private void stopAudio() {
        try {
            if (player != null) {
                if (player.isPlaying()) player.stop();
                player.release();
                player = null;
            }
        } catch (Exception ignored) {}
    }

    private void startVibe() {
        try {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                long[] pat = {0, 600, 400, 600, 800};
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pat, 0));
                } else {
                    //noinspection deprecation
                    vibrator.vibrate(pat, 0);
                }
            }
        } catch (Exception ignored) {}
    }

    private void stopVibe() {
        try {
            if (vibrator != null) vibrator.cancel();
        } catch (Exception ignored) {}
    }

    @Override
    public void onDestroy() {
        stopAudio();
        stopVibe();
        super.onDestroy();
    }
}
