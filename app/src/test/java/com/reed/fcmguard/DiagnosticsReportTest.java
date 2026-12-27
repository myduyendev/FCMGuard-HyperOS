package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DiagnosticsReportTest {
    /** Nothing could be read: every value prints "unknown", in the fixed order. */
    @Test public void emptySnapshotPrintsUnknownForEveryValue() {
        String expected = ""
                + "[report]\n"
                + "format: 1\n"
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
                + "\n"
                + "[power]\n"
                + "battery_saver: unknown\n"
                + "ignoring_battery_optimizations: unknown\n"
                + "\n"
                + "[glass]\n"
                + "device_supported: unknown\n"
                + "blur_supported_prop: unknown\n"
                + "preference: unknown\n"
                + "allowed_now: unknown\n"
                + "\n"
                + "[fcm-apps]\n"
                + "scan: not scanned\n";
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

        String expected = ""
                + "[report]\n"
                + "format: 1\n"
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
                + "\n"
                + "[power]\n"
                + "battery_saver: no\n"
                + "ignoring_battery_optimizations: yes\n"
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
                + "unknown: 2\n";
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
}
