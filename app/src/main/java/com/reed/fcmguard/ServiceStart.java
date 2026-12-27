package com.reed.fcmguard;

import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * The one way the guard service is started, from the page and from the boot receiver.
 * HyperOS can kill the service at any time, so with protection on every page resume
 * restarts it: the start is idempotent (GuardService only re-applies what changed).
 * Whether the notification can be shown does not decide whether the guard runs; it only
 * decides how visible it is.
 */
final class ServiceStart {
    enum Mode { NONE, BACKGROUND, FOREGROUND }

    private ServiceStart() {}

    static Mode mode(boolean protectionEnabled, boolean persistentNotification) {
        if (!protectionEnabled) return Mode.NONE;
        return persistentNotification ? Mode.FOREGROUND : Mode.BACKGROUND;
    }

    /** startForegroundService() exists from API 26; older releases use a plain start. */
    static boolean usesForegroundStart(Mode mode, int sdk) {
        return mode == Mode.FOREGROUND && sdk >= Build.VERSION_CODES.O;
    }

    /**
     * Starts the guard as the saved settings require; does nothing with protection off.
     * Returns the failure (also logged as service_start_failed), or null.
     */
    static Throwable start(Context context, String from) {
        Mode mode = mode(SettingsGuard.isProtectionEnabled(context),
                SettingsGuard.usePersistentNotification(context));
        if (mode == Mode.NONE) return null;
        Intent service = new Intent(context, GuardService.class);
        try {
            if (mode == Mode.FOREGROUND) GuardService.ensureNotificationChannel(context);
            if (usesForegroundStart(mode, Build.VERSION.SDK_INT)) {
                context.startForegroundService(service);
            } else {
                context.startService(service);
            }
            return null;
        } catch (Throwable t) {
            EventLogs.record(context, "service_start_failed", "from", from,
                    "mode", mode.name().toLowerCase(java.util.Locale.ROOT),
                    "error", t.getClass().getSimpleName());
            return t;
        }
    }
}
