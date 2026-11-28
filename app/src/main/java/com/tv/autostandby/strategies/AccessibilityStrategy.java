package com.tv.autostandby.strategies;

import android.content.Context;
import android.os.Build;

import com.tv.autostandby.LockAccessibilityService;
import com.tv.autostandby.StandbyStrategy;

/** Uses AccessibilityService.performGlobalAction(LOCK_SCREEN) on API 28+. */
public class AccessibilityStrategy implements StandbyStrategy {

    @Override
    public String name() {
        return "AccessibilityService.LOCK_SCREEN";
    }

    @Override
    public String standby(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return "requires Android 9 / API 28";
        }
        LockAccessibilityService service = LockAccessibilityService.instance;
        if (service == null) {
            return "accessibility service not enabled";
        }
        return service.lockScreen() ? null : "performGlobalAction returned false";
    }
}
