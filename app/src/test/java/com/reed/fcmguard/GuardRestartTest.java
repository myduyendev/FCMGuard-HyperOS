package com.reed.fcmguard;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GuardRestartTest {
    @Test public void schedulesOnlyWhileProtectionIsOn() {
        assertTrue(GuardRestart.shouldSchedule(true));
        assertFalse(GuardRestart.shouldSchedule(false));
    }

    /** "A few seconds out": soon enough to matter, late enough to outlive the kill. */
    @Test public void delayIsAFewSeconds() {
        assertTrue(GuardRestart.DELAY_MS >= 2000L);
        assertTrue(GuardRestart.DELAY_MS <= 10000L);
    }

    @Test public void logDetailsNameTheTriggerAndDelay() {
        assertArrayEquals(new String[] {"from", "task_removed", "delay_ms", "5000"},
                GuardRestart.details("task_removed", 5000L));
        assertArrayEquals(new String[] {"from", "destroyed", "delay_ms", "3000"},
                GuardRestart.details("destroyed", 3000L));
    }

    @Test public void startIntentKindTellsAlarmRestartsApart() {
        assertEquals("null_sticky_restart", GuardRestart.startKind(false, false));
        assertEquals("restart_alarm", GuardRestart.startKind(true, true));
        assertEquals("explicit", GuardRestart.startKind(true, false));
    }
}
