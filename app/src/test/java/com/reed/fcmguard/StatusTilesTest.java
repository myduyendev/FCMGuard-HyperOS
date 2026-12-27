package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import com.reed.fcmguard.AutostartStatusReader.Status;
import com.reed.fcmguard.StatusTiles.Action;
import com.reed.fcmguard.StatusTiles.Item;

import org.junit.Test;

import java.util.List;

public class StatusTilesTest {
    private static StatusTiles.State healthy() {
        return new StatusTiles.State(true, true, true, true, true, Status.ENABLED);
    }

    private static Item tile(List<Item> items, int labelRes) {
        for (Item item : items) if (item.labelRes == labelRes) return item;
        throw new AssertionError("no tile " + labelRes);
    }

    /** Release notes: "A red tile opens the setting that fixes it." */
    @Test public void everyRedTileHasAnAction() {
        Status[] statuses = Status.values();
        for (int bits = 0; bits < 32; bits++) {
            for (Status autostart : statuses) {
                StatusTiles.State state = new StatusTiles.State((bits & 1) != 0, (bits & 2) != 0,
                        (bits & 4) != 0, (bits & 8) != 0, (bits & 16) != 0, autostart);
                for (Item item : StatusTiles.build(state)) {
                    if (item.tone == StatusTiles.TONE_BAD) {
                        assertNotNull("red tile " + item.labelRes + " has no action", item.action);
                    }
                }
            }
        }
    }

    @Test public void missingRequiredItemOffersProtectNow() {
        StatusTiles.State state = new StatusTiles.State(true, true, false, true, true, Status.ENABLED);
        Item item = tile(StatusTiles.build(state), R.string.status_label_required_item);
        assertEquals(StatusTiles.TONE_BAD, item.tone);
        assertEquals(Action.PROTECT_NOW, item.action);
    }

    @Test public void unreadableAutostartIsYellowAndOpensAutostartSettings() {
        StatusTiles.State state = new StatusTiles.State(true, true, true, true, true, Status.UNKNOWN);
        Item item = tile(StatusTiles.build(state), R.string.status_label_self_autostart);
        assertEquals(StatusTiles.TONE_WARN, item.tone);
        assertEquals(R.string.autostart_unknown, item.valueRes);
        assertEquals(Action.OPEN_OWN_AUTOSTART, item.action);
    }

    @Test public void mostSevereTileComesFirst() {
        StatusTiles.State state = new StatusTiles.State(true, true, true, true, false, Status.ENABLED);
        List<Item> items = StatusTiles.build(state);
        assertEquals(R.string.status_label_self_whitelist, items.get(0).labelRes);
        assertEquals(Action.OPEN_OWN_BATTERY, items.get(0).action);
    }

    @Test public void healthyDeviceHasNoActions() {
        for (Item item : StatusTiles.build(healthy())) {
            assertEquals(StatusTiles.TONE_GOOD, item.tone);
            assertEquals(null, item.action);
        }
    }
}
