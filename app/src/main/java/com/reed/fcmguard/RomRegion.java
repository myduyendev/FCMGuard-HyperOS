package com.reed.fcmguard;

import java.util.Locale;

/**
 * China or Global ROM, judged from HyperOS's region hints: {@code ro.product.mod_device}
 * ends in {@code _global} on every Global ROM (including EEA and India), while China ROMs
 * leave the device name bare and report the region {@code CN}.
 */
enum RomRegion {
    CHINA("China"),
    GLOBAL("Global"),
    UNKNOWN("unknown");

    /** Stable English text for the diagnostics report. */
    final String reportText;

    RomRegion(String reportText) {
        this.reportText = reportText;
    }

    /** @param region {@code ro.miui.region}; @param modDevice {@code ro.product.mod_device} */
    static RomRegion of(String region, String modDevice) {
        String r = region == null ? "" : region.trim();
        String device = modDevice == null ? "" : modDevice.trim().toLowerCase(Locale.ROOT);
        if (device.endsWith("_global")) return GLOBAL;
        if ("CN".equalsIgnoreCase(r)) return CHINA;
        if (!device.isEmpty()) return CHINA;
        if (!r.isEmpty()) return GLOBAL;
        return UNKNOWN;
    }
}
