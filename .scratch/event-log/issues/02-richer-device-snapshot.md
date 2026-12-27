# 02: Richer device and app state in the Diagnostics report

**What to build:** The Diagnostics report answers the usual "why is push late on this phone" questions without a second round trip, by adding the state Android and HyperOS use to decide whether an app may run in the background. Existing report sections and keys keep their order and meaning; new keys are appended within the matching section or in new sections at the end.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Add (each read guarded; `unknown` when unavailable or the API level is too low):
- `[device]` locale, time zone, screen size in dp and density, total RAM, uptime since boot, last boot time
- `[power]` battery level and charging state, app standby bucket (API 28+), background restricted by the user (API 28+), device idle / Doze mode now
- `[guard]` guard service running now and since when (from the service itself, not inferred), persistent-notification channel importance (explains `foreground_visible: no` when the channel is blocked or lowered), notifications enabled for the app
- `[gms]` Google Play services battery state: ignoring battery optimizations, standby bucket if readable, background restricted if readable — only where readable without new permissions
- `[report]` bump format to 2

Rules: no network, no new permissions, all reads off the UI thread, pure formatter stays the only place that decides text.

- [ ] Formatter unit tests updated for format 2: new keys in the documented places, `unknown` for missing values, old keys unchanged in order and meaning
- [ ] Service-running state comes from the service (e.g. a start timestamp it sets/clears), unit-tested where it is pure
- [ ] Unit tests, assembleDebug and assembleRelease pass
- [ ] On the emulator the new fields are filled (or `unknown` where the emulator cannot supply them) and match what Android settings show
