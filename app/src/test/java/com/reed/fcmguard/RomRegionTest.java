package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RomRegionTest {
    @Test public void chinaRegionIsChina() {
        assertEquals(RomRegion.CHINA, RomRegion.of("CN", "houji", true));
        assertEquals(RomRegion.CHINA, RomRegion.of("cn", null, false));
    }

    /** India, Vietnam and EEA phones can report a bare mod_device; the region still says Global. */
    @Test public void nonChinaRegionIsGlobalEvenWithBareModDevice() {
        assertEquals(RomRegion.GLOBAL, RomRegion.of("IN", "houji", true));
        assertEquals(RomRegion.GLOBAL, RomRegion.of("VN", "houji", true));
        assertEquals(RomRegion.GLOBAL, RomRegion.of("EU", "", false));
    }

    @Test public void globalSuffixOnModDeviceIsGlobal() {
        assertEquals(RomRegion.GLOBAL, RomRegion.of("", "houji_eea_global", true));
        assertEquals(RomRegion.GLOBAL, RomRegion.of(null, "houji_in_global", false));
    }

    /** China ROMs name the device without a region suffix; only trusted on a Xiaomi ROM. */
    @Test public void bareModDeviceOnXiaomiRomIsChina() {
        assertEquals(RomRegion.CHINA, RomRegion.of("", "houji", true));
    }

    @Test public void bareModDeviceOnNonXiaomiDeviceIsUnknown() {
        assertEquals(RomRegion.UNKNOWN, RomRegion.of(null, "generic_x86_64", false));
    }

    @Test public void noHintsIsUnknown() {
        assertEquals(RomRegion.UNKNOWN, RomRegion.of(null, null, true));
        assertEquals(RomRegion.UNKNOWN, RomRegion.of(" ", "", false));
    }
}
