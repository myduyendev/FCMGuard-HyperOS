package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;

import com.reed.fcmguard.AutostartStatusReader.Status;

import org.junit.Test;

public class HeadlineTest {
    @Test public void everythingInPlaceIsProtected() {
        assertEquals(Headline.PROTECTED, Headline.of(true, true, true, true, Status.ENABLED));
    }

    @Test public void protectionSwitchedOffIsReady() {
        assertEquals(Headline.READY, Headline.of(false, true, true, true, Status.ENABLED));
    }

    @Test public void missingPermissionItemOrWhitelistNeedsAttention() {
        assertEquals(Headline.ATTENTION, Headline.of(true, false, true, true, Status.ENABLED));
        assertEquals(Headline.ATTENTION, Headline.of(true, true, false, true, Status.ENABLED));
        assertEquals(Headline.ATTENTION, Headline.of(true, true, true, false, Status.ENABLED));
    }

    @Test public void autostartOffOrPartialNeedsAttention() {
        assertEquals(Headline.ATTENTION, Headline.of(true, true, true, true, Status.DISABLED));
        assertEquals(Headline.ATTENTION, Headline.of(true, true, true, true, Status.PARTIAL));
    }

    /** Decision 2026-12-27: an unreadable Autostart keeps the headline Protected. */
    @Test public void unreadableAutostartStaysProtected() {
        assertEquals(Headline.PROTECTED, Headline.of(true, true, true, true, Status.UNKNOWN));
    }
}
