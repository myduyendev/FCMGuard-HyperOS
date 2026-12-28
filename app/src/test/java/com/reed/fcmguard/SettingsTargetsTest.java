package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import com.reed.fcmguard.SettingsTargets.Candidate;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class SettingsTargetsTest {
    private static List<String> ids(List<Candidate> candidates) {
        List<String> ids = new ArrayList<>();
        for (Candidate c : candidates) ids.add(c.id());
        return ids;
    }

    @Test public void autostartTriesTheAutostartPagesThenAppDetails() {
        assertEquals(java.util.Arrays.asList(
                "com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity",
                "miui.intent.action.OP_AUTO_START",
                "com.miui.securitycenter/com.miui.appmanager.ApplicationsDetailsActivity",
                "android.settings.APPLICATION_DETAILS_SETTINGS"),
                ids(SettingsTargets.autostart("com.reed.fcmguard")));
    }

    /** On HyperOS 4 the tile landed on "Other permissions"; that editor is never a candidate. */
    @Test public void autostartNeverOpensThePermissionsEditor() {
        for (Candidate c : SettingsTargets.autostart("com.reed.fcmguard")) {
            assertFalse(c.id(), c.id().contains("PermissionsEditor"));
        }
    }

    @Test public void batteryTriesThePerAppBatterySaverPageFirst() {
        List<Candidate> list = SettingsTargets.battery("com.reed.fcmguard", "FCM Guard");
        assertEquals(java.util.Arrays.asList(
                "com.miui.powerkeeper/com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
                "com.miui.securitycenter/com.miui.appmanager.ApplicationsDetailsActivity",
                "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS",
                "android.settings.APPLICATION_DETAILS_SETTINGS"),
                ids(list));
        Candidate first = list.get(0);
        assertEquals("com.reed.fcmguard", first.extras.get("package_name"));
        assertEquals("FCM Guard", first.extras.get("package_label"));
        assertNull(first.action);
    }

    @Test public void appDetailsCarriesThePackageUri() {
        List<Candidate> list = SettingsTargets.battery("com.reed.fcmguard", "FCM Guard");
        Candidate details = list.get(list.size() - 1);
        assertEquals("package:com.reed.fcmguard", details.data);
        assertNull(details.packageName);
    }

    @Test public void batteryOptimisationListNeedsApi23() {
        Candidate c = SettingsTargets.battery("p", "l").get(2);
        assertEquals(23, c.minSdk);
    }

    @Test public void logDetailsNameTargetComponentAndOutcome() {
        org.junit.Assert.assertArrayEquals(new String[] {"target", "battery",
                        "component", "com.miui.powerkeeper/com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
                        "ok", "true"},
                SettingsTargets.logDetails("battery",
                        SettingsTargets.battery("p", "l").get(0), true));
        org.junit.Assert.assertArrayEquals(new String[] {"target", "autostart", "component", "none", "ok", "false"},
                SettingsTargets.logDetails("autostart", null, false));
    }
}
