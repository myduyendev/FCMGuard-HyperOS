package com.reed.fcmguard;

import android.content.Context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * The "Scan FCM apps" pipeline: find installed FCM/GCM apps, read each one's Autostart
 * state, re-read those states on request, and drop the result of any scan or re-check
 * that a newer one (or {@link #cancel()}) superseded.
 *
 * Device queries run on the background executor; results and all state changes happen on
 * the UI executor. Call every method from the UI thread.
 */
final class FcmAppScan {
    /** The Android-bound queries. Both are binder calls, so they only run in the background. */
    interface Device {
        List<FcmAppScanner.AppEntry> findFcmApps();

        AutostartStatusReader.Status readAutostart(FcmAppScanner.AppEntry app);
    }

    /** Called on the UI executor. */
    interface Listener {
        /** A fresh scan finished; {@code result.rows} may be empty. */
        void onScanFinished(Result result);

        /** A re-check found at least one Autostart state that changed. */
        void onStatusesChanged(Result result);
    }

    static final class Row {
        final FcmAppScanner.AppEntry app;
        final AutostartStatusReader.Status status;

        Row(FcmAppScanner.AppEntry app, AutostartStatusReader.Status status) {
            this.app = app;
            this.status = status;
        }
    }

    static final class Result {
        /** Most attention first (Disabled, Partial, Unknown, Enabled); scan order within each. */
        final List<Row> rows;
        final int enabledCount;
        /** Disabled or Partial. */
        final int attentionCount;
        final int unknownCount;

        Result(List<FcmAppScanner.AppEntry> apps, AutostartStatusReader.Status[] statuses) {
            List<Row> rows = new ArrayList<>(apps.size());
            int enabled = 0;
            int attention = 0;
            int unknown = 0;
            for (int i = 0; i < apps.size(); i++) {
                AutostartStatusReader.Status status = statuses[i];
                rows.add(new Row(apps.get(i), status));
                switch (Tone.ofListedAppAutostart(status)) {
                    case GOOD: enabled++; break;
                    case WARN: case BAD: attention++; break;
                    default: unknown++; break;
                }
            }
            // Collections.sort is stable, so the scan order (alphabetical) holds inside each
            // tone. (List.sort needs API 24.)
            Collections.sort(rows, (a, b) -> Tone.MOST_SEVERE_FIRST.compare(
                    Tone.ofListedAppAutostart(a.status), Tone.ofListedAppAutostart(b.status)));
            this.rows = Collections.unmodifiableList(rows);
            this.enabledCount = enabled;
            this.attentionCount = attention;
            this.unknownCount = unknown;
        }
    }

    private final Device device;
    private final Executor background;
    private final Executor ui;

    private int generation = 0;
    private boolean scanInFlight = false;
    private List<FcmAppScanner.AppEntry> apps;
    private AutostartStatusReader.Status[] statuses;

    FcmAppScan(Device device, Executor background, Executor ui) {
        this.device = device;
        this.background = background;
        this.ui = ui;
    }

    /** The real device: PackageManager discovery and HyperOS Autostart AppOps. */
    static Device deviceOf(Context context) {
        final Context appContext = context.getApplicationContext();
        return new Device() {
            @Override public List<FcmAppScanner.AppEntry> findFcmApps() {
                return FcmAppScanner.scan(appContext);
            }

            @Override public AutostartStatusReader.Status readAutostart(FcmAppScanner.AppEntry app) {
                return AutostartStatusReader.check(appContext, app.packageName, app.uid);
            }
        };
    }

    boolean isScanning() {
        return scanInFlight;
    }

    /** The last finished scan (with any re-checked states), or null when none ran. */
    Result lastResult() {
        return apps == null ? null : new Result(apps, statuses);
    }

    /** True when the last finished scan found at least one app. */
    boolean hasApps() {
        return apps != null && !apps.isEmpty();
    }

    /**
     * Starts a fresh scan, superseding anything in flight.
     *
     * @return false if the background executor refused the work (it was shut down)
     */
    boolean start(Listener listener) {
        final int scanGeneration = ++generation;
        scanInFlight = true;
        boolean queued = runInBackground(() -> {
            List<FcmAppScanner.AppEntry> found = device.findFcmApps();
            AutostartStatusReader.Status[] read = readStatuses(found);
            ui.execute(() -> {
                if (scanGeneration != generation) return;
                scanInFlight = false;
                apps = found;
                statuses = read;
                listener.onScanFinished(new Result(found, read));
            });
        });
        if (!queued) scanInFlight = false;
        return queued;
    }

    /**
     * Re-reads the Autostart states of the last scan's apps (HyperOS settings may have
     * changed them) and reports only if something changed. Does nothing while a scan is
     * running or when the last scan found no apps.
     */
    void recheck(Listener listener) {
        if (scanInFlight || !hasApps()) return;
        final int recheckGeneration = ++generation;
        final List<FcmAppScanner.AppEntry> scanned = apps;
        runInBackground(() -> {
            AutostartStatusReader.Status[] read = readStatuses(scanned);
            ui.execute(() -> {
                if (recheckGeneration != generation || scanned != apps) return;
                if (Arrays.equals(read, statuses)) return;
                statuses = read;
                listener.onStatusesChanged(new Result(scanned, read));
            });
        });
    }

    /** Drops whatever scan or re-check is in flight; its result will never be reported. */
    void cancel() {
        generation++;
        scanInFlight = false;
    }

    private AutostartStatusReader.Status[] readStatuses(List<FcmAppScanner.AppEntry> list) {
        AutostartStatusReader.Status[] read = new AutostartStatusReader.Status[list.size()];
        for (int i = 0; i < list.size(); i++) {
            read[i] = device.readAutostart(list.get(i));
        }
        return read;
    }

    private boolean runInBackground(Runnable task) {
        try {
            background.execute(task);
            return true;
        } catch (RejectedExecutionException ignored) {
            return false;
        }
    }
}
