package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RomRegionTest {
    @Test public void globalSuffixOnModDeviceIsGlobal() {
        assertEquals(RomRegion.GLOBAL, RomRegion.of("GB", "houji_global"));
        assertEquals(RomRegion.GLOBAL, RomRegion.of("", "houji_eea_global"));
        assertEquals(RomRegion.GLOBAL, RomRegion.of(null, "houji_in_global"));
    }

    @Test public void chinaRegionIsChina() {
        assertEquals(RomRegion.CHINA, RomRegion.of("CN", "houji"));
        assertEquals(RomRegion.CHINA, RomRegion.of("cn", null));
    }

    /** China ROMs name the device without a region suffix. */
    @Test public void modDeviceWithoutGlobalSuffixIsChina() {
        assertEquals(RomRegion.CHINA, RomRegion.of("", "houji"));
    }

    @Test public void nonChinaRegionWithoutModDeviceIsGlobal() {
        assertEquals(RomRegion.GLOBAL, RomRegion.of("VN", ""));
    }

    @Test public void noHintsIsUnknown() {
        assertEquals(RomRegion.UNKNOWN, RomRegion.of(null, null));
        assertEquals(RomRegion.UNKNOWN, RomRegion.of(" ", ""));
    }
}
