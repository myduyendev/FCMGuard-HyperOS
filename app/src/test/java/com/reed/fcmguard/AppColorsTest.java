package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class AppColorsTest {
    @Test public void opaqueTintHidesTheBase() {
        assertEquals(0xFF336699, AppColors.over(0xFF336699, 0xFFFFFFFF));
    }

    @Test public void transparentTintLeavesTheBase() {
        assertEquals(0xFF102030, AppColors.over(0x00FF0000, 0xFF102030));
    }

    /** Alpha 0x80 = 128/255; red 255 over 0 -> 128, white over black per channel. */
    @Test public void halfTintBlendsChannelByChannel() {
        assertEquals(0xFF800000, AppColors.over(0x80FF0000, 0xFF000000));
        assertEquals(0xFF7F7F7F, AppColors.over(0x80000000, 0xFFFFFFFF));
    }

    /** Result is always opaque, so stacked tiles hide each other. */
    @Test public void resultIsOpaque() {
        assertEquals(0xFF0A1428, AppColors.over(0x40000000, 0xFF0D1B35));
    }
}
