package com.reed.fcmguard;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;

/**
 * Brings the guard back after HyperOS kills it. On a swipe from recents HyperOS kills the
 * process, Android recreates the service and HyperOS kills it again before
 * onStartCommand(), so START_STICKY alone left the guard dead for hours. When protection
 * is on, the service asks for one restart a few seconds out from onTaskRemoved() and
 * onDestroy().
 *
 * The alarm is ELAPSED_REALTIME (not _WAKEUP): it never wakes the phone, it fires at the
 * next moment the phone is awake anyway. One alarm at a time (it replaces the previous
 * one), no periodic timer, no wake lock, no new permission. targetSdk 22 keeps the start
 * free of background-start limits.
 */
final class GuardRestart {
    static final long DELAY_MS = 5000L;
    /** Marks a start that came from this alarm, so the event log can tell it apart. */
    static final String EXTRA_FROM_ALARM = "com.reed.fcmguard.extra.RESTART_ALARM";
    private static final int REQUEST_CODE = 4261;

    private GuardRestart() {}

    static boolean shouldSchedule(boolean protectionEnabled) {
        return protectionEnabled;
    }

    /** Details of the restart_scheduled event. */
    static String[] details(String from, long delayMs) {
        return new String[] {"from", from, "delay_ms", Long.toString(delayMs)};
    }

    /** How the service_start event names the start intent. */
    static String startKind(boolean hasIntent, boolean fromAlarm) {
        if (!hasIntent) return "null_sticky_restart";
        return fromAlarm ? "restart_alarm" : "explicit";
    }

    /** Schedules the restart when protection is on; logs restart_scheduled. */
    static void scheduleIfProtected(Context context, String from) {
        if (!shouldSchedule(SettingsGuard.isProtectionEnabled(context))) return;
        try {
            AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarms == null) return;
            ServiceStart.Mode mode = ServiceStart.mode(true,
                    SettingsGuard.usePersistentNotification(context));
            if (mode == ServiceStart.Mode.FOREGROUND) GuardService.ensureNotificationChannel(context);
            boolean foreground = ServiceStart.usesForegroundStart(mode, Build.VERSION.SDK_INT);
            // The foreground and plain starts are different PendingIntents, so
            // FLAG_UPDATE_CURRENT does not replace one with the other. Drop a pending alarm
            // of the other kind: a stale foreground start fired after the notification pref
            // was turned off would never call startForeground() and crash on API 26+.
            cancelKind(context, alarms, !foreground);
            PendingIntent pi = pendingIntent(context, foreground, PendingIntent.FLAG_UPDATE_CURRENT);
            long at = SystemClock.elapsedRealtime() + DELAY_MS;
            // Exact so "a few seconds" stays a few seconds; allowed without a permission
            // for targetSdk 22. Still non-waking.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                alarms.setExact(AlarmManager.ELAPSED_REALTIME, at, pi);
            } else {
                alarms.set(AlarmManager.ELAPSED_REALTIME, at, pi);
            }
            EventLogs.record(context, "restart_scheduled", details(from, DELAY_MS));
        } catch (Throwable t) {
            EventLogs.record(context, "restart_schedule_failed", "from", from,
                    "error", t.getClass().getSimpleName());
        }
    }

    /** Cancels a pending restart (both start kinds); called when protection is turned off. */
    static void cancel(Context context) {
        try {
            AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarms == null) return;
            cancelKind(context, alarms, false);
            cancelKind(context, alarms, true);
        } catch (Throwable ignored) {
        }
    }

    private static void cancelKind(Context context, AlarmManager alarms, boolean foreground) {
        if (foreground && Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        PendingIntent pi = pendingIntent(context, foreground, PendingIntent.FLAG_NO_CREATE);
        if (pi != null) {
            alarms.cancel(pi);
            pi.cancel();
        }
    }

    private static PendingIntent pendingIntent(Context context, boolean foreground, int flags) {
        Intent service = new Intent(context, GuardService.class).putExtra(EXTRA_FROM_ALARM, true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        if (foreground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return PendingIntent.getForegroundService(context, REQUEST_CODE, service, flags);
        }
        return PendingIntent.getService(context, REQUEST_CODE, service, flags);
    }
}
