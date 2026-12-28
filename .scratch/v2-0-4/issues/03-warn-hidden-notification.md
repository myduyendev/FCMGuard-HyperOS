# 03: Warn when the guard notification is hidden

**What to build:** The user blocked the guard's notification channel (report: `notification_channel_importance NONE`, `foreground_visible no`) and the page showed nothing alarming. When protection and the persistent notification pref are on but the channel is blocked / importance NONE or app notifications are off, the status card shows a WARN tile "Protection notification is off" whose action opens the channel's settings (`Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS`, falling back to the app notification settings). Strings in all 10 locales. `notification_channel state=blocked|ok` is logged on change.

**Blocked by:** None (can start immediately)

**Status:** done (device verification pending)

- [x] Pure, JVM-tested rule: hidden = protection && pref && !shown; the tile is WARN with an action only then
- [x] Tile action opens the channel settings, falling back to app notification settings
- [x] Strings in en, de, es, fr, ja, ko, pt, ru, zh-rCN, zh-rTW
- [x] `notification_channel state=blocked|ok` logged only on change
- [x] Existing six-tile layout unchanged otherwise
- [x] Unit tests, assembleDebug and assembleRelease pass
