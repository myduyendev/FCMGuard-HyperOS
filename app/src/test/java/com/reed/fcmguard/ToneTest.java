package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;

import com.reed.fcmguard.AutostartStatusReader.Status;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ToneTest {
    /** FCM app list badge: an unreadable state is neutral grey. */
    @Test public void autostartStatusMapsToTone() {
        assertEquals(Tone.GOOD, Tone.ofListedAppAutostart(Status.ENABLED));
        assertEquals(Tone.WARN, Tone.ofListedAppAutostart(Status.PARTIAL));
        assertEquals(Tone.BAD, Tone.ofListedAppAutostart(Status.DISABLED));
        assertEquals(Tone.NEUTRAL, Tone.ofListedAppAutostart(Status.UNKNOWN));
    }

    /**
     * FCM Guard's own tile (decision 2026-12-27): unreadable is a yellow "check it". A partial
     * grant is red there, as shipped in 2.0.1.
     */
    @Test public void ownAutostartUnknownIsAWarning() {
        assertEquals(Tone.GOOD, Tone.ofOwnAutostart(Status.ENABLED));
        assertEquals(Tone.BAD, Tone.ofOwnAutostart(Status.PARTIAL));
        assertEquals(Tone.BAD, Tone.ofOwnAutostart(Status.DISABLED));
        assertEquals(Tone.WARN, Tone.ofOwnAutostart(Status.UNKNOWN));
    }

    /** Status tiles and the FCM app list both put red first, then yellow, grey, green. */
    @Test public void mostSevereFirst() {
        List<Tone> tones = new ArrayList<>(Arrays.asList(Tone.GOOD, Tone.NEUTRAL, Tone.WARN, Tone.BAD));
        Collections.sort(tones, Tone.MOST_SEVERE_FIRST);
        assertEquals(Arrays.asList(Tone.BAD, Tone.WARN, Tone.NEUTRAL, Tone.GOOD), tones);
    }

    /** One colour pair per tone, shared by the status tiles and the Autostart badge. */
    @Test public void eachToneHasItsBackgroundAndTextColour() {
        assertEquals(R.attr.pal_status_value_green_bg, Tone.GOOD.backgroundAttr);
        assertEquals(R.attr.pal_badge_text_green, Tone.GOOD.textAttr);
        assertEquals(R.attr.pal_status_value_yellow_bg, Tone.WARN.backgroundAttr);
        assertEquals(R.attr.pal_badge_text_yellow, Tone.WARN.textAttr);
        assertEquals(R.attr.pal_status_value_red_bg, Tone.BAD.backgroundAttr);
        assertEquals(R.attr.pal_badge_text_red, Tone.BAD.textAttr);
        assertEquals(R.attr.pal_status_value_neutral_bg, Tone.NEUTRAL.backgroundAttr);
        assertEquals(R.attr.pal_badge_text_neutral, Tone.NEUTRAL.textAttr);
    }
}
