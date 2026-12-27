package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.reed.fcmguard.AutostartStatusReader.Status;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

public class FcmAppScanTest {
    /** Stands in for PackageManager + AppOps: a fixed app list and a mutable Autostart table. */
    private static final class FakeDevice implements FcmAppScan.Device {
        final List<FcmAppScanner.AppEntry> apps = new ArrayList<>();
        final Map<String, Status> autostart = new HashMap<>();

        FakeDevice app(String label, Status status) {
            apps.add(new FcmAppScanner.AppEntry("pkg." + label, label, apps.size()));
            autostart.put("pkg." + label, status);
            return this;
        }

        @Override public List<FcmAppScanner.AppEntry> findFcmApps() {
            return new ArrayList<>(apps);
        }

        @Override public Status readAutostart(FcmAppScanner.AppEntry app) {
            return autostart.get(app.packageName);
        }
    }

    /** Holds tasks until the test runs them, like a real background thread would. */
    private static final class QueuedExecutor implements Executor {
        final ArrayDeque<Runnable> tasks = new ArrayDeque<>();

        @Override public void execute(Runnable task) {
            tasks.add(task);
        }

        void runAll() {
            while (!tasks.isEmpty()) tasks.poll().run();
        }
    }

    private static final Executor DIRECT = Runnable::run;

    private static final class RecordingListener implements FcmAppScan.Listener {
        FcmAppScan.Result finished;
        FcmAppScan.Result changed;
        int finishedCalls;

        @Override public void onScanFinished(FcmAppScan.Result result) {
            finished = result;
            finishedCalls++;
        }

        @Override public void onStatusesChanged(FcmAppScan.Result result) {
            changed = result;
        }
    }

    private static List<String> labels(FcmAppScan.Result result) {
        List<String> labels = new ArrayList<>();
        for (FcmAppScan.Row row : result.rows) labels.add(row.app.label);
        return labels;
    }

    @Test public void resultsListMostAttentionFirstKeepingScanOrderWithinATone() {
        FakeDevice device = new FakeDevice()
                .app("Alpha", Status.ENABLED)
                .app("Bravo", Status.UNKNOWN)
                .app("Charlie", Status.PARTIAL)
                .app("Delta", Status.DISABLED)
                .app("Echo", Status.ENABLED)
                .app("Foxtrot", Status.DISABLED);
        RecordingListener listener = new RecordingListener();

        new FcmAppScan(device, DIRECT, DIRECT).start(listener);

        // Disabled (red), then Partial (yellow), Unknown (grey), Enabled (green).
        assertEquals(Arrays.asList("Delta", "Foxtrot", "Charlie", "Bravo", "Alpha", "Echo"),
                labels(listener.finished));
        assertEquals(Status.DISABLED, listener.finished.rows.get(0).status);
        assertEquals(2, listener.finished.enabledCount);
        assertEquals(3, listener.finished.attentionCount); // Disabled or Partial.
        assertEquals(1, listener.finished.unknownCount);
    }

    @Test public void aScanSupersededByANewerScanIsDropped() {
        FakeDevice device = new FakeDevice().app("Alpha", Status.ENABLED);
        QueuedExecutor background = new QueuedExecutor();
        RecordingListener listener = new RecordingListener();
        FcmAppScan scan = new FcmAppScan(device, background, DIRECT);

        scan.start(listener);
        device.app("Bravo", Status.DISABLED);
        scan.start(listener);
        background.runAll();

        assertEquals(1, listener.finishedCalls);
        assertEquals(Arrays.asList("Bravo", "Alpha"), labels(listener.finished));
    }

    @Test public void aCancelledScanIsDropped() {
        FakeDevice device = new FakeDevice().app("Alpha", Status.ENABLED);
        QueuedExecutor background = new QueuedExecutor();
        RecordingListener listener = new RecordingListener();
        FcmAppScan scan = new FcmAppScan(device, background, DIRECT);

        scan.start(listener);
        scan.cancel();
        background.runAll();

        assertNull(listener.finished);
    }

    @Test public void cancellingAScanMidFlightStopsItCountingAsScanning() {
        FakeDevice device = new FakeDevice().app("Alpha", Status.ENABLED);
        QueuedExecutor background = new QueuedExecutor();
        FcmAppScan scan = new FcmAppScan(device, background, DIRECT);

        scan.start(new RecordingListener());
        assertTrue(scan.isScanning());
        scan.cancel();
        assertFalse(scan.isScanning());

        background.runAll(); // The dropped scan finishing must not revive it.
        assertFalse(scan.isScanning());
    }

    @Test public void aRecheckSupersededByANewerRecheckIsDropped() {
        FakeDevice device = new FakeDevice()
                .app("Alpha", Status.ENABLED)
                .app("Bravo", Status.ENABLED);
        QueuedExecutor background = new QueuedExecutor();
        QueuedExecutor ui = new QueuedExecutor();
        RecordingListener listener = new RecordingListener();
        FcmAppScan scan = new FcmAppScan(device, background, ui);
        scan.start(listener);
        background.runAll();
        ui.runAll();

        device.autostart.put("pkg.Bravo", Status.DISABLED);
        scan.recheck(listener);
        background.runAll();
        Runnable staleDelivery = ui.tasks.poll();
        device.autostart.put("pkg.Bravo", Status.ENABLED);
        device.autostart.put("pkg.Alpha", Status.PARTIAL);
        scan.recheck(listener);
        background.runAll();
        ui.runAll();
        staleDelivery.run(); // The older re-check lands last; it must not win.

        assertEquals(Arrays.asList("Alpha", "Bravo"), labels(listener.changed));
        assertEquals(Status.PARTIAL, listener.changed.rows.get(0).status);
        assertEquals(Status.ENABLED, listener.changed.rows.get(1).status);
    }

    @Test public void aRecheckThatFindsNoChangeReportsNothing() {
        FakeDevice device = new FakeDevice().app("Alpha", Status.ENABLED);
        RecordingListener listener = new RecordingListener();
        FcmAppScan scan = new FcmAppScan(device, DIRECT, DIRECT);
        scan.start(listener);

        scan.recheck(listener);

        assertNull(listener.changed);
        assertTrue(scan.hasApps());
    }
}
