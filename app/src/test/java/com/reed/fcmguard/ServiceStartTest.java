package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;

import com.reed.fcmguard.ServiceStart.Mode;

import org.junit.Test;

public class ServiceStartTest {
    @Test public void protectionOffStartsNothing() {
        assertEquals(Mode.NONE, ServiceStart.onPageResume(false, true));
        assertEquals(Mode.NONE, ServiceStart.onPageResume(false, false));
    }

    /** The guard may have been killed by HyperOS; opening the page must bring it back. */
    @Test public void quietModeStillRestartsTheGuard() {
        assertEquals(Mode.BACKGROUND, ServiceStart.onPageResume(true, false));
    }

    /** Even when the channel is blocked or not created yet, the guard must run. */
    @Test public void persistentModeStartsInTheForeground() {
        assertEquals(Mode.FOREGROUND, ServiceStart.onPageResume(true, true));
    }
}
