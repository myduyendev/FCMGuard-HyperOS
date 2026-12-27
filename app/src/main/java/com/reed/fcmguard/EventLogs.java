package com.reed.fcmguard;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/**
 * The app's single event log, backed by a file in app-private storage. Every call is
 * best-effort: logging never throws into the caller. Writes are a single small append,
 * made only when an event happens (no timers, no wakeups).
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
                instance = new EventLog(new FileStorage(file), CAP,
                        System::currentTimeMillis, TimeZone.getDefault());
                installCrashHandler();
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
        record(context, "repair", EventLog.repairDetails(trigger, result.success, result.changed,
                result.failure, result.previous, result.value,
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

    /** Logs an uncaught exception, then lets the previous handler crash the process as usual. */
    private static void installCrashHandler() {
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                EventLog log = instance;
                if (log != null) log.record("crash", EventLog.crashDetails(thread.getName(), error, 8));
            } catch (Throwable ignored) {
            }
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }

    /** One line per entry, UTF-8. Append for the common path, rewrite via a temp file. */
    static final class FileStorage implements EventLog.Storage {
        private final File file;

        FileStorage(File file) {
            this.file = file;
        }

        @Override public List<String> load() {
            List<String> out = new ArrayList<>();
            if (!file.exists()) return out;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(file), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.isEmpty()) out.add(line);
                }
            } catch (Throwable ignored) {
            }
            return out;
        }

        @Override public void append(String line) {
            try (OutputStream out = new FileOutputStream(file, true)) {
                out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
            } catch (Throwable ignored) {
            }
        }

        @Override public void replace(List<String> lines) {
            File tmp = new File(file.getPath() + ".tmp");
            try (OutputStream out = new FileOutputStream(tmp, false)) {
                StringBuilder sb = new StringBuilder(lines.size() * 80);
                for (String line : lines) sb.append(line).append('\n');
                out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            } catch (Throwable ignored) {
                return;
            }
            if (!tmp.renameTo(file)) {
                file.delete();
                tmp.renameTo(file);
            }
        }
    }
}
