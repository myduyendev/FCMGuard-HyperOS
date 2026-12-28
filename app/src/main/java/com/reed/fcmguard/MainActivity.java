package com.reed.fcmguard;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.BackgroundColorSpan;
import android.text.style.StyleSpan;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String STATE_THEME_PANEL = "theme_panel_open";
    private static final String STATE_THEME_SCROLL = "theme_panel_scroll";
    private static final String[] LANGUAGE_CODES = {
            "system", "en", "zh-CN", "zh-TW", "fr", "ja", "ko", "es", "pt", "de", "ru"
    };

    private EditText keyEdit;
    private EditText itemEdit;
    private TextView statusHeadline;
    private TextView statusMessage;
    /** Tile slots in display order (two per row); filled most severe first. */
    private View[] statusTiles;
    private TextView currentValueText;
    private TextView fcmAppsStatusText;
    private LinearLayout fcmAppsContainer;
    private Button languageButton;
    private Button themeButton;
    private ThemePanel themePanel;
    private Button scanFcmAppsBtn;
    private Switch protectionSwitch;
    private Switch notificationSwitch;
    private Button permissionBtn;
    private RadioGroup appearanceGroup;
    private StickyDashboardLayout dashboard;
    private Switch glassSwitch;
    private TextView glassSummary;
    private boolean suppressGlassCallbacks = false;
    private boolean suppressSwitchCallbacks = false;
    private boolean suppressAppearanceCallbacks = false;
    /** Night bit of the configuration this page was built for. */
    private int shownNightMode;
    private boolean notificationAccessPending = false;
    private boolean fcmListExpanded = false;
    /** Created in onCreate(): the device adapter needs the application context. */
    private FcmAppScan fcmScan;

    /**
     * Package-manager and AppOps queries for other apps are binder calls (and label
     * loading touches their resources), so they never run on the UI thread.
     */
    private final ExecutorService backgroundExecutor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            runnable.run();
        }, "fcmguard-scan");
        thread.setDaemon(true);
        return thread;
    });

    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    /** FCM Guard's own Autostart state, read off the UI thread; null until the first read. */
    private AutostartStatusReader.Status selfAutostart;
    /** The open diagnostics report dialog, dismissed in onDestroy so its window never leaks. */
    private AlertDialog reportDialog;
    /** The open event log dialog, dismissed in onDestroy for the same reason. */
    private AlertDialog eventLogDialog;
    private String lastStatusMessage;

    /** Pauses or resumes the glass when Battery saver is toggled while the page is open. */
    private final BroadcastReceiver powerSaveReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
            EventLogs.record(MainActivity.this, "battery_saver",
                    "state", power == null ? "unknown" : power.isPowerSaveMode() ? "on" : "off");
            updateGlassMaterial();
        }
    };
    private final Runnable notificationAccessFollowUp = new Runnable() {
        @Override public void run() {
            if (!notificationAccessPending || !hasWindowFocus()) return;
            if (SettingsGuard.usePersistentNotification(MainActivity.this) &&
                    !GuardService.canShowPersistentNotification(MainActivity.this)) {
                notificationAccessPending = false;
                openNotificationSettings();
            } else {
                notificationAccessPending = false;
            }
        }
    };

    @Override protected void attachBaseContext(Context newBase) {
        Context localized = LocaleHelper.apply(newBase);
        super.attachBaseContext(ThemeHelper.apply(localized));
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        // The palette overlays the pal_* colours of AppTheme before anything is inflated.
        getTheme().applyStyle(ThemeHelper.getPalette(this).style, true);
        super.onCreate(savedInstanceState);
        EventLogs.record(this, "app_opened", "recreated", String.valueOf(savedInstanceState != null));
        shownNightMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        // A recreated activity can keep its window, so set the background explicitly.
        getWindow().setBackgroundDrawable(new ColorDrawable(AppColors.get(this, R.attr.pal_bg)));
        LocaleHelper.migrateLegacyPreference(this);
        configureFullEdgeToEdge();
        setContentView(R.layout.activity_main);
        PageTransition.playPending(this);
        applySystemBarInsets();
        bindViews();
        LiquidBead.style(dashboard);
        loadConfigIntoFields();
        setupLanguagePicker();
        setupThemePicker();
        TextView heroTitle = findViewById(R.id.heroTitle);
        heroTitle.setTypeface(Fonts.title());
        heroTitle.setText(BrandText.appName(getString(R.string.app_name)));
        setupAppearance();
        setupGlassMaterial();
        setupSwitches();
        fcmScan = new FcmAppScan(FcmAppScan.deviceOf(this), backgroundExecutor, this::runOnUiThread);
        bindActions();
        if (savedInstanceState != null && savedInstanceState.getBoolean(STATE_THEME_PANEL)) {
            // Recreated for a theme switch: keep the picker open, scrolled where it was.
            themePanel.restoreScrollX(savedInstanceState.getInt(STATE_THEME_SCROLL, -1));
            themePanel.show(false);
        }
        // refreshStatus() runs in onResume(), which always follows onCreate().
    }

    /**
     * uiMode is handled here (see the manifest) so that a system dark-mode switch while
     * the page follows the system crossfades like an in-app switch instead of flashing.
     */
    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        int night = newConfig.uiMode & Configuration.UI_MODE_NIGHT_MASK;
        if (night != shownNightMode && ThemeHelper.MODE_SYSTEM.equals(ThemeHelper.getMode(this))) {
            shownNightMode = night;
            PageTransition.recreate(this);
        }
    }

    @Override protected void onPause() {
        // Android is about to recreate the page itself (see PageTransition.captureForRelaunch).
        if (isChangingConfigurations()) PageTransition.captureForRelaunch(this);
        unregisterReceiver(powerSaveReceiver);
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        EventLogs.recordIfChanged(this, "write_settings",
                "state", Settings.System.canWrite(this) ? "granted" : "missing");
        configureFullEdgeToEdge();
        startProtectionService();
        refreshStatus(null);
        recheckFcmAutostartStatuses();
        // Battery saver may have been toggled while we were away; apply after attach so
        // the vendor blur is set on views that already have a render node.
        dashboard.post(this::updateGlassMaterial);
        registerReceiver(powerSaveReceiver,
                new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
    }

    @Override protected void onDestroy() {
        if (reportDialog != null) {
            reportDialog.dismiss();
            reportDialog = null;
        }
        if (eventLogDialog != null) {
            eventLogDialog.dismiss();
            eventLogDialog = null;
        }
        fcmScan.cancel();
        backgroundExecutor.shutdownNow();
        uiHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            configureFullEdgeToEdge();
            if (notificationAccessPending) {
                uiHandler.removeCallbacks(notificationAccessFollowUp);
                uiHandler.postDelayed(notificationAccessFollowUp, 250L);
            }
        }
    }

    private void bindViews() {
        keyEdit = findViewById(R.id.keyEdit);
        itemEdit = findViewById(R.id.itemEdit);
        statusHeadline = findViewById(R.id.statusHeadline);
        statusMessage = findViewById(R.id.statusMessage);
        statusTiles = new View[] {
                findViewById(R.id.statusTile1), findViewById(R.id.statusTile2),
                findViewById(R.id.statusTile3), findViewById(R.id.statusTile4),
                findViewById(R.id.statusTile5), findViewById(R.id.statusTile6)
        };
        currentValueText = findViewById(R.id.currentValueText);
        fcmAppsStatusText = findViewById(R.id.fcmAppsStatusText);
        fcmAppsContainer = findViewById(R.id.fcmAppsContainer);
        languageButton = findViewById(R.id.languageButton);
        themeButton = findViewById(R.id.themeButton);
        scanFcmAppsBtn = findViewById(R.id.scanFcmAppsBtn);
        protectionSwitch = findViewById(R.id.protectionSwitch);
        notificationSwitch = findViewById(R.id.notificationSwitch);
        permissionBtn = findViewById(R.id.permissionBtn);
        appearanceGroup = findViewById(R.id.appearanceGroup);
        dashboard = findViewById(R.id.root);
        glassSwitch = findViewById(R.id.glassSwitch);
        glassSummary = findViewById(R.id.glassSummary);
    }

    private void loadConfigIntoFields() {
        keyEdit.setText(SettingsGuard.getConfiguredKey(this));
        itemEdit.setText(SettingsGuard.getConfiguredRequiredItem(this));
    }

    private void setupLanguagePicker() {
        String languageName = currentLanguageName();
        languageButton.setText(languageName);
        languageButton.setContentDescription(getString(R.string.language) + ": " + languageName);
        languageButton.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33) {
                try {
                    Intent intent = new Intent(
                            Settings.ACTION_APP_LOCALE_SETTINGS,
                            Uri.parse("package:" + getPackageName())
                    );
                    startActivity(intent);
                    return;
                } catch (Throwable ignored) {}
            }
            showLegacyLanguagePicker();
        });
    }

    /** Native name of the language the UI is actually shown in (resolves "system"). */
    private String currentLanguageName() {
        String code = LocaleHelper.getLanguage(this);
        if ("system".equals(code)) {
            java.util.Locale shown = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                    ? getResources().getConfiguration().getLocales().get(0)
                    : getResources().getConfiguration().locale;
            code = LocaleHelper.normalize(shown == null ? null : shown.toLanguageTag());
            if ("system".equals(code)) code = "en"; // Unsupported locales fall back to English.
        }
        String[] names = getResources().getStringArray(R.array.language_entries);
        for (int i = 1; i < LANGUAGE_CODES.length && i < names.length; i++) {
            if (LANGUAGE_CODES[i].equals(code)) return names[i];
        }
        return getString(R.string.language);
    }

    private void showLegacyLanguagePicker() {
        String lang = LocaleHelper.getLanguage(this);
        int checked = 0;
        for (int i = 0; i < LANGUAGE_CODES.length; i++) {
            if (LANGUAGE_CODES[i].equals(lang)) {
                checked = i;
                break;
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.language)
                .setSingleChoiceItems(R.array.language_entries, checked, (d, which) -> {
                    d.dismiss();
                    if (which < 0 || which >= LANGUAGE_CODES.length || LANGUAGE_CODES[which].equals(lang)) {
                        return;
                    }
                    LocaleHelper.setLanguage(this, LANGUAGE_CODES[which]);
                    if (Build.VERSION.SDK_INT < 33) PageTransition.recreate(this);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.show();
    }

    private void setupThemePicker() {
        themeButton.setContentDescription(getString(R.string.theme_title) + ": "
                + getString(ThemeHelper.getPalette(this).nameRes));
        themePanel = new ThemePanel(this, themeButton, this::onThemePicked);
        themeButton.setOnClickListener(v -> themePanel.show(true));
    }

    /**
     * Applies a theme with the panel left open: the page is recreated under the same
     * crossfade and the panel comes back, so themes can be compared one after another.
     */
    private void onThemePicked(int index) {
        if (index == Palettes.currentIndex(this)) return;
        ThemeHelper.setPalette(this, Palettes.ALL.get(index));
        themePanel.select(index);
        PageTransition.recreate(this);
    }

    @Override public void onBackPressed() {
        if (themePanel != null && themePanel.isOpen()) {
            themePanel.dismiss();
            return;
        }
        super.onBackPressed();
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_THEME_PANEL, themePanel != null && themePanel.isOpen());
        if (themePanel != null) outState.putInt(STATE_THEME_SCROLL, themePanel.scrollX());
    }

    private void setupAppearance() {
        // Segment labels: primary when selected, secondary otherwise (palette-aware).
        ColorStateList segmentText = new ColorStateList(
                new int[][] {{android.R.attr.state_checked}, {}},
                new int[] {
                        AppColors.get(this, R.attr.pal_text_primary),
                        AppColors.get(this, R.attr.pal_text_secondary)
                });
        for (int id : new int[] {R.id.themeSystem, R.id.themeLight, R.id.themeDark}) {
            ((RadioButton) findViewById(id)).setTextColor(segmentText);
        }

        String mode = ThemeHelper.getMode(this);
        suppressAppearanceCallbacks = true;
        if (ThemeHelper.MODE_DARK.equals(mode)) {
            appearanceGroup.check(R.id.themeDark);
        } else if (ThemeHelper.MODE_LIGHT.equals(mode)) {
            appearanceGroup.check(R.id.themeLight);
        } else {
            appearanceGroup.check(R.id.themeSystem);
        }
        suppressAppearanceCallbacks = false;

        appearanceGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (suppressAppearanceCallbacks) return;
            String next;
            if (checkedId == R.id.themeDark) next = ThemeHelper.MODE_DARK;
            else if (checkedId == R.id.themeLight) next = ThemeHelper.MODE_LIGHT;
            else next = ThemeHelper.MODE_SYSTEM;

            if (!next.equals(ThemeHelper.getMode(this))) {
                ThemeHelper.setMode(this, next);
                PageTransition.recreate(this);
            }
        });
    }

    private void setupGlassMaterial() {
        boolean supported = HyperOsMaterial.isDeviceSupported();
        suppressGlassCallbacks = true;
        glassSwitch.setChecked(supported && ThemeHelper.isGlassEnabled(this));
        suppressGlassCallbacks = false;
        glassSwitch.setEnabled(supported);
        glassSummary.setText(supported
                ? R.string.glass_material_summary
                : R.string.glass_material_unavailable);

        glassSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            if (suppressGlassCallbacks) return;
            ThemeHelper.setGlassEnabled(this, checked);
            PageTransition.crossfade(this, dashboard.glassRegionBottomInWindow(), this::updateGlassMaterial);
        });
    }

    private void updateGlassMaterial() {
        if (isFinishing() || isDestroyed()) return;
        dashboard.setGlassMaterial(HyperOsMaterial.isBlurWanted(this));
    }

    private void setupSwitches() {
        suppressSwitchCallbacks = true;
        protectionSwitch.setChecked(SettingsGuard.isProtectionEnabled(this));
        notificationSwitch.setChecked(SettingsGuard.usePersistentNotification(this));
        suppressSwitchCallbacks = false;

        protectionSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            if (suppressSwitchCallbacks) return;

            if (checked) {
                SettingsGuard.saveConfig(this, keyEdit.getText().toString(), itemEdit.getText().toString());
                if (!Settings.System.canWrite(this)) {
                    EventLogs.record(this, "protection_switch", "state", "on", "blocked", "no_permission");
                    SettingsGuard.setProtectionEnabled(this, false);
                    suppressSwitchCallbacks = true;
                    protectionSwitch.setChecked(false);
                    suppressSwitchCallbacks = false;
                    toast(getString(R.string.permission_missing));
                    openWriteSettings();
                    refreshStatus(null);
                    return;
                }

                EventLogs.record(this, "protection_switch", "state", "on");
                SettingsGuard.setProtectionEnabled(this, true);
                if (SettingsGuard.usePersistentNotification(this)) {
                    ensurePersistentNotificationAccess();
                }
                startProtectionService();
                SettingsGuard.Result result = SettingsGuard.repair(this);
                EventLogs.repair(this, "switch", result);
                if (result.changed) FcmReconnect.kick(this, "repair");
                toast(getString(R.string.service_started));
            } else {
                EventLogs.record(this, "protection_switch", "state", "off");
                // Pref first: onDestroy() then sees protection off and schedules no restart.
                SettingsGuard.setProtectionEnabled(this, false);
                GuardRestart.cancel(this);
                stopService(new Intent(this, GuardService.class));
                toast(getString(R.string.service_stopped));
            }
            refreshStatus(null);
        });

        notificationSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            if (suppressSwitchCallbacks) return;
            EventLogs.record(this, "notification_switch", "state", checked ? "on" : "off");
            SettingsGuard.setPersistentNotification(this, checked);
            if (checked) {
                ensurePersistentNotificationAccess();
            } else {
                notificationAccessPending = false;
                uiHandler.removeCallbacks(notificationAccessFollowUp);
            }
            startProtectionService();
            refreshStatus(null);
        });
    }

    private void bindActions() {
        findViewById(R.id.saveBtn).setOnClickListener(v -> {
            SettingsGuard.saveConfig(this, keyEdit.getText().toString(), itemEdit.getText().toString());
            loadConfigIntoFields();
            startProtectionService();
            toast(getString(R.string.saved));
            refreshStatus(getString(R.string.saved));
        });

        permissionBtn.setOnClickListener(v -> openWriteSettings());

        findViewById(R.id.protectNowBtn).setOnClickListener(v -> protectNow());

        findViewById(R.id.wakeBtn).setOnClickListener(v -> {
            FcmReconnect.kick(this, "manual");
            toast(getString(R.string.wake_sent));
            refreshStatus(getString(R.string.wake_sent));
        });

        findViewById(R.id.diagBtn).setOnClickListener(v -> openFcmDiagnostics());
        findViewById(R.id.diagnosticsReportBtn).setOnClickListener(v -> showDiagnosticsReport());
        findViewById(R.id.eventLogBtn).setOnClickListener(v -> showEventLog());
        scanFcmAppsBtn.setOnClickListener(v -> toggleFcmAppsList());
        findViewById(R.id.openAutostartBtn).setOnClickListener(v -> {
            if (!HyperOsSettings.openOwnAutostart(this)) {
                toast(getString(R.string.autostart_manager_unavailable));
            }
        });
    }

    private void toggleFcmAppsList() {
        if (fcmScan.isScanning()) return;
        if (fcmListExpanded) {
            fcmScan.cancel(); // Drop any in-flight background re-check.
            fcmListExpanded = false;
            fcmAppsContainer.setVisibility(View.GONE);
            fcmAppsStatusText.setVisibility(View.GONE);
            updateScanButton(false);
            return;
        }
        scanFcmApps();
    }

    /** Receives scan results on the UI thread; ignored once the page is going away. */
    private final FcmAppScan.Listener fcmScanListener = new FcmAppScan.Listener() {
        @Override public void onScanFinished(FcmAppScan.Result result) {
            if (isFinishing() || isDestroyed()) return;
            onFcmScanFinished(result);
        }

        @Override public void onStatusesChanged(FcmAppScan.Result result) {
            if (isFinishing() || isDestroyed()) return;
            renderFcmAppStatuses(result);
        }
    };

    private void scanFcmApps() {
        scanFcmAppsBtn.setEnabled(false);
        scanFcmAppsBtn.setText(R.string.scanning_fcm_apps);
        fcmAppsStatusText.setVisibility(View.VISIBLE);
        fcmAppsStatusText.setText(R.string.scanning_fcm_apps);

        if (!fcmScan.start(fcmScanListener)) {
            scanFcmAppsBtn.setEnabled(true);
            updateScanButton(false);
            fcmAppsStatusText.setVisibility(View.GONE);
        }
    }

    private void onFcmScanFinished(FcmAppScan.Result result) {
        scanFcmAppsBtn.setEnabled(true);
        fcmListExpanded = true;
        fcmAppsStatusText.setVisibility(View.VISIBLE);
        updateScanButton(true);

        if (result.rows.isEmpty()) {
            fcmAppsContainer.removeAllViews();
            fcmAppsContainer.setVisibility(View.GONE);
            fcmAppsStatusText.setText(R.string.no_fcm_apps);
            return;
        }

        renderFcmAppStatuses(result);
    }

    /**
     * Autostart can be changed in HyperOS while FCM Guard is in the background. Re-read
     * the states off the UI thread; the rows are rebuilt only when something changed.
     */
    private void recheckFcmAutostartStatuses() {
        if (fcmListExpanded) fcmScan.recheck(fcmScanListener);
    }

    private void renderFcmAppStatuses(FcmAppScan.Result result) {
        fcmAppsContainer.removeAllViews();
        int total = result.rows.size();
        if (result.unknownCount == total) {
            fcmAppsContainer.setVisibility(View.GONE);
            fcmAppsStatusText.setText(getString(
                    R.string.fcm_autostart_status_unavailable, total));
            return;
        }

        fcmAppsContainer.setVisibility(View.VISIBLE);
        fcmAppsStatusText.setText(getString(
                R.string.fcm_apps_status_summary,
                total, result.enabledCount, result.attentionCount, result.unknownCount));
        for (FcmAppScan.Row row : result.rows) {
            addFcmAppRow(row);
        }
    }

    private void updateScanButton(boolean expanded) {
        if (scanFcmAppsBtn == null) return;
        if (expanded) {
            scanFcmAppsBtn.setText(R.string.collapse_fcm_apps);
            scanFcmAppsBtn.setTextColor(AppColors.get(this, R.attr.pal_blue));
            LiquidBead.setBackground(scanFcmAppsBtn, LiquidBead.pill(new LiquidBead.Look(this)));
        } else {
            scanFcmAppsBtn.setText(R.string.scan_fcm_apps);
            scanFcmAppsBtn.setTextColor(Color.WHITE);
            LiquidBead.setBackground(scanFcmAppsBtn, LiquidBead.primary(new LiquidBead.Look(this)));
        }
    }

    private void addFcmAppRow(FcmAppScan.Row scanned) {
        FcmAppScanner.AppEntry app = scanned.app;
        AutostartStatusReader.Status autostartStatus = scanned.status;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Dimens.dp(this, 4), Dimens.dp(this, 8), Dimens.dp(this, 2), Dimens.dp(this, 8));
        row.setMinimumHeight(Dimens.dp(this, 52));
        row.setBackground(selectableItemBackground());
        row.setClickable(true);
        row.setContentDescription(app.label + ", " + getString(StatusTiles.autostartText(autostartStatus)));
        row.setOnClickListener(v -> {
            if (!HyperOsSettings.openAppPermissionEditor(this, app.packageName)) {
                toast(getString(R.string.app_settings_unavailable));
            }
        });

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);

        TextView label = new TextView(this);
        label.setText(app.label);
        label.setTextColor(AppColors.get(this, R.attr.pal_text_primary));
        label.setTextSize(14f);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        label.setMaxLines(1);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);

        TextView packageName = new TextView(this);
        packageName.setText(app.packageName);
        packageName.setTextColor(AppColors.get(this, R.attr.pal_text_secondary));
        packageName.setTextSize(12f);
        packageName.setMaxLines(1);
        packageName.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        packageName.setPadding(0, Dimens.dp(this, 2), Dimens.dp(this, 8), 0);

        labels.addView(label);
        labels.addView(packageName);
        row.addView(labels, labelsParams);

        TextView badge = new TextView(this);
        badge.setText(StatusTiles.autostartText(autostartStatus));
        Tone badgeTone = Tone.ofListedAppAutostart(autostartStatus);
        badge.setTextColor(AppColors.get(this, badgeTone.textAttr));
        badge.setTextSize(11.5f);
        badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        badge.setGravity(Gravity.CENTER);
        badge.setMinWidth(Dimens.dp(this, 72));
        badge.setPadding(Dimens.dp(this, 10), Dimens.dp(this, 6), Dimens.dp(this, 10), Dimens.dp(this, 6));
        badge.setBackground(makeStatusBadgeBackground(badgeTone));
        row.addView(badge, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView chevron = new TextView(this);
        chevron.setText("›");
        chevron.setTextColor(AppColors.get(this, R.attr.pal_text_secondary));
        chevron.setTextSize(20f);
        chevron.setPadding(Dimens.dp(this, 8), 0, Dimens.dp(this, 4), Dimens.dp(this, 2));
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(chevron);

        fcmAppsContainer.addView(row);

        View divider = new View(this);
        divider.setBackgroundColor(AppColors.get(this, R.attr.pal_divider));
        fcmAppsContainer.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Dimens.dp(this, 1)));
    }

    private android.graphics.drawable.Drawable selectableItemBackground() {
        android.util.TypedValue value = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return getResources().getDrawable(value.resourceId, getTheme());
    }

    private GradientDrawable makeStatusBadgeBackground(Tone tone) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(AppColors.get(this, tone.backgroundAttr));
        background.setCornerRadius(Dimens.dp(this, 12));
        return background;
    }

    /** Starts (or restarts) the guard when protection is on; see ServiceStart. */
    private void startProtectionService() {
        Throwable failure = ServiceStart.start(this, "page");
        if (failure != null) toast(failure.getClass().getSimpleName());
    }

    private void ensurePersistentNotificationAccess() {
        boolean createdNow = GuardService.ensureNotificationChannel(this);
        if (GuardService.canShowPersistentNotification(this)) {
            notificationAccessPending = false;
            return;
        }

        notificationAccessPending = true;
        uiHandler.removeCallbacks(notificationAccessFollowUp);
        if (createdNow) {
            uiHandler.postDelayed(notificationAccessFollowUp, 900L);
        } else {
            notificationAccessPending = false;
            openNotificationSettings();
        }
    }

    /**
     * The guard channel's own settings page (where a blocked channel is turned back on),
     * falling back to the app's notification settings when the channel page is missing
     * or app notifications as a whole are off.
     */
    private void openGuardChannelSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            GuardService.ensureNotificationChannel(this);
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && nm.areNotificationsEnabled()) {
                Intent channel = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                        .putExtra(Settings.EXTRA_CHANNEL_ID, GuardService.CHANNEL_ID);
                try {
                    if (channel.resolveActivity(getPackageManager()) != null) {
                        startActivity(channel);
                        return;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        openNotificationSettings();
    }

    private void openNotificationSettings() {
        try {
            Intent intent;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            } else {
                intent = new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())
                );
            }
            startActivity(intent);
        } catch (Throwable ignored) {}
    }

    private void openWriteSettings() {
        Intent intent = new Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:" + getPackageName())
        );
        startActivity(intent);
    }

    private void openFcmDiagnostics() {
        String[] knownActivities = {
                "com.google.android.gms.gcm.GcmDiagnostics",
                "com.google.android.gms.gtalkservice.diagnostics.GTalkServiceDiagnostics"
        };
        for (String className : knownActivities) {
            if (startGooglePlayServicesActivity(className)) return;
        }

        try {
            PackageInfo info = getPackageManager().getPackageInfo(
                    "com.google.android.gms", PackageManager.GET_ACTIVITIES);
            if (info.activities != null) {
                for (ActivityInfo activity : info.activities) {
                    String name = activity.name;
                    if (name == null) continue;
                    String lower = name.toLowerCase(java.util.Locale.ROOT);
                    if ((lower.contains("gcm") || lower.contains("fcm") || lower.contains("gtalk")) &&
                            lower.contains("diagnostic")) {
                        if (startGooglePlayServicesActivity(name)) return;
                    }
                }
            }
        } catch (Throwable ignored) {}

        toast(getString(R.string.diagnostics_unavailable));
    }

    /**
     * Shows the diagnostics report and lets the user copy it. The device is read on the
     * background executor; the dialog says "Collecting" until the report is ready.
     */
    private void showDiagnosticsReport() {
        TextView body = newReportBody();
        body.setText(R.string.diagnostics_report_collecting);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);

        if (reportDialog != null) reportDialog.dismiss();
        String[] report = new String[1];
        AlertDialog dialog = new AlertDialog.Builder(this, R.style.FcmAlertDialog)
                .setTitle(R.string.diagnostics_report_title)
                .setView(scroll)
                .setPositiveButton(R.string.diagnostics_report_copy, (d, which) -> copyReport(report[0]))
                .setNegativeButton(R.string.diagnostics_report_close, null)
                .create();
        dialog.setOnDismissListener(d -> {
            if (reportDialog == d) reportDialog = null;
        });
        reportDialog = dialog;
        LiquidBead.styleDialog(dialog);
        dialog.show();
        Button copy = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        copy.setEnabled(false);

        Context app = getApplicationContext();
        FcmAppScan.Result lastScan = fcmScan.lastResult();
        AutostartStatusReader.Status cardAutostart = selfAutostart;
        try {
            backgroundExecutor.execute(() -> {
                String text = DiagnosticsReport.format(DiagnosticsCollector.collect(app, lastScan, cardAutostart));
                uiHandler.post(() -> {
                    if (isFinishing() || isDestroyed() || !dialog.isShowing()) return;
                    report[0] = text;
                    body.setText(text);
                    copy.setEnabled(true);
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            dialog.dismiss(); // Activity is being destroyed.
        }
    }

    /**
     * Shows the event log (header, then entries newest last) with Copy / Clear / Close.
     * The text is built on the background executor: until the stored log has been read
     * once, building it reads the log file.
     */
    private void showEventLog() {
        TextView body = newReportBody();
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);

        EventLog log = EventLogs.get(this);
        String version = appVersionLabel();
        // The log is never empty here: app_opened is logged before the page exists and
        // Clear leaves a log_cleared line, so there is no empty state to show.
        renderEventLog(log, version, body, scroll, false);

        if (eventLogDialog != null) eventLogDialog.dismiss();
        AlertDialog dialog = new AlertDialog.Builder(this, R.style.FcmAlertDialog)
                .setTitle(R.string.event_log_title)
                .setView(scroll)
                .setPositiveButton(R.string.event_log_copy, (d, which) ->
                        // Copy exactly what the dialog shows.
                        copyText(getString(R.string.event_log_title), body.getText().toString(),
                                R.string.event_log_copied, R.string.event_log_copy_failed))
                .setNeutralButton(R.string.event_log_clear, null)
                .setNegativeButton(R.string.event_log_close, null)
                .create();
        dialog.setOnDismissListener(d -> {
            if (eventLogDialog == d) eventLogDialog = null;
        });
        eventLogDialog = dialog;
        LiquidBead.styleDialog(dialog);
        dialog.show();
        // Clear keeps the dialog open so the user sees the result.
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                renderEventLog(log, version, body, scroll, true));
    }

    /** Builds the event-log text on the background executor (clearing first if asked), then shows it. */
    private void renderEventLog(EventLog log, String version, TextView body, ScrollView scroll,
            boolean clearFirst) {
        try {
            backgroundExecutor.execute(() -> {
                if (clearFirst) log.clear();
                String text = log.report(version);
                uiHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    body.setText(text);
                    // Newest entries are last: open scrolled to the bottom.
                    scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // Activity is being destroyed.
        }
    }

    /** The selectable monospace text body shared by the report and event-log dialogs. */
    private TextView newReportBody() {
        int pad = Dimens.dp(this, 20);
        TextView body = new TextView(this);
        body.setTextColor(AppColors.get(this, R.attr.pal_text_primary));
        body.setTextSize(12);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        body.setPadding(pad, pad / 2, pad, 0);
        return body;
    }

    private String appVersionLabel() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            @SuppressWarnings("deprecation") long code = Build.VERSION.SDK_INT >= 28
                    ? info.getLongVersionCode() : info.versionCode;
            return info.versionName + " (" + code + ")";
        } catch (Throwable t) {
            return null;
        }
    }

    private void copyText(String label, String text, int copiedRes, int failedRes) {
        try {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text));
            toast(getString(copiedRes));
        } catch (Throwable t) {
            toast(getString(failedRes));
        }
    }

    private void copyReport(String text) {
        if (text == null) return;
        copyText(getString(R.string.diagnostics_report_title), text,
                R.string.diagnostics_report_copied, R.string.diagnostics_report_copy_failed);
    }

    private boolean startGooglePlayServicesActivity(String className) {
        try {
            Intent intent = new Intent();
            intent.setClassName("com.google.android.gms", className);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Renders the status card now, then re-reads FCM Guard's own Autostart in the background. */
    private void refreshStatus(String firstLine) {
        renderStatus(firstLine);
        checkSelfAutostart();
    }

    /**
     * The Autostart query is a vendor AppOps binder call made by reflection, so it runs on
     * the background executor. The card is re-rendered only when the state changed.
     */
    private void checkSelfAutostart() {
        Context app = getApplicationContext();
        String self = getPackageName();
        try {
            backgroundExecutor.execute(() -> {
                AutostartStatusReader.Status status = AutostartStatusReader.check(app, self);
                // Change-only, so the extra vendor probe runs only while the state is unknown.
                String query = status != AutostartStatusReader.Status.UNKNOWN ? "available"
                        : AutostartStatusReader.isVendorQueryAvailable(app, self) ? "available" : "unavailable";
                EventLogs.recordIfChanged(app, "self_autostart",
                        "state", status.name().toLowerCase(java.util.Locale.ROOT), "vendor_query", query);
                uiHandler.post(() -> {
                    if (isFinishing() || isDestroyed() || status == selfAutostart) return;
                    selfAutostart = status;
                    renderStatus(lastStatusMessage);
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // Activity is being destroyed.
        }
    }

    private void renderStatus(String firstLine) {
        lastStatusMessage = firstLine;
        boolean canWrite = Settings.System.canWrite(this);
        boolean enabled = SettingsGuard.isProtectionEnabled(this);
        boolean notification = SettingsGuard.usePersistentNotification(this);
        String current = SettingsGuard.read(this);
        boolean present = SettingsGuard.hasRequiredItem(this, current);

        suppressSwitchCallbacks = true;
        protectionSwitch.setChecked(enabled);
        notificationSwitch.setChecked(notification);
        suppressSwitchCallbacks = false;

        boolean selfWhitelisted = SettingsGuard.containsPackage(current, getPackageName());
        AutostartStatusReader.Status selfAutostart = this.selfAutostart != null
                ? this.selfAutostart : AutostartStatusReader.Status.UNKNOWN;
        switch (Headline.of(enabled, canWrite, present, selfWhitelisted, selfAutostart)) {
            case PROTECTED:
                setHeadline(R.string.status_protected, R.attr.pal_green, R.drawable.ic_status_protected);
                break;
            case READY:
                setHeadline(R.string.status_ready, R.attr.pal_blue, R.drawable.ic_status_ready);
                break;
            default:
                setHeadline(R.string.status_attention, R.attr.pal_red, R.drawable.ic_status_attention);
                break;
        }

        boolean hasMessage = firstLine != null && !firstLine.trim().isEmpty();
        statusMessage.setVisibility(hasMessage ? View.VISIBLE : View.GONE);
        if (hasMessage) statusMessage.setText(firstLine.trim());

        boolean canShow = GuardService.canShowPersistentNotification(this);
        if (notification) GuardService.logNotificationChannelState(this, canShow);
        boolean visibleForeground = notification && enabled && canShow;
        java.util.List<StatusTiles.Item> items = StatusTiles.build(new StatusTiles.State(
                canWrite, enabled, present, visibleForeground, selfWhitelisted, selfAutostart,
                StatusTiles.notificationHidden(enabled, notification, canShow)));
        for (int i = 0; i < statusTiles.length && i < items.size(); i++) {
            StatusTiles.Item item = items.get(i);
            bindStatusTile(statusTiles[i], item, tileAction(item.action));
        }
        currentValueText.setText(buildWhitelistValue(current));
        permissionBtn.setVisibility(canWrite ? View.GONE : View.VISIBLE);
    }

    private void setHeadline(int textRes, int colorRes, int iconRes) {
        statusHeadline.setText(textRes);
        statusHeadline.setTextColor(AppColors.get(this, colorRes));
        statusHeadline.setCompoundDrawablesRelativeWithIntrinsicBounds(iconRes, 0, 0, 0);
    }

    private void protectNow() {
        SettingsGuard.saveConfig(this, keyEdit.getText().toString(), itemEdit.getText().toString());
        SettingsGuard.Result result = SettingsGuard.repair(this);
        EventLogs.repair(this, "manual", result);
        if (result.changed) FcmReconnect.kick(this, "repair");
        refreshStatus(result.message);
    }

    private View.OnClickListener tileAction(StatusTiles.Action action) {
        if (action == null) return null;
        switch (action) {
            case OPEN_WRITE_SETTINGS: return v -> openWriteSettings();
            case PROTECT_NOW: return v -> protectNow();
            case OPEN_OWN_BATTERY: return v -> openOwnBatterySettings();
            case OPEN_OWN_AUTOSTART: return v -> openOwnAutostartSettings();
            case OPEN_NOTIFICATION_SETTINGS: return v -> openGuardChannelSettings();
            default: return null;
        }
    }

    /** The tint composited over the card surface: opaque, so stacked rows hide each other. */
    private int opaqueTint(int tintRes) {
        return AppColors.over(AppColors.get(this, tintRes), AppColors.get(this, R.attr.pal_surface));
    }

    /**
     * One status item as a compact rounded tile tinted by its state. Tiles with an
     * action get ripple feedback and a chevron, and open the setting that fixes them.
     */
    private void bindStatusTile(View tile, StatusTiles.Item item, View.OnClickListener action) {
        TextView label = tile.findViewById(R.id.statusRowLabel);
        TextView value = tile.findViewById(R.id.statusRowValue);
        TextView chevron = tile.findViewById(R.id.statusRowChevron);
        int tintRes = item.tone.backgroundAttr;
        int valueColorRes = item.tone.textAttr;

        label.setText(item.labelRes);
        value.setText(item.valueRes);
        value.setTextColor(AppColors.get(this, valueColorRes));
        chevron.setTextColor(AppColors.get(this, valueColorRes));
        chevron.setVisibility(action != null ? View.VISIBLE : View.GONE);

        GradientDrawable bar = new GradientDrawable();
        bar.setColor(opaqueTint(tintRes));
        bar.setCornerRadius(Dimens.dp(this, 10));
        if (action != null) {
            tile.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(
                            AppColors.get(this, R.attr.pal_ripple_neutral)),
                    bar, null));
            tile.setOnClickListener(action);
        } else {
            tile.setBackground(bar);
            tile.setOnClickListener(null);
            tile.setClickable(false);
        }
    }

    private void openOwnBatterySettings() {
        if (!HyperOsSettings.openOwnBatterySettings(this, getString(R.string.app_name))) {
            toast(getString(R.string.app_settings_unavailable));
        }
    }

    private void openOwnAutostartSettings() {
        if (!HyperOsSettings.openOwnAutostart(this)) {
            toast(getString(R.string.autostart_manager_unavailable));
        }
    }

    private GradientDrawable makePill(int colorRes, int radiusPx) {
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(AppColors.get(this, colorRes));
        pill.setCornerRadius(radiusPx);
        return pill;
    }

    private CharSequence buildWhitelistValue(String current) {
        if (current == null || current.trim().isEmpty()) {
            SpannableStringBuilder missing = new SpannableStringBuilder(getString(R.string.missing_current));
            missing.setSpan(
                    new BackgroundColorSpan(AppColors.get(this, R.attr.pal_status_value_red_bg)),
                    0,
                    missing.length(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            );
            return missing;
        }

        SpannableStringBuilder out = new SpannableStringBuilder();
        String[] packages = current.split(",");
        for (String raw : packages) {
            String packageName = raw.trim();
            if (packageName.isEmpty()) continue;
            if (out.length() > 0) out.append(", ");
            int start = out.length();
            out.append(packageName);
            int end = out.length();

            int colorRes = packageChipColor(packageName);
            if (colorRes != 0) {
                out.setSpan(
                        new BackgroundColorSpan(AppColors.get(this, colorRes)),
                        start,
                        end,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                );
                out.setSpan(
                        new StyleSpan(Typeface.BOLD),
                        start,
                        end,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                );
            }
        }
        return out;
    }

    private int packageChipColor(String packageName) {
        if ("com.google.android.gms".equals(packageName)) return R.attr.pal_status_value_blue_bg;
        if (getPackageName().equals(packageName)) return R.attr.pal_status_value_purple_bg;
        return 0;
    }

    /**
     * Called from onCreate(), onResume() and onWindowFocusChanged() because HyperOS can
     * reset legacy-target windows after returning from system settings. Every setter is
     * guarded so the common case (nothing changed) costs no window-manager round trip.
     */
    @SuppressWarnings("deprecation")
    private void configureFullEdgeToEdge() {
        Window window = getWindow();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            int translucent = WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS |
                    WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION;
            int currentFlags = window.getAttributes().flags;
            if ((currentFlags & translucent) != 0) window.clearFlags(translucent);
            if ((currentFlags & WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS) == 0) {
                window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            }
            if (window.getStatusBarColor() != Color.TRANSPARENT) {
                window.setStatusBarColor(Color.TRANSPARENT);
            }
            if (window.getNavigationBarColor() != Color.TRANSPARENT) {
                window.setNavigationBarColor(Color.TRANSPARENT);
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (window.isStatusBarContrastEnforced()) window.setStatusBarContrastEnforced(false);
            if (window.isNavigationBarContrastEnforced()) window.setNavigationBarContrastEnforced(false);
        }

        boolean dark = ThemeHelper.isDark(this);
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (!dark && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        if (!dark && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        View decor = window.getDecorView();
        if (decor.getSystemUiVisibility() != flags) decor.setSystemUiVisibility(flags);
    }

    @SuppressWarnings("deprecation")
    private void applySystemBarInsets() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return;

        final View root = findViewById(R.id.root);
        final View scroll = findViewById(R.id.scroll);
        final View content = findViewById(R.id.contentRoot);
        final int baseLeft = content.getPaddingLeft();
        final int baseRight = content.getPaddingRight();
        final int baseBottom = content.getPaddingBottom();
        final int extraBottom = Dimens.dp(this, 8);

        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            int bottom = Math.max(
                    insets.getSystemWindowInsetBottom(),
                    insets.getStableInsetBottom()
            );
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                DisplayCutout cutout = insets.getDisplayCutout();
                if (cutout != null) bottom = Math.max(bottom, cutout.getSafeInsetBottom());
            }

            content.setPadding(
                    baseLeft,
                    content.getPaddingTop(),
                    baseRight,
                    baseBottom + bottom + extraBottom
            );
            return insets;
        });
        root.requestApplyInsets();
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }
}
