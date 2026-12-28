package com.reed.fcmguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The settings pages the own-Autostart and own-battery tiles try, in order. Plain Java so
 * the order is tested; HyperOsSettings turns each candidate into an Intent and launches
 * the first that resolves and starts, logging every attempt as settings_opened.
 *
 * On HyperOS 4 (China) both tiles landed on MIUI's "Other permissions" page: the Autostart
 * tile started with the permissions editor, and the battery tile started with the
 * HIDDEN_APPS_CONFIG action alias. Neither is a candidate any more.
 */
final class SettingsTargets {
    static final String SECURITY_CENTER = "com.miui.securitycenter";
    static final String POWER_KEEPER = "com.miui.powerkeeper";
    private static final String APP_DETAILS = "android.settings.APPLICATION_DETAILS_SETTINGS";

    /** One way to open a page: an explicit component or an action, with data and extras. */
    static final class Candidate {
        /** Null for an action-only candidate. */
        final String packageName;
        final String className;
        /** Null for a component candidate. */
        final String action;
        /** Data URI, or null. */
        final String data;
        final Map<String, String> extras;
        /** Lowest SDK where the candidate exists. */
        final int minSdk;

        private Candidate(String packageName, String className, String action, String data,
                Map<String, String> extras, int minSdk) {
            this.packageName = packageName;
            this.className = className;
            this.action = action;
            this.data = data;
            this.extras = Collections.unmodifiableMap(extras);
            this.minSdk = minSdk;
        }

        /** "pkg/cls" for a component, else the action; what settings_opened logs. */
        String id() {
            return packageName != null ? packageName + "/" + className : action;
        }
    }

    private SettingsTargets() {}

    /** FCM Guard's own Autostart switch. */
    static List<Candidate> autostart(String packageName) {
        List<Candidate> list = new ArrayList<>();
        // The Autostart list in Security; the page the tile's name promises.
        list.add(component(SECURITY_CENTER, "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        // The same list through MIUI's public action, for builds that move the class.
        list.add(new Candidate(null, null, "miui.intent.action.OP_AUTO_START", null,
                new LinkedHashMap<>(), 1));
        // MIUI's own app info page, which carries the Autostart switch for one app.
        list.add(miuiAppInfo(packageName));
        list.add(appDetails(packageName));
        return list;
    }

    /** FCM Guard's own battery saver choice ("No restrictions" keeps it whitelisted). */
    static List<Candidate> battery(String packageName, String label) {
        List<Candidate> list = new ArrayList<>();
        Candidate hidden = component(POWER_KEEPER, "com.miui.powerkeeper.ui.HiddenAppsConfigActivity");
        Map<String, String> extras = new LinkedHashMap<>();
        extras.put("package_name", packageName);
        extras.put("package_label", label);
        list.add(new Candidate(hidden.packageName, hidden.className, null, null, extras, 1));
        // MIUI's app info page: its "Battery saver" row is one tap away.
        list.add(miuiAppInfo(packageName));
        // Android's battery optimisation list; needs no permission (the per-app
        // REQUEST_IGNORE_BATTERY_OPTIMIZATIONS dialog would).
        list.add(new Candidate(null, null, "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS",
                null, new LinkedHashMap<>(), 23));
        list.add(appDetails(packageName));
        return list;
    }

    /** Details of settings_opened; a null candidate means nothing could be opened. */
    static String[] logDetails(String target, Candidate candidate, boolean ok) {
        return new String[] {"target", target,
                "component", candidate == null ? "none" : candidate.id(),
                "ok", ok ? "true" : "false"};
    }

    private static Candidate component(String pkg, String cls) {
        return new Candidate(pkg, cls, null, null, new LinkedHashMap<>(), 1);
    }

    private static Candidate miuiAppInfo(String packageName) {
        Map<String, String> extras = new LinkedHashMap<>();
        extras.put("package_name", packageName);
        return new Candidate(SECURITY_CENTER, "com.miui.appmanager.ApplicationsDetailsActivity",
                null, null, extras, 1);
    }

    private static Candidate appDetails(String packageName) {
        return new Candidate(null, null, APP_DETAILS, "package:" + packageName,
                new LinkedHashMap<>(), 1);
    }
}
