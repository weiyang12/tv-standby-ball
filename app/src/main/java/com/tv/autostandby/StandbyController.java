package com.tv.autostandby;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.widget.Toast;

import com.tv.autostandby.strategies.AccessibilityStrategy;
import com.tv.autostandby.strategies.BroadcastStrategy;
import com.tv.autostandby.strategies.DeviceAdminStrategy;
import com.tv.autostandby.strategies.KeyEventStrategy;
import com.tv.autostandby.strategies.PowerManagerStrategy;
import com.tv.autostandby.strategies.ScreenTimeoutStrategy;
import com.tv.autostandby.strategies.ShellStrategy;

import java.util.ArrayList;
import java.util.List;

/**
 * Chooses and runs standby strategies. Strategies are tried in order until one
 * reports success, which makes the app work across different TV box firmwares.
 */
public final class StandbyController {

    public interface ResultListener {
        void onResult(boolean ok, String detail);
    }

    private static final List<StandbyStrategy> EXTRA = new ArrayList<>();
    private static boolean inProgress;

    /** Add a custom strategy; registered strategies are tried first in AUTO mode. */
    public static synchronized void register(StandbyStrategy strategy) {
        if (strategy != null) {
            EXTRA.add(0, strategy);
        }
    }

    public static void standby(Context context, ResultListener listener) {
        synchronized (StandbyController.class) {
            if (inProgress) {
                if (listener != null) {
                    listener.onResult(false, "another standby request is running");
                }
                return;
            }
            inProgress = true;
        }

        final Context app = context.getApplicationContext();
        final List<StandbyStrategy> chain = buildChain(app);
        final StringBuilder log = new StringBuilder();

        new Thread(() -> {
            boolean ok = false;
            for (StandbyStrategy strategy : chain) {
                try {
                    String error = strategy.standby(app);
                    log.append(strategy.name())
                            .append(" => ")
                            .append(error == null ? "OK" : error)
                            .append('\n');
                    if (error == null) {
                        // A strategy returning 0 does not prove the screen went off
                        // (common with "input keyevent 26" on vendor ROMs).
                        try {
                            Thread.sleep(1800L);
                        } catch (InterruptedException ignored) {
                            Thread.currentThread().interrupt();
                        }
                        PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
                        boolean stillOn = pm == null || pm.isInteractive();
                        if (!stillOn) {
                            ok = true;
                            break;
                        }
                        log.append("  -> screen still on, trying next\n");
                    }
                } catch (Throwable t) {
                    log.append(strategy.name())
                            .append(" => ")
                            .append(t.getClass().getSimpleName())
                            .append('\n');
                }
            }
            final boolean success = ok;
            final String detail = log.toString().trim();
            synchronized (StandbyController.class) {
                inProgress = false;
            }
            new Handler(Looper.getMainLooper()).post(() -> {
                if (listener != null) {
                    listener.onResult(success, detail);
                }
                Toast.makeText(app,
                        (success ? "已待机\n" : "待机失败\n") + detail,
                        Toast.LENGTH_LONG).show();
            });
        }, "standby-worker").start();
    }

    private static List<StandbyStrategy> buildChain(Context c) {
        List<StandbyStrategy> chain = new ArrayList<>();
        chain.addAll(EXTRA);

        int method = Prefs.getInt(c, Prefs.KEY_METHOD, Prefs.METHOD_AUTO);
        switch (method) {
            case Prefs.METHOD_SHELL:
                chain.add(new ShellStrategy("input keyevent 26"));
                break;
            case Prefs.METHOD_CUSTOM_CMD:
                chain.add(new ShellStrategy(Prefs.getStr(c, Prefs.KEY_CUSTOM_CMD, "")));
                break;
            case Prefs.METHOD_POWER_MANAGER:
                chain.add(new PowerManagerStrategy());
                break;
            case Prefs.METHOD_KEY_EVENT:
                chain.add(new KeyEventStrategy());
                break;
            case Prefs.METHOD_BROADCAST:
                chain.add(new BroadcastStrategy(Prefs.getStr(c, Prefs.KEY_CUSTOM_ACTION, "")));
                break;
            case Prefs.METHOD_SCREEN_TIMEOUT:
                chain.add(new ScreenTimeoutStrategy());
                break;
            case Prefs.METHOD_DEVICE_ADMIN:
                chain.add(new DeviceAdminStrategy());
                break;
            case Prefs.METHOD_ACCESSIBILITY:
                chain.add(new AccessibilityStrategy());
                break;
            case Prefs.METHOD_AUTO:
            default:
                String custom = Prefs.getStr(c, Prefs.KEY_CUSTOM_CMD, "");
                if (custom != null && !custom.trim().isEmpty()) {
                    chain.add(new ShellStrategy(custom));
                }
                chain.add(new ShellStrategy("su -c 'input keyevent 26'"));
                chain.add(new ShellStrategy("input keyevent 26"));
                chain.add(new AccessibilityStrategy());
                chain.add(new DeviceAdminStrategy());
                chain.add(new ScreenTimeoutStrategy());
                chain.add(new PowerManagerStrategy());
                chain.add(new KeyEventStrategy());
                break;
        }
        return chain;
    }

    private StandbyController() {
    }
}
