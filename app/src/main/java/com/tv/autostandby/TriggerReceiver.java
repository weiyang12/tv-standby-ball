package com.tv.autostandby;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * External control surface. Example via ADB:
 *
 * <pre>
 * adb shell am broadcast -a com.tv.autostandby.TRIGGER_STANDBY
 * adb shell am broadcast -a com.tv.autostandby.RESET_TIMER
 * adb shell am broadcast -a com.tv.autostandby.OPEN_SETTINGS
 * </pre>
 */
public class TriggerReceiver extends BroadcastReceiver {
    public static final String TRIGGER_STANDBY = "com.tv.autostandby.TRIGGER_STANDBY";
    public static final String RESET_TIMER = "com.tv.autostandby.RESET_TIMER";
    public static final String OPEN_SETTINGS = "com.tv.autostandby.OPEN_SETTINGS";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (action == null) {
            return;
        }
        if (TRIGGER_STANDBY.equals(action)) {
            StandbyController.standby(context, null);
        } else if (RESET_TIMER.equals(action)) {
            StandbyService.reset(context);
        } else if (OPEN_SETTINGS.equals(action)) {
            Intent settings = new Intent(context, SettingsActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                context.startActivity(settings);
            } catch (Exception ignored) {
                // Some launchers block background activity starts.
            }
        }
    }
}
