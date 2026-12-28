package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class ReportedAppsTest {
    /** Whitelist first in stored order, duplicates dropped, then the installed messaging apps. */
    @Test public void whitelistInOrderThenInstalledExtrasNotAlreadyListed() {
        List<String> whitelist = Arrays.asList("com.microsoft.teams", "com.google.android.gm",
                "com.microsoft.teams", "com.google.android.gms");
        List<String> picked = ReportedApps.pick(whitelist, pkg -> !pkg.equals("com.facebook.orca"));
        assertEquals(Arrays.asList("com.microsoft.teams", "com.google.android.gm",
                "com.google.android.gms", "com.zing.zalo"), picked);
    }

    /** Whitelisted apps are always listed (installed or not); extras only when installed. */
    @Test public void extrasThatAreNotInstalledAreLeftOut() {
        List<String> picked = ReportedApps.pick(Collections.singletonList("com.gone.app"), pkg -> false);
        assertEquals(Collections.singletonList("com.gone.app"), picked);
    }

    @Test public void unreadableWhitelistStillListsTheInstalledExtras() {
        assertEquals(Arrays.asList("com.zing.zalo", "com.facebook.orca", "com.google.android.gm"),
                ReportedApps.pick(null, pkg -> true));
    }
}
