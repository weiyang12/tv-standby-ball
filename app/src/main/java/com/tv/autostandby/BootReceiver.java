package com.tv.autostandby;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restarts the floating ball after boot / app update. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        StandbyService.start(context);
    }
}
