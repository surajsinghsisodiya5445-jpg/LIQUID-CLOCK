package com.suraj.liquidclock;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AlarmActivity extends Activity {
    private static AlarmActivity currentInstance = null;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView tvClock;
    private boolean is24 = false;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateTimeText();
            handler.postDelayed(this, 1000L);
        }
    };

    public static void finishIfOpen() {
        if (currentInstance != null) {
            try { currentInstance.finish(); } catch (Exception ignored) {}
            currentInstance = null;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        currentInstance = this;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        Window w = getWindow();
        w.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        );

        SharedPreferences sp = getSharedPreferences(ClockAlarmPlugin.PREFS, Context.MODE_PRIVATE);
        String theme = sp.getString(ClockAlarmPlugin.KEY_THEME, "slate");
        is24 = sp.getBoolean(ClockAlarmPlugin.KEY_IS24, false);

        int[] bgColors = themeGradient(theme);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            w.setStatusBarColor(bgColors[0]);
            w.setNavigationBarColor(bgColors[1]);
        }

        int alarmId = getIntent().getIntExtra("id", 1);
        String label = getIntent().getStringExtra("label");
        int snoozeMin = getIntent().getIntExtra("snoozeMin", 5);
        boolean doVibe = getIntent().getBooleanExtra("vibrate", true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(24), dp(86), dp(24), dp(54));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, bgColors));

        TextView pill = new TextView(this);
        pill.setText("ALARM");
        pill.setTextColor(Color.WHITE);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pill.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        pill.setLetterSpacing(0.18f);
        pill.setPadding(dp(16), dp(7), dp(16), dp(7));
        pill.setBackground(glassPill(Color.parseColor("#33FFFFFF"), Color.parseColor("#88FFFFFF"), 99));
        root.addView(pill);

        tvClock = new TextView(this);
        tvClock.setTextColor(Color.WHITE);
        tvClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 68);
        tvClock.setTypeface(Typeface.create("sans-serif-light", Typeface.BOLD));
        tvClock.setLetterSpacing(-0.03f);
        tvClock.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cLp.topMargin = dp(24);
        root.addView(tvClock, cLp);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label != null && !label.trim().isEmpty() ? label.trim() : "Wake Up");
        tvLabel.setTextColor(Color.parseColor("#E6FFFFFF"));
        tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        tvLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lLp.topMargin = dp(10);
        root.addView(tvLabel, lLp);

        root.addView(new View(this), new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        // Glossy Emerald Green Glass Stop Button (544182.jpg inspired!)
        TextView btnStop = new TextView(this);
        btnStop.setText("Stop Alarm");
        btnStop.setTextColor(Color.WHITE);
        btnStop.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        btnStop.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnStop.setGravity(Gravity.CENTER);
        btnStop.setPadding(dp(24), dp(18), dp(24), dp(18));
        GradientDrawable stopBg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.parseColor("#2BE07A"), Color.parseColor("#00A951")}
        );
        stopBg.setCornerRadius(dp(99));
        stopBg.setStroke(dp(1), Color.parseColor("#99FFFFFF"));
        btnStop.setBackground(stopBg);
        btnStop.setOnClickListener(v -> {
            sendBroadcast(new Intent(this, AlarmReceiver.class).setAction(ClockAlarmPlugin.ACTION_STOP));
            finish();
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        sLp.bottomMargin = dp(14);
        root.addView(btnStop, sLp);

        // Frosted Glass Snooze Capsule
        TextView btnSnooze = new TextView(this);
        btnSnooze.setText("Snooze  " + snoozeMin + " min");
        btnSnooze.setTextColor(Color.WHITE);
        btnSnooze.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        btnSnooze.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btnSnooze.setGravity(Gravity.CENTER);
        btnSnooze.setPadding(dp(24), dp(15), dp(24), dp(15));
        btnSnooze.setBackground(glassPill(Color.parseColor("#2EFFFFFF"), Color.parseColor("#77FFFFFF"), 99));
        btnSnooze.setOnClickListener(v -> {
            Intent snz = new Intent(this, AlarmReceiver.class)
                .setAction(ClockAlarmPlugin.ACTION_SNOOZE)
                .putExtra("id", alarmId)
                .putExtra("label", label)
                .putExtra("snoozeMin", snoozeMin)
                .putExtra("vibrate", doVibe);
            sendBroadcast(snz);
            finish();
        });
        root.addView(btnSnooze, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        setContentView(root);
        updateTimeText();
        handler.post(ticker);
    }

    private int[] themeGradient(String theme) {
        if ("pink".equals(theme)) {
            return new int[]{Color.parseColor("#3B556E"), Color.parseColor("#C86446")};
        } else if ("fire".equals(theme)) {
            return new int[]{Color.parseColor("#180C06"), Color.parseColor("#B44408")};
        } else if ("ocean".equals(theme)) {
            return new int[]{Color.parseColor("#0B142C"), Color.parseColor("#006BFF")};
        }
        return new int[]{Color.parseColor("#4B5565"), Color.parseColor("#7C8594")};
    }

    private GradientDrawable glassPill(int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(dp(1), stroke);
        return d;
    }

    private void updateTimeText() {
        String pattern = is24 ? "HH:mm" : "h:mm a";
        tvClock.setText(new SimpleDateFormat(pattern, Locale.US).format(new Date()));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(ticker);
        if (currentInstance == this) currentInstance = null;
        super.onDestroy();
    }
}
