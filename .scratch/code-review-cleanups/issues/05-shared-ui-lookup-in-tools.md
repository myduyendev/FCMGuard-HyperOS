# 05: One UI-element lookup shared by the emulator scripts

**What to build:** The demo-recording script and the screenshot script find on-screen elements the same way (dump the UI hierarchy with uiautomator, then compute an element's centre from its bounds) through one shared helper, instead of each carrying its own dump-and-parse code. The screenshot script already sources the recording script, so the helper can live in one of them or in a small shared file both source. Output is unchanged.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] Exactly one implementation of "dump UI, find element, return its centre" remains, used by both scripts
- [ ] The helper works under Git Bash on Windows as well as on the CI runner (no path mangling of device paths such as /sdcard)
- [ ] Running the screenshot workflow on the emulator produces the same set of screenshots as before
- [ ] Running the demo-recording script produces the same clips (same taps land on the same elements)
