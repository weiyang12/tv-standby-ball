package com.tv.autostandby;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;

/**
 * Launcher entry point. It shows no UI of its own: it just starts the ball
 * service and finishes. On first run it asks for the overlay permission.
 */
public class LauncherActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("需要悬浮窗权限")
                    .setMessage("请允许本应用显示在其他应用上层。\n\n电视盒子无设置界面时，可用 ADB 执行：\n"
                            + "appops set com.tv.autostandby SYSTEM_ALERT_WINDOW allow")
                    .setPositiveButton("去授权", (dialog, which) -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:" + getPackageName())));
                        }
                    })
                    .setNegativeButton("稍后", null)
                    .setOnDismissListener(dialog -> finish())
                    .show();
            return;
        }
        StandbyService.start(this);
        finish();
    }
}
