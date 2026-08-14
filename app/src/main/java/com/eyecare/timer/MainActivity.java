package com.eyecare.timer;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 主界面：启动服务 + 实时显示计时 + 自定义计时时长
 */
public class MainActivity extends Activity {

    private static final String PREFS = "eyecare";
    private static final String KEY_MINUTES = "timer_minutes";
    private static final int DEFAULT_MINUTES = 20;

    private TextView timeView;
    private EditText minuteInput;
    private TextView permView;
    private final Handler handler = new Handler();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 申请通知权限（Android 13+ 需要，未授权会导致通知不弹出）
        requestNotificationPermission();

        // 启动后台服务
        startService();
        // 检查悬浮窗权限（覆盖番茄小说等 App 需要）
        requestOverlayPermission();

        // 用代码画界面
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.rgb(15, 23, 42));

        // 标题
        TextView title = new TextView(this);
        title.setText("👁️ 护眼计时");
        title.setTextSize(20);
        title.setTextColor(Color.rgb(148, 163, 184));
        title.setGravity(Gravity.CENTER);

        // 计时显示
        timeView = new TextView(this);
        timeView.setText("00:00");
        timeView.setTextSize(64);
        timeView.setTextColor(Color.WHITE);
        timeView.setGravity(Gravity.CENTER);
        timeView.setPadding(0, 40, 0, 20);

        // 提示
        TextView tip = new TextView(this);
        tip.setText("已连续使用时长");
        tip.setTextSize(14);
        tip.setTextColor(Color.rgb(100, 116, 139));
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, 0, 0, 30);

        // 设置行：计时时长 [输入框] 分钟 [保存]
        LinearLayout setRow = new LinearLayout(this);
        setRow.setOrientation(LinearLayout.HORIZONTAL);
        setRow.setGravity(Gravity.CENTER);

        TextView label = new TextView(this);
        label.setText("计时时长");
        label.setTextSize(14);
        label.setTextColor(Color.rgb(148, 163, 184));

        minuteInput = new EditText(this);
        minuteInput.setText(String.valueOf(getTimerMinutes()));
        minuteInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        minuteInput.setTextColor(Color.WHITE);
        minuteInput.setTextSize(16);
        minuteInput.setGravity(Gravity.CENTER);
        minuteInput.setBackgroundColor(Color.rgb(30, 41, 59));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(80, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = 12;
        lp.rightMargin = 8;
        minuteInput.setLayoutParams(lp);

        TextView unit = new TextView(this);
        unit.setText("分钟");
        unit.setTextSize(14);
        unit.setTextColor(Color.rgb(148, 163, 184));

        Button saveBtn = new Button(this);
        saveBtn.setText("保存");
        saveBtn.setTextSize(13);
        saveBtn.setTextColor(Color.rgb(15, 23, 42));
        saveBtn.setBackgroundColor(Color.rgb(59, 130, 246));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = 12;
        saveBtn.setLayoutParams(blp);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveMinutes();
            }
        });

        setRow.addView(label);
        setRow.addView(minuteInput);
        setRow.addView(unit);
        setRow.addView(saveBtn);

        layout.addView(title);
        layout.addView(timeView);
        layout.addView(tip);
        layout.addView(setRow);

        // 悬浮窗权限状态灯（绿=已开，红=未开，点击跳转开启）
        permView = new TextView(this);
        permView.setGravity(Gravity.CENTER);
        permView.setTextSize(16);
        permView.setPadding(0, 30, 0, 0);
        permView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openOverlayPermission();
            }
        });
        layout.addView(permView);

        setContentView(layout);

        updateTime();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermStatus();
    }

    // 刷新悬浮窗权限状态灯（从系统权限页返回时自动更新）
    private void updatePermStatus() {
        if (permView == null) return;
        if (Settings.canDrawOverlays(this)) {
            permView.setText("✅ 悬浮窗权限：已开启");
            permView.setTextColor(Color.rgb(74, 222, 128));
        } else {
            permView.setText("❌ 悬浮窗权限：未开启（点此开启）");
            permView.setTextColor(Color.rgb(248, 113, 113));
        }
    }

    // 跳转到悬浮窗授权页
    private void openOverlayPermission() {
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "请手动到 设置→应用管理→护眼计时→权限→悬浮窗 开启", Toast.LENGTH_LONG).show();
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
            }
        }
    }

    // 检查并引导开启悬浮窗权限（覆盖其他 App 的关键权限）
    private void requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "请开启「显示在其他应用上层」权限，才能在看小说时弹出休息提醒", Toast.LENGTH_LONG).show();
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } catch (Exception e) {
                // 跳转失败也不崩溃
            }
        }
    }

    private void startService() {
        Intent intent = new Intent(this, EyeCareService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    private int getTimerMinutes() {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getInt(KEY_MINUTES, DEFAULT_MINUTES);
    }

    // 保存自定义计时时长，并重启服务应用新设置
    private void saveMinutes() {
        String str = minuteInput.getText().toString().trim();
        int minutes;
        try {
            minutes = Integer.parseInt(str);
        } catch (Exception e) {
            minutes = DEFAULT_MINUTES;
        }
        if (minutes < 1) minutes = 1;
        if (minutes > 600) minutes = 600;

        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt(KEY_MINUTES, minutes).apply();
        minuteInput.setText(String.valueOf(minutes));

        // 重启服务，应用新的计时时长
        Intent svc = new Intent(this, EyeCareService.class);
        stopService(svc);
        startService();

        Toast.makeText(this, "已设置 " + minutes + " 分钟提醒", Toast.LENGTH_SHORT).show();
    }

    // 每秒读取 Service 里的计时状态并刷新显示
    private void updateTime() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                long start = EyeCareService.startTime;
                long elapsed = (start == 0) ? 0 : (System.currentTimeMillis() - start) / 1000;
                long min = elapsed / 60;
                long sec = elapsed % 60;
                timeView.setText(String.format("%02d:%02d", min, sec));
                handler.postDelayed(this, 1000);
            }
        }, 0);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
