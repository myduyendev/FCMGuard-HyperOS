package com.reed.fcmguard;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;

import java.lang.reflect.Method;

/**
 * Best-effort, read-only probe for Xiaomi/HyperOS Autostart AppOps.
 *
 * This class never changes AppOps. HyperOS may block these vendor-specific queries on
 * some builds; in that case callers must present UNKNOWN rather than guessing.
 *
 * Thread-safe: callers run it on a background executor so a long FCM app list never
 * blocks the UI thread.
 */
public final class AutostartStatusReader {
    private static final int OP_MIUI_AUTOSTART = 10008;
    private static final int OP_MIUI_AUTOSTART_SWITCH = 10053;

    public enum Status {
        ENABLED,
        PARTIAL,
        DISABLED,
        UNKNOWN
    }

    private static final Object METHOD_LOCK = new Object();
    private static Method checkOpNoThrow;
    private static boolean checkOpLookupDone;

    private AutostartStatusReader() {}

    public static Status check(Context context, String packageName) {
        try {
            return check(context, packageName, uidOf(context, packageName));
        } catch (Throwable ignored) {
            return Status.UNKNOWN;
        }
    }

    /** Same as {@link #check(Context, String)} but reuses a uid the caller already knows. */
    public static Status check(Context context, String packageName, int uid) {
        try {
            Query query = Query.open(context, packageName, uid);
            if (query == null) return Status.UNKNOWN;

            Integer primary = query.mode(OP_MIUI_AUTOSTART);
            Integer switchOp = query.mode(OP_MIUI_AUTOSTART_SWITCH);

            if (isAllowed(primary) && isAllowed(switchOp)) return Status.ENABLED;
            if (isIgnored(primary) && isIgnored(switchOp)) return Status.DISABLED;
            if ((isAllowed(primary) && isIgnored(switchOp)) ||
                    (isIgnored(primary) && isAllowed(switchOp))) {
                return Status.PARTIAL;
            }
            return Status.UNKNOWN;
        } catch (Throwable ignored) {
            return Status.UNKNOWN;
        }
    }

    /**
     * True when this ROM answers the vendor Autostart query at all (stock Android rejects
     * the op number). Read-only, like {@link #check}.
     */
    public static boolean isVendorQueryAvailable(Context context, String packageName) {
        try {
            Query query = Query.open(context, packageName, uidOf(context, packageName));
            return query != null && query.mode(OP_MIUI_AUTOSTART) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static int uidOf(Context context, String packageName) throws Exception {
        ApplicationInfo info = context.getPackageManager().getApplicationInfo(packageName, 0);
        return info.uid;
    }

    /** The AppOps service and the reflected checkOpNoThrow, bound to one package. */
    private static final class Query {
        private final AppOpsManager manager;
        private final Method method;
        private final int uid;
        private final String packageName;

        private Query(AppOpsManager manager, Method method, int uid, String packageName) {
            this.manager = manager;
            this.method = method;
            this.uid = uid;
            this.packageName = packageName;
        }

        /** Null when this ROM has no AppOps service or no int-op checkOpNoThrow. */
        static Query open(Context context, String packageName, int uid) {
            AppOpsManager manager = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
            Method method = checkOpMethod();
            if (manager == null || method == null) return null;
            return new Query(manager, method, uid, packageName);
        }

        /** The op's mode, or null when the ROM rejects the op. */
        Integer mode(int op) {
            return checkOp(method, manager, op, uid, packageName);
        }
    }

    private static boolean isAllowed(Integer mode) {
        return mode != null && mode == AppOpsManager.MODE_ALLOWED;
    }

    private static boolean isIgnored(Integer mode) {
        return mode != null && mode == AppOpsManager.MODE_IGNORED;
    }

    private static Integer checkOp(Method method, AppOpsManager manager, int op, int uid, String packageName) {
        try {
            Object result = method.invoke(manager, op, uid, packageName);
            return result instanceof Integer ? (Integer) result : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Xiaomi keeps these vendor AppOps outside the public SDK constants, so the int-op
     * overload is reached through reflection. The lookup is done once per process instead
     * of twice per scanned app.
     */
    private static Method checkOpMethod() {
        synchronized (METHOD_LOCK) {
            if (checkOpLookupDone) return checkOpNoThrow;
            checkOpLookupDone = true;
            try {
                checkOpNoThrow = AppOpsManager.class.getMethod(
                        "checkOpNoThrow", int.class, int.class, String.class);
            } catch (Throwable ignored) {
                try {
                    Method method = AppOpsManager.class.getDeclaredMethod(
                            "checkOpNoThrow", int.class, int.class, String.class);
                    method.setAccessible(true);
                    checkOpNoThrow = method;
                } catch (Throwable alsoIgnored) {
                    checkOpNoThrow = null;
                }
            }
            return checkOpNoThrow;
        }
    }
}
