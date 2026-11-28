package com.tv.autostandby.strategies;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.PowerManager;
import android.os.SystemClock;

import com.tv.autostandby.StandbyStrategy;

import java.lang.reflect.Method;

/** Calls the hidden PowerManager.goToSleep() API (works when system-signed). */
public class PowerManagerStrategy implements StandbyStrategy {

    @Override
    public String name() {
        return "PowerManager.goToSleep";
    }

    @SuppressLint("PrivateApi")
    @Override
    public String standby(Context context) {
        try {
            PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (pm == null) {
                return "no PowerManager";
            }
            Method m = findMethod(pm.getClass(), "goToSleep", long.class);
            if (m == null) {
                return "method not found";
            }
            m.setAccessible(true);
            m.invoke(pm, SystemClock.uptimeMillis());
            return null;
        } catch (Exception e) {
            return ShellStrategy.describe(e);
        }
    }

    static Method findMethod(Class<?> clazz, String name, Class<?>... types) {
        try {
            return clazz.getMethod(name, types);
        } catch (NoSuchMethodException ignored) {
            try {
                Method m = clazz.getDeclaredMethod(name, types);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException e) {
                return null;
            }
        }
    }
}
