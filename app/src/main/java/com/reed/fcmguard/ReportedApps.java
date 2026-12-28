package com.reed.fcmguard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Which apps the diagnostics report describes one by one: every whitelist entry, so a
 * report shows how each protected app is treated, plus the messaging apps users compare
 * against each other when one of them misses notifications.
 */
final class ReportedApps {
    /** Always described when installed, whitelisted or not. */
    static final List<String> EXTRAS = Arrays.asList(
            "com.zing.zalo", "com.facebook.orca", "com.google.android.gm");

    interface Installed {
        boolean test(String packageName);
    }

    private ReportedApps() {}

    /**
     * The whitelist in stored order (duplicates dropped; installed or not), then each
     * extra that is installed and not already listed.
     *
     * @param whitelist the stored entries; null when the setting could not be read
     */
    static List<String> pick(List<String> whitelist, Installed installed) {
        Set<String> out = new LinkedHashSet<>();
        if (whitelist != null) out.addAll(whitelist);
        for (String extra : EXTRAS) {
            if (!out.contains(extra) && installed.test(extra)) out.add(extra);
        }
        return new ArrayList<>(out);
    }
}
