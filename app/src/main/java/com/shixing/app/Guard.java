package com.shixing.app;

import android.app.*;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.widget.Toast;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class Guard extends Service {
    private static final String CHANNEL = "app_limits";
    static final String STOP = "com.shixing.guard.STOP";
    static final String TEST = "com.shixing.guard.TEST";
    static boolean active;
    static String issue = "";
    static int prompts;
    static boolean useAllowed(Context c) {
        AppOpsManager ops = c.getSystemService(AppOpsManager.class);
        try {
            return ops != null && ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
        } catch (SecurityException denied) { return false; }
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, Long> permits = new HashMap<>(), urgent = new HashMap<>();
    private final Runnable tick = this::poll;
    private Ledger ledger;
    private Set<String> safe;
    private UsageStatsManager usage;
    private Gate gate;
    private long lastPoll, homeBy;
    private String front = "", leaving = "", lastLabel = "";
    private LocalDate day = LocalDate.now();
    private boolean listening;
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent event) {
            handler.removeCallbacks(tick);
            if (Intent.ACTION_SCREEN_OFF.equals(event.getAction())) {
                gate.hide();
                leaving = "";
            } else if (active) poll();
        }
    };

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        ledger = new Ledger(this);
        safe = Apps.protectedPackages(this);
        usage = getSystemService(UsageStatsManager.class);
        gate = new Gate(this, ledger);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || STOP.equals(intent.getAction())) {
            finishGuard("");
            return START_NOT_STICKY;
        }
        if (TEST.equals(intent.getAction())) {
            String id = intent.getStringExtra("target");
            if (active && id != null && ledger.selected().contains(id)) {
                permits.remove(id);
                urgent.remove(id);
            }
            return START_NOT_STICKY;
        }
        try {
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "应用守护", NotificationManager.IMPORTANCE_LOW));
            PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE);
            PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, Guard.class)
                    .setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
            startForeground(7, new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_star)
                    .setContentTitle("拾星正在守护").setContentText("提醒已选应用的打开与到时 · 点击查看")
                    .setOngoing(true).setContentIntent(open)
                    .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,
                            "停止守护", stop).build()).build());
            if (!listening) {
                IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
                f.addAction(Intent.ACTION_SCREEN_ON);
                f.addAction(Intent.ACTION_USER_PRESENT);
                if (Build.VERSION.SDK_INT >= 33) registerReceiver(screen, f, Context.RECEIVER_NOT_EXPORTED);
                else registerReceiver(screen, f);
                listening = true;
            }
        } catch (RuntimeException e) {
            finishGuard("无法启动守护服务，请在拾星前台重试");
            return START_NOT_STICKY;
        }
        if (!active) {
            lastPoll = System.currentTimeMillis();
            prompts = 0;
            active = true;
            issue = "";
        }
        poll();
        return START_NOT_STICKY;
    }

    // Re-read a small overlap so a late event does not leave a stale foreground app.
    private void readFront() {
        long now = System.currentTimeMillis();
        if (now < lastPoll) { lastPoll = now; front = ""; }
        long begin = Math.max(lastPoll - 2200, now - 120_000);
        UsageEvents events = usage.queryEvents(begin, now + 1);
        if (events == null) { front = ""; return; }
        UsageEvents.Event e = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            String id = e.getPackageName();
            if (id == null) continue;
            // These values are also ACTIVITY_RESUMED / PAUSED on Android 10+.
            if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) front = id;
            else if (e.getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND && id.equals(front)) front = "";
        }
        lastPoll = now;
    }

    private void poll() {
        handler.removeCallbacks(tick);
        if (!active) return;
        if (!getSystemService(PowerManager.class).isInteractive()) {
            gate.hide();
            return;
        }
        if (getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            gate.hide();
            handler.postDelayed(tick, 1000);
            return;
        }
        if (!useAllowed(this) || !Settings.canDrawOverlays(this)) {
            finishGuard("权限已关闭，请检查下面两项授权");
            return;
        }
        if (ledger.selected().isEmpty()) { finishGuard(""); return; }
        try { readFront(); }
        catch (RuntimeException e) {
            finishGuard("暂时无法读取应用切换，检查使用情况访问权限后重试");
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (!leaving.isEmpty()) {
            if (!front.isEmpty() && !front.equals(leaving)) {
                boolean star = ledger.leave(lastLabel);
                leaving = "";
                toast(star ? "已放下，拾到一颗星" : "已放下，星星每分钟最多奖励一次");
            } else if (now >= homeBy) {
                leaving = "";
                toast("请用系统手势返回桌面");
            }
        }
        LocalDate date = LocalDate.now();
        if (!day.equals(date)) {
            permits.clear();
            day = date;
        }
        boolean focus = ledger.remaining() > 0, rest = ledger.quiet();
        if (focus || rest) permits.clear();
        if (!front.isEmpty() && !safe.contains(front) && ledger.selected().contains(front)
                && leaving.isEmpty() && permits.getOrDefault(front, 0L) <= now
                && urgent.getOrDefault(front, 0L) <= now) {
            ledger.settle();
            Long normalEnd = permits.remove(front), urgentEnd = urgent.remove(front);
            boolean expired = normalEnd != null || urgentEnd != null;
            if (!gate.show(front, focus, rest, expired)) {
                finishGuard("拦截页显示失败，请检查悬浮窗权限后重试");
                return;
            }
        } else if (leaving.isEmpty() || !front.equals(leaving)) gate.hide();
        handler.postDelayed(tick, leaving.isEmpty() ? 420 : 150);
    }

    void leave(String id) {
        if (!front.equals(id) || !active) return;
        leaving = id;
        lastLabel = Apps.label(this, id);
        homeBy = SystemClock.elapsedRealtime() + 3000;
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) { toast("请用系统手势返回桌面"); }
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 160);
    }

    void allow(String id, int minutes, boolean emergency) {
        if (!front.equals(id) || !active || !leaving.isEmpty()) return;
        long now = SystemClock.elapsedRealtime();
        if (emergency) {
            urgent.put(id, now + Rules.MINUTE);
            ledger.emergency();
        } else if (minutes > 0 && minutes <= 60 && ledger.remaining() == 0 && !ledger.quiet()
                && ledger.quota(id, minutes) == minutes * Rules.MINUTE) {
            ledger.spend(id, minutes * Rules.MINUTE);
            permits.put(id, now + minutes * Rules.MINUTE);
        }
        poll();
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    void finishGuard(String reason) {
        issue = reason;
        active = false;
        gate.hide();
        handler.removeCallbacks(tick);
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override public void onDestroy() {
        active = false;
        gate.hide();
        handler.removeCallbacksAndMessages(null);
        if (listening) unregisterReceiver(screen);
        super.onDestroy();
    }
}
