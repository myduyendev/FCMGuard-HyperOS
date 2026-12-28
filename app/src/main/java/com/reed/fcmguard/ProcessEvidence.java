package com.reed.fcmguard;

import android.os.Build;
import android.os.Process;
import android.os.SystemClock;

/**
 * What service_created says about the process, so the event log tells "the service was
 * recreated in the same process" apart from "a new process after a kill": the pid, whether
 * the service was already created once in this process, and how old the process is.
 */
final class ProcessEvidence {
    /** Set on the first service creation in this process; a new process starts false. */
    private static boolean serviceCreatedBefore;

    private ProcessEvidence() {}

    /** Details of service_created; {@code startElapsed} is -1 when the start is unknown. */
    static String[] serviceCreated(int pid, long startElapsed, long nowElapsed, boolean createdBefore) {
        String age = startElapsed < 0 ? "unknown" : Long.toString(Math.max(0L, nowElapsed - startElapsed));
        return new String[] {"pid", Integer.toString(pid),
                "process", createdBefore ? "same" : "new",
                "process_age_ms", age};
    }

    /** The details for this process, marking it as having created the service. */
    static String[] onServiceCreated() {
        long start = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                ? Process.getStartElapsedRealtime() : -1L;
        String[] details = serviceCreated(Process.myPid(), start,
                SystemClock.elapsedRealtime(), serviceCreatedBefore);
        serviceCreatedBefore = true;
        return details;
    }
}
