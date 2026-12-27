# 02: A Tone type for status colours and severity

**What to build:** Every place that colours something by state (good / warning / bad / neutral) gets its background colour, text colour and severity rank from one Tone type instead of int constants and repeated if-cascades. That covers the status-card tiles, the Autostart badge in the FCM app list (text colour and badge background), and both severity orderings (the status tiles' "most severe first" and the FCM app list's attention ranking). While here, rename the tile-binding function so its name says it binds a tile, not a row. Nothing the user sees changes.

**Blocked by:** None (can start immediately)

**Status:** done

- [x] No int tone constants remain; status tiles carry a Tone
- [x] The state→colour mapping (background attr, text attr) is defined once, on Tone, and the status tiles and the Autostart badge both use it
- [x] Severity ordering is defined once, on Tone; the status-tile sort and the FCM app list attention ranking both use it
- [x] Autostart status → Tone is defined on Tone only: listed apps (enabled good, partial warning, disabled bad, unknown neutral) and FCM Guard's own tile (unknown warning per 2026-12-27; partial kept red as shipped, to keep the screen unchanged)
- [x] The tile-binding function is renamed to reflect that it binds a tile
- [x] Status-tile unit tests are expressed in Tone and still pass (every bad tile has an action; missing required item offers Protect now; unreadable Autostart is a warning that opens Autostart settings; most severe first)
- [x] Emulator screenshots of the status card (healthy, needs-attention, unknown-Autostart states) and the scanned FCM app list are pixel-identical to a baseline captured before the change
