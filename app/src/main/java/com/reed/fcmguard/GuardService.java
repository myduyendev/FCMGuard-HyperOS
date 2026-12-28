package com.reed.fcmguard;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;

public class GuardService extends Service {
    // v2 intentionally uses a new channel id. Android does not allow an app to raise
    // an existing channel from IMPORTANCE_MIN to IMPORTANCE_LOW after creation.
    static final String CHANNEL_ID = "fcm_guard_persistent_v2";
    private static final int NOTIFICATION_ID = 426;
    private static final long FALLBACK_INTERVAL_MS = 30L * 60L * 1000L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ContentObserver observer;
    private String observedKey;
    private String observedRequiredItem;
    private boolean foreground;
    /** null until the first onStartCommand(); then the notification mode last applied. */
    private Boolean appliedPersistentMode;
    private boolean fallbackScheduled;

    /** The periodic check; reschedules itself every FALLBACK_INTERVAL_MS. */
    private final Runnable fallbackCheck = new Runnable() {
        @Override public void run() {
            repair(false, "fallback");
            handler.postDelayed(this, FALLBACK_INTERVAL_MS);
        }
    };

    /** The immediate check after a (re)start; then hands over to the periodic one. */
    private final Runnable startCheck = new Runnable() {
        @Override public void run() {
            repair(false, "start");
            handler.postDelayed(fallbackCheck, FALLBACK_INTERVAL_MS);
        }
    };

    private final Runnable repairDebounced = new Runnable() {
        @Override public void run() {
            repair(true, "observer");
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        EventLogs.record(this, "service_created", ProcessEvidence.onServiceCreated());
        SettingsGuard.rememberIfUseful(this);
        // Observer, foreground state and the first check are set up in onStartCommand(),
        // which always follows onCreate() for this started-only service.
    }

    /**
     * Idempotent: MainActivity calls startService() on every resume, so a repeated start
     * only re-applies what actually changed instead of re-registering the observer and
     * running a full repair each time.
     */
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        GuardRunState.SERVICE.started(System.currentTimeMillis());
        SettingsGuard.setProtectionEnabled(this, true);
        boolean modeChanged = applyExecutionMode();
        if (appliedPersistentMode) logNotificationChannelState(this, canShowPersistentNotification(this));
        boolean configChanged = registerObserverIfNeeded();
        boolean checkNow = configChanged || !fallbackScheduled;
        // The page restarts the guard on every resume; only a start that changed
        // something is worth a line, so page opens cannot push guard events out.
        if (configChanged || modeChanged) {
            EventLogs.record(this, "service_start",
                    "intent", GuardRestart.startKind(intent != null,
                            intent != null && intent.getBooleanExtra(GuardRestart.EXTRA_FROM_ALARM, false)),
                    "observer", configChanged ? "registered" : "kept",
                    "mode", appliedPersistentMode ? "foreground" : "background",
                    "check", checkNow ? "now" : "scheduled");
        }
        if (checkNow) {
            handler.removeCallbacks(fallbackCheck);
            handler.removeCallbacks(startCheck);
            handler.post(startCheck);
            fallbackScheduled = true;
        }
        return START_STICKY;
    }

    private void repair(boolean notifyFailure, String trigger) {
        SettingsGuard.Result result = SettingsGuard.repair(this);
        EventLogs.repair(this, trigger, result);
        if (result.changed) {
            FcmReconnect.kick(this, "repair");
            if (foreground) refreshNotification(getString(R.string.notification_repaired));
        } else if (!result.success && notifyFailure && foreground) {
            refreshNotification(result.message);
        }
    }

