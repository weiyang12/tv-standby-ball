package com.tv.autostandby.strategies;

import android.content.Context;
import android.content.Intent;

import com.tv.autostandby.StandbyStrategy;

/** Sends a vendor-specific standby broadcast. */
public class BroadcastStrategy implements StandbyStrategy {
    private final String action;

    public BroadcastStrategy(String action) {
        this.action = action;
    }

    @Override
    public String name() {
        return "Broadcast{" + (action == null ? "" : action) + "}";
    }

    @Override
    public String standby(Context context) {
        if (action == null || action.trim().isEmpty()) {
            return "no action configured";
        }
        try {
            context.sendBroadcast(new Intent(action));
            return null;
        } catch (Exception e) {
            return ShellStrategy.describe(e);
        }
    }
}
