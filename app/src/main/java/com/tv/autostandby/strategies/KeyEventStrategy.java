package com.tv.autostandby.strategies;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.KeyEvent;

import com.tv.autostandby.StandbyStrategy;

import java.lang.reflect.Method;

/** Injects a POWER key event through the hidden InputManager API. */
public class KeyEventStrategy implements StandbyStrategy {

    @Override
    public String name() {
        return "InputManager.injectInputEvent(POWER)";
    }

    @SuppressLint({"PrivateApi", "WrongConstant"})
    @Override
    public String standby(Context context) {
        try {
            Class<?> imClass = Class.forName("android.hardware.input.InputManager");
            Method getInstance = PowerManagerStrategy.findMethod(imClass, "getInstance");
            if (getInstance == null) {
                return "getInstance not found";
            }
            Object im = getInstance.invoke(null);
            Method inject = PowerManagerStrategy.findMethod(
                    imClass, "injectInputEvent", android.view.InputEvent.class, int.class);
            if (inject == null) {
                return "injectInputEvent not found";
            }
            inject.setAccessible(true);
            inject.invoke(im, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_POWER), 0);
            inject.invoke(im, new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_POWER), 0);
            return null;
        } catch (Exception e) {
            return ShellStrategy.describe(e);
        }
    }
}