    /**
     * Watches the configured key. Returns true when the key or the required item changed
     * since the last call (including the very first call), i.e. when an immediate check
     * is worthwhile.
     */
    private boolean registerObserverIfNeeded() {
        String key = SettingsGuard.getConfiguredKey(this);
        String requiredItem = SettingsGuard.getConfiguredRequiredItem(this);
        boolean keyChanged = observer == null || !key.equals(observedKey);
        boolean changed = keyChanged || !requiredItem.equals(observedRequiredItem);
        observedRequiredItem = requiredItem;
        if (!keyChanged) return changed;

        ContentResolver resolver = getContentResolver();
        try {
            if (observer != null) resolver.unregisterContentObserver(observer);
        } catch (Throwable ignored) {}

        observer = new ContentObserver(handler) {
            @Override public void onChange(boolean selfChange, Uri uri) {
                EventLogs.record(GuardService.this, "observer_fired", "key", observedKey);
                handler.removeCallbacks(repairDebounced);
                handler.postDelayed(repairDebounced, 400L);
            }
        };
        resolver.registerContentObserver(Settings.System.getUriFor(key), false, observer);
        observedKey = key;
        return true;
    }

    /** Applies the notification mode; true when it differs from the one applied last. */
    private boolean applyExecutionMode() {
        boolean persistent = SettingsGuard.usePersistentNotification(this);
        boolean modeChanged = appliedPersistentMode == null || appliedPersistentMode != persistent;
        appliedPersistentMode = persistent;

        if (persistent) {
            if (modeChanged) ensureNotificationChannel(this);
            // Always re-enter the foreground: a startForegroundService() call must be
            // answered with startForeground(), and it re-posts the notification after the
            // user re-enables notifications in system settings.
            startForeground(NOTIFICATION_ID, buildNotification(getString(R.string.notification_active)));
            if (!foreground) EventLogs.record(this, "foreground", "state", "on");
            foreground = true;
        } else if (modeChanged) {
            if (foreground) stopForeground(true);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(NOTIFICATION_ID);
            if (foreground) EventLogs.record(this, "foreground", "state", "off");
            foreground = false;
        }
        return modeChanged;
    }

    /**
     * Creates the visible-but-silent foreground-service channel. Returns true only
     * when this call created the channel for the first time.
     */
    public static boolean ensureNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return false;

        boolean created = nm.getNotificationChannel(CHANNEL_ID) == null;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
        );
        channel.setDescription(context.getString(R.string.notification_channel_description));
        channel.setShowBadge(false);
        channel.enableVibration(false);
        channel.enableLights(false);
        channel.setSound(null, null);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        nm.createNotificationChannel(channel);
        return created;
    }

    /** True when Android will actually place the foreground notification in the shade. */
    public static boolean canShowPersistentNotification(Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return false;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && !nm.areNotificationsEnabled()) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = nm.getNotificationChannel(CHANNEL_ID);
            return channel != null && channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
        }
        return true;
    }

    /** Logs notification_channel state=blocked|ok, only when it changed since last logged. */
    static void logNotificationChannelState(Context context, boolean canShow) {
        EventLogs.recordIfChanged(context, "notification_channel", "state", canShow ? "ok" : "blocked");
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
        EventLogs.record(this, "task_removed");
        // HyperOS kills the process right after this; ask for a restart before it does.
        GuardRestart.scheduleIfProtected(this, "task_removed");
        super.onTaskRemoved(rootIntent);
    }

    @Override public void onDestroy() {
        EventLogs.record(this, "service_destroyed");
        // Turning protection off clears the pref before stopping the service, so this
        // only schedules when the system (not the user) stopped the guard.
        GuardRestart.scheduleIfProtected(this, "destroyed");
        GuardRunState.SERVICE.stopped();
        handler.removeCallbacksAndMessages(null);
        fallbackScheduled = false;
        try {
            if (observer != null) getContentResolver().unregisterContentObserver(observer);
        } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private void refreshNotification(String text) {
        if (!foreground) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIFICATION_ID, buildNotification(text));
    }

    private Notification buildNotification(String text) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(
                this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this).setPriority(Notification.PRIORITY_LOW);
        }

        return builder
                .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(text)
                .setContentIntent(pi)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .build();
    }
}
