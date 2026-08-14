# 👀 护眼计时（EyeCare Timer）

> 一款极简的护眼小工具：亮屏自动计时，连续用满 20 分钟全屏提醒你休息 20 秒，帮你养成护眼习惯，远离视疲劳。

<p align="center">
  <img src="https://img.shields.io/badge/Android-5.0%2B-green" alt="Android 5.0+">
  <img src="https://img.shields.io/badge/HarmonyOS-兼容-blue" alt="HarmonyOS 兼容">
  <img src="https://img.shields.io/badge/APK-约21KB-lightgrey" alt="APK 约21KB">
  <img src="https://img.shields.io/badge/纯本地-不联网-brightgreen" alt="纯本地不联网">
</p>

## ✨ 功能

- 🕐 **亮屏自动计时**：解锁手机后自动开始计时，无需手动操作
- 👁️ **满时长全屏提醒**：连续使用满时长（默认 20 分钟，App 内可改），强制全屏提醒休息
- ⏱️ **20 秒休息倒计时**：全屏悬浮窗显示 20→0 秒倒计时，覆盖任何 App（含看小说），结束自动返回
- 🔒 **锁屏自动清零**：中途锁屏/熄屏，计时立即归零，下次解锁重新计算
- 🔋 **纯本地运行**：不联网、不上传任何数据、无广告

## 📱 系统要求

| 项目 | 要求 |
|------|------|
| 最低系统 | Android 5.0（API 21） |
| 目标版本 | Android 14（API 34） |
| 兼容系统 | 鸿蒙 HarmonyOS 2.0+ |
| 已测试设备 | 华为 nova 11 Pro（HarmonyOS 4.2） |

## 🔐 申请的权限（共 6 个，均必要）

| 权限 | 用途 |
|------|------|
| `POST_NOTIFICATIONS` | 通知权限（Android 13+ 必开，否则提醒不弹） |
| `FOREGROUND_SERVICE` | 前台服务，保持后台计时 |
| `VIBRATE` | 震动提醒 |
| `USE_FULL_SCREEN_INTENT` | 全屏弹出（悬浮窗失败时的兜底） |
| `SYSTEM_ALERT_WINDOW` | **悬浮窗**（覆盖其他 App 的关键，必须开） |
| `SCHEDULE_EXACT_ALARM` | 精确闹钟，保证到点准时提醒（不延迟） |

❌ **不申请**：位置、通讯录、存储、相机、麦克风、电话

## 🚀 安装 + 必开的开关（华为 HarmonyOS 重点看这里）

> ⚠️ 华为手机**下面这些开关必须全开**，缺一个就会「只在软件内弹、切到别的 App 不弹」。

### 安装

1. 下载 `eyecare.apk` 到手机
2. 点击安装（需允许「未知来源」）
3. 打开 App，按下面的顺序把开关都打开

### 需要开启的权限 / 开关

| # | 去哪里开 | 开什么 |
|---|---------|--------|
| 1 | 设置 → 应用和服务 → 应用管理 → **护眼计时** → 权限 → **悬浮窗** | 允许（=「显示在其他应用上层」） |
| 2 | 设置 → 应用和服务 → 应用管理 → **护眼计时** → 权限 → **后台弹窗** | 允许（**华为单独一项，最容易漏**） |
| 3 | 设置 → 应用和服务 → 应用管理 → **护眼计时** → **通知** | 允许 |
| 4 | 设置 → 应用和服务 → **应用启动管理** → 护眼计时 | **关闭「自动管理」**，手动勾选「允许自启动 + 允许关联启动 + 允许后台活动」 |
| 5 | 设置 → 电池 → 应用耗电详情 → 护眼计时 | 设为 **不限制** |

> 💡 App 主界面底部有一行**权限状态灯**（绿=悬浮窗已开 / 红=未开），一眼能看出第 1 项有没有开成功。

## 🛠️ 实现原理

### 监听亮屏/锁屏
动态注册 `BroadcastReceiver`，监听 3 个系统广播：

```java
Intent.ACTION_SCREEN_ON     // 亮屏 → 开始计时
Intent.ACTION_SCREEN_OFF    // 锁屏 → 清零
Intent.ACTION_USER_PRESENT  // 解锁 → 开始计时
```

### 精确计时（AlarmManager，不怕华为冻结后台）
用系统闹钟计时，而不是 `Handler`（`Handler` 会被华为冻结导致不触发）：

```java
am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
```

### 全屏休息弹窗（悬浮窗，覆盖任何 App）
到点后由 `AlarmReceiver` 启动服务，服务用 `WindowManager` 添加 `TYPE_APPLICATION_OVERLAY` 全屏悬浮窗，20 秒倒计时后自动关闭；若悬浮窗权限没开，则退回全屏通知。

### 后台保活
前台服务 `START_STICKY`，被系统杀掉后自动重启。

## 📁 项目结构

```
app/src/main/
├── AndroidManifest.xml            # 权限 + SDK版本 + 组件声明
└── java/com/eyecare/timer/
    ├── MainActivity.java          # 主界面：实时计时 + 自定义时长 + 权限状态灯
    ├── EyeCareService.java        # 核心：亮屏计时/锁屏清零/悬浮窗弹窗
    ├── AlarmReceiver.java         # 闹钟接收器：到点触发服务弹窗
    └── RestActivity.java          # 全屏休息倒计时（悬浮窗兜底）
```

## 🧰 技术栈

- 语言：Java
- 无第三方依赖，纯 Android 系统 API
- APK 体积约 **21 KB**

## ⚙️ 自定义

**计时时长**：直接在 App 主界面输入分钟数 → 点「保存」即可（默认 20 分钟，范围 1–600）。存于本地 `SharedPreferences`，无需改代码。

**休息时长**：固定 20 秒，如要修改，改 `EyeCareService.java` 里的 `restLeft` 初始值（`showOverlay()` 中 `restLeft = 20`）。

## 📄 许可证

[MIT](LICENSE)

## ⚠️ 注意事项

- `build/keystore.jks` 是签名密钥，**切勿上传公开仓库**，否则别人能冒名签名
- 编译需 JDK 17（JDK 25 会导致 d8 崩溃、javac 编码问题）
- 华为等国产系统省电管理较激进，务必按上文「必开的开关」全部打开，否则提醒会被系统拦截
