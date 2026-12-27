package com.reed.fcmguard;

/**
 * Whether the guard service is running in this process and since when, as the service
 * itself reports it (set in onStartCommand, cleared in onDestroy), so the diagnostics
 * report does not have to infer it. Thread-safe: the service writes on the main thread,
 * the report reads on a background thread.
 */
final class GuardRunState {
    /** The one the service writes and the report reads. */
    static final GuardRunState SERVICE = new GuardRunState();

    private Long runningSince;

    /** Idempotent: a repeated start keeps the first start time. */
    synchronized void started(long nowMillis) {
        if (runningSince == null) runningSince = nowMillis;
    }

    synchronized void stopped() {
        runningSince = null;
    }

    synchronized boolean isRunning() {
        return runningSince != null;
    }

    /** Wall-clock millis of the first start since the last stop; null when not running. */
    synchronized Long runningSince() {
        return runningSince;
    }
}
