package com.shixing.app;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.shixing.app.Ui.*;

public final class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Ledger ledger;
    private Sky sky;
    private LinearLayout body, nav;
    private ScrollView scroll;
    private int page, sign, range = 7, duration = 25;
    private TextView counter;
    private boolean running;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running || page != 0 || counter == null) return;
            long seconds = (ledger.remaining() + 999) / 1000;
            if (seconds == 0) {
                if (ledger.settle()) toast("专注完成，拾到一颗星");
                sign = currentSign();
                render();
                return;
            }
            counter.setText(String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60));
            handler.postDelayed(this, 500);
        }
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ledger = new Ledger(this);
        sign = currentSign();
        if (saved != null) {
            page = saved.getInt("page", 0);
            sign = saved.getInt("sign", sign);
            duration = saved.getInt("duration", duration);
            range = saved.getInt("range", range);
        }
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xff080e22);
        sky = new Sky(this);
        root.addView(sky, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout shell = column(this);
        root.addView(shell, new FrameLayout.LayoutParams(-1, -1));
        if (Build.VERSION.SDK_INT >= 30) {
            shell.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        body = column(this);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(px(22), px(14), px(22), px(12));
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        nav = new LinearLayout(this);
        nav.setBackgroundColor(0xee080e22);
        nav.setPadding(px(12), px(5), px(12), px(9));
        shell.addView(nav, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        running = true;
        int before = ledger.stars();
        if (ledger.settle()) toast("专注完成，拾到一颗星");
        if (ledger.stars() != before || page == 0) sign = currentSign();
        render();
    }

    @Override protected void onPause() {
        running = false;
        handler.removeCallbacks(tick);
        sky.animateSky(false);
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("page", page);
        state.putInt("sign", sign);
        state.putInt("duration", duration);
        state.putInt("range", range);
    }

    private int currentSign() { return Math.min(11, ledger.stars() / 6); }
    private int px(float value) { return dp(this, value); }
    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

    private void render() {
        handler.removeCallbacks(tick);
        counter = null;
        body.removeAllViews();
        nav.removeAllViews();
        scroll.scrollTo(0, 0);
        sky.setStars(ledger.stars(), sign);
        sky.animateSky(running && page == 0);
        scroll.setBackgroundColor(page == 0 ? 0x00000000 : 0xea080e22);
        String[] tabs = {"星空", "记录", "守护"};
        for (int i=0; i<tabs.length; i++) {
            final int target = i;
            TextView tab = label(this, tabs[i], 15, page == i ? MINT : SOFT, page == i);
            tab.setMinHeight(px(48));
            tab.setFocusable(true);
            tab.setSelected(page == i);
            if (page == i) tab.setBackground(shape(this,0x1920bfb2,16,0));
            tab.setOnClickListener(v -> { page = target; render(); });
            nav.addView(tab, new LinearLayout.LayoutParams(0, -2, 1));
        }
        if (page == 0) home();
        else if (page == 1) history();
        else settings();
    }

    private void title(String text) {
        TextView t = label(this, text, 27, PAPER, true);
        t.setGravity(Gravity.START);
        append(body, t, 8);
    }

    private void note(String text) {
        TextView t = label(this, text, 14, SOFT, false);
        t.setGravity(Gravity.START);
        append(body, t, 12);
    }

    private void line(String text, Runnable tap) {
        TextView t = action(this, text, false, tap);
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        t.setPadding(px(17), px(13), px(17), px(13));
        append(body, t, 10);
    }

    private void home() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = label(this, "拾星", 26, PAPER, true);
        brand.setGravity(Gravity.START);
        row.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView total = label(this, "✦  " + ledger.stars() + "  颗星", 16, GOLD, true);
        row.addView(total);
        append(body, row, 2);
        View gap = new View(this);
        gap.setMinimumHeight(px(162));
        body.addView(gap, new LinearLayout.LayoutParams(-1, -2, 1));
        int lit = Math.max(0, Math.min(6, ledger.stars() - sign * 6));
        LinearLayout row2 = new LinearLayout(this);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        for (int i=-1; i<=1; i++) {
            final int offset = i;
            String title = i == -1 ? "‹" : i == 1 ? "›" : Sky.NAMES[sign] + "    " + lit + " / 6";
            TextView x = action(this, title, false, () -> {
                if (offset == 0) {
                    new AlertDialog.Builder(this).setTitle("选择星座")
                        .setItems(Sky.NAMES, (d, which) -> {sign = which; render();}).show();
                } else {
                    sign = (sign + offset + 12) % 12;
                    render();
                }
            });
            if (i != 0) {
                x.setTextSize(23);
                x.setContentDescription(i < 0 ? "上一个星座" : "下一个星座");
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(i == 0 ? 0 : px(48), -2,
                    i == 0 ? 1 : 0);
            if (i == 0) lp.setMargins(px(8),0,px(8),0);
            row2.addView(x, lp);
        }
        append(body, row2, 4);
        boolean focused = ledger.remaining() > 0;
        if (focused) {
            counter = label(this, "00:00", 43, PAPER, true);
            append(body, counter, 12);
            append(body, label(this, "专注中   ·   " + ledger.value("focusMin") + " 分钟", 14, SOFT, false), 3);
            append(body, action(this, "提前结束", false, this::endFocus), 16);
            handler.post(tick);
        } else {
            TextView status = label(this, ledger.stars() == 0 ? "完成专注或主动离开应用，点亮第一颗星"
                    : "今日专注  " + ledger.today("focus") + " 分钟     ·     放下  "
                    + ledger.today("quit") + " 次", 14, PAPER, false);
            status.setShadowLayer(px(3), 0, 1, 0xff0c142a);
            append(body, status, 18);
            LinearLayout times = new LinearLayout(this);
            for (int n : new int[]{5, 15, 25, 45}) {
                TextView choice = label(this, n + " 分", 15, duration == n ? MINT : SOFT, true);
                choice.setMinHeight(px(48));
                choice.setSelected(duration == n);
                choice.setFocusable(true);
                if (duration == n) choice.setBackground(shape(this,0x182bf3cc,16,0x6685dfd1));
                choice.setOnClickListener(v -> {duration = n; render();});
                times.addView(choice,new LinearLayout.LayoutParams(0,-2,1));
            }
            append(body, times, 15);
            append(body, action(this, "开始专注", true, () -> {ledger.startFocus(duration); render();}), 14);
        }
        append(body, label(this, serviceEnabled() && !ledger.selected().isEmpty()
                ? "正在守护 " + ledger.selected().size() + " 个应用" : "仅计时   ·   可在「守护」开启应用提醒",
                13, SOFT, false), 13);
    }

    private void endFocus() {
        new AlertDialog.Builder(this).setTitle("提前结束这次专注？")
                .setMessage("未完成的专注不计入时长，也不会获得星星。")
                .setNegativeButton("继续专注", null)
                .setPositiveButton("结束", (d,w) -> {
                    if (!ledger.settle()) ledger.cancel();
                    render();
                }).show();
    }

    private boolean serviceEnabled() {
        AccessibilityManager a = getSystemService(AccessibilityManager.class);
        if (a == null) return false;
        for (AccessibilityServiceInfo info : a.getEnabledAccessibilityServiceList(
                AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            ResolveInfo r = info.getResolveInfo();
            if (r != null && r.serviceInfo != null && getPackageName().equals(r.serviceInfo.packageName)
                    && Guard.class.getName().equals(r.serviceInfo.name)) return true;
        }
        return false;
    }

    private void settings() {
        title("应用守护");
        note("选择想少刷的应用。请保留支付、通信、出行等必要应用的正常使用。");
        line("选择应用      " + ledger.selected().size() + " 个已选", this::chooseApps);
        line("无障碍服务      " + (serviceEnabled() ? "已开启" : "未开启"), this::explainService);
        note("全部受限应用共享每日额度。按申请时长扣减，提前退出不返还。每天零点重置。");
        int budget = ledger.value("budget"), cap = ledger.value("cap");
        line("每日时长      " + (budget == 0 ? "不限" : budget + " 分钟"), () ->
            chooseNumber("每日时长", "budget", new int[]{0,15,30,45,60,90,120}, " 分钟"));
        line("每日放行      " + (cap == 0 ? "不限" : cap + " 次"), () ->
            chooseNumber("每日放行次数", "cap", new int[]{0,1,3,5,8,10,15}, " 次"));
        boolean quiet = ledger.p.getBoolean("quiet", false);
        line("定时限制      " + (quiet ? "已开启" : "已关闭"), () -> {
            ledger.p.edit().putBoolean("quiet", !quiet).apply();
            render();
        });
        if (quiet) {
            line("开始时间      " + clock(ledger.start()), () -> chooseTime(true));
            line("结束时间      " + clock(ledger.end()), () -> chooseTime(false));
        }
        note("专注中、受限时段或没有剩余额度时，仍可紧急使用 1 分钟。要停止提醒，可在系统无障碍设置中关闭拾星。");
    }

    private void explainService() {
        new AlertDialog.Builder(this).setTitle("启用或关闭应用守护")
                .setMessage("拾星使用无障碍服务接收窗口切换时的应用包名，检查是否需要提醒。选择离开时会返回桌面。\n\n星星来源和统计只保存在此设备。拾星不读取屏幕内容，不联网。\n\n请在系统设置中找到「拾星应用守护」并手动切换。")
                .setNegativeButton("取消", null)
                .setPositiveButton("打开系统设置", (d, w) -> {
                    try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
                    catch (android.content.ActivityNotFoundException e) { toast("请在系统设置中搜索无障碍"); }
                }).show();
    }

    private void chooseApps() {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Set<String> excluded = Apps.protectedPackages(this);
        List<ResolveInfo> list = new ArrayList<>(getPackageManager().queryIntentActivities(intent, 0));
        list.sort(new ResolveInfo.DisplayNameComparator(getPackageManager()));
        Map<String,String> apps = new LinkedHashMap<>();
        for (ResolveInfo a : list) {
            String id = a.activityInfo.packageName;
            if (!excluded.contains(id)) apps.putIfAbsent(id, a.loadLabel(getPackageManager()).toString());
        }
        List<String> ids = new ArrayList<>(apps.keySet());
        Set<String> enabled = new HashSet<>(ledger.selected());
        enabled.retainAll(ids);
        boolean[] checks = new boolean[ids.size()];
        for (int i=0;i<ids.size();i++) checks[i]=enabled.contains(ids.get(i));
        new AlertDialog.Builder(this).setTitle("选择需要提醒的应用")
                .setMultiChoiceItems(apps.values().toArray(new String[0]), checks, (d,w,on) -> {
                    if (on) enabled.add(ids.get(w)); else enabled.remove(ids.get(w));
                }).setPositiveButton("保存", (d,w) -> {
                    ledger.p.edit().putStringSet("blocked", new HashSet<>(enabled)).apply();
                    render();
                }).setNegativeButton("取消",null).show();
    }

    private void chooseNumber(String title,String key,int[] options,String suffix) {
        String[] labels = new String[options.length];
        int selected=0;
        for (int i=0;i<options.length;i++) {
            labels[i] = options[i] == 0 ? "不限" : options[i] + suffix;
            if(ledger.value(key)==options[i]) selected=i;
        }
        new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(labels,selected,(d,w) -> {
            ledger.p.edit().putInt(key, options[w]).apply();
            d.dismiss();
            render();
        }).setNegativeButton("取消", null).show();
    }

    private void chooseTime(boolean start) {
        int n = start ? ledger.start() : ledger.end();
        new TimePickerDialog(this, (view,h,m) -> {
            if (h*60+m == (start ? ledger.end() : ledger.start())) {
                toast("开始和结束时间需要不同");
                return;
            }
            ledger.p.edit().putInt(start ? "start" : "end", h*60+m).apply();
            render();
        }, n/60, n%60, true).show();
    }

    private void history() {
        title("拾星记录");
        LinearLayout ranges = new LinearLayout(this);
        for (int n : new int[]{1,7,30}) {
            TextView option = action(this, n==1 ? "今天" : "近 "+n+" 天", n == range,
                    () -> {range=n; render();});
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,-2,1);
            lp.setMargins(px(2),0,px(2),0);
            ranges.addView(option,lp);
        }
        append(body, ranges, 20);
        LocalDate today = LocalDate.now();
        String[] keys = {"focus","quit","stars","opens","minutes","emergency"};
        String[] labels = {"完成专注","主动放下","收获星星","申请使用","申请时长","紧急使用"};
        String[] units = {"分钟","次","颗","次","分钟","次"};
        LinearLayout panel = column(this);
        panel.setPadding(px(18),px(8),px(18),px(14));
        panel.setBackground(shape(this,GLASS,20,0x244288ac));
        for (int j=0;j<keys.length;j++) {
            int sum=0;
            for (int i=0;i<range;i++) sum += ledger.day(today.minusDays(i), keys[j]);
            LinearLayout item = new LinearLayout(this);
            TextView key = label(this, labels[j], 15, SOFT, false);
            key.setGravity(Gravity.START);
            item.addView(key, new LinearLayout.LayoutParams(0,-2,1));
            item.addView(label(this,sum + " " + units[j],16,j==2 ? GOLD : PAPER,true));
            append(panel,item,14);
        }
        append(body,panel,18);
        note("申请时长记录获准的时间，不代表实际亮屏时长。");
        title("星星档案");
        int n = ledger.stars();
        if(n==0) note("每次完成专注或主动放下应用，都会在这里留下记录。");
        else {
            int end = Math.min(n, 100);
            for(int i=n;i>n-end;i--) {
                String msg = ledger.p.getString("star_" + i, "早期收集");
                note("✦  " + msg);
            }
            if (n > end) note("显示最近 100 颗星，共 " + n + " 颗。");
        }
    }
}
