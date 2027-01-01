package com.shixing.app;

import android.graphics.PixelFormat;
import android.view.*;
import android.widget.*;

import static com.shixing.app.Ui.*;

final class Gate {
    private final Guard c;
    private final Ledger ledger;
    private final WindowManager wm;
    private FrameLayout root;
    private ScrollView scroll;
    private String id = "", title;
    private boolean focus, rest, expired, ready, requesting, custom;
    private int limit, minutes;

    Gate(Guard c, Ledger ledger) {
        this.c = c;
        this.ledger = ledger;
        wm = c.getSystemService(WindowManager.class);
    }

    boolean show(String app, boolean focus, boolean rest, boolean expired) {
        int left = (int)(ledger.quota(app, 60) / Rules.MINUTE);
        boolean fresh = !id.equals(app) || root == null;
        boolean changed = this.focus != focus || this.rest != rest || limit != left;
        if (!fresh && !changed && ready == ledger.rewardReady()) return true;
        if (fresh) {
            hide();
            id = app;
            title = Apps.label(c, app);
            this.expired = expired;
        }
        this.focus = focus;
        this.rest = rest;
        ready = ledger.rewardReady();
        limit = left;
        if (fresh || changed) {
            requesting = custom = false;
            minutes = Math.min(2, limit);
        }
        if (fresh) {
            root = new FrameLayout(c);
            Sky sky = new Sky(c);
            sky.setStars(ledger.stars(), Math.min(11, ledger.stars() / 6));
            root.addView(sky, new FrameLayout.LayoutParams(-1,-1));
            scroll = new ScrollView(c);
            scroll.setFillViewport(true);
            scroll.setBackgroundColor(0x88070e21);
            root.addView(scroll, new FrameLayout.LayoutParams(-1,-1));
        }
        draw();
        if (!fresh) return true;
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, 0, PixelFormat.OPAQUE);
        p.setTitle("拾星应用守护");
        try {
            wm.addView(root, p);
            Guard.prompts++;
            return true;
        } catch (RuntimeException e) {
            hide();
            return false;
        }
    }

    private void draw() {
        scroll.removeAllViews();
        LinearLayout box = column(c);
        box.setGravity(Gravity.CENTER);
        int side = dp(c, 24);
        box.setPadding(side, dp(c, 36), side, dp(c, 28));
        scroll.addView(box, new ScrollView.LayoutParams(-1, -2));
        append(box, label(c, "✦", 42, GOLD, false), 0);
        TextView app = label(c, "拾星   ·   " + title, 16, MINT, true);
        app.setMaxLines(2);
        append(box, app, 10);
        boolean normal = !focus && !rest && limit > 0;
        String reason = focus ? "专注还在继续" : rest ? "现在是休息时段"
                : limit == 0 ? "今日额度已用完" : requesting ? "这次需要多久？"
                : expired ? "这次的时间到了" : "是习惯，还是需要？";
        append(box, label(c, reason, 25, PAPER, true), 14);
        int cap = ledger.value("cap");
        String detail = focus ? "完成专注后再来吧" : rest
                ? clock(ledger.start()) + " — " + clock(ledger.end()) + "   ·   定时限制"
                : "今天已打开 " + ledger.today("open." + id) + (cap == 0 ? "" : " / " + cap)
                + " 次    ·    已放下 " + ledger.today("quit") + " 次";
        append(box, label(c, detail, 14, PAPER, false), 12);
        if (normal && requesting) durations(box);
        append(box, action(c, ready ? "退出应用，点亮一颗星" : "退出应用", true,
                () -> c.leave(id)), 28);
        if (normal) {
            if (!requesting) {
                append(box, action(c, "申请使用", false, () -> { requesting = true; draw(); }), 10);
            } else {
                append(box, action(c, "解锁 " + minutes + " 分钟", false,
                        () -> c.allow(id, minutes, false)), 10);
                append(box, label(c, "从解锁开始计时，到时会再次提醒", 13, SOFT, false), 10);
            }
        }
        TextView sos = action(c, "紧急使用 1 分钟", false, () -> c.allow(id, 1, true));
        sos.setBackground(null);
        sos.setTextSize(14);
        sos.setTextColor(SOFT);
        append(box, sos, 8);
    }

    private void durations(LinearLayout box) {
        LinearLayout times = new LinearLayout(c);
        for (int n : new int[]{2, 5, 10, 0}) {
            if (n > limit) continue;
            TextView choice = action(c, n == 0 ? "自定义" : n + " 分", n == 0 ? custom : !custom && n == minutes,
                    () -> { custom = n == 0; minutes = custom ? 1 : n; draw(); });
            choice.setTextSize(14);
            choice.setPadding(0, dp(c, 8), 0, dp(c, 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(dp(c, 2), 0, dp(c, 2), 0);
            times.addView(choice, lp);
        }
        append(box, times, 20);
        if (custom || limit < 2) {
            LinearLayout step = new LinearLayout(c);
            step.setGravity(Gravity.CENTER);
            step.addView(action(c, "−", false, () -> { minutes = Math.max(1, minutes-1); draw(); }),
                    new LinearLayout.LayoutParams(dp(c, 60), -2));
            step.addView(label(c, minutes + " 分钟", 18, PAPER, true), new LinearLayout.LayoutParams(0,-2,1));
            step.addView(action(c, "+", false, () -> { minutes = Math.min(limit, minutes+1); draw(); }),
                    new LinearLayout.LayoutParams(dp(c, 60), -2));
            append(box, step, 10);
        }
    }

    void hide() {
        if (root == null) return;
        try { wm.removeViewImmediate(root); }
        catch (IllegalArgumentException ignored) { /* Android already detached it. */ }
        root = null;
        scroll = null;
        id = "";
    }
}
