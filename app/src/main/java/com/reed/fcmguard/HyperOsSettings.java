package com.reed.fcmguard;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

/** HyperOS/MIUI settings deep links with safe Android fallbacks. */
public final class HyperOsSettings {
    private HyperOsSettings() {}

    /** FCM Guard's own Autostart page; see SettingsTargets for the order. */
    public static boolean openOwnAutostart(Context context) {
        return launchFirst(context, "autostart", SettingsTargets.autostart(context.getPackageName()));
    }

    /**
     * FCM Guard's own battery saver page (where "No restrictions" is chosen); see
     * SettingsTargets for the order.
     */
    public static boolean openOwnBatterySettings(Context context, CharSequence label) {
        return launchFirst(context, "battery",
                SettingsTargets.battery(context.getPackageName(), String.valueOf(label)));
    }

    /**
     * Starts the first candidate that resolves and starts. Every resolving attempt logs
     * settings_opened ok=true|false; when no candidate resolves, one component=none ok=false
     * line (a candidate that resolved but failed is already logged with its component).
     */
    private static boolean launchFirst(Context context, String target,
            java.util.List<SettingsTargets.Candidate> candidates) {
        boolean anyResolved = false;
        for (SettingsTargets.Candidate candidate : candidates) {
            if (Build.VERSION.SDK_INT < candidate.minSdk) continue;
            Intent intent = toIntent(candidate);
            try {
                if (intent.resolveActivity(context.getPackageManager()) == null) continue;
            } catch (Throwable t) {
                continue;
            }
            anyResolved = true;
            boolean ok;
            try {
                context.startActivity(intent);
                ok = true;
            } catch (Throwable t) {
                ok = false;
            }
            EventLogs.record(context, "settings_opened", SettingsTargets.logDetails(target, candidate, ok));
            if (ok) return true;
        }
        if (!anyResolved) {
            EventLogs.record(context, "settings_opened", SettingsTargets.logDetails(target, null, false));
        }
        return false;
    }

    private static Intent toIntent(SettingsTargets.Candidate candidate) {
        Intent intent = new Intent();
        if (candidate.packageName != null) {
            intent.setComponent(new ComponentName(candidate.packageName, candidate.className));
        } else {
            intent.setAction(candidate.action);
            intent.addCategory(Intent.CATEGORY_DEFAULT);
        }
        if (candidate.data != null) intent.setData(Uri.parse(candidate.data));
        for (java.util.Map.Entry<String, String> extra : candidate.extras.entrySet()) {
            intent.putExtra(extra.getKey(), extra.getValue());
        }
        return intent;
    }

    public static boolean openAppPermissionEditor(Context context, String packageName) {
        String[] activityNames = {
                "com.miui.permcenter.permissions.PermissionsEditorActivity",
                "com.miui.permcenter.permissions.AppPermissionsEditorActivity"
        };

        for (String activityName : activityNames) {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName("com.miui.securitycenter", activityName));
            intent.putExtra("extra_pkgname", packageName);
            intent.putExtra("package_name", packageName);
            if (launch(context, intent)) return true;
        }

        Intent details = new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + packageName)
        );
        details.addCategory(Intent.CATEGORY_DEFAULT);
        return launch(context, details);
    }

    private static boolean launch(Context context, Intent intent) {
        try {
            if (intent.resolveActivity(context.getPackageManager()) == null) return false;
            context.startActivity(intent);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
