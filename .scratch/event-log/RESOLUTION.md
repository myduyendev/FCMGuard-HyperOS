# Resolution (2026-12-27)

Both tickets shipped in 2.0.3 (versionCode 35), plus one review-fix round and a bug the new report exposed
(f25a0fc: the page never restarted a killed guard in quiet mode or with the notification channel missing).

Verification: 82/82 JVM tests; assembleDebug/assembleRelease pass. The R8 release APK, signed with the local debug key,
was installed on the Android 14 emulator. Removing GMS from MILLET_NO_RESTRICT_APP logged observer_fired →
repair outcome=repaired required=absent->present count=1->2 → fcm_kick; repeated page opens add no lines; the log
survives force-stop; the format 2 report shows service_running=yes, channel importance, standby bucket. No crashes.
Not included: Google Play services standby bucket (needs PACKAGE_USAGE_STATS).
