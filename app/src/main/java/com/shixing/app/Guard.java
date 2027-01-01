package com.shixing.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static com.shixing.app.Ui.*;

public final class Guard extends AccessibilityService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, Long> permits = new HashMap<>();
    private final Map<String, Long> urgent = new HashMap<>();
    private LocalDate day = LocalDate.now();
    private String current = "", shown = "";
    private WindowManager wm;
    private Ledger ledger;
    private Set<String> excluded;
    private View overlay;
    private boolean listening;
    private final Runnable refresh = this::check;
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                handler.removeCallbacks(refresh);
                hide();
            } else check();
        }
    };

    @Override protected void onServiceConnected() {
        ledger = new Ledger(this);
        wm = getSystemService(WindowManager.class);
        excluded = Apps.protectedPackages(this);
        if (!listening) {
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            registerReceiver(screen, filter);
            listening = true;
        }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (ledger == null || event.getPackageName() == null ||
                event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        String next = event.getPackageName().toString();
        // Ignore this service's own window events, but never cover its settings screen.
        if (next.equals(getPackageName()) && overlay != null &&
                !MainActivity.class.getName().contentEquals(
                        event.getClassName() == null ? "" : event.getClassName())) return;
        if (!next.equals(current)) hide();
        current = next;
        check();
    }

    private void check() {
        handler.removeCallbacks(refresh);
        if (ledger == null || current.isEmpty() || excluded.contains(current)
                || !ledger.selected().contains(current)
                || !getSystemService(PowerManager.class).isInteractive()
                || getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            hide();
            return;
        }
        LocalDate date = LocalDate.now();
        if (!date.equals(day)) {
            permits.clear();
            day = date;
        }
        ledger.settle();
        long now = SystemClock.elapsedRealtime();
        boolean focus = ledger.remaining() > 0;
        boolean rest = ledger.quiet();
        if (focus || rest) permits.clear();
        if (urgent.getOrDefault(current, 0L) > now || permits.getOrDefault(current, 0L) > now) {
            hide();
        } else {
            String reason = focus ? "专注还在继续" : rest ? "现在是休息时段"
                    : ledger.quota(15) == 0 ? "今天的额度已用完" : "此刻，需要打开它吗？";
            String state = current + reason + ledger.rewardReady() + ledger.quota(15);
            if (!state.equals(shown)) show(current, reason, !focus && !rest, state);
        }
        // Poll only while a selected application is in front.
        handler.postDelayed(refresh, 1000);
    }

    private void show(String id, String reason, boolean mayAllow, String state) {
        hide();
        String title = Apps.label(this, id);
        ScrollView scroller = new ScrollView(this);
        scroller.setFillViewport(true);
        scroller.setBackgroundColor(0xff0d1932);
        LinearLayout card = column(this);
        card.setGravity(Gravity.CENTER);
        int side = dp(this, 28);
        card.setPadding(side, dp(this, 54), side, dp(this, 42));
        scroller.addView(card, new ScrollView.LayoutParams(-1, -2));
        append(card, label(this, "✦", 46, GOLD, false), 0);
        append(card, label(this, "拾星   /   " + title, 16, MINT, true), 12);
        append(card, label(this, reason, 24, PAPER, true), 18);
        append(card, label(this, "今天已放下 " + ledger.today("quit") + " 次", 15, SOFT, false), 12);
        append(card, action(this, ledger.rewardReady() ? "返回桌面，点亮一颗星" : "返回桌面", true, () -> {
            if (!current.equals(id)) return;
            if (performGlobalAction(GLOBAL_ACTION_HOME)) {
                boolean star = ledger.leave(title);
                reset();
                Toast.makeText(this, star ? "拾到一颗星" : "已放下，星星奖励每分钟一次",
                        Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "请使用系统手势返回桌面", Toast.LENGTH_SHORT).show();
            }
        }), 32);
        if (mayAllow) {
            long previous = 0;
            for (int minutes : new int[]{5, 10, 15}) {
                long amount = ledger.quota(minutes);
                if (amount == 0 || previous == amount) continue;
                previous = amount;
                append(card, action(this, "使用 " + (amount / Rules.MINUTE) + " 分钟", false,
                        () -> allow(id, minutes)), 10);
            }
        }
        append(card, action(this, "紧急使用 1 分钟", false, () -> {
            if (!current.equals(id)) return;
            urgent.put(id, SystemClock.elapsedRealtime() + Rules.MINUTE);
            ledger.emergency();
            hide();
            check();
        }), 18);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                -1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.OPAQUE);
        params.gravity = Gravity.CENTER;
        params.setTitle("拾星应用守护");
        try {
            wm.addView(scroller, params);
            overlay = scroller;
            shown = state;
        } catch (WindowManager.BadTokenException | SecurityException ex) {
            reset();
        }
    }

    private void allow(String id, int minutes) {
        long duration = ledger.quota(minutes);
        if (current.equals(id) && ledger.remaining() == 0 && !ledger.quiet() && duration > 0) {
            ledger.spend(duration);
            permits.put(id, SystemClock.elapsedRealtime() + duration);
            hide();
        }
        check();
    }

    private void hide() {
        shown = "";
        if (overlay == null) return;
        View previous = overlay;
        overlay = null;
        try {
            wm.removeViewImmediate(previous);
        } catch (IllegalArgumentException ignored) {
            // The system can detach the window first when switching users.
        }
    }

    private void reset() {
        handler.removeCallbacks(refresh);
        current = "";
        hide();
    }

    @Override public void onInterrupt() { reset(); }

    @Override public void onDestroy() {
        reset();
        if (listening) unregisterReceiver(screen);
        super.onDestroy();
    }
}
