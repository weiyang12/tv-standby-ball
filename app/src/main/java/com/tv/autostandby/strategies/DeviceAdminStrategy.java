package com.tv.autostandby.strategies;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;

import com.tv.autostandby.AdminReceiver;
import com.tv.autostandby.StandbyStrategy;

/** Uses DevicePolicyManager.lockNow() when device owner/admin is active. */
public class DeviceAdminStrategy implements StandbyStrategy {

    @Override
    public String name() {
        return "DevicePolicyManager.lockNow";
    }

    @Override
    public String standby(Context context) {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) context.getSystemService(
                    Context.DEVICE_POLICY_SERVICE);
            if (dpm == null) {
                return "no DevicePolicyManager";
            }
            ComponentName admin = new ComponentName(context, AdminReceiver.class);
            boolean owner = dpm.isDeviceOwnerApp(context.getPackageName());
            boolean active = dpm.isAdminActive(admin);
            if (!owner && !active) {
                return "device owner/admin not active";
            }
            dpm.lockNow();
            return null;
        } catch (Exception e) {
            return ShellStrategy.describe(e);
        }
    }
}
