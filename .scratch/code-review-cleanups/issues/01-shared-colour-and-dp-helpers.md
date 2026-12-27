# 01: One colour-compositing helper and one dp helper

**What to build:** The status tiles and the theme-panel previews tint their surfaces with the same "alpha-over-base" colour compositing, so they can never drift apart. Today the same compositing body exists twice (in the main page and in the theme preview view), and the dp-to-pixel conversion exists twice (main page and theme panel). Collapse each into a single shared helper used by every caller. Nothing the user sees changes.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] Exactly one implementation of alpha-over-base colour compositing remains; the status tiles and the theme previews both call it
- [ ] Exactly one dp-to-pixel helper remains; the main page and the theme panel both call it
- [ ] Unit test for the compositing helper using known-good literal colours (e.g. fully opaque tint returns the tint, fully transparent tint returns the base, a 50% case worked out by hand) — not recomputed the way the code does
- [ ] Existing unit tests pass
- [ ] Emulator screenshots of the main page and the theme panel in all 9 themes, light and dark, are pixel-identical to a baseline captured before the change
