package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.reed.fcmguard.ServiceStart.Mode;

import org.junit.Test;

public class ServiceStartTest {
    @Test public void protectionOffStartsNothing() {
        assertEquals(Mode.NONE, ServiceStart.mode(false, true));
        assertEquals(Mode.NONE, ServiceStart.mode(false, false));
    }

    /** The guard may have been killed by HyperOS; opening the page must bring it back. */
    @Test public void quietModeStillRestartsTheGuard() {
        assertEquals(Mode.BACKGROUND, ServiceStart.mode(true, false));
    }

    /** Even when the channel is blocked or not created yet, the guard must run. */
    @Test public void persistentModeStartsInTheForeground() {
        assertEquals(Mode.FOREGROUND, ServiceStart.mode(true, true));
    }

    /** startForegroundService() exists from Android 8 (API 26); before that a plain start. */
    @Test public void onlyForegroundModeOnOreoAndLaterUsesAForegroundStart() {
        assertTrue(ServiceStart.usesForegroundStart(Mode.FOREGROUND, 26));
        assertTrue(ServiceStart.usesForegroundStart(Mode.FOREGROUND, 36));
        assertFalse(ServiceStart.usesForegroundStart(Mode.FOREGROUND, 25));
        assertFalse(ServiceStart.usesForegroundStart(Mode.BACKGROUND, 36));
    }
}
