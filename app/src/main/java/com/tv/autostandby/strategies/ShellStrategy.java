package com.tv.autostandby.strategies;

import android.content.Context;

import com.tv.autostandby.StandbyStrategy;

import java.io.InputStream;

/** Runs a shell command such as "input keyevent 26". */
public class ShellStrategy implements StandbyStrategy {
    private final String command;

    public ShellStrategy(String command) {
        this.command = command;
    }

    @Override
    public String name() {
        return "Shell{" + (command == null ? "" : command) + "}";
    }

    @Override
    public String standby(Context context) {
        String cmd = command;
        if (cmd == null || cmd.trim().isEmpty()) {
            cmd = "input keyevent 26";
        }
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"sh", "-c", cmd});
            p.getOutputStream().close();
            drain(p.getInputStream());
            drain(p.getErrorStream());
            int code = p.waitFor();
            return code == 0 ? null : "exit=" + code;
        } catch (Exception e) {
            return describe(e);
        }
    }

    private static void drain(InputStream in) {
        try {
            byte[] buf = new byte[256];
            while (in.read(buf) != -1) {
                // discard
            }
            in.close();
        } catch (Exception ignored) {
            // best effort
        }
    }

    static String describe(Throwable t) {
        Throwable c = t;
        while (c.getCause() != null) {
            c = c.getCause();
        }
        return c.getClass().getSimpleName() + ": " + c.getMessage();
    }
}
