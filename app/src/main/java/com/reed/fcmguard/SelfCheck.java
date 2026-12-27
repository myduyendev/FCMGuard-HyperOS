package com.reed.fcmguard;

/**
 * Whether FCM Guard itself is safe from being frozen by HyperOS. If it is frozen, nothing
 * repairs the whitelist when Google Play services is removed from it.
 *
 * It must be on the no-restrict whitelist (HyperOS keeps apps set to battery "No
 * restrictions" there) and its Autostart must not be off. An unreadable Autostart state
 * (ROMs that block the vendor AppOps query) does not fail the check, so those ROMs do not
 * show a permanent red headline; the Autostart tile still asks the user to check it.
 */
final class SelfCheck {
    private SelfCheck() {}

    static boolean isOk(boolean whitelisted, AutostartStatusReader.Status autostart) {
        boolean autostartOff = autostart == AutostartStatusReader.Status.DISABLED ||
                autostart == AutostartStatusReader.Status.PARTIAL;
        return whitelisted && !autostartOff;
    }
}
