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
            StringBuilder err = new StringBuilder();
            drain(p.getInputStream(), null);
            drain(p.getErrorStream(), err);
            int code = p.waitFor();
            if (code == 0) {
                return null;
            }
            String detail = err.toString().trim();
            return "exit=" + code + (detail.isEmpty() ? "" : " " + detail);
        } catch (Exception e) {
            return describe(e);
        }
    }

    private static void drain(InputStream in, StringBuilder out) {
        try {
            byte[] buf = new byte[256];
            int n;
            while ((n = in.read(buf)) != -1) {
                if (out != null) {
                    out.append(new String(buf, 0, n, "UTF-8"));
                }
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
