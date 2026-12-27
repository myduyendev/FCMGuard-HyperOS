package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

public class PalettesTest {
    /** Theme panel order: Classic, HyperOS Blue, Guardian Teal, Indigo Dusk, Google Classic,
     *  Sakura, Sunset Amber, Graphite, Aurora. Ids are what saved preferences hold. */
    @Test public void nineThemesInPanelOrder() {
        List<String> ids = new ArrayList<>();
        List<Integer> names = new ArrayList<>();
        for (Palettes.Palette p : Palettes.ALL) {
            ids.add(p.id);
            names.add(p.nameRes);
        }
        assertEquals(Arrays.asList("classic", "hyper_blue", "guardian_teal", "indigo_dusk",
                "google", "sakura", "sunset_amber", "graphite", "aurora"), ids);
        assertEquals(Arrays.asList(R.string.palette_classic, R.string.palette_hyper_blue,
                R.string.palette_guardian_teal, R.string.palette_indigo_dusk,
                R.string.palette_google, R.string.palette_sakura, R.string.palette_sunset_amber,
                R.string.palette_graphite, R.string.palette_aurora), names);
    }

    @Test public void idsAndStylesAreUnique() {
        Set<String> ids = new HashSet<>();
        Set<Integer> styles = new HashSet<>();
        for (Palettes.Palette p : Palettes.ALL) {
            assertTrue("duplicate id " + p.id, ids.add(p.id));
            assertTrue("duplicate style for " + p.id, styles.add(p.style));
        }
    }

    /** A theme saved before an upgrade is restored by its id. */
    @Test public void savedIdFindsItsPalette() {
        Palettes.Palette sakura = Palettes.byId("sakura");
        assertEquals("sakura", sakura.id);
        assertEquals(R.style.Palette_Sakura, sakura.style);
    }

    @Test public void unknownOrMissingIdFallsBackToClassic() {
        assertEquals("classic", Palettes.DEFAULT.id);
        assertSame(Palettes.DEFAULT, Palettes.byId("no_such_theme"));
        assertSame(Palettes.DEFAULT, Palettes.byId(null));
        assertSame(Palettes.DEFAULT, Palettes.byId(""));
    }
}
