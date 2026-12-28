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
    /** What tapping a tile does. */
    enum Action { OPEN_WRITE_SETTINGS, PROTECT_NOW, OPEN_OWN_BATTERY, OPEN_OWN_AUTOSTART, OPEN_NOTIFICATION_SETTINGS }

    static final class State {
        final boolean canWrite;
        final boolean protectionEnabled;
        final boolean requiredItemPresent;
        final boolean visibleForeground;
        final boolean selfWhitelisted;
        final AutostartStatusReader.Status selfAutostart;
        /** See {@link #notificationHidden}. */
        final boolean notificationHidden;

        State(boolean canWrite, boolean protectionEnabled, boolean requiredItemPresent,
                boolean visibleForeground, boolean selfWhitelisted,
                AutostartStatusReader.Status selfAutostart, boolean notificationHidden) {
            this.canWrite = canWrite;
            this.protectionEnabled = protectionEnabled;
            this.requiredItemPresent = requiredItemPresent;
            this.visibleForeground = visibleForeground;
            this.selfWhitelisted = selfWhitelisted;
            this.selfAutostart = selfAutostart;
            this.notificationHidden = notificationHidden;
        }
    }

    static final class Item {
        final int labelRes;
        final int valueRes;
        final Tone tone;
        final Action action;

        Item(int labelRes, int valueRes, Tone tone, Action action) {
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
                s.canWrite ? Tone.GOOD : Tone.BAD,
                s.canWrite ? null : Action.OPEN_WRITE_SETTINGS));
        items.add(new Item(R.string.status_label_protection,
                s.protectionEnabled ? R.string.status_value_enabled : R.string.status_value_disabled,
                s.protectionEnabled ? Tone.GOOD : Tone.WARN, null));
        items.add(new Item(R.string.status_label_required_item,
                s.requiredItemPresent ? R.string.status_value_yes : R.string.status_value_no,
                s.requiredItemPresent ? Tone.GOOD : Tone.BAD,
                s.requiredItemPresent ? null : Action.PROTECT_NOW));
        if (s.notificationHidden) {
            items.add(new Item(R.string.status_label_background_mode,
                    R.string.status_value_notification_off, Tone.WARN, Action.OPEN_NOTIFICATION_SETTINGS));
        } else {
            items.add(new Item(R.string.status_label_background_mode,
                    s.visibleForeground ? R.string.status_value_foreground : R.string.status_value_quiet,
                    s.visibleForeground ? Tone.GOOD : Tone.WARN, null));
        }
        items.add(new Item(R.string.status_label_self_whitelist,
                s.selfWhitelisted ? R.string.status_value_yes : R.string.status_value_no,
                s.selfWhitelisted ? Tone.GOOD : Tone.BAD,
                s.selfWhitelisted ? null : Action.OPEN_OWN_BATTERY));
        Tone autostartTone = Tone.ofOwnAutostart(s.selfAutostart);
        items.add(new Item(R.string.status_label_self_autostart,
                autostartText(s.selfAutostart), autostartTone,
                autostartTone == Tone.GOOD ? null : Action.OPEN_OWN_AUTOSTART));
        Collections.sort(items, (x, y) -> Tone.MOST_SEVERE_FIRST.compare(x.tone, y.tone));
        return items;
    }

    /**
     * The guard should show its notification (protection and the persistent pref on) but
     * Android will not: the channel is blocked or app notifications are off.
     */
    static boolean notificationHidden(boolean protectionEnabled, boolean persistentPref, boolean canShow) {
        return protectionEnabled && persistentPref && !canShow;
    }

    static int autostartText(AutostartStatusReader.Status status) {
        if (status == AutostartStatusReader.Status.ENABLED) return R.string.autostart_enabled;
        if (status == AutostartStatusReader.Status.PARTIAL) return R.string.autostart_partial;
        if (status == AutostartStatusReader.Status.DISABLED) return R.string.autostart_disabled;
        return R.string.autostart_unknown;
    }
}
