package com.tv.autostandby.strategies;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import com.tv.autostandby.StandbyStrategy;

/**
 * Temporarily forces the system screen-off timeout to 1 second, then restores
 * the original value. Works on unrooted devices once WRITE_SETTINGS is granted.
 */
public class ScreenTimeoutStrategy implements StandbyStrategy {

    @Override
    public String name() {
        return "screen_off_timeout=1s (temporary)";
    }

    @Override
    public String standby(Context context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    && !Settings.System.canWrite(context)) {
                return "WRITE_SETTINGS not granted";
            }
            final Context app = context.getApplicationContext();
            final int original = Settings.System.getInt(
                    app.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, 60000);
            Settings.System.putInt(
                    app.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, 1000);
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    Settings.System.putInt(
                            app.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, original);
                } catch (Exception ignored) {
                    // restore is best effort
                }
            }, 5000L);
            return null;
        } catch (Exception e) {
            return ShellStrategy.describe(e);
        }
    }
}
