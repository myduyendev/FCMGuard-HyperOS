package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DiagnosticsReportTest {
    /** Nothing could be read: every value prints "unknown", in the fixed order. */
    @Test public void emptySnapshotPrintsUnknownForEveryValue() {
        String expected = ""
                + "[report]\n"
                + "format: 3\n"
                + "generated: unknown\n"
                + "\n"
                + "[app]\n"
                + "version_name: unknown\n"
                + "version_code: unknown\n"
                + "build_type: unknown\n"
                + "signing_sha256: unknown\n"
                + "installer: unknown\n"
                + "\n"
                + "[device]\n"
                + "manufacturer: unknown\n"
                + "model: unknown\n"
                + "marketname: unknown\n"
                + "android_release: unknown\n"
                + "sdk: unknown\n"
                + "hyperos_version: unknown\n"
                + "hyperos_incremental: unknown\n"
                + "miui_ui_version: unknown\n"
                + "build_incremental: unknown\n"
                + "miui_region: unknown\n"
                + "mod_device: unknown\n"
                + "china_rom: unknown\n"
                + "locale: unknown\n"
                + "time_zone: unknown\n"
                + "screen_dp: unknown\n"
                + "density_dpi: unknown\n"
                + "total_ram_mb: unknown\n"
                + "uptime: unknown\n"
                + "last_boot: unknown\n"
                + "\n"
                + "[guard]\n"
                + "headline: unknown\n"
                + "settings_key: unknown\n"
                + "required_item: unknown\n"
                + "can_write_settings: unknown\n"
                + "required_item_present: unknown\n"
                + "self_whitelisted: unknown\n"
                + "protection_enabled: unknown\n"
                + "persistent_notification_pref: unknown\n"
                + "foreground_visible: unknown\n"
                + "notifications_allowed: unknown\n"
                + "whitelist_count: unknown\n"
                + "service_running: unknown\n"
                + "service_running_since: unknown\n"
                + "notification_channel_importance: unknown\n"
                + "post_notifications_granted: unknown\n"
                + "\n"
                + "[autostart]\n"
                + "self: unknown\n"
                + "vendor_query_available: unknown\n"
                + "\n"
                + "[gms]\n"
                + "installed: unknown\n"
                + "enabled: unknown\n"
                + "version_name: unknown\n"
                + "version_code: unknown\n"
                + "ignoring_battery_optimizations: unknown\n"
                + "background_restricted: unknown\n"
                + "\n"
                + "[power]\n"
                + "battery_saver: unknown\n"
                + "ignoring_battery_optimizations: unknown\n"
                + "battery_level: unknown\n"
                + "battery_status: unknown\n"
                + "standby_bucket: unknown\n"
                + "background_restricted: unknown\n"
                + "device_idle: unknown\n"
                + "\n"
                + "[glass]\n"
                + "device_supported: unknown\n"
                + "blur_supported_prop: unknown\n"
                + "preference: unknown\n"
                + "allowed_now: unknown\n"
                + "\n"
                + "[fcm-apps]\n"
                + "scan: not scanned\n"
                + "\n"
                + "[apps]\n"
                + "count: unknown\n";
        assertEquals(expected, DiagnosticsReport.format(new DiagnosticsReport.Snapshot()));
    }

    /** A HyperOS 3 China ROM phone whose own Autostart cannot be read (headline stays Protected). */
    @Test public void filledSnapshotPrintsEveryValueAndTheWhitelistEntries() {
        DiagnosticsReport.Snapshot s = new DiagnosticsReport.Snapshot();
        s.generated = "2026-12-27T10:15:30+07:00";
        s.versionName = "2.0.1";
        s.versionCode = 33L;
        s.buildType = "release";
        s.signingSha256 = "AB:CD:EF";
        s.installer = "none";
        s.manufacturer = "Xiaomi";
        s.model = "23127PN0CC";
        s.marketName = "Xiaomi 14";
        s.androidRelease = "15";
        s.sdk = 35;
        s.hyperOsVersion = "OS2.0";
        s.hyperOsIncremental = "OS2.0.105.0.VNCCNXM";
        s.miuiUiVersion = "V816";
        s.buildIncremental = "OS2.0.105.0.VNCCNXM";
        s.miuiRegion = "CN";
        s.modDevice = "houji";
        s.settingsKey = "cloud_hyperos_whitelist";
        s.requiredItem = "com.google.android.gms";
        s.canWriteSettings = true;
        s.requiredItemPresent = true;
        s.selfWhitelisted = true;
        s.protectionEnabled = true;
        s.persistentNotificationPref = false;
        s.foregroundVisible = false;
        s.notificationsAllowed = true;
        s.whitelist = java.util.Arrays.asList("com.google.android.gms", "com.reed.fcmguard");
        s.selfAutostart = AutostartStatusReader.Status.UNKNOWN;
        s.vendorAutostartQueryAvailable = false;
        s.gmsInstalled = true;
        s.gmsEnabled = true;
        s.gmsVersionName = "24.49.33";
        s.gmsVersionCode = 244933038L;
        s.batterySaver = false;
        s.ignoringBatteryOptimizations = true;
        s.glassDeviceSupported = true;
        s.blurSupportedProp = "true";
        s.glassPreference = true;
        s.glassAllowedNow = true;
        s.fcmEnabled = 4;
        s.fcmAttention = 1;
        s.fcmUnknown = 2;
        s.locale = "vi-VN";
        s.timeZone = "Asia/Ho_Chi_Minh";
        s.screenWidthDp = 393;
        s.screenHeightDp = 873;
        s.densityDpi = 440;
        s.totalRamBytes = 11811160064L;
        s.uptimeMillis = 93784000L; // 1 day 2:03:04
        s.lastBootMillis = 1798247546000L; // 2026-12-26T08:12:26+07:00
        s.serviceRunning = true;
        s.serviceRunningSince = 1798336800000L; // 2026-12-27T09:00:00+07:00
        s.notificationChannelPresent = true;
        s.notificationChannelImportance = 2;
        s.postNotificationsGranted = true;
        s.gmsIgnoringBatteryOptimizations = true;
        s.gmsBackgroundRestricted = false;
        s.batteryLevelPercent = 57;
        s.batteryStatus = 3;
        s.standbyBucket = 10;
        s.backgroundRestricted = false;
        s.deviceIdle = false;
        s.apps = new java.util.ArrayList<>();

        String expected = ""
                + "[report]\n"
                + "format: 3\n"
                + "generated: 2026-12-27T10:15:30+07:00\n"
                + "\n"
                + "[app]\n"
                + "version_name: 2.0.1\n"
                + "version_code: 33\n"
                + "build_type: release\n"
                + "signing_sha256: AB:CD:EF\n"
                + "installer: none\n"
                + "\n"
                + "[device]\n"
                + "manufacturer: Xiaomi\n"
                + "model: 23127PN0CC\n"
                + "marketname: Xiaomi 14\n"
                + "android_release: 15\n"
                + "sdk: 35\n"
                + "hyperos_version: OS2.0\n"
                + "hyperos_incremental: OS2.0.105.0.VNCCNXM\n"
                + "miui_ui_version: V816\n"
                + "build_incremental: OS2.0.105.0.VNCCNXM\n"
                + "miui_region: CN\n"
                + "mod_device: houji\n"
                + "china_rom: yes\n"
                + "locale: vi-VN\n"
                + "time_zone: Asia/Ho_Chi_Minh\n"
                + "screen_dp: 393x873\n"
                + "density_dpi: 440\n"
                + "total_ram_mb: 11264\n"
                + "uptime: 1d 02:03:04\n"
                + "last_boot: 2026-12-26T08:12:26+07:00\n"
                + "\n"
                + "[guard]\n"
                + "headline: Protected\n"
                + "settings_key: cloud_hyperos_whitelist\n"
                + "required_item: com.google.android.gms\n"
                + "can_write_settings: yes\n"
                + "required_item_present: yes\n"
                + "self_whitelisted: yes\n"
                + "protection_enabled: yes\n"
                + "persistent_notification_pref: no\n"
                + "foreground_visible: no\n"
                + "notifications_allowed: yes\n"
                + "whitelist_count: 2\n"
                + "whitelist.1: com.google.android.gms\n"
                + "whitelist.2: com.reed.fcmguard\n"
                + "service_running: yes\n"
                + "service_running_since: 2026-12-27T09:00:00+07:00\n"
                + "notification_channel_importance: LOW\n"
                + "post_notifications_granted: yes\n"
                + "\n"
                + "[autostart]\n"
                + "self: UNKNOWN\n"
                + "vendor_query_available: no\n"
                + "\n"
                + "[gms]\n"
                + "installed: yes\n"
                + "enabled: yes\n"
                + "version_name: 24.49.33\n"
                + "version_code: 244933038\n"
                + "ignoring_battery_optimizations: yes\n"
                + "background_restricted: no\n"
                + "\n"
                + "[power]\n"
                + "battery_saver: no\n"
                + "ignoring_battery_optimizations: yes\n"
                + "battery_level: 57%\n"
                + "battery_status: discharging\n"
                + "standby_bucket: ACTIVE\n"
                + "background_restricted: no\n"
                + "device_idle: no\n"
                + "\n"
                + "[glass]\n"
                + "device_supported: yes\n"
                + "blur_supported_prop: true\n"
                + "preference: yes\n"
                + "allowed_now: yes\n"
                + "\n"
                + "[fcm-apps]\n"
                + "scan: done\n"
                + "total: 7\n"
                + "enabled: 4\n"
                + "attention: 1\n"
                + "unknown: 2\n"
                + "\n"
                + "[apps]\n"
                + "count: 0\n";
        assertEquals(expected, DiagnosticsReport.format(s));
    }

    @Test public void protectionOffReportsReadyAndGlobalRomIsNotChina() {
        DiagnosticsReport.Snapshot s = new DiagnosticsReport.Snapshot();
        s.canWriteSettings = true;
        s.requiredItemPresent = true;
        s.selfWhitelisted = true;
        s.protectionEnabled = false;
        s.selfAutostart = AutostartStatusReader.Status.ENABLED;
        s.modDevice = "houji_global";
        String report = DiagnosticsReport.format(s);
        org.junit.Assert.assertTrue(report.contains("\nheadline: Ready\n"));
        org.junit.Assert.assertTrue(report.contains("\nchina_rom: no\n"));
    }

    /**
     * The headline follows the Autostart value the status card shows, so the pasted report
     * says what the card said; the live read is still printed, and the card value is added
     * only when the two disagree.
     */
    @Test public void headlineUsesTheCardAutostartAndPrintsItWhenItDiffersFromLive() {
        DiagnosticsReport.Snapshot s = new DiagnosticsReport.Snapshot();
        s.canWriteSettings = true;
        s.requiredItemPresent = true;
        s.selfWhitelisted = true;
        s.protectionEnabled = true;
        s.selfAutostart = AutostartStatusReader.Status.ENABLED;
        s.selfAutostartCard = AutostartStatusReader.Status.DISABLED;
        String report = DiagnosticsReport.format(s);
        org.junit.Assert.assertTrue(report.contains("\nheadline: Needs attention\n"));
        org.junit.Assert.assertTrue(report.contains(
                "\n[autostart]\nself: ENABLED\nself_card: DISABLED\nvendor_query_available: unknown\n"));
    }

    @Test public void cardAutostartMatchingLiveIsNotRepeated() {
        DiagnosticsReport.Snapshot s = new DiagnosticsReport.Snapshot();
        s.canWriteSettings = true;
        s.requiredItemPresent = true;
        s.selfWhitelisted = true;
        s.protectionEnabled = true;
        s.selfAutostart = AutostartStatusReader.Status.DISABLED;
        s.selfAutostartCard = AutostartStatusReader.Status.DISABLED;
        String report = DiagnosticsReport.format(s);
        org.junit.Assert.assertTrue(report.contains("\nheadline: Needs attention\n"));
        org.junit.Assert.assertFalse(report.contains("self_card"));
    }

    /** Before the card has its first Autostart reading, the live read decides the headline. */
    @Test public void withoutACardValueTheLiveAutostartDecidesTheHeadline() {
        DiagnosticsReport.Snapshot s = new DiagnosticsReport.Snapshot();
        s.canWriteSettings = true;
        s.requiredItemPresent = true;
        s.selfWhitelisted = true;
        s.protectionEnabled = true;
        s.selfAutostart = AutostartStatusReader.Status.DISABLED;
        String report = DiagnosticsReport.format(s);
        org.junit.Assert.assertTrue(report.contains("\nheadline: Needs attention\n"));
        org.junit.Assert.assertFalse(report.contains("self_card"));
    }

    /** A stopped service says so instead of "unknown", and a blocked channel is named. */
    @Test public void stoppedServiceAndBlockedChannelAreSpelledOut() {
        DiagnosticsReport.Snapshot s = new DiagnosticsReport.Snapshot();
        s.serviceRunning = false;
        s.notificationChannelPresent = true;
        s.notificationChannelImportance = 0;
        String report = DiagnosticsReport.format(s);
        org.junit.Assert.assertTrue(report.contains(
                "\nservice_running: no\nservice_running_since: not running\nnotification_channel_importance: NONE\n"));
    }

    @Test public void missingChannelAndRestrictedBucketAndFullBattery() {
        DiagnosticsReport.Snapshot s = new DiagnosticsReport.Snapshot();
        s.notificationChannelPresent = false;
        s.standbyBucket = 45;
        s.batteryStatus = 5;
        String report = DiagnosticsReport.format(s);
        org.junit.Assert.assertTrue(report.contains("\nnotification_channel_importance: missing\n"));
        org.junit.Assert.assertTrue(report.contains("\nstandby_bucket: RESTRICTED\n"));
        org.junit.Assert.assertTrue(report.contains("\nbattery_status: full\n"));
    }

    /** A bucket number this build does not know is printed raw rather than hidden. */
    @Test public void unknownStandbyBucketIsPrintedAsItsNumber() {
        DiagnosticsReport.Snapshot s = new DiagnosticsReport.Snapshot();
        s.standbyBucket = 35;
        org.junit.Assert.assertTrue(DiagnosticsReport.format(s).contains("\nstandby_bucket: 35\n"));
    }

    /** Without a readable time zone, times are printed in UTC; short uptimes have no day part. */
    @Test public void timesFallBackToUtcAndShortUptimeHasNoDays() {
        DiagnosticsReport.Snapshot s = new DiagnosticsReport.Snapshot();
        s.lastBootMillis = 1798247546000L;
        s.uptimeMillis = 3723000L;
        String report = DiagnosticsReport.format(s);
        org.junit.Assert.assertTrue(report.contains("\nlast_boot: 2026-12-26T01:12:26Z\n"));
        org.junit.Assert.assertTrue(report.contains("\nuptime: 01:02:03\n"));
    }

    /**
     * Each app prints its package, then its readings in a fixed order. A notification
     * reading is printed only when it could be read; an uninstalled app prints only what
     * is known about it.
     */
    @Test public void appsSectionListsEachAppWithItsReadings() {
        DiagnosticsReport.Snapshot s = new DiagnosticsReport.Snapshot();
        DiagnosticsReport.App zalo = new DiagnosticsReport.App("com.zing.zalo");
        zalo.installed = true;
        zalo.enabled = true;
        zalo.versionName = "25.12.01";
        zalo.inWhitelist = true;
        zalo.autostart = AutostartStatusReader.Status.DISABLED;
        zalo.ignoringBatteryOptimizations = false;
        zalo.backgroundRestricted = true;
        zalo.stopped = false;
        DiagnosticsReport.App gmail = new DiagnosticsReport.App("com.google.android.gm");
        gmail.installed = true;
        gmail.inWhitelist = false;
        gmail.autostart = AutostartStatusReader.Status.ENABLED;
        gmail.notifications = true;
        DiagnosticsReport.App gone = new DiagnosticsReport.App("com.gone.app");
        gone.installed = false;
        gone.inWhitelist = true;
        s.apps = java.util.Arrays.asList(zalo, gmail, gone);

        String report = DiagnosticsReport.format(s);
        String expected = ""
                + "\n[apps]\n"
                + "count: 3\n"
                + "app.1: com.zing.zalo\n"
                + "app.1.installed: yes\n"
                + "app.1.enabled: yes\n"
                + "app.1.version_name: 25.12.01\n"
                + "app.1.in_whitelist: yes\n"
                + "app.1.autostart: DISABLED\n"
                + "app.1.ignoring_battery_optimizations: no\n"
                + "app.1.background_restricted: yes\n"
                + "app.1.stopped: no\n"
                + "app.2: com.google.android.gm\n"
                + "app.2.installed: yes\n"
                + "app.2.enabled: unknown\n"
                + "app.2.version_name: unknown\n"
                + "app.2.in_whitelist: no\n"
                + "app.2.autostart: ENABLED\n"
                + "app.2.ignoring_battery_optimizations: unknown\n"
                + "app.2.background_restricted: unknown\n"
                + "app.2.stopped: unknown\n"
                + "app.2.notifications: yes\n"
                + "app.3: com.gone.app\n"
                + "app.3.installed: no\n"
                + "app.3.in_whitelist: yes\n";
        org.junit.Assert.assertTrue(report, report.endsWith(expected));
        org.junit.Assert.assertTrue(report.contains("\n[fcm-apps]\nscan: not scanned\n\n[apps]\n"));
    }
}
