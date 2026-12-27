# 02: A Tone type for status colours and severity

**What to build:** Every place that colours something by state (good / warning / bad / neutral) gets its background colour, text colour and severity rank from one Tone type instead of int constants and repeated if-cascades. That covers the status-card tiles, the Autostart badge in the FCM app list (text colour and badge background), and both severity orderings (the status tiles' "most severe first" and the FCM app list's attention ranking). While here, rename the tile-binding function so its name says it binds a tile, not a row. Nothing the user sees changes.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] No int tone constants remain; status tiles carry a Tone
- [ ] The state→colour mapping (background attr, text attr) is defined once, on Tone, and the status tiles and the Autostart badge both use it
- [ ] Severity ordering is defined once, on Tone; the status-tile sort and the FCM app list attention ranking both use it
- [ ] An Autostart status maps to a Tone in one place (enabled → good, partial → warning, disabled → bad, unknown → warning for FCM Guard's own tile, as decided on 2026-12-27)
- [ ] The tile-binding function is renamed to reflect that it binds a tile
- [ ] Status-tile unit tests are expressed in Tone and still pass (every bad tile has an action; missing required item offers Protect now; unreadable Autostart is a warning that opens Autostart settings; most severe first)
- [ ] Emulator screenshots of the status card (healthy, needs-attention, unknown-Autostart states) and the scanned FCM app list are pixel-identical to a baseline captured before the change
