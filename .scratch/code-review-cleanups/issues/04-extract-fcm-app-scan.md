# 04: Move the FCM app scan out of the main page

**What to build:** Finding installed FCM/GCM apps, reading their Autostart state, re-checking it after the user returns from HyperOS settings, and discarding results from a scan that was superseded all live in their own module. The main page only asks for a scan and renders the result. Behaviour is unchanged: "Scan FCM apps" lists the same apps in the same order with the same badges, the work stays off the UI thread, and a stale scan never overwrites a newer one.

**Blocked by:** 02 (the scan list's attention ranking and badge colours move onto Tone there)

**Status:** ready-for-agent

- [ ] The scan pipeline (discovery, Autostart reads, re-check, superseded-scan cancellation) lives outside the main page; the main page only triggers it and renders results
- [ ] All package-manager and AppOps calls still run on the background executor, never on the UI thread
- [ ] Unit tests at the module's public interface: results are ordered most-attention-first using Tone; a result from an older scan generation is dropped when a newer scan has started
- [ ] The main page is measurably smaller (the scan code is gone from it)
- [ ] On the emulator, "Scan FCM apps" shows the same list, order and badges as before; returning from "Configure all in HyperOS" re-checks the statuses
- [ ] Existing unit tests pass
