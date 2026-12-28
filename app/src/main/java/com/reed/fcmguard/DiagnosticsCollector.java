package com.reed.fcmguard;

import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.usage.UsageStatsManager;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.os.BatteryManager;
import android.os.SystemClock;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Reads one {@link DiagnosticsReport.Snapshot} from the device. Package-manager, AppOps
 * and system-property reads are binder calls, so call it on a background thread. Every
 * read is guarded: one that fails leaves its field null ("unknown") and never throws.
 */
final class DiagnosticsCollector {
    private static final String GMS = "com.google.android.gms";
    /** AppOpsManager.OPSTR_RUN_ANY_IN_BACKGROUND (hidden constant, public string op). */
    private static final String OP_RUN_ANY_IN_BACKGROUND = "android:run_any_in_background";

    private interface Read<T> {
        T get() throws Exception;
    }

    private DiagnosticsCollector() {}

    /**
     * @param lastScan the FCM app scan of this session, read on the UI thread; may be null
     * @param cardAutostart the Autostart value the status card shows; null before its first reading
     */
    static DiagnosticsReport.Snapshot collect(Context context, FcmAppScan.Result lastScan,
            AutostartStatusReader.Status cardAutostart) {
        final Context app = context.getApplicationContext();
        final String self = app.getPackageName();
        final PackageManager pm = app.getPackageManager();
        DiagnosticsReport.Snapshot s = new DiagnosticsReport.Snapshot();

        s.generated = read(() -> new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZZZZZ", Locale.US)
                .format(new Date()));

        PackageInfo own = read(() -> pm.getPackageInfo(self, PackageManager.GET_SIGNATURES));
        if (own != null) {
            s.versionName = own.versionName;
            s.versionCode = versionCode(own);
            s.signingSha256 = read(() -> sha256(own.signatures));
            s.buildType = read(() -> (own.applicationInfo.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0
                    ? "debug" : "release");
        }
        s.installer = read(() -> {
            String installer = pm.getInstallerPackageName(self);
            return installer == null ? "none" : installer;
        });

        s.manufacturer = Build.MANUFACTURER;
        s.model = Build.MODEL;
        s.marketName = HyperOsMaterial.readProperty("ro.product.marketname");
        s.androidRelease = Build.VERSION.RELEASE;
        s.sdk = Build.VERSION.SDK_INT;
        s.hyperOsVersion = HyperOsMaterial.readProperty("ro.mi.os.version.name");
        s.hyperOsIncremental = HyperOsMaterial.readProperty("ro.mi.os.version.incremental");
        s.miuiUiVersion = HyperOsMaterial.readProperty("ro.miui.ui.version.name");
        s.buildIncremental = Build.VERSION.INCREMENTAL;
        s.miuiRegion = HyperOsMaterial.readProperty("ro.miui.region");
        s.modDevice = HyperOsMaterial.readProperty("ro.product.mod_device");
        s.locale = read(() -> Locale.getDefault().toLanguageTag());
        s.timeZone = read(() -> TimeZone.getDefault().getID());
        Configuration config = read(() -> app.getResources().getConfiguration());
        if (config != null) {
            if (config.screenWidthDp != Configuration.SCREEN_WIDTH_DP_UNDEFINED &&
                    config.screenHeightDp != Configuration.SCREEN_HEIGHT_DP_UNDEFINED) {
                s.screenWidthDp = config.screenWidthDp;
                s.screenHeightDp = config.screenHeightDp;
            }
            if (config.densityDpi != Configuration.DENSITY_DPI_UNDEFINED) s.densityDpi = config.densityDpi;
        }
        s.totalRamBytes = read(() -> {
            ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(info);
            return info.totalMem > 0 ? info.totalMem : null;
        });
        long uptime = SystemClock.elapsedRealtime();
        s.uptimeMillis = uptime;
        s.lastBootMillis = System.currentTimeMillis() - uptime;

        s.settingsKey = read(() -> SettingsGuard.getConfiguredKey(app));
        s.requiredItem = read(() -> SettingsGuard.getConfiguredRequiredItem(app));
        s.canWriteSettings = read(() -> Settings.System.canWrite(app));
        s.protectionEnabled = read(() -> SettingsGuard.isProtectionEnabled(app));
        s.persistentNotificationPref = read(() -> SettingsGuard.usePersistentNotification(app));
        Reading<String> whitelist = attempt(() -> SettingsGuard.read(app));
        if (whitelist != null) {
            String current = whitelist.value; // null when the setting has never been written
            s.whitelist = entries(current);
            s.requiredItemPresent = read(() -> SettingsGuard.hasRequiredItem(app, current));
            s.selfWhitelisted = SettingsGuard.containsPackage(current, self);
        }
        Boolean canShow = read(() -> GuardService.canShowPersistentNotification(app));
        if (canShow != null && s.persistentNotificationPref != null && s.protectionEnabled != null) {
            s.foregroundVisible = s.persistentNotificationPref && s.protectionEnabled && canShow;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            s.notificationsAllowed = read(() ->
                    app.getSystemService(NotificationManager.class).areNotificationsEnabled());
        }

        s.serviceRunning = GuardRunState.SERVICE.isRunning();
        s.serviceRunningSince = GuardRunState.SERVICE.runningSince();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Reading<NotificationChannel> channel = attempt(() -> app.getSystemService(NotificationManager.class)
                    .getNotificationChannel(GuardService.CHANNEL_ID));
            if (channel != null) {
                s.notificationChannelPresent = channel.value != null;
                if (channel.value != null) s.notificationChannelImportance = channel.value.getImportance();
            }
        }
        if (Build.VERSION.SDK_INT >= 33) {
            s.postNotificationsGranted = read(() -> app.checkSelfPermission(
                    "android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED);
        } else {
            s.postNotificationsGranted = true; // no runtime permission before Android 13
        }

        s.selfAutostart = AutostartStatusReader.check(app, self);
        s.selfAutostartCard = cardAutostart;
        s.vendorAutostartQueryAvailable = AutostartStatusReader.isVendorQueryAvailable(app, self);

        try {
            PackageInfo gms = pm.getPackageInfo(GMS, 0);
            s.gmsInstalled = true;
            s.gmsEnabled = read(() -> gms.applicationInfo.enabled);
            s.gmsVersionName = gms.versionName;
            s.gmsVersionCode = versionCode(gms);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                s.gmsBackgroundRestricted = read(() -> backgroundRestrictedByAppOps(app, gms.applicationInfo.uid, GMS));
            }
        } catch (PackageManager.NameNotFoundException e) {
            s.gmsInstalled = false;
        } catch (Throwable ignored) {
            // Package manager unreachable: leave the GMS fields unknown.
        }

        PowerManager power = read(() -> (PowerManager) app.getSystemService(Context.POWER_SERVICE));
        if (power != null) {
            s.batterySaver = read(power::isPowerSaveMode);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                s.ignoringBatteryOptimizations = read(() -> power.isIgnoringBatteryOptimizations(self));
                s.gmsIgnoringBatteryOptimizations = Boolean.TRUE.equals(s.gmsInstalled)
                        ? read(() -> power.isIgnoringBatteryOptimizations(GMS)) : null;
                s.deviceIdle = read(power::isDeviceIdleMode);
            }
        }
        Intent battery = read(() -> app.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
        if (battery != null) {
            int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            if (level >= 0 && scale > 0) s.batteryLevelPercent = Math.round(level * 100f / scale);
            int status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            if (status >= 0) s.batteryStatus = status;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            s.standbyBucket = read(() -> ((UsageStatsManager) app.getSystemService(Context.USAGE_STATS_SERVICE))
                    .getAppStandbyBucket());
            s.backgroundRestricted = read(() -> ((ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE))
                    .isBackgroundRestricted());
        }

        s.glassDeviceSupported = read(HyperOsMaterial::isDeviceSupported);
        s.blurSupportedProp = HyperOsMaterial.readProperty(HyperOsMaterial.PROP_BLUR_SUPPORTED);
        s.glassPreference = read(() -> ThemeHelper.isGlassEnabled(app));
        s.glassAllowedNow = read(() -> HyperOsMaterial.isAllowedNow(app));

        if (lastScan != null) {
            s.fcmEnabled = lastScan.enabledCount;
            s.fcmAttention = lastScan.attentionCount;
            s.fcmUnknown = lastScan.unknownCount;
        }

        final List<String> whitelisted = s.whitelist;
        s.apps = read(() -> {
            List<DiagnosticsReport.App> apps = new ArrayList<>();
            for (String pkg : ReportedApps.pick(whitelisted, p -> isInstalled(pm, p))) {
                apps.add(app(app, pm, power, pkg, whitelisted));
            }
            return apps;
        });
        return s;
    }

    /** A read that succeeded; its value may still be null. */
    private static final class Reading<T> {
        final T value;

        Reading(T value) {
            this.value = value;
        }
    }

    private static <T> T read(Read<T> read) {
        Reading<T> reading = attempt(read);
        return reading == null ? null : reading.value;
    }

    /** Null when the read failed, so a failed read is told apart from a null value. */
    private static <T> Reading<T> attempt(Read<T> read) {
        try {
            return new Reading<>(read.get());
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isInstalled(PackageManager pm, String pkg) {
        try {
            pm.getApplicationInfo(pkg, 0);
            return true;
        } catch (Throwable notInstalledOrUnreadable) {
            return false;
        }
    }

    /**
     * One app's readings. Nothing here needs a permission at targetSdk 22: no package
     * visibility filtering applies, and AppOps checks, battery-optimization exemptions and
     * ApplicationInfo flags are readable for any package. Whether another app may post
     * notifications is not (NotificationManager only answers for the caller), so that
     * field stays null and its line is left out.
     */
    private static DiagnosticsReport.App app(Context app, PackageManager pm, PowerManager power,
            String pkg, List<String> whitelist) {
        DiagnosticsReport.App a = new DiagnosticsReport.App(pkg);
        a.inWhitelist = whitelist == null ? null : whitelist.contains(pkg);
        PackageInfo info;
        try {
            info = pm.getPackageInfo(pkg, 0);
            a.installed = true;
        } catch (PackageManager.NameNotFoundException e) {
            a.installed = false;
            return a;
        } catch (Throwable unreadable) {
            return a;
        }
        if (info == null || info.applicationInfo == null) return a;
        final ApplicationInfo ai = info.applicationInfo;
        a.enabled = read(() -> ai.enabled);
        a.versionName = info.versionName;
        a.stopped = read(() -> (ai.flags & ApplicationInfo.FLAG_STOPPED) != 0);
        a.autostart = AutostartStatusReader.check(app, pkg, ai.uid);
        if (power != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            a.ignoringBatteryOptimizations = read(() -> power.isIgnoringBatteryOptimizations(pkg));
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            a.backgroundRestricted = read(() -> backgroundRestrictedByAppOps(app, ai.uid, pkg));
        }
        return a;
    }

    /**
     * The user's "restrict background activity" switch for another app, read from its
     * app op (no permission needed to check). Null when the mode is neither allowed nor ignored.
     */
    @SuppressWarnings("deprecation")
    private static Boolean backgroundRestrictedByAppOps(Context app, int uid, String pkg) {
        AppOpsManager ops = (AppOpsManager) app.getSystemService(Context.APP_OPS_SERVICE);
        int mode = ops.checkOpNoThrow(OP_RUN_ANY_IN_BACKGROUND, uid, pkg);
        if (mode == AppOpsManager.MODE_ALLOWED) return false;
        if (mode == AppOpsManager.MODE_IGNORED) return true;
        return null;
    }

    @SuppressWarnings("deprecation")
    private static Long versionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                ? info.getLongVersionCode() : (long) info.versionCode;
    }

    /** The whitelist as stored: comma-separated, blanks dropped, order and duplicates kept. */
    private static List<String> entries(String value) {
        List<String> out = new ArrayList<>();
        if (value == null) return out;
        for (String part : value.split(",")) {
            String p = part.trim();
            if (!p.isEmpty()) out.add(p);
        }
        return out;
    }

    /** SHA-256 of the first signing certificate, as colon-separated upper-case hex. */
    private static String sha256(Signature[] signatures) throws Exception {
        if (signatures == null || signatures.length == 0) return null;
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray());
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) {
            if (hex.length() > 0) hex.append(':');
            hex.append(String.format(Locale.ROOT, "%02X", b & 0xff));
        }
        return hex.toString();
    }
}
