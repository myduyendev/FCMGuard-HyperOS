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
    static final int FORMAT_VERSION = 3;
    private static final String UNKNOWN = "unknown";

    /**
     * One app described in {@code [apps]}. A null field could not be read and prints
     * "unknown", except {@link #notifications}, which is left out when unreadable.
     */
    static final class App {
        final String packageName;
        Boolean installed;
        Boolean enabled;
        String versionName;
        Boolean inWhitelist;
        /** Vendor Autostart query; UNKNOWN when the ROM does not answer it. */
        AutostartStatusReader.Status autostart;
        Boolean ignoringBatteryOptimizations;
        /** AppOps RUN_ANY_IN_BACKGROUND for the app's uid. */
        Boolean backgroundRestricted;
        /** ApplicationInfo.FLAG_STOPPED: force-stopped, or never launched since install. */
        Boolean stopped;
        /** Whether the app may post notifications; null (line omitted) when unreadable. */
        Boolean notifications;

        App(String packageName) {
            this.packageName = packageName;
        }
    }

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

        // Format 2 additions.
        /** BCP 47 tag of the default locale, e.g. "vi-VN". */
        String locale;
        /** Time zone ID; also the zone the report's timestamps are printed in (UTC if null). */
        String timeZone;
        Integer screenWidthDp;
        Integer screenHeightDp;
        Integer densityDpi;
        Long totalRamBytes;
        /** Elapsed realtime since boot, including deep sleep. */
        Long uptimeMillis;
        /** Wall-clock millis of the last boot. */
        Long lastBootMillis;

        /** From {@link GuardRunState}: what the service itself says. */
        Boolean serviceRunning;
        Long serviceRunningSince;
        /** False when the persistent-notification channel does not exist (yet). */
        Boolean notificationChannelPresent;
        /** NotificationManager.IMPORTANCE_* of that channel. */
        Integer notificationChannelImportance;
        Boolean postNotificationsGranted;

        Boolean gmsIgnoringBatteryOptimizations;
        Boolean gmsBackgroundRestricted;

        Integer batteryLevelPercent;
        /** BatteryManager.BATTERY_STATUS_*. */
        Integer batteryStatus;
        /** UsageStatsManager.STANDBY_BUCKET_* of FCM Guard itself. */
        Integer standbyBucket;
        Boolean backgroundRestricted;
        Boolean deviceIdle;

        // Format 3 additions.
        /** The apps of {@link ReportedApps#pick}, in that order; null when not collected. */
        java.util.List<App> apps;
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
        line(out, "locale", s.locale);
        line(out, "time_zone", s.timeZone);
        line(out, "screen_dp", s.screenWidthDp == null || s.screenHeightDp == null
                ? null : s.screenWidthDp + "x" + s.screenHeightDp);
        line(out, "density_dpi", s.densityDpi);
        line(out, "total_ram_mb", s.totalRamBytes == null ? null : s.totalRamBytes / (1024L * 1024L));
        line(out, "uptime", s.uptimeMillis == null ? null : duration(s.uptimeMillis));
        line(out, "last_boot", s.lastBootMillis == null ? null : timestamp(s.lastBootMillis, s.timeZone));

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
        line(out, "service_running", s.serviceRunning);
        line(out, "service_running_since", Boolean.FALSE.equals(s.serviceRunning) ? "not running"
                : s.serviceRunningSince == null ? null : timestamp(s.serviceRunningSince, s.timeZone));
        line(out, "notification_channel_importance", Boolean.FALSE.equals(s.notificationChannelPresent)
                ? "missing" : importance(s.notificationChannelImportance));
        line(out, "post_notifications_granted", s.postNotificationsGranted);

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
        line(out, "ignoring_battery_optimizations", s.gmsIgnoringBatteryOptimizations);
        line(out, "background_restricted", s.gmsBackgroundRestricted);

        section(out, "power");
        line(out, "battery_saver", s.batterySaver);
        line(out, "ignoring_battery_optimizations", s.ignoringBatteryOptimizations);
        line(out, "battery_level", s.batteryLevelPercent == null ? null : s.batteryLevelPercent + "%");
        line(out, "battery_status", batteryStatus(s.batteryStatus));
        line(out, "standby_bucket", standbyBucket(s.standbyBucket));
        line(out, "background_restricted", s.backgroundRestricted);
        line(out, "device_idle", s.deviceIdle);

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

        section(out, "apps");
        line(out, "count", s.apps == null ? null : s.apps.size());
        if (s.apps != null) {
            for (int i = 0; i < s.apps.size(); i++) app(out, "app." + (i + 1), s.apps.get(i));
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

    private static void app(StringBuilder out, String key, App a) {
        line(out, key, a.packageName);
        String k = key + ".";
        line(out, k + "installed", a.installed);
        if (Boolean.FALSE.equals(a.installed)) {
            line(out, k + "in_whitelist", a.inWhitelist);
            return;
        }
        line(out, k + "enabled", a.enabled);
        line(out, k + "version_name", a.versionName);
        line(out, k + "in_whitelist", a.inWhitelist);
        line(out, k + "autostart", a.autostart);
        line(out, k + "ignoring_battery_optimizations", a.ignoringBatteryOptimizations);
        line(out, k + "background_restricted", a.backgroundRestricted);
        line(out, k + "stopped", a.stopped);
        if (a.notifications != null) line(out, k + "notifications", a.notifications);
    }

    private static String chinaRom(RomRegion region) {
        if (region == RomRegion.CHINA) return "yes";
        if (region == RomRegion.GLOBAL) return "no";
        return null;
    }

    /** NotificationManager.IMPORTANCE_* by value. */
    private static String importance(Integer value) {
        if (value == null) return null;
        switch (value) {
            case -1000: return "UNSPECIFIED";
            case 0: return "NONE";
            case 1: return "MIN";
            case 2: return "LOW";
            case 3: return "DEFAULT";
            case 4: return "HIGH";
            case 5: return "MAX";
            default: return String.valueOf(value);
        }
    }

    /** BatteryManager.BATTERY_STATUS_* by value. */
    private static String batteryStatus(Integer value) {
        if (value == null) return null;
        switch (value) {
            case 1: return null; // BATTERY_STATUS_UNKNOWN
            case 2: return "charging";
            case 3: return "discharging";
            case 4: return "not charging";
            case 5: return "full";
            default: return String.valueOf(value);
        }
    }

    /** UsageStatsManager.STANDBY_BUCKET_* by value; a newer bucket prints its number. */
    private static String standbyBucket(Integer value) {
        if (value == null) return null;
        switch (value) {
            case 5: return "EXEMPTED";
            case 10: return "ACTIVE";
            case 20: return "WORKING_SET";
            case 30: return "FREQUENT";
            case 40: return "RARE";
            case 45: return "RESTRICTED";
            case 50: return "NEVER";
            default: return String.valueOf(value);
        }
    }

    /** "1d 02:03:04", or "02:03:04" under a day. */
    private static String duration(long millis) {
        long total = Math.max(0L, millis / 1000L);
        long days = total / 86400L;
        String clock = String.format(java.util.Locale.ROOT, "%02d:%02d:%02d",
                (total / 3600L) % 24L, (total / 60L) % 60L, total % 60L);
        return days > 0 ? days + "d " + clock : clock;
    }

    /**
     * ISO 8601 with offset ("2026-12-26T08:12:26+07:00", "...Z" in UTC). Built by hand
     * because SimpleDateFormat's ISO offset pattern needs API 24 and differs on the JVM.
     */
    private static String timestamp(long millis, String zoneId) {
        java.util.TimeZone zone = java.util.TimeZone.getTimeZone(zoneId == null ? "UTC" : zoneId);
        java.util.Calendar c = java.util.Calendar.getInstance(zone, java.util.Locale.ROOT);
        c.setTimeInMillis(millis);
        String base = String.format(java.util.Locale.ROOT, "%04d-%02d-%02dT%02d:%02d:%02d",
                c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1,
                c.get(java.util.Calendar.DAY_OF_MONTH), c.get(java.util.Calendar.HOUR_OF_DAY),
                c.get(java.util.Calendar.MINUTE), c.get(java.util.Calendar.SECOND));
        int offsetMinutes = zone.getOffset(millis) / 60000;
        if (offsetMinutes == 0) return base + "Z";
        int abs = Math.abs(offsetMinutes);
        return base + String.format(java.util.Locale.ROOT, "%s%02d:%02d",
                offsetMinutes < 0 ? "-" : "+", abs / 60, abs % 60);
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
