package com.reed.fcmguard;

import android.app.NotificationManager;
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

/**
 * Reads one {@link DiagnosticsReport.Snapshot} from the device. Package-manager, AppOps
 * and system-property reads are binder calls, so call it on a background thread. Every
 * read is guarded: one that fails leaves its field null ("unknown") and never throws.
 */
final class DiagnosticsCollector {
    private static final String GMS = "com.google.android.gms";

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

        s.selfAutostart = AutostartStatusReader.check(app, self);
        s.selfAutostartCard = cardAutostart;
        s.vendorAutostartQueryAvailable = AutostartStatusReader.isVendorQueryAvailable(app, self);

        try {
            PackageInfo gms = pm.getPackageInfo(GMS, 0);
            s.gmsInstalled = true;
            s.gmsEnabled = read(() -> gms.applicationInfo.enabled);
            s.gmsVersionName = gms.versionName;
            s.gmsVersionCode = versionCode(gms);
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
            }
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
