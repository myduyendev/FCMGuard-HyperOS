package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TimeZone;
import org.junit.Test;

public class EventLogTest {
    private static final TimeZone HANOI = TimeZone.getTimeZone("GMT+07:00");
    /** 2026-12-27T14:03:05.123+07:00 */
    private static final long T0 = 1798354985123L;

    @Test public void lineIsLocalIsoTimeThenEventThenDetails() {
        assertEquals("2026-12-27T14:03:05.123+07:00 repair outcome=repaired count=3->4",
                EventLog.formatLine(T0, HANOI, "repair", "outcome", "repaired", "count", "3->4"));
    }

    /** A crash message can hold spaces, quotes and newlines; the entry must stay one line. */
    @Test public void awkwardValuesAreQuotedAndKeptOnOneLine() {
        assertEquals("2026-12-27T14:03:05.123+07:00 crash msg=\"bad \\\"key\\\"\\nnext\" cause=null",
                EventLog.formatLine(T0, HANOI, "crash", "msg", "bad \"key\"\nnext", "cause", null));
    }

    @Test public void recordedEventsReadBackOldestFirst() {
        MemoryStorage storage = new MemoryStorage();
        long[] now = {T0};
        EventLog log = new EventLog(storage, 500, () -> now[0], HANOI);
        log.record("service_created");
        now[0] += 1000;
        log.record("foreground", "state", "on");

        assertEquals(Arrays.asList(
                "2026-12-27T14:03:05.123+07:00 service_created",
                "2026-12-27T14:03:06.123+07:00 foreground state=on"), log.lines());
    }

    @Test public void capKeepsOnlyTheNewestEntries() {
        MemoryStorage storage = new MemoryStorage();
        EventLog log = new EventLog(storage, 3, () -> T0, HANOI);
        for (int i = 1; i <= 5; i++) log.record("e" + i);

        assertEquals(Arrays.asList(
                "2026-12-27T14:03:05.123+07:00 e3",
                "2026-12-27T14:03:05.123+07:00 e4",
                "2026-12-27T14:03:05.123+07:00 e5"), log.lines());
    }

    /** A new process (or a reboot) reads the same entries back, in order, still capped. */
    @Test public void reloadFromStorageKeepsOrderAndCap() {
        MemoryStorage storage = new MemoryStorage();
        EventLog first = new EventLog(storage, 3, () -> T0, HANOI);
        for (int i = 1; i <= 5; i++) first.record("e" + i);

        EventLog second = new EventLog(storage, 3, () -> T0, HANOI);
        second.record("e6");

        assertEquals(Arrays.asList(
                "2026-12-27T14:03:05.123+07:00 e4",
                "2026-12-27T14:03:05.123+07:00 e5",
                "2026-12-27T14:03:05.123+07:00 e6"), second.lines());
    }

    /** The guard runs for days: storage must stay bounded however many events arrive. */
    @Test public void storageNeverGrowsPastTwiceTheCap() {
        MemoryStorage storage = new MemoryStorage();
        EventLog log = new EventLog(storage, 10, () -> T0, HANOI);
        for (int i = 0; i < 1000; i++) {
            log.record("e" + i);
            assertTrue(storage.stored.size() <= 20);
        }
        assertEquals("2026-12-27T14:03:05.123+07:00 e999", storage.stored.get(storage.stored.size() - 1));
    }

    @Test public void clearLeavesOnlyTheClearedLineAlsoAfterReload() {
        MemoryStorage storage = new MemoryStorage();
        EventLog log = new EventLog(storage, 500, () -> T0, HANOI);
        log.record("e1");
        log.record("e2");
        log.clear();

        List<String> expected = Arrays.asList("2026-12-27T14:03:05.123+07:00 log_cleared");
        assertEquals(expected, log.lines());
        assertEquals(expected, new EventLog(storage, 500, () -> T0, HANOI).lines());
    }

    @Test public void reportHasHeaderThenEntriesNewestLast() {
        long[] now = {T0};
        EventLog log = new EventLog(new MemoryStorage(), 500, () -> now[0], HANOI);
        log.record("boot", "action", "BOOT_COMPLETED");
        now[0] += 60_000;
        log.record("service_created");

        assertEquals(""
                + "[event log]\n"
                + "app_version: 2.0.2 (34)\n"
                + "entries: 2\n"
                + "oldest: 2026-12-27T14:03:05.123+07:00\n"
                + "newest: 2026-12-27T14:04:05.123+07:00\n"
                + "\n"
                + "2026-12-27T14:03:05.123+07:00 boot action=BOOT_COMPLETED\n"
                + "2026-12-27T14:04:05.123+07:00 service_created\n", log.report("2.0.2 (34)"));
    }

