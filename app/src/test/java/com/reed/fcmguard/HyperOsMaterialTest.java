package com.reed.fcmguard;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HyperOsMaterialTest {
    private static final int S = 31;

    @Test public void blursOnAndroid12WhenEverythingAllowsIt() {
        assertTrue(HyperOsMaterial.blurAllowed(S, "", true, false));
        assertTrue(HyperOsMaterial.blurAllowed(35, "true", true, false));
    }

    /** RenderEffect needs Android 12: older versions (down to minSdk 21) stay solid. */
    @Test public void solidBeforeAndroid12() {
        assertFalse(HyperOsMaterial.blurAllowed(30, "", true, false));
        assertFalse(HyperOsMaterial.blurAllowed(21, "", true, false));
    }

    /** The ROM's advanced-material tier says no ("false", any case). */
    @Test public void solidWhereTheRomDisablesAdvancedMaterial() {
        assertFalse(HyperOsMaterial.blurAllowed(S, "false", true, false));
        assertFalse(HyperOsMaterial.blurAllowed(S, "FALSE", true, false));
    }

    @Test public void solidWhenTheUserTurnsGlassOff() {
        assertFalse(HyperOsMaterial.blurAllowed(S, "", false, false));
    }

    /** Battery saver pauses the blur, like HyperOS's own system UI. */
    @Test public void pausedInBatterySaver() {
        assertFalse(HyperOsMaterial.blurAllowed(S, "", true, true));
    }
}
