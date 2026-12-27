package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GuardRunStateTest {
    @Test public void notRunningUntilStarted() {
        GuardRunState state = new GuardRunState();
        assertFalse(state.isRunning());
        assertNull(state.runningSince());
    }

    /** MainActivity restarts the service on every resume; the first start time is kept. */
    @Test public void repeatedStartsKeepTheFirstStartTime() {
        GuardRunState state = new GuardRunState();
        state.started(1000L);
        state.started(5000L);
        assertTrue(state.isRunning());
        assertEquals(Long.valueOf(1000L), state.runningSince());
    }

    @Test public void stopClearsAndANewStartBeginsAgain() {
        GuardRunState state = new GuardRunState();
        state.started(1000L);
        state.stopped();
        assertFalse(state.isRunning());
        assertNull(state.runningSince());
        state.started(9000L);
        assertEquals(Long.valueOf(9000L), state.runningSince());
    }
}
