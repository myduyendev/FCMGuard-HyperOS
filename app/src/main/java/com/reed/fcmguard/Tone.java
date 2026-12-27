package com.reed.fcmguard;

import java.util.Comparator;

/** How something is coloured by its state: good (green), warn (yellow), bad (red), neutral (grey). */
enum Tone {
    GOOD(R.attr.pal_status_value_green_bg, R.attr.pal_badge_text_green, 3),
    WARN(R.attr.pal_status_value_yellow_bg, R.attr.pal_badge_text_yellow, 1),
    BAD(R.attr.pal_status_value_red_bg, R.attr.pal_badge_text_red, 0),
    NEUTRAL(R.attr.pal_status_value_neutral_bg, R.attr.pal_badge_text_neutral, 2);

    /** Red, then yellow, grey, green. */
    static final Comparator<Tone> MOST_SEVERE_FIRST =
            (x, y) -> Integer.compare(x.severityRank, y.severityRank);

    /** Theme attr of the tinted background behind a tile or badge. */
    final int backgroundAttr;
    /** Theme attr of the text (and chevron) drawn on that background. */
    final int textAttr;
    private final int severityRank;

    Tone(int backgroundAttr, int textAttr, int severityRank) {
        this.backgroundAttr = backgroundAttr;
        this.textAttr = textAttr;
        this.severityRank = severityRank;
    }

    /** An Autostart state as the FCM app list shows it: unreadable is neutral. */
    static Tone ofListedAppAutostart(AutostartStatusReader.Status status) {
        if (status == AutostartStatusReader.Status.ENABLED) return GOOD;
        if (status == AutostartStatusReader.Status.PARTIAL) return WARN;
        if (status == AutostartStatusReader.Status.DISABLED) return BAD;
        return NEUTRAL;
    }

    /**
     * FCM Guard's own Autostart tile: unreadable is a yellow "check it" (decision 2026-12-27),
     * and a partial grant is red (as shipped in 2.0.1).
     */
    static Tone ofOwnAutostart(AutostartStatusReader.Status status) {
        if (status == AutostartStatusReader.Status.UNKNOWN) return WARN;
        if (status == AutostartStatusReader.Status.PARTIAL) return BAD;
        return ofListedAppAutostart(status);
    }
}
