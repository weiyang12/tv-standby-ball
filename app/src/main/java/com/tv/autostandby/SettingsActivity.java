package com.tv.autostandby;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

/** Compact settings panel; only appears after tapping the floating ball. */
public class SettingsActivity extends Activity {

    private Spinner methodSpinner;
    private EditText customCommand;
    private EditText customAction;
    private EditText interval;
    private CheckBox immediateOnWake;

    private final AdapterView.OnItemSelectedListener visibilityListener =
            new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    updateFieldVisibility();
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                    updateFieldVisibility();
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("定时待机球 · 设置");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);
        root.setMinimumWidth(dp(460));

        root.addView(label("待机间隔（分钟，1–1440）"));
        interval = new EditText(this);
        interval.setInputType(InputType.TYPE_CLASS_NUMBER);
        interval.setText(String.valueOf(Prefs.getInt(this, Prefs.KEY_INTERVAL_MIN, 15)));
        interval.setSelection(interval.getText().length());
        root.addView(fullWidth(interval));

        root.addView(label("待机方式"));
        methodSpinner = new Spinner(this);
        String[] methods = new String[]{
                "自动（依次尝试，推荐）",
                "Shell: input keyevent 26",
                "自定义 Shell 命令",
                "PowerManager.goToSleep",
                "注入电源键事件",
                "发送自定义广播",
                "临时修改屏幕超时（免Root）",
                "设备管理员锁屏（免Root）",
                "无障碍锁屏（Android 9+）"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, methods);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        methodSpinner.setAdapter(adapter);
        methodSpinner.setSelection(Prefs.getInt(this, Prefs.KEY_METHOD, Prefs.METHOD_AUTO));
        methodSpinner.setOnItemSelectedListener(visibilityListener);
        root.addView(fullWidth(methodSpinner));

        customCommand = new EditText(this);
        customCommand.setHint("自定义命令，例如：input keyevent 26");
        customCommand.setText(Prefs.getStr(this, Prefs.KEY_CUSTOM_CMD, ""));
        root.addView(fullWidth(customCommand));

        customAction = new EditText(this);
        customAction.setHint("自定义广播 Action，例如 com.vendor.tv.STANDBY");
        customAction.setText(Prefs.getStr(this, Prefs.KEY_CUSTOM_ACTION, ""));
        root.addView(fullWidth(customAction));
        updateFieldVisibility();

        immediateOnWake = new CheckBox(this);
        immediateOnWake.setText("重启后若计时已超时，立即补执行待机");
        immediateOnWake.setChecked(Prefs.getBool(this, Prefs.KEY_IMMEDIATE_ON_WAKE, false));
        root.addView(fullWidth(immediateOnWake));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(weight(button("保存", v -> save()), 1));
        actions.addView(weight(button("测试待机", v ->
                StandbyController.standby(this, (ok, detail) ->
                        new AlertDialog.Builder(SettingsActivity.this)
                                .setTitle(ok ? "待机成功" : "待机失败")
                                .setMessage(detail)
                                .setPositiveButton("知道了", null)
                                .show())), 1));
        actions.addView(weight(button("重置计时", v -> {
            StandbyService.reset(this);
            Toast.makeText(this, "倒计时已重置", Toast.LENGTH_SHORT).show();
        }), 1));
        root.addView(actions);

        LinearLayout system = new LinearLayout(this);
        system.setOrientation(LinearLayout.HORIZONTAL);
        system.addView(weight(button("悬浮窗权限", v -> openOverlayPermission()), 1));
        system.addView(weight(button("开机自启", v -> showAutostartHelp()), 1));
        system.addView(weight(button("暂时关闭", v -> {
            StandbyService.stop(this);
            Toast.makeText(this, "已关闭，重启设备后会按开机自启设置恢复", Toast.LENGTH_LONG).show();
            finish();
        }), 1));
        root.addView(system);

        Button writeSettings = button("授权修改系统设置（免Root待机需要）", v -> openWriteSettingsPermission());
        root.addView(fullWidth(writeSettings));

        Button admin = button("激活设备管理员（免Root锁屏）", v -> activateDeviceAdmin());
        root.addView(fullWidth(admin));

        Button accessibility = button("开启无障碍锁屏服务（Android 9+）", v -> {
            try {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (Exception e) {
                Toast.makeText(this, "请通过 ADB 启用：\n"
                        + "settings put secure enabled_accessibility_services "
                        + "com.tv.autostandby/com.tv.autostandby.LockAccessibilityService\n"
                        + "settings put secure accessibility_enabled 1", Toast.LENGTH_LONG).show();
            }
        });
        root.addView(fullWidth(accessibility));

        TextView status = new TextView(this);
        status.setTextSize(12f);
        status.setTextColor(0xFF444444);
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        ComponentName adminName = new ComponentName(this, AdminReceiver.class);
        boolean isOwner = dpm != null && dpm.isDeviceOwnerApp(getPackageName());
        boolean isAdmin = dpm != null && dpm.isAdminActive(adminName);
        boolean canWriteSettings = Build.VERSION.SDK_INT < Build.VERSION_CODES.M
                || Settings.System.canWrite(this);
        String enabledServices = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        boolean accessibilityOn = enabledServices != null
                && enabledServices.contains(getPackageName());
        status.setText("当前状态：悬浮窗 " + (canOverlay() ? "已授权" : "未授权")
                + " | 修改系统设置 " + (canWriteSettings ? "已授权" : "未授权")
                + " | 无障碍服务 " + (accessibilityOn ? "已开启" : "未开启")
                + " | 设备管理员 " + (isAdmin ? "已激活" : "未激活")
                + " | 设备所有者 " + (isOwner ? "是" : "否"));
        status.setPadding(0, dp(12), 0, 0);
        root.addView(status);

        TextView tips = new TextView(this);
        tips.setTextSize(12f);
        tips.setTextColor(0xFF888888);
        tips.setText("ADB 快捷指令：\n"
                + "am broadcast -a com.tv.autostandby.TRIGGER_STANDBY\n"
                + "am broadcast -a com.tv.autostandby.RESET_TIMER\n"
                + "appops set com.tv.autostandby SYSTEM_ALERT_WINDOW allow\n"
                + "appops set com.tv.autostandby WRITE_SETTINGS allow\n"
                + "dpm set-device-owner com.tv.autostandby/.AdminReceiver\n"
                + "settings put secure enabled_accessibility_services com.tv.autostandby/com.tv.autostandby.LockAccessibilityService\n"
                + "settings put secure accessibility_enabled 1");
        tips.setPadding(0, dp(16), 0, 0);
        root.addView(tips);

        setContentView(root);
    }

    private void updateFieldVisibility() {
        if (methodSpinner == null) {
            return;
        }
        int method = methodSpinner.getSelectedItemPosition();
        customCommand.setVisibility(
                method == Prefs.METHOD_CUSTOM_CMD || method == Prefs.METHOD_AUTO
                        ? android.view.View.VISIBLE : android.view.View.GONE);
        customAction.setVisibility(method == Prefs.METHOD_BROADCAST
                ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    private void save() {
        int minutes;
        try {
            minutes = Integer.parseInt(interval.getText().toString().trim());
        } catch (NumberFormatException e) {
            minutes = 15;
        }
        if (minutes < 1) {
            minutes = 1;
        }
        if (minutes > 1440) {
            minutes = 1440;
        }
        Prefs.putInt(this, Prefs.KEY_INTERVAL_MIN, minutes);
        Prefs.putInt(this, Prefs.KEY_METHOD, methodSpinner.getSelectedItemPosition());
        Prefs.putStr(this, Prefs.KEY_CUSTOM_CMD, customCommand.getText().toString().trim());
        Prefs.putStr(this, Prefs.KEY_CUSTOM_ACTION, customAction.getText().toString().trim());
        Prefs.putBool(this, Prefs.KEY_IMMEDIATE_ON_WAKE, immediateOnWake.isChecked());
        StandbyService.reset(this);
        Toast.makeText(this, "已保存：每 " + minutes + " 分钟待机一次", Toast.LENGTH_SHORT).show();
        finish();
    }

    private boolean canOverlay() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);
    }

    private void openOverlayPermission() {
        if (canOverlay()) {
            Toast.makeText(this, "悬浮窗权限已授予", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                Toast.makeText(this, "请通过 ADB 授予悬浮窗权限", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void openWriteSettingsPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            Toast.makeText(this, "当前系统版本无需单独授权", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Settings.System.canWrite(this)) {
            Toast.makeText(this, "修改系统设置权限已授予", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            Toast.makeText(this, "请通过 ADB 执行：\n"
                    + "appops set com.tv.autostandby WRITE_SETTINGS allow", Toast.LENGTH_LONG).show();
        }
    }

    private void activateDeviceAdmin() {
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        ComponentName admin = new ComponentName(this, AdminReceiver.class);
        if (dpm != null && (dpm.isDeviceOwnerApp(getPackageName()) || dpm.isAdminActive(admin))) {
            Toast.makeText(this, "设备管理员/所有者已激活", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent intent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin);
            intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "用于免 Root 执行待机锁屏");
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "请通过 ADB 执行：\n"
                    + "dpm set-device-owner com.tv.autostandby/.AdminReceiver\n"
                    + "或：dpm set-active-admin com.tv.autostandby/.AdminReceiver",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showAutostartHelp() {
        new AlertDialog.Builder(this)
                .setTitle("开机自启")
                .setMessage("应用已注册系统开机广播（BOOT_COMPLETED）。\n\n"
                        + "部分国产电视盒子会在“自启动管理 / 开机启动项”中拦截第三方应用，"
                        + "请在此处将“定时待机球”加入白名单。\n\n"
                        + "如需验证：adb shell am broadcast -a android.intent.action.BOOT_COMPLETED")
                .setPositiveButton("打开应用详情", (dialog, which) -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Exception e) {
                        Toast.makeText(this, "该设备未提供应用详情设置", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("知道了", null)
                .show();
    }

    private TextView label(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14f);
        tv.setTextColor(0xFF555555);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        tv.setLayoutParams(lp);
        return tv;
    }

    private Button button(String text, android.view.View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13f);
        b.setOnClickListener(listener);
        return b;
    }

    private <T extends android.view.View> T fullWidth(T view) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        view.setLayoutParams(lp);
        return view;
    }

    private <T extends android.view.View> T weight(T view, float value) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, value);
        lp.setMargins(dp(2), dp(8), dp(2), 0);
        view.setLayoutParams(lp);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
