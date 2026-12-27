package com.reed.fcmguard;

/**
 * The copyable diagnostics report: everything FCM Guard knows about the device and its own
 * state, as plain {@code key: value} lines under {@code [section]} headers in a fixed
 * order. Keys and values are stable English in every UI language, so reports from a real
 * phone and the emulator diff line by line.
 *
 * {@link #format} is pure; {@link DiagnosticsCollector} fills the snapshot on a device.
 */
final class DiagnosticsReport {
    static final int FORMAT_VERSION = 1;
    private static final String UNKNOWN = "unknown";

    /** One reading of the device. A null field could not be read and prints "unknown". */
    static final class Snapshot {
        String generated;

        String versionName;
        Long versionCode;
        String buildType;
        String signingSha256;
        String installer;

        String manufacturer;
        String model;
        String marketName;
        String androidRelease;
        Integer sdk;
        String hyperOsVersion;
        String hyperOsIncremental;
        String miuiUiVersion;
        String buildIncremental;
        String miuiRegion;
        String modDevice;

        String settingsKey;
        String requiredItem;
        Boolean canWriteSettings;
        Boolean requiredItemPresent;
        Boolean selfWhitelisted;
        Boolean protectionEnabled;
        Boolean persistentNotificationPref;
        Boolean foregroundVisible;
        Boolean notificationsAllowed;
        /** The whitelist entries in stored order. */
        java.util.List<String> whitelist;

        /** FCM Guard's own Autostart, read live for this report. */
        AutostartStatusReader.Status selfAutostart;
        /** The Autostart value the status card shows; null before the card's first reading. */
        AutostartStatusReader.Status selfAutostartCard;
        Boolean vendorAutostartQueryAvailable;

        Boolean gmsInstalled;
        Boolean gmsEnabled;
        String gmsVersionName;
        Long gmsVersionCode;

        Boolean batterySaver;
        Boolean ignoringBatteryOptimizations;

        Boolean glassDeviceSupported;
        String blurSupportedProp;
        Boolean glassPreference;
        Boolean glassAllowedNow;

        /** Counts of the last FCM app scan this session; all null when none ran. */
        Integer fcmEnabled;
        Integer fcmAttention;
        Integer fcmUnknown;
    }

    private DiagnosticsReport() {}

    static String format(Snapshot s) {
        StringBuilder out = new StringBuilder();
        section(out, "report");
        line(out, "format", FORMAT_VERSION);
        line(out, "generated", s.generated);

        section(out, "app");
        line(out, "version_name", s.versionName);
        line(out, "version_code", s.versionCode);
        line(out, "build_type", s.buildType);
        line(out, "signing_sha256", s.signingSha256);
        line(out, "installer", s.installer);

        section(out, "device");
        line(out, "manufacturer", s.manufacturer);
        line(out, "model", s.model);
        line(out, "marketname", s.marketName);
        line(out, "android_release", s.androidRelease);
        line(out, "sdk", s.sdk);
        line(out, "hyperos_version", s.hyperOsVersion);
        line(out, "hyperos_incremental", s.hyperOsIncremental);
        line(out, "miui_ui_version", s.miuiUiVersion);
        line(out, "build_incremental", s.buildIncremental);
        line(out, "miui_region", s.miuiRegion);
        line(out, "mod_device", s.modDevice);
        line(out, "china_rom", chinaRom(RomRegion.of(s.miuiRegion, s.modDevice,
                !isBlank(s.hyperOsVersion) || !isBlank(s.miuiUiVersion))));

        section(out, "guard");
        line(out, "headline", headline(s));
        line(out, "settings_key", s.settingsKey);
        line(out, "required_item", s.requiredItem);
        line(out, "can_write_settings", s.canWriteSettings);
        line(out, "required_item_present", s.requiredItemPresent);
        line(out, "self_whitelisted", s.selfWhitelisted);
        line(out, "protection_enabled", s.protectionEnabled);
        line(out, "persistent_notification_pref", s.persistentNotificationPref);
        line(out, "foreground_visible", s.foregroundVisible);
        line(out, "notifications_allowed", s.notificationsAllowed);
        line(out, "whitelist_count", s.whitelist == null ? null : s.whitelist.size());
        if (s.whitelist != null) {
            for (int i = 0; i < s.whitelist.size(); i++) {
                line(out, "whitelist." + (i + 1), s.whitelist.get(i));
            }
        }

        section(out, "autostart");
        line(out, "self", s.selfAutostart);
        if (s.selfAutostartCard != null && s.selfAutostartCard != s.selfAutostart) {
            line(out, "self_card", s.selfAutostartCard);
        }
        line(out, "vendor_query_available", s.vendorAutostartQueryAvailable);

        section(out, "gms");
        line(out, "installed", s.gmsInstalled);
        line(out, "enabled", s.gmsEnabled);
        line(out, "version_name", s.gmsVersionName);
        line(out, "version_code", s.gmsVersionCode);

        section(out, "power");
        line(out, "battery_saver", s.batterySaver);
        line(out, "ignoring_battery_optimizations", s.ignoringBatteryOptimizations);

        section(out, "glass");
        line(out, "device_supported", s.glassDeviceSupported);
        line(out, "blur_supported_prop", s.blurSupportedProp);
        line(out, "preference", s.glassPreference);
        line(out, "allowed_now", s.glassAllowedNow);

        section(out, "fcm-apps");
        if (s.fcmEnabled == null || s.fcmAttention == null || s.fcmUnknown == null) {
            line(out, "scan", "not scanned");
        } else {
            line(out, "scan", "done");
            line(out, "total", s.fcmEnabled + s.fcmAttention + s.fcmUnknown);
            line(out, "enabled", s.fcmEnabled);
            line(out, "attention", s.fcmAttention);
            line(out, "unknown", s.fcmUnknown);
        }
        return out.toString();
    }

    /**
     * Same rule and same Autostart value as the status card (the live read only when the
     * card has none yet); unknown when any other input could not be read.
     */
    private static String headline(Snapshot s) {
        if (s.protectionEnabled == null || s.canWriteSettings == null ||
                s.requiredItemPresent == null || s.selfWhitelisted == null) {
            return null;
        }
        AutostartStatusReader.Status autostart = s.selfAutostartCard != null
                ? s.selfAutostartCard : s.selfAutostart;
        if (autostart == null) autostart = AutostartStatusReader.Status.UNKNOWN;
        return Headline.of(s.protectionEnabled, s.canWriteSettings, s.requiredItemPresent,
                s.selfWhitelisted, autostart).reportText;
    }

    private static String chinaRom(RomRegion region) {
        if (region == RomRegion.CHINA) return "yes";
        if (region == RomRegion.GLOBAL) return "no";
        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static void section(StringBuilder out, String name) {
        if (out.length() > 0) out.append('\n');
        out.append('[').append(name).append("]\n");
    }

    private static void line(StringBuilder out, String key, Object value) {
        out.append(key).append(": ").append(text(value)).append('\n');
    }

    private static String text(Object value) {
        if (value == null) return UNKNOWN;
        if (value instanceof Boolean) return ((Boolean) value) ? "yes" : "no";
        String s = value.toString().trim();
        return s.isEmpty() ? UNKNOWN : s;
    }
}
