package com.tv.autostandby;

import android.content.Context;
import android.content.SharedPreferences;

/** Tiny SharedPreferences wrapper. All tunables live here. */
public final class Prefs {
    private static final String NAME = "standby_prefs";

    public static final String KEY_INTERVAL_MIN = "interval_min";
    public static final String KEY_METHOD = "method";
    public static final String KEY_CUSTOM_CMD = "custom_cmd";
    public static final String KEY_CUSTOM_ACTION = "custom_action";
    public static final String KEY_NEXT_AT = "next_at";
    public static final String KEY_IMMEDIATE_ON_WAKE = "immediate_on_wake";
    public static final String KEY_BALL_X = "ball_x";
    public static final String KEY_BALL_Y = "ball_y";

    public static final int METHOD_AUTO = 0;
    public static final int METHOD_SHELL = 1;
    public static final int METHOD_CUSTOM_CMD = 2;
    public static final int METHOD_POWER_MANAGER = 3;
    public static final int METHOD_KEY_EVENT = 4;
    public static final int METHOD_BROADCAST = 5;
    public static final int METHOD_SCREEN_TIMEOUT = 6;
    public static final int METHOD_DEVICE_ADMIN = 7;
    public static final int METHOD_ACCESSIBILITY = 8;

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static int getInt(Context c, String k, int def) {
        return sp(c).getInt(k, def);
    }

    public static void putInt(Context c, String k, int v) {
        sp(c).edit().putInt(k, v).apply();
    }

    public static long getLong(Context c, String k, long def) {
        return sp(c).getLong(k, def);
    }

    public static void putLong(Context c, String k, long v) {
        sp(c).edit().putLong(k, v).apply();
    }

    public static boolean getBool(Context c, String k, boolean def) {
        return sp(c).getBoolean(k, def);
    }

    public static void putBool(Context c, String k, boolean v) {
        sp(c).edit().putBoolean(k, v).apply();
    }

    public static String getStr(Context c, String k, String def) {
        return sp(c).getString(k, def);
    }

    public static void putStr(Context c, String k, String v) {
        sp(c).edit().putString(k, v).apply();
    }

    /** Clamped interval in milliseconds (1..1440 minutes). */
    public static int intervalMillis(Context c) {
        int m = getInt(c, KEY_INTERVAL_MIN, 15);
        if (m < 1) m = 1;
        if (m > 1440) m = 1440;
        return m * 60 * 1000;
    }

    private Prefs() {
    }
}
