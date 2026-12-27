package com.reed.fcmguard;

/**
 * The status card's headline for one snapshot of the device state. The diagnostics report
 * uses the same derivation, so a pasted report always says what the card said.
 */
enum Headline {
    PROTECTED("Protected"),
    READY("Ready"),
    ATTENTION("Needs attention");

    /** Stable English text for the diagnostics report (never translated). */
    final String reportText;

    Headline(String reportText) {
        this.reportText = reportText;
    }

    static Headline of(boolean protectionEnabled, boolean canWrite, boolean requiredItemPresent,
            boolean selfWhitelisted, AutostartStatusReader.Status selfAutostart) {
        boolean ready = canWrite && requiredItemPresent && SelfCheck.isOk(selfWhitelisted, selfAutostart);
        if (!ready) return ATTENTION;
        return protectionEnabled ? PROTECTED : READY;
    }
}
