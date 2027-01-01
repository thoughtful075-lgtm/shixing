package com.shixing.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Set;

final class Ledger {
    final SharedPreferences p;
    final int boot;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    Ledger(Context c) {
        p = c.getSharedPreferences("stars", Context.MODE_PRIVATE);
        boot = Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
    }

    Set<String> selected() {
        return p.getStringSet("blocked", Collections.emptySet());
    }

    int stars() { return p.getInt("count", 0); }
    int value(String key) { return p.getInt(key, 0); }
    int today(String key) { return day(LocalDate.now(), key); }
    int day(LocalDate date, String key) { return value(date + "_" + key); }

    private SharedPreferences.Editor add(SharedPreferences.Editor editor, String key, int amount) {
        String field = LocalDate.now() + "_" + key;
        return editor.putInt(field, value(field) + amount);
    }

    boolean rewardReady() {
        return Rules.canReward(p.getLong("lastReward", 0), System.currentTimeMillis());
    }

    private void giveStar(SharedPreferences.Editor edit, String source) {
        int number = stars() + 1;
        String title = LocalDate.now() + "  " + TIME.format(LocalTime.now()) + "   ·   " + source;
        edit.putInt("count", number).putString("star_" + number, title);
        add(edit, "stars", 1);
    }

    boolean leave(String appLabel) {
        SharedPreferences.Editor edit = add(p.edit(), "quit", 1);
        boolean grant = rewardReady();
        if (grant) {
            giveStar(edit, "放下 " + appLabel);
            edit.putLong("lastReward", System.currentTimeMillis());
        }
        edit.apply();
        return grant;
    }

    void startFocus(int minutes) {
        long duration = minutes * Rules.MINUTE;
        p.edit().putInt("focusMin", minutes).putInt("boot", boot)
                .putLong("dueElapsed", SystemClock.elapsedRealtime() + duration)
                .putLong("dueWall", System.currentTimeMillis() + duration).apply();
    }

    long remaining() {
        return Rules.remaining(p.getLong("dueElapsed", 0), p.getInt("boot", -1), boot,
                p.getLong("dueWall", 0), SystemClock.elapsedRealtime(), System.currentTimeMillis());
    }

    private SharedPreferences.Editor clearTimer() {
        return p.edit().remove("dueElapsed").remove("dueWall").remove("boot").remove("focusMin");
    }

    void cancel() { clearTimer().apply(); }

    // Both entry points run on the main thread in the same process.
    boolean settle() {
        if (!p.contains("dueWall") || remaining() > 0) return false;
        int minutes = value("focusMin");
        SharedPreferences.Editor edit = clearTimer();
        add(edit, "focus", minutes);
        giveStar(edit, "专注 " + minutes + " 分钟");
        edit.apply();
        return true;
    }

    int start() { return p.getInt("start", 23 * 60 + 30); }
    int end() { return p.getInt("end", 7 * 60); }
    boolean quiet() {
        return p.getBoolean("quiet", false)
                && Rules.inQuietHours(LocalTime.now().toSecondOfDay() / 60, start(), end());
    }

    long quota(String id, int minutes) {
        return Rules.available(minutes, value("budget"), today("minutes"), value("cap"), today("open." + id));
    }

    void spend(String id, long ms) {
        SharedPreferences.Editor edit = add(p.edit(), "minutes", (int)(ms / Rules.MINUTE));
        add(edit, "open." + id, 1);
        add(edit, "opens", 1).apply();
    }

    void emergency() { add(p.edit(), "emergency", 1).apply(); }
}
