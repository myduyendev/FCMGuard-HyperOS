# 01: Guard survives swipe / kill

**What to build:** On the real device (Xiaomi 17 Pro Max, HyperOS 4.0 China, SDK 37) every swipe from recents logs `service_created` then `task_removed` in the same millisecond and then nothing for hours: the process is killed, Android recreates the service, and it is killed again before `onStartCommand`. When protection is on, the guard schedules a non-waking restart (AlarmManager `ELAPSED_REALTIME`, not `_WAKEUP`, a few seconds out) from `onTaskRemoved` and from `onDestroy`; the PendingIntent starts GuardService (foreground start when the persistent notification pref is on). Turning protection off cancels it. targetSdk 22 stays (no background-start limits). No new permissions, no wake locks, no extra periodic timers.

**Blocked by:** None (can start immediately)

**Status:** done (device verification pending)

- [x] Pure, JVM-tested policy decides whether to schedule (protection on) and formats `restart_scheduled from=task_removed|destroyed delay_ms=…`
- [x] `onTaskRemoved` and `onDestroy` (protection still on) schedule the restart; protection off cancels it
- [x] The restart uses ELAPSED_REALTIME (non-waking), foreground start when the persistent pref is on (API 26+)
- [x] A restart started by the alarm is distinguishable in `service_start` (`intent=restart_alarm`)
- [x] No new permissions, wake locks or periodic timers; targetSdk stays 22
- [x] Unit tests, assembleDebug and assembleRelease pass
