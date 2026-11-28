package com.tv.autostandby;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Toast;

/** Foreground service that owns the overlay and the countdown. */
public class StandbyService extends Service {

    public static final String ACTION_START = "com.tv.autostandby.START";
    public static final String ACTION_STOP = "com.tv.autostandby.STOP";
    public static final String ACTION_RESET = "com.tv.autostandby.RESET";
    public static final String ACTION_TEST = "com.tv.autostandby.TEST";

    private static final String CHANNEL_ID = "standby_channel";
    private static final int NOTIFICATION_ID = 1001;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!active) {
                return;
            }
            int interval = Prefs.intervalMillis(StandbyService.this);
            if (interval != lastInterval) {
                lastInterval = interval;
                resetTimer();
            }
            long now = SystemClock.elapsedRealtime();
            if (now >= nextAt) {
                // Only fire when the screen is actually on. On some TVs the standby
                // command only blanks the screen; elapsedRealtime keeps counting
                // while it is off, so nextAt would already be overdue on wake.
                if (isScreenOn()) {
                    StandbyController.standby(StandbyService.this, null);
                }
                // Always start a fresh full interval from this point.
                resetTimer();
            }
            updateBall();
            handler.postDelayed(this, 1000L);
        }
    };

    private boolean active;
    private long nextAt;
    private int lastInterval;
    private WindowManager windowManager;
    private WindowManager.LayoutParams params;
    private FloatingBall ball;
    private boolean screenReceiverRegistered;

    /**
     * Reset the countdown whenever the screen wakes. This is what makes the ball
     * show a full fresh interval after a standby -> wake cycle.
     */
    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                resetTimer();
                updateBall();
            }
        }
    };

    private boolean isScreenOn() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    public static void start(Context context) {
        send(context, ACTION_START);
    }

    public static void reset(Context context) {
        send(context, ACTION_RESET);
    }

    public static void stop(Context context) {
        send(context, ACTION_STOP);
    }

    public static void send(Context context, String action) {
        Intent intent = new Intent(context, StandbyService.class).setAction(action);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        active = true;
        createChannel();
        startForeground(NOTIFICATION_ID, buildNotification());

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        addBall();

        lastInterval = Prefs.intervalMillis(this);
        long stored = Prefs.getLong(this, Prefs.KEY_NEXT_AT, 0L);
        long now = SystemClock.elapsedRealtime();
        if (stored > now && stored <= now + lastInterval) {
            nextAt = stored;
        } else if (stored > 0 && stored <= now
                && Prefs.getBool(this, Prefs.KEY_IMMEDIATE_ON_WAKE, false)) {
            nextAt = now; // catch up on the first tick
        } else {
            resetTimer();
        }
        registerScreenReceiver();
        handler.post(tick);
    }

    private void registerScreenReceiver() {
        if (screenReceiverRegistered) {
            return;
        }
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        try {
            registerReceiver(screenReceiver, filter);
            screenReceiverRegistered = true;
        } catch (Exception ignored) {
            // Not fatal; isScreenOn() guard in tick still prevents bad re-triggers.
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_RESET.equals(action)) {
            resetTimer();
            updateBall();
        } else if (ACTION_TEST.equals(action)) {
            StandbyController.standby(this, null);
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        active = false;
        handler.removeCallbacks(tick);
        if (screenReceiverRegistered) {
            try {
                unregisterReceiver(screenReceiver);
            } catch (Exception ignored) {
                // already unregistered
            }
            screenReceiverRegistered = false;
        }
        removeBall();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void resetTimer() {
        nextAt = SystemClock.elapsedRealtime() + Prefs.intervalMillis(this);
        Prefs.putLong(this, Prefs.KEY_NEXT_AT, nextAt);
    }

    private void updateBall() {
        if (ball != null) {
            ball.setCountdown(nextAt - SystemClock.elapsedRealtime(),
                    Prefs.intervalMillis(this));
        }
    }

    private boolean canOverlay() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);
    }

    private void addBall() {
        if (ball != null || windowManager == null || !canOverlay()) {
            return;
        }
        int size = Math.round(96 * getResources().getDisplayMetrics().density);
        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        params = new WindowManager.LayoutParams(size, size, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = clampX(Prefs.getInt(this, Prefs.KEY_BALL_X, 40));
        params.y = clampY(Prefs.getInt(this, Prefs.KEY_BALL_Y, 120));

        ball = new FloatingBall(this);
        ball.setCallback(new FloatingBall.Callback() {
            @Override
            public void onDrag(int dx, int dy) {
                if (params == null) {
                    return;
                }
                params.x = clampX(params.x + dx);
                params.y = clampY(params.y + dy);
                try {
                    windowManager.updateViewLayout(ball, params);
                } catch (Exception ignored) {
                    // view may have been detached
                }
            }

            @Override
            public void onDragEnd() {
                if (params != null) {
                    Prefs.putInt(StandbyService.this, Prefs.KEY_BALL_X, params.x);
                    Prefs.putInt(StandbyService.this, Prefs.KEY_BALL_Y, params.y);
                }
            }

            @Override
            public void onClick() {
                openSettings();
            }

            @Override
            public void onLongClick() {
                resetTimer();
                updateBall();
                Toast.makeText(StandbyService.this, "倒计时已重置", Toast.LENGTH_SHORT).show();
            }
        });

        try {
            windowManager.addView(ball, params);
        } catch (Exception e) {
            ball = null;
            Toast.makeText(this, "悬浮球添加失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void removeBall() {
        if (ball != null && windowManager != null) {
            try {
                windowManager.removeView(ball);
            } catch (Exception ignored) {
                // already gone
            }
        }
        ball = null;
    }

    private int clampX(int x) {
        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getMetrics(metrics);
        return Math.max(0, Math.min(x, Math.max(0, metrics.widthPixels - ballSize())));
    }

    private int clampY(int y) {
        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getMetrics(metrics);
        return Math.max(0, Math.min(y, Math.max(0, metrics.heightPixels - ballSize())));
    }

    private int ballSize() {
        return Math.round(96 * getResources().getDisplayMetrics().density);
    }

    private void openSettings() {
        Intent intent = new Intent(this, SettingsActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (Exception ignored) {
            // launcher restricted background activity start; use ADB broadcast instead
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                        getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW);
                channel.setShowBadge(false);
                nm.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }

        Intent open = new Intent(this, SettingsActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, flags);

        return builder
                .setSmallIcon(R.drawable.ic_ball)
                .setContentTitle(getString(R.string.app_name))
                .setContentText("悬浮球运行中 · 点击设置")
                .setContentIntent(pi)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .build();
    }
}
