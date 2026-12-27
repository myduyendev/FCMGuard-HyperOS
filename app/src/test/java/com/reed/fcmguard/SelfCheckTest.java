package com.reed.fcmguard;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.reed.fcmguard.AutostartStatusReader.Status;

import org.junit.Test;

public class SelfCheckTest {
    @Test public void whitelistedWithAutostartOnIsOk() {
        assertTrue(SelfCheck.isOk(true, Status.ENABLED));
    }

    @Test public void notWhitelistedNeedsAttention() {
        assertFalse(SelfCheck.isOk(false, Status.ENABLED));
    }

    @Test public void autostartOffOrPartialNeedsAttention() {
        assertFalse(SelfCheck.isOk(true, Status.DISABLED));
        assertFalse(SelfCheck.isOk(true, Status.PARTIAL));
    }

    /** A ROM that blocks the query must not turn the headline red forever. */
    @Test public void unreadableAutostartDoesNotBlockTheHeadline() {
        assertTrue(SelfCheck.isOk(true, Status.UNKNOWN));
    }
}