    @Test public void emptyReportSaysNone() {
        EventLog log = new EventLog(new MemoryStorage(), 500, () -> T0, HANOI);
        assertEquals(""
                + "[event log]\n"
                + "app_version: unknown\n"
                + "entries: 0\n"
                + "oldest: none\n"
                + "newest: none\n", log.report(null));
    }

    @Test public void repairThatChangedShowsPresenceAndCountBeforeAndAfter() {
        String[] details = EventLog.repairDetails("observer",
                new SettingsGuard.Result(true, true, "com.tencent.mm,com.android.vending",
                        "com.tencent.mm,com.android.vending,com.google.android.gms", null, "Repaired"),
                "com.google.android.gms");
        assertEquals("2026-12-27T14:03:05.123+07:00 repair trigger=observer outcome=repaired"
                        + " required=absent->present count=2->3",
                EventLog.formatLine(T0, HANOI, "repair", details));
    }

    @Test public void repairThatFoundNothingIsUnchanged() {
        String[] details = EventLog.repairDetails("fallback",
                new SettingsGuard.Result(true, false, "a,com.google.android.gms",
                        "a,com.google.android.gms", null, "Already protected"),
                "com.google.android.gms");
        assertEquals("2026-12-27T14:03:05.123+07:00 repair trigger=fallback outcome=unchanged count=2",
                EventLog.formatLine(T0, HANOI, "repair", details));
    }

    @Test public void failedRepairCarriesItsReason() {
        String[] details = EventLog.repairDetails("manual",
                new SettingsGuard.Result(false, false, null, null, "no_permission", "Missing"),
                "com.google.android.gms");
        assertEquals("2026-12-27T14:03:05.123+07:00 repair trigger=manual outcome=failed"
                        + " reason=no_permission required=absent count=0",
                EventLog.formatLine(T0, HANOI, "repair", details));
    }

    /** Blank and doubled commas are not entries. */
    @Test public void whitelistEntryCountIgnoresBlanks() {
        assertEquals(0, SettingsGuard.countEntries(null));
        assertEquals(0, SettingsGuard.countEntries(" , "));
        assertEquals(2, SettingsGuard.countEntries("a,, b ,"));
    }

    @Test public void crashShowsThreadClassMessageAndTopFrames() {
        IllegalStateException e = new IllegalStateException("boom");
        e.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.reed.fcmguard.A", "run", "A.java", 10),
                new StackTraceElement("com.reed.fcmguard.B", "go", "B.java", 20),
                new StackTraceElement("android.os.Handler", "dispatch", null, -1),
                new StackTraceElement("android.os.Looper", "loop", "Looper.java", 1)});
        assertEquals("2026-12-27T14:03:05.123+07:00 crash thread=main"
                        + " class=java.lang.IllegalStateException msg=boom"
                        + " at=com.reed.fcmguard.A.run:10|com.reed.fcmguard.B.go:20|android.os.Handler.dispatch",
                EventLog.formatLine(T0, HANOI, "crash", EventLog.crashDetails("main", e, 3)));
    }

    /** A huge exception message must not turn one crash into a wall of text. */
    @Test public void crashMessageIsCappedAt300Chars() {
        StringBuilder msg = new StringBuilder();
        for (int i = 0; i < 1000; i++) msg.append('x');
        String[] details = EventLog.crashDetails("main", new IllegalStateException(msg.toString()), 0);
        StringBuilder expected = new StringBuilder();
        for (int i = 0; i < 300; i++) expected.append('x');
        expected.append("...");
        assertEquals(expected.toString(), details[5]);
    }

    @Test public void negativeOffsetsAreSigned() {
        assertEquals("2026-12-26T21:33:05.123-09:30 app_opened",
                EventLog.formatLine(T0, TimeZone.getTimeZone("GMT-09:30"), "app_opened"));
    }

    /** Stands in for the app-private file: what was written is what a new process reads. */
    static final class MemoryStorage implements EventLog.Storage {
        final List<String> stored = new ArrayList<>();

        @Override public List<String> load() { return new ArrayList<>(stored); }
        @Override public void append(String line) { stored.add(line); }
        @Override public void replace(List<String> lines) {
            stored.clear();
            stored.addAll(lines);
        }
    }
}
