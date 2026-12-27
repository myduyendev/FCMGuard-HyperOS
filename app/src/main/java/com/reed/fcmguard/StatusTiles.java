package com.reed.fcmguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The status card's tiles for one snapshot of the device state: label, value, tone and the
 * action that fixes the tile. Every red tile has an action. The list is ordered most
 * severe first (stable), so the tile left on top of the collapsed stack is the one that
 * needs attention.
 */
final class StatusTiles {
    static final int TONE_GOOD = 0;
    static final int TONE_WARN = 1;
    static final int TONE_BAD = 2;
    static final int TONE_NEUTRAL = 3;

    /** What tapping a tile does. */
    enum Action { OPEN_WRITE_SETTINGS, PROTECT_NOW, OPEN_OWN_BATTERY, OPEN_OWN_AUTOSTART }

    static final class State {
        final boolean canWrite;
        final boolean protectionEnabled;
        final boolean requiredItemPresent;
        final boolean visibleForeground;
        final boolean selfWhitelisted;
        final AutostartStatusReader.Status selfAutostart;

        State(boolean canWrite, boolean protectionEnabled, boolean requiredItemPresent,
                boolean visibleForeground, boolean selfWhitelisted,
                AutostartStatusReader.Status selfAutostart) {
            this.canWrite = canWrite;
            this.protectionEnabled = protectionEnabled;
            this.requiredItemPresent = requiredItemPresent;
            this.visibleForeground = visibleForeground;
            this.selfWhitelisted = selfWhitelisted;
            this.selfAutostart = selfAutostart;
        }
    }

    static final class Item {
        final int labelRes;
        final int valueRes;
        final int tone;
        final Action action;

        Item(int labelRes, int valueRes, int tone, Action action) {
            this.labelRes = labelRes;
            this.valueRes = valueRes;
            this.tone = tone;
            this.action = action;
        }
    }

    private StatusTiles() {}

    static List<Item> build(State s) {
        List<Item> items = new ArrayList<>();
        items.add(new Item(R.string.status_label_permission,
                s.canWrite ? R.string.status_value_granted : R.string.status_value_not_granted,
                s.canWrite ? TONE_GOOD : TONE_BAD,
                s.canWrite ? null : Action.OPEN_WRITE_SETTINGS));
        items.add(new Item(R.string.status_label_protection,
                s.protectionEnabled ? R.string.status_value_enabled : R.string.status_value_disabled,
                s.protectionEnabled ? TONE_GOOD : TONE_WARN, null));
        items.add(new Item(R.string.status_label_required_item,
                s.requiredItemPresent ? R.string.status_value_yes : R.string.status_value_no,
                s.requiredItemPresent ? TONE_GOOD : TONE_BAD,
                s.requiredItemPresent ? null : Action.PROTECT_NOW));
        items.add(new Item(R.string.status_label_background_mode,
                s.visibleForeground ? R.string.status_value_foreground : R.string.status_value_quiet,
                s.visibleForeground ? TONE_GOOD : TONE_WARN, null));
        items.add(new Item(R.string.status_label_self_whitelist,
                s.selfWhitelisted ? R.string.status_value_yes : R.string.status_value_no,
                s.selfWhitelisted ? TONE_GOOD : TONE_BAD,
                s.selfWhitelisted ? null : Action.OPEN_OWN_BATTERY));
        int autostartTone = autostartTone(s.selfAutostart);
        items.add(new Item(R.string.status_label_self_autostart,
                autostartText(s.selfAutostart), autostartTone,
                autostartTone == TONE_GOOD ? null : Action.OPEN_OWN_AUTOSTART));
        Collections.sort(items, (x, y) -> Integer.compare(severity(x.tone), severity(y.tone)));
        return items;
    }

    /** An unreadable Autostart state is a yellow "check it", not a red failure. */
    private static int autostartTone(AutostartStatusReader.Status status) {
        if (status == AutostartStatusReader.Status.ENABLED) return TONE_GOOD;
        if (status == AutostartStatusReader.Status.UNKNOWN) return TONE_WARN;
        return TONE_BAD;
    }

    static int autostartText(AutostartStatusReader.Status status) {
        if (status == AutostartStatusReader.Status.ENABLED) return R.string.autostart_enabled;
        if (status == AutostartStatusReader.Status.PARTIAL) return R.string.autostart_partial;
        if (status == AutostartStatusReader.Status.DISABLED) return R.string.autostart_disabled;
        return R.string.autostart_unknown;
    }

    private static int severity(int tone) {
        if (tone == TONE_BAD) return 0;
        if (tone == TONE_WARN) return 1;
        if (tone == TONE_NEUTRAL) return 2;
        return 3;
    }
}
