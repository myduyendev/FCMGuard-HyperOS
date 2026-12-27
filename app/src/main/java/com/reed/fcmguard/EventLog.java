package com.reed.fcmguard;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** A small, capped history of what FCM Guard did and saw. Plain Java; storage is injected. */
public final class EventLog {
    /** Where lines persist. Lines are stored oldest first. */
    public interface Storage {
        List<String> load();
        void append(String line);
        void replace(List<String> lines);
    }

    public interface Clock {
        long now();
    }

    /** Longest crash message kept; anything longer is cut and marked with "...". */
    static final int MAX_CRASH_MESSAGE = 300;

    private final Storage storage;
    private final int cap;
    private final Clock clock;
    private final TimeZone zone;
    private List<String> lines;
    /** Lines currently in storage; may exceed the cap until the next rewrite. */
    private int storedCount;

    public EventLog(Storage storage, int cap, Clock clock, TimeZone zone) {
        this.storage = storage;
        this.cap = cap;
        this.clock = clock;
        this.zone = zone;
    }

    /** Records one event; {@code details} alternates key, value. */
    public synchronized void record(String event, String... details) {
        String line = formatLine(clock.now(), zone, event, details);
        List<String> current = loaded();
        current.add(line);
        dropOldest(current);
        // Appending is the cheap common path. The file may hold up to 2 x cap lines; only
        // then is it rewritten with the newest cap lines, so a rewrite happens once per
        // cap events at most.
        if (storedCount + 1 > 2 * cap) {
            storage.replace(new ArrayList<>(current));
            storedCount = current.size();
        } else {
            storage.append(line);
            storedCount++;
        }
    }

    /** Empties the log, leaving a single "log_cleared" entry. */
    public synchronized void clear() {
        lines = new ArrayList<>();
        lines.add(formatLine(clock.now(), zone, "log_cleared"));
        storage.replace(new ArrayList<>(lines));
        storedCount = lines.size();
    }

    /** The copyable text: a short header (version, count, time span), then the entries. */
    public synchronized String report(String appVersion) {
        List<String> current = loaded();
        StringBuilder sb = new StringBuilder(128 + current.size() * 80);
        sb.append("[event log]\n");
        sb.append("app_version: ").append(appVersion == null ? "unknown" : appVersion).append('\n');
        sb.append("entries: ").append(current.size()).append('\n');
        sb.append("oldest: ").append(current.isEmpty() ? "none" : timeOf(current.get(0))).append('\n');
        sb.append("newest: ").append(current.isEmpty() ? "none" : timeOf(current.get(current.size() - 1))).append('\n');
        if (!current.isEmpty()) {
            sb.append('\n');
            for (String line : current) sb.append(line).append('\n');
        }
        return sb.toString();
    }

    private static String timeOf(String line) {
        int space = line.indexOf(' ');
        return space < 0 ? line : line.substring(0, space);
    }

    /** A copy of the entries, oldest first. */
    public synchronized List<String> lines() {
        return new ArrayList<>(loaded());
    }

    private List<String> loaded() {
        if (lines == null) {
            lines = new ArrayList<>(storage.load());
            storedCount = lines.size();
            dropOldest(lines);
        }
        return lines;
    }

    private void dropOldest(List<String> list) {
        int excess = list.size() - cap;
        if (excess > 0) list.subList(0, excess).clear();
    }

    /**
     * One log line: local ISO-8601 time with offset, the event name, then key=value pairs.
     * {@code details} alternates key, value.
     */
    public static String formatLine(long millis, TimeZone zone, String event, String... details) {
        StringBuilder sb = new StringBuilder(64);
        appendTime(sb, millis, zone);
        sb.append(' ').append(event);
        for (int i = 0; i + 1 < details.length; i += 2) {
            sb.append(' ').append(details[i]).append('=');
            appendValue(sb, details[i + 1]);
        }
        return sb.toString();
    }

    /**
     * Details for a "repair" line. A repair that changed the whitelist shows the required
     * item's presence and the entry count before -> after; a failure carries its reason.
     */
    public static String[] repairDetails(String trigger, SettingsGuard.Result result, String required) {
        List<String> out = new ArrayList<>();
        out.add("trigger");
        out.add(trigger);
        out.add("outcome");
        out.add(!result.success ? "failed" : result.changed ? "repaired" : "unchanged");
        if (!result.success) {
            out.add("reason");
            out.add(result.failure == null ? "unknown" : result.failure);
        }
        int countBefore = SettingsGuard.countEntries(result.previous);
        if (result.changed) {
            out.add("required");
            out.add(presence(result.previous, required) + "->" + presence(result.value, required));
            out.add("count");
            out.add(countBefore + "->" + SettingsGuard.countEntries(result.value));
        } else {
            if (!result.success) {
                out.add("required");
                out.add(presence(result.previous, required));
            }
            out.add("count");
            out.add(String.valueOf(countBefore));
        }
        return out.toArray(new String[0]);
    }

    /** Details for a "crash" line: thread, exception class, message and the top frames. */
    public static String[] crashDetails(String thread, Throwable error, int frames) {
        StringBuilder at = new StringBuilder();
        StackTraceElement[] trace = error.getStackTrace();
        for (int i = 0; i < trace.length && i < frames; i++) {
            if (at.length() > 0) at.append('|');
            StackTraceElement f = trace[i];
            at.append(f.getClassName()).append('.').append(f.getMethodName());
            if (f.getLineNumber() >= 0) at.append(':').append(f.getLineNumber());
        }
        return new String[]{
                "thread", thread,
                "class", error.getClass().getName(),
                "msg", capped(error.getMessage(), MAX_CRASH_MESSAGE),
                "at", at.toString()};
    }

    private static String capped(String value, int max) {
        if (value == null || value.length() <= max) return value;
        return value.substring(0, max) + "...";
    }

    private static String presence(String whitelist, String required) {
        return SettingsGuard.containsPackage(whitelist, required) ? "present" : "absent";
    }

    /** Plain tokens stay bare; anything with whitespace, '=' or '"' is quoted and escaped. */
    private static void appendValue(StringBuilder sb, String value) {
        if (value == null) {
            sb.append("null");
            return;
        }
        boolean plain = !value.isEmpty();
        for (int i = 0; plain && i < value.length(); i++) {
            char ch = value.charAt(i);
            plain = ch > ' ' && ch != '=' && ch != '"' && ch != '\\';
        }
        if (plain) {
            sb.append(value);
            return;
        }
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default: sb.append(ch < ' ' ? ' ' : ch);
            }
        }
        sb.append('"');
    }

    private static void appendTime(StringBuilder sb, long millis, TimeZone zone) {
        // Built by hand: SimpleDateFormat's "XXX" offset needs API 24 and minSdk is 21.
        Calendar c = Calendar.getInstance(zone, Locale.ROOT);
        c.setTimeInMillis(millis);
        sb.append(String.format(Locale.ROOT, "%04d-%02d-%02dT%02d:%02d:%02d.%03d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND),
                c.get(Calendar.MILLISECOND)));
        int offsetMinutes = zone.getOffset(millis) / 60000;
        sb.append(offsetMinutes < 0 ? '-' : '+');
        int abs = Math.abs(offsetMinutes);
        sb.append(String.format(Locale.ROOT, "%02d:%02d", abs / 60, abs % 60));
    }
}
