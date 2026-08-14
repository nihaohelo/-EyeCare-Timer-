package com.eyecare.timer;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 护眼计时核心服务：
 * - 监听亮屏/解锁/锁屏事件
 * - 解锁后开始计时，连续 20 分钟弹通知提醒休息
 * - 锁屏立即清零，下次解锁重新从 0 开始
 */
public class EyeCareService extends Service {

    private static final int DEFAULT_MINUTES = 20;   // 默认 20 分钟
    private static final String PREFS = "eyecare";
    private static final String KEY_MINUTES = "timer_minutes";
    private static final String CHANNEL_ID = "eyecare";       // 常驻通知（隐藏）
    private static final String REST_CHANNEL = "rest";         // 休息提醒（全屏弹出）
    private static final int NOTIFY_ID = 1;
    private static final int REST_NOTIFY_ID = 2;

    private final Handler handler = new Handler(Looper.getMainLooper());
    // 公开当前计时开始时间，供 MainActivity 实时显示
    public static volatile long startTime = 0;
    // 公开悬浮窗权限状态，供 MainActivity 显示
    public static volatile boolean overlayPerm = false;
    private boolean running = false;

    // 亮屏/解锁/锁屏广播接收器（动态注册，Android 8.0+ 必须这样）
    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action == null) return;
            switch (action) {
                case Intent.ACTION_USER_PRESENT:   // 解锁
                case Intent.ACTION_SCREEN_ON:      // 亮屏
                    startTimer();
                    break;
                case Intent.ACTION_SCREEN_OFF:     // 锁屏/熄屏
                    resetTimer();
                    break;
            }
        }
    };

    private final Runnable limitReached = new Runnable() {
        @Override
        public void run() {
            showOverlay();   // 显示全屏悬浮窗（覆盖任何 App，含番茄小说）
            resetTimer();    // 提醒后清零，等下次解锁重新计时
        }
    };

    // 悬浮窗相关
    private WindowManager wm;
    private View overlayView;
    private TextView overlayCount;
    private int restLeft = 20;
    private final Runnable restTick = new Runnable() {
        @Override
        public void run() {
            restLeft--;
            if (restLeft <= 0) {
                hideOverlay();
                return;
            }
            if (overlayCount != null) overlayCount.setText(String.valueOf(restLeft));
            handler.postDelayed(this, 1000);
        }
    };

    // 显示全屏悬浮窗（覆盖番茄小说等任何 App）
    private void showOverlay() {
        overlayPerm = Settings.canDrawOverlays(this);
        // 没有悬浮窗权限则退回全屏 Intent
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            startRestActivity();
            return;
        }
        try {
            wm = (WindowManager) getSystemService(WINDOW_SERVICE);

            LinearLayout layout = new LinearLayout(this);
            layout.setOrientation(LinearLayout.VERTICAL);
            layout.setGravity(Gravity.CENTER);
            layout.setBackgroundColor(Color.rgb(15, 23, 42));
            layout.setPadding(40, 40, 40, 40);

            TextView title = new TextView(this);
            title.setText("👁️ 该休息了！");
            title.setTextSize(26);
            title.setTextColor(Color.rgb(251, 191, 36));
            title.setGravity(Gravity.CENTER);

            overlayCount = new TextView(this);
            overlayCount.setText("20");
            overlayCount.setTextSize(80);
            overlayCount.setTextColor(Color.WHITE);
            overlayCount.setGravity(Gravity.CENTER);
            overlayCount.setPadding(0, 40, 0, 40);

            TextView tip = new TextView(this);
            tip.setText("闭眼放松，保护视力");
            tip.setTextSize(16);
            tip.setTextColor(Color.rgb(148, 163, 184));
            tip.setGravity(Gravity.CENTER);

            Button btn = new Button(this);
            btn.setText("继续使用");
            btn.setTextSize(16);
            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { hideOverlay(); }
            });

            layout.addView(title);
            layout.addView(overlayCount);
            layout.addView(tip);
            layout.addView(btn);
            overlayView = layout;

            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_FULLSCREEN
                            | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                    PixelFormat.TRANSLUCENT);

            wm.addView(overlayView, params);

            // 20 秒倒计时
            restLeft = 20;
            handler.removeCallbacks(restTick);
            handler.postDelayed(restTick, 1000);
        } catch (Exception e) {
            startRestActivity();  // 悬浮窗失败退回全屏 Intent
        }
    }

    private void hideOverlay() {
        try {
            if (wm != null && overlayView != null) {
                wm.removeView(overlayView);
            }
        } catch (Exception ignored) {}
        overlayView = null;
        handler.removeCallbacks(restTick);
    }

    // 启动全屏休息弹窗（用全屏 Intent 通知，像闹钟一样强制弹出，即使在看其他软件）
    private void startRestActivity() {
        try {
            Intent intent = new Intent(this, RestActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent fullScreenPi = PendingIntent.getActivity(this, 0, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                b = new Notification.Builder(this, REST_CHANNEL);
            } else {
                b = new Notification.Builder(this);
            }
            b.setContentTitle("👁️ 护眼提醒")
                    .setContentText("该休息了，闭眼放松 20 秒")
                    .setSmallIcon(R.drawable.ic_eye)
                    .setFullScreenIntent(fullScreenPi, true)   // 强制全屏弹出
                    .setAutoCancel(true);

            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.notify(REST_NOTIFY_ID, b.build());
        } catch (Exception ignored) {
            notifyRest();  // 弹窗失败则退回通知提醒
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        startForeground(NOTIFY_ID, buildNotification("运行中"));
        registerReceiver();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getBooleanExtra("rest", false)) {
            // 闹钟到点，显示悬浮窗（覆盖番茄小说等任何 App）
            showOverlay();
            resetTimer();
        } else if (intent != null && intent.getBooleanExtra("reset", false)) {
            resetTimer();
        } else {
            startTimer(); // 服务一启动立即开始计时
        }
        return START_STICKY; // 被系统杀掉后自动重启
    }

    @Override
    public void onDestroy() {
        resetTimer();
        try { unregisterReceiver(screenReceiver); } catch (Exception ignored) {}
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    private void registerReceiver() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screenReceiver, filter);
    }

    private void startTimer() {
        if (running) return;           // 已在计时，不重复
        running = true;
        startTime = System.currentTimeMillis();
        setAlarm(getTimerMinutes() * 60 * 1000L);  // 用系统闹钟计时
    }

    // 读取用户设置的计时分钟数（默认 20）
    private int getTimerMinutes() {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getInt(KEY_MINUTES, DEFAULT_MINUTES);
    }

    private void resetTimer() {
        running = false;
        startTime = 0;
        cancelAlarm();
    }

    // 设置系统闹钟（精确闹钟，准时触发；被拒绝则降级为普通闹钟）
    private void setAlarm(long delayMs) {
        AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
        Intent intent = new Intent(this, AlarmReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long triggerAt = System.currentTimeMillis() + delayMs;
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            }
        } catch (SecurityException e) {
            // 精确闹钟权限被拒绝，降级为普通闹钟
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        }
    }

    // 取消系统闹钟
    private void cancelAlarm() {
        AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
        Intent intent = new Intent(this, AlarmReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
    }

    private void notifyRest() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify(NOTIFY_ID, buildNotification("已连续使用20分钟，请休息20秒"));
    }

    private Notification buildNotification(String text) {
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            b = new Notification.Builder(this, CHANNEL_ID);
        } else {
            b = new Notification.Builder(this);
        }
        return b.setContentTitle("护眼计时")
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_eye)
                .setContentIntent(pi)
                .setOngoing(false)
                .build();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);

            // 常驻通知渠道（最低优先级，隐藏）
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "护眼计时", NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);

            // 休息提醒渠道（高优先级，全屏弹出）
            NotificationChannel restCh = new NotificationChannel(
                    REST_CHANNEL, "休息提醒", NotificationManager.IMPORTANCE_HIGH);
            restCh.setDescription("连续使用满时长后全屏提醒休息");
            nm.createNotificationChannel(restCh);
        }
    }
}
