# 03: Each theme is one Palette record

**What to build:** A theme is described by a single Palette value (id, style, display name) held in one ordered list, instead of three parallel arrays that must stay index-aligned. The theme panel and theme persistence read from that list. Theme preferences are opened through one accessor instead of being re-fetched in every getter and setter. Nothing the user sees changes, and a theme the user saved before the change is still restored.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] The three parallel theme arrays are replaced by one ordered list of Palette values
- [ ] The theme panel, the live previews and theme persistence all read from that list
- [ ] Theme preferences are opened through a single accessor
- [ ] Unit tests: there are exactly 9 palettes in the documented order (Classic, HyperOS Blue, Guardian Teal, Indigo Dusk, Google Classic, Sakura, Sunset Amber, Graphite, Aurora); ids are unique; looking up an unknown saved id falls back to the default palette
- [ ] Upgrade check: install the current release, pick a non-default theme, install the new build over it, and the same theme is still selected
- [ ] Emulator screenshots of the theme panel and the main page in all 9 themes, light and dark, are pixel-identical to a baseline captured before the change
