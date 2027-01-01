package com.shixing.app;

final class Rules {
    static final long MINUTE = 60_000L;

    static boolean inQuietHours(int minute, int start, int end) {
        if (start == end) return false;
        if (start < end) return minute >= start && minute < end;
        return minute >= start || minute < end;
    }

    static long available(int requested, int dailyLimit, int allocated, int dailyOpens, int opens) {
        if (dailyOpens > 0 && opens >= dailyOpens) return 0;
        int left = dailyLimit <= 0 ? requested : Math.max(0, dailyLimit - allocated);
        return Math.max(0, Math.min(requested, left)) * MINUTE;
    }

    static boolean canReward(long last, long now) {
        return last == 0 || now - last >= MINUTE || now < last;
    }

    static long remaining(long dueElapsed, int boot, int currentBoot,
                          long dueWall, long elapsed, long wall) {
        if (dueWall <= 0) return 0;
        long delta = boot >= 0 && boot == currentBoot ? dueElapsed - elapsed : dueWall - wall;
        return Math.max(0, delta);
    }

    private Rules() {}
}
