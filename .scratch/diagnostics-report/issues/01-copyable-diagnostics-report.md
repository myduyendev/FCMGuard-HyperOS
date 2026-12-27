# 01: Copyable diagnostics report

**What to build:** A "Diagnostics report" entry in the Tools card opens a dialog showing a plain-text report of everything FCM Guard knows about the device and its own state, with a "Copy" button that puts the report on the clipboard. The user pastes it into a chat so a developer can compare a real HyperOS phone with the emulator run, field by field. The report is the same in every UI language (stable English keys), so reports from different phones diff cleanly.

**Blocked by:** None (can start immediately)

**Status:** done

Report content (one `key: value` per line, grouped under `[section]` headers, fixed order; unknown/unreadable values print `unknown`, never crash):
- `[report]` format version (start at 1), generated time (ISO-8601 local)
- `[app]` versionName, versionCode, build type (debug/release), signing certificate SHA-256 fingerprint (to tell an official build from a local one), installer package
- `[device]` manufacturer, model, marketing name (`ro.product.marketname`), Android release + SDK, HyperOS version (`ro.mi.os.version.name`, `ro.mi.os.version.incremental`), MIUI UI version, build incremental, region hints (`ro.miui.region`, `ro.product.mod_device`; a `_global` suffix means Global ROM), China ROM yes/no/unknown derived from those
- `[guard]` headline state (Protected / Ready / Needs attention, computed exactly as the status card does), settings key, required item, can write settings, required item present, FCM Guard on no-restrict list, protection enabled, persistent notification preference, foreground service visible, notifications allowed, whitelist entry count and the whitelist entries
- `[autostart]` FCM Guard's own Autostart status (ENABLED / PARTIAL / DISABLED / UNKNOWN), and whether the vendor query is available at all on this ROM
- `[gms]` Google Play services installed, enabled, versionName, versionCode
- `[power]` Battery saver on, FCM Guard ignoring battery optimizations
- `[glass]` device supports glass (`persist.sys.background_blur_supported`), glass preference, glass allowed now
- `[fcm-apps]` result of the last FCM app scan if one ran this session (enabled / attention / unknown counts), otherwise `not scanned`

Rules:
- All PackageManager / AppOps / system-property reads run on the background executor; the dialog shows a short "Collecting…" state until ready.
- No network, no new permissions. Nothing is sent anywhere; only the user copies it.
- Strings for the entry, dialog title, Copy button, "Copied" toast and "Collecting…" are translated in all 10 UI languages; report keys stay English.

- [x] Formatting is a pure function of a snapshot value; JVM unit tests cover: section/key order, `unknown` for missing values, headline state derivation matches SelfCheck/status card for protected / ready / attention / unknown-Autostart cases, China-vs-Global derivation from region hints (`..._global` → Global, China hints → China, none → unknown)
- [x] Tools card has the new entry; dialog shows the report and Copy puts the exact text on the clipboard
- [x] Collection never runs on the UI thread and never throws (every read guarded)
- [x] Unit tests, assembleDebug and assembleRelease pass
- [x] On the emulator, the copied report matches what the status card shows

**Resolution (2026-12-27):** shipped in 2.0.2 (versionCode 34). 44/44 JVM tests; assembleDebug/assembleRelease pass. The R8 release APK, signed with the local debug key, was installed on the Android 14 emulator: the report opens from Tools → Diagnostics report, Copy works, and every field matches the status card. Emulator reference report: D:/tmp/fcmguard-test/emulator-report-2.0.2.txt (outside the repo).
