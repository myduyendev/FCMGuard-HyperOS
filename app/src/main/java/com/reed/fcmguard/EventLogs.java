package com.reed.fcmguard;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The app's single event log, backed by a file in app-private storage. Every call is
 * best-effort: logging never throws into the caller. Writes are a single small append,
 * made only when an event happens (no timers, no wakeups), on one background thread so
 * callers on the UI thread never wait for the disk.
 */
public final class EventLogs {
    static final int CAP = 500;
    private static final String FILE_NAME = "event_log.txt";
    /** Last logged value of the change-only events (permission, Autostart). */
    private static final String STATE_PREFS = "event_log_state";

    private static volatile EventLog instance;

    private EventLogs() {}

    public static EventLog get(Context context) {
        EventLog log = instance;
        if (log != null) return log;
        synchronized (EventLogs.class) {
            if (instance == null) {
                Context app = context.getApplicationContext();
                File file = new File(app.getFilesDir(), FILE_NAME);
                ExecutorService io = Executors.newSingleThreadExecutor(task -> {
                    Thread thread = new Thread(task, "event-log");
                    thread.setDaemon(true);
                    return thread;
                });
                instance = new EventLog(new EventLogFile(file), CAP,
                        System::currentTimeMillis, TimeZone.getDefault(), io);
            }
            return instance;
        }
    }

    /** Records one event; {@code details} alternates key, value. */
    public static void record(Context context, String event, String... details) {
        try {
            get(context).record(event, details);
        } catch (Throwable ignored) {
        }
    }

    /** Records a repair attempt with its outcome and before -> after details. */
    public static void repair(Context context, String trigger, SettingsGuard.Result result) {
        record(context, "repair", EventLog.repairDetails(trigger, result,
                SettingsGuard.getConfiguredRequiredItem(context)));
    }

    /**
     * Records the event only when its details differ from those last logged for it, so a
     * repeated read (every page resume) does not flood the log. Survives process death.
     */
    public static void recordIfChanged(Context context, String event, String... details) {
        try {
            StringBuilder sb = new StringBuilder();
            for (String d : details) sb.append(d).append('\u0001');
            String value = sb.toString();
            SharedPreferences prefs = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE);
            if (value.equals(prefs.getString(event, null))) return;
            prefs.edit().putString(event, value).apply();
            record(context, event, details);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Called once at process start (FcmGuardApp): starts loading the log in the background
     * and logs any uncaught exception, then lets the previous handler crash the process.
     */
    static void installCrashHandler(Context context) {
        EventLog log = get(context);
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                // Synchronous: the process dies as soon as the previous handler runs.
                log.recordNow("crash", EventLog.crashDetails(thread.getName(), error, 8));
            } catch (Throwable ignored) {
            }
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }
}
