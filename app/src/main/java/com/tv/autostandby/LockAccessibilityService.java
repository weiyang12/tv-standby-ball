package com.tv.autostandby;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

/** Optional accessibility service used to lock the screen without root. */
public class LockAccessibilityService extends AccessibilityService {

    public static volatile LockAccessibilityService instance;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // No event handling needed.
    }

    @Override
    public void onInterrupt() {
        // No event handling needed.
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    public boolean lockScreen() {
        return performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }
}
