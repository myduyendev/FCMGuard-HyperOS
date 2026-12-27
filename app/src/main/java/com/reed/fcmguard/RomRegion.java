package com.reed.fcmguard;

import java.util.Locale;

/**
 * China or Global ROM, judged from HyperOS's region hints. {@code ro.miui.region} wins when
 * set: {@code CN} is China, any other region (IN, VN, EU, ...) is Global, because some Global
 * ROMs leave {@code ro.product.mod_device} bare. Without a region, a {@code _global} device
 * suffix means Global, and a bare device name means China only on a Xiaomi ROM (non-Xiaomi
 * devices also set mod_device and say nothing about the region).
 */
enum RomRegion {
    CHINA,
    GLOBAL,
    UNKNOWN;

    /**
     * @param region {@code ro.miui.region}
     * @param modDevice {@code ro.product.mod_device}
     * @param xiaomiRom a HyperOS or MIUI version is present
     */
    static RomRegion of(String region, String modDevice, boolean xiaomiRom) {
        String r = region == null ? "" : region.trim();
        String device = modDevice == null ? "" : modDevice.trim().toLowerCase(Locale.ROOT);
        if ("CN".equalsIgnoreCase(r)) return CHINA;
        if (!r.isEmpty()) return GLOBAL;
        if (device.contains("_global")) return GLOBAL;
        if (!device.isEmpty() && xiaomiRom) return CHINA;
        return UNKNOWN;
    }
}
