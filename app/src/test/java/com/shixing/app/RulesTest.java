package com.shixing.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class RulesTest {
    @Test public void overnightAndDaytimeIntervals() {
        assertTrue(Rules.inQuietHours(1380, 1380, 420));
        assertTrue(Rules.inQuietHours(0, 1380, 420));
        assertFalse(Rules.inQuietHours(420, 1380, 420));
        assertFalse(Rules.inQuietHours(800, 1380, 420));
        assertTrue(Rules.inQuietHours(800, 720, 900));
        assertFalse(Rules.inQuietHours(900, 720, 900));
        assertFalse(Rules.inQuietHours(0, 0, 0));
    }
    @Test public void obeyBothBudgets() {
        assertEquals(120000L, Rules.available(5, 30, 28, 3, 2));
        assertEquals(0L, Rules.available(10, 30, 30, 0, 1));
        assertEquals(0L, Rules.available(5, 0, 20, 3, 3));
        assertEquals(900000L, Rules.available(15, 0, 100, 0, 12));
    }
    @Test public void limitRewards() {
        assertTrue(Rules.canReward(0, 1));
        assertFalse(Rules.canReward(1000, 60999));
        assertTrue(Rules.canReward(1000, 61000));
    }
    @Test public void focusUsesMonotonicClockAndFallsBackAfterReboot() {
        assertEquals(9000, Rules.remaining(10000, 1, 1, 200000, 1000, 990000));
        assertEquals(12000, Rules.remaining(10000, 1, 2, 200000, 1000, 188000));
        assertEquals(0, Rules.remaining(10000, 1, 1, 200000, 10001, 12000));
        assertEquals(0, Rules.remaining(10000, 1, 1, 0, 0, 0));
    }
}
