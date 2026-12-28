package com.reed.fcmguard;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

public class ProcessEvidenceTest {
    @Test public void firstCreationInAFreshProcessIsNew() {
        assertArrayEquals(new String[] {"pid", "4321", "process", "new", "process_age_ms", "180"},
                ProcessEvidence.serviceCreated(4321, 1000L, 1180L, false));
    }

    @Test public void laterCreationInTheSameProcessIsSame() {
        assertArrayEquals(new String[] {"pid", "4321", "process", "same", "process_age_ms", "3600000"},
                ProcessEvidence.serviceCreated(4321, 1000L, 3601000L, true));
    }

    /** Process.getStartElapsedRealtime() exists from API 24; older releases pass -1. */
    @Test public void unknownStartGivesUnknownAge() {
        assertArrayEquals(new String[] {"pid", "77", "process", "new", "process_age_ms", "unknown"},
                ProcessEvidence.serviceCreated(77, -1L, 5000L, false));
    }
}
