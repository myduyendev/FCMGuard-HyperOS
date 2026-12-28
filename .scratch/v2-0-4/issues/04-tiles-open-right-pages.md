# 04: Status tiles open the right HyperOS pages

**What to build:** The "FCM Guard autostart" and "FCM Guard whitelist" tiles open MIUI's "Other permissions" page on HyperOS 4 instead of the Autostart page / the app's battery saver page. The autostart tile tries known Autostart activities in order, then app details; the battery tile tries the per-app battery saver page (`com.miui.powerkeeper/.ui.HiddenAppsConfigActivity` with `package_name` / `package_label`, then HyperOS equivalents), then Android's battery optimisation / app details pages. Every launch logs `settings_opened target=autostart|battery component=<pkg/cls or action> ok=true|false` so the next real-device log shows which one worked. The candidate list lives in one pure, tested place.

**Blocked by:** None (can start immediately)

**Status:** done (device verification pending)

- [x] Candidate lists (order, components, extras) are a pure, JVM-tested class
- [x] The autostart tile no longer starts with the "Other permissions" editor
- [x] Each attempt that resolves logs `settings_opened` with ok=true|false; nothing resolving logs `component=none ok=false`
- [x] No new permissions
- [x] Unit tests, assembleDebug and assembleRelease pass
