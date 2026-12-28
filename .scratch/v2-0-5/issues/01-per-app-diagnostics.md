# 01: Per-app diagnostics in the report

**What to build:** On the real device (Xiaomi 17 Pro Max, HyperOS 4.0 China, SDK 37) Gmail, Messenger and TikTok notifications arrive reliably but Zalo (`com.zing.zalo`) is intermittent, while GMS stays in `MILLET_NO_RESTRICT_APP`. The Diagnostics report only describes FCM Guard and GMS, and `[fcm-apps]` says `scan: not scanned` unless the user runs the scan by hand, so a report cannot show why one app differs from the others.

Report format 3 adds an `[apps]` section (after `[fcm-apps]`, which stays as is), collected automatically on the existing background thread when the report is generated. No new permissions; every read guarded (a failed read prints `unknown`).

Packages: every whitelist entry in stored order (duplicates dropped), then `com.zing.zalo`, `com.facebook.orca`, `com.google.android.gm` when installed and not already listed.

Per package, in this order:
`app.N: <package>`, then `app.N.installed`, `app.N.enabled`, `app.N.version_name`, `app.N.in_whitelist`, `app.N.autostart` (AutostartStatusReader vendor query; UNKNOWN when unavailable), `app.N.ignoring_battery_optimizations`, `app.N.background_restricted` (AppOps `android:run_any_in_background` for the app's uid; unknown when unreadable or below API 28), `app.N.stopped` (ApplicationInfo.FLAG_STOPPED), `app.N.notifications` (only when readable without a permission; omitted otherwise). A package that is not installed prints only `installed: no` and `in_whitelist`.

Privacy: only package names of whitelisted apps and the three named messaging apps; nothing else new.

**Blocked by:** None (can start immediately)

**Status:** done (device verification pending)

- [x] Pure, JVM-tested policy picks the packages (whitelist order, dedupe, installed extras appended)
- [x] Pure formatter prints `[apps]` with stable key order; report format is 3
- [x] Collector fills the per-app fields on the background thread, every read guarded, no new permissions
- [x] versionCode 37, versionName 2.0.5; signing untouched
- [x] Unit tests, assembleDebug and assembleRelease pass
