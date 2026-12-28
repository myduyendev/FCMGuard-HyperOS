package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BeadColorsTest {
    /** WCAG 2.x: black on white is 21:1, a colour on itself 1:1, order does not matter. */
    @Test public void contrastFollowsWcag() {
        assertEquals(21.0, BeadColors.contrast(0xFF000000, 0xFFFFFFFF), 0.01);
        assertEquals(21.0, BeadColors.contrast(0xFFFFFFFF, 0xFF000000), 0.01);
        assertEquals(1.0, BeadColors.contrast(0xFF336699, 0xFF336699), 0.001);
        // #767676 is the classic "just passes 4.5:1 on white" grey.
        assertEquals(4.54, BeadColors.contrast(0xFF767676, 0xFFFFFFFF), 0.01);
    }

    /** Alpha replaces (not multiplies) the colour's own alpha and is clamped to 0..1. */
    @Test public void withAlphaReplacesAlpha() {
        assertEquals(0x80336699, BeadColors.withAlpha(0xFF336699, 0.5f));
        assertEquals(0x00336699, BeadColors.withAlpha(0x40336699, -1f));
        assertEquals(0xFF336699, BeadColors.withAlpha(0x10336699, 2f));
    }

    /** Linear blend per channel, alpha included: 0 is the first colour, 1 the second. */
    @Test public void mixBlendsEveryChannel() {
        assertEquals(0xFF404040, BeadColors.mix(0xFF000000, 0xFFFFFFFF, 0.25f));
        assertEquals(0x80FF0000, BeadColors.mix(0x00FF0000, 0xFFFF0000, 0.5f));
        assertEquals(0xFF123456, BeadColors.mix(0xFF123456, 0xFFFFFFFF, 0f));
    }

    /** A dark accent already carries a white label: it is returned untouched. */
    @Test public void readableAccentIsKept() {
        assertEquals(0xFF1A56DB, BeadColors.readableUnderWhite(0xFF1A56DB, 4.5));
    }

    /** Dark palettes use light accents (pink #FF8FB1): darkened just enough for 4.5:1. */
    @Test public void lightAccentIsDarkenedJustEnough() {
        int fixed = BeadColors.readableUnderWhite(0xFFFF8FB1, 4.5);
        double ratio = BeadColors.contrast(fixed, 0xFFFFFFFF);
        assertEquals(true, ratio >= 4.5);
        assertEquals(true, ratio < 5.0);
        // Still the same hue family: red stays the strongest channel, blue above green.
        int r = (fixed >> 16) & 0xFF, g = (fixed >> 8) & 0xFF, b = fixed & 0xFF;
        assertEquals(true, r > b && b > g);
        assertEquals(0xFF, fixed >>> 24);
    }
}
