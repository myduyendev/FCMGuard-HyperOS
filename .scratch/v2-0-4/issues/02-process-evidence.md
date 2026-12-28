# 02: Process-level evidence in the event log

**What to build:** `service_created` carries `pid=`, the process age (`process_age_ms=`, from `Process.getStartElapsedRealtime()` on API 24+, else `unknown`) and whether this is the first service creation in this process (`process=new|same`), so the log tells "service recreated in the same process" apart from "new process after a kill".

**Blocked by:** None (can start immediately)

**Status:** done (device verification pending)

- [x] Detail formatting is a pure, JVM-tested function (pid, age, new/same, unknown age)
- [x] `service_created` uses it
- [x] 500-line cap and privacy rules unchanged (no package lists)
- [x] Unit tests, assembleDebug and assembleRelease pass
