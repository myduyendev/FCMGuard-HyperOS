# 01: Event log — what FCM Guard did and saw, over time

**What to build:** FCM Guard keeps a small local history of what it did and what it observed, so that when push is late on a real phone the developer can see *when* and *why*, instead of guessing from a single snapshot. A new "Event log" entry in the Tools card opens a dialog with the log (newest last) and Copy / Clear / Close buttons. The log is separate from the Diagnostics report (snapshot) so each can be copied on its own.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

What gets recorded (one line each: ISO-8601 local time, event name, short `key=value` details; stable English):
- Guard service: created, start command (and whether the observer was re-registered), destroyed, foreground on/off, task removed if available
- Boot / package-replaced receiver fired
- Whitelist observer fired; every repair attempt with outcome (unchanged / repaired / failed + reason) and, when it changed, the required item's presence before → after and the entry count before → after
- 30-minute fallback check ran (and whether it found anything to repair)
- FCM reconnect kick sent
- App opened / resumed, permission "Modify system settings" granted or lost (on change only)
- Own Autostart status read result, logged only when it changes (incl. vendor query unavailable)
- Battery saver toggled (while the page is open)
- Protection switch / persistent notification switch changed by the user
- Uncaught exception in the app process: exception class, message, top stack frames (then the default handler still runs)

Rules:
- Stored in app-private storage only; capped (e.g. last 500 lines, oldest dropped) so it can never grow unbounded. No network, no new permissions, no wakeups, no timers added just for logging; writes happen only when an event happens and must not block the UI thread noticeably.
- Survives process death and reboot. Clear empties it (and logs one "log cleared" line).
- The dialog header shows: app version, entry count, oldest and newest timestamp.
- UI strings (entry, title, Copy, Clear, Close, Copied, empty state) translated in all 10 languages; log lines stay English.

- [ ] Ring-buffer store is unit-tested at its public interface (append, cap drops oldest, reload from storage keeps order, clear, line format) with storage injected so tests run on the JVM
- [ ] Each listed event is recorded from its real call site; repair outcome lines carry before → after details
- [ ] Event log dialog with Copy / Clear / Close; Copy puts the exact text on the clipboard
- [ ] Unit tests, assembleDebug and assembleRelease pass
- [ ] On the emulator: removing Google Play services from the whitelist via `settings put` produces observer + repaired lines; toggling Battery saver with the page open produces a line; a reboot-free process kill keeps the log
