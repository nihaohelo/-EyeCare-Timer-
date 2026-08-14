package com.eyecare.timer;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 全屏休息倒计时弹窗
 * - 20 分钟到点后弹出，显示 20→0 秒倒计时
 * - 同时在通知栏顶部显示"休息倒计时 X 秒"（像系统计时器）
 * - 倒计时结束自动关闭
 */
public class RestActivity extends Activity {

    private static final int REST_SECONDS = 20;          // 休息 20 秒
    private static final int REST_NOTIFY_ID = 2;        // 倒计时通知 ID
    private static final String REST_CHANNEL = "rest";  // 倒计时通知渠道

    private NotificationManager nm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 全屏 + 锁屏也能显示 + 点亮屏幕 + 保持常亮
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN
                        | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                WindowManager.LayoutParams.FLAG_FULLSCREEN
                        | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        createRestChannel();

        // 用代码画界面（无 XML 资源，APK 更小）
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.rgb(15, 23, 42));

        TextView title = new TextView(this);
        title.setText("该休息了，闭眼放松");
        title.setTextSize(20);
        title.setTextColor(Color.rgb(251, 191, 36));
        title.setGravity(Gravity.CENTER);

        final TextView count = new TextView(this);
        count.setText(String.valueOf(REST_SECONDS));
        count.setTextSize(90);
        count.setTextColor(Color.WHITE);
        count.setGravity(Gravity.CENTER);
        count.setPadding(0, 40, 0, 20);

        TextView tip = new TextView(this);
        tip.setText("倒计时结束自动返回");
        tip.setTextSize(14);
        tip.setTextColor(Color.rgb(148, 163, 184));
        tip.setGravity(Gravity.CENTER);

        layout.addView(title);
        layout.addView(count);
        layout.addView(tip);
        setContentView(layout);

        // 20 秒倒计时 + 同步更新通知栏
        new CountDownTimer(REST_SECONDS * 1000L, 1000L) {
            @Override
            public void onTick(long msUntilFinished) {
                int s = (int) (msUntilFinished / 1000);
                count.setText(String.valueOf(s));
                updateNotification(s);   // 更新顶部通知栏倒计时
            }

            @Override
            public void onFinish() {
                nm.cancel(REST_NOTIFY_ID);  // 取消通知
                finish();                    // 关闭弹窗
            }
        }.start();
    }

    // 通知栏顶部显示倒计时（像系统计时器）
    private void updateNotification(int seconds) {
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            b = new Notification.Builder(this, REST_CHANNEL);
        } else {
            b = new Notification.Builder(this);
        }
        b.setContentTitle("👁️ 休息倒计时")
                .setContentText("还剩 " + seconds + " 秒，请闭眼休息")
                .setSmallIcon(R.drawable.ic_eye)
                .setContentIntent(pi)
                .setOngoing(true);   // 持续显示，不手动滑不掉
        nm.notify(REST_NOTIFY_ID, b.build());
    }

    private void createRestChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    REST_CHANNEL, "休息倒计时", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("休息倒计时提醒");
            nm.createNotificationChannel(ch);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
    }
}
