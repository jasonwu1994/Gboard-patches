package dev.jason.gboardpatches.extension.typinghistory;

import android.Manifest;
import android.app.Activity;
import android.app.AppOpsManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.PowerManager;
import android.os.Process;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.autofill.AutofillManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * PIN-protected separate Activity for the saved list.
 *
 * <p>Programmatic UI, matching the repo's GboardPatchesSettingsActivity style
 * (no XML layouts). Kept deliberately simple — ScrollView + LinearLayout
 * instead of RecyclerView — so the skeleton is easy to review; swap in a
 * RecyclerView once the fork's dependency set is confirmed.
 *
 * <p>States: PIN setup → PIN entry → list. Auto-locks when the Activity
 * pauses (background) — see onPause().
 *
 * <p>Material look: dark card background, rounded corners are approximated
 * with padding + a darker card colour (TODO: use the repo's card drawable /
 * MaterialColors once the fork confirms which theme helpers exist).
 */
public final class GboardTypingHistoryActivity extends Activity {

    private static final int MAX_LIST = 200;
    private static final int REQUEST_POST_NOTIFICATIONS = 0x4750;
    private static final int COLOR_BG = 0xFF121212;
    private static final int COLOR_CARD = 0xFF1E1E1E;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_MUTED = 0xFFAAAAAA;
    private static final int COLOR_ACCENT = 0xFFBB86FC;
    private static final int COLOR_GRANTED = 0xFF4CAF50;
    private static final int COLOR_MISSING = 0xFFF44336;
    private static final int COLOR_WARN_BG = 0xFF3A2A00;

    private boolean unlocked;
    private String pinBuffer = "";
    private TextView pinDots;
    private LinearLayout root;
    private EditText searchBox;
    private LinearLayout listContainer;
    // Permission section, rebuilt on every onResume() so the status is
    // always fresh after the user comes back from Android Settings.
    private LinearLayout permissionsContainer;
    private TextView permissionsBanner;
    private String filter = "ALL"; // ALL | APPS | WEBSITES | PASSWORDS
    private String query = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));
        setContentView(root);
        if (TypingHistoryPinManager.isPinSet(this)) showPinEntry();
        else showPinSetup();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // User may have just granted a permission in Android Settings and
        // come back — re-check every row (and the banner) right away.
        if (unlocked) refreshPermissionsSection();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
            int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_POST_NOTIFICATIONS && unlocked) refreshPermissionsSection();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Auto-lock: leaving the Activity always requires the PIN again.
        unlocked = false;
    }

    // ---------------- PIN screens ----------------

    private void showPinSetup() {
        root.removeAllViews();
        root.addView(title("4-digit PIN set koro"));
        root.addView(muted("Ei PIN chara tomar lekha keu dekhte parbe na. PIN bhule gele lekha ar fire pawa jabe na."));
        pinDots = dotsView();
        root.addView(pinDots);
        addPinPad(true);
    }

    private void showPinEntry() {
        root.removeAllViews();
        root.addView(title("PIN dao"));
        root.addView(muted("Amar Lekha khulte 4-digit PIN lagbe."));
        pinDots = dotsView();
        root.addView(pinDots);
        addPinPad(false);
    }

    private TextView dotsView() {
        TextView v = new TextView(this);
        v.setTextSize(28);
        v.setGravity(Gravity.CENTER);
        v.setTextColor(COLOR_TEXT);
        v.setPadding(0, dp(16), 0, dp(16));
        updateDots(v);
        return v;
    }

    private void updateDots(TextView v) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < TypingHistoryPinManager.PIN_LENGTH; i++) {
            sb.append(i < pinBuffer.length() ? "● " : "○ ");
        }
        v.setText(sb.toString().trim());
    }

    /** Simple numeric pad (1-9, 0, backspace). No system keyboard is used. */
    private void addPinPad(final boolean setupMode) {
        pinBuffer = "";
        LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        String[][] rows = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"", "0", "⌫"}};
        for (String[] row : rows) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            for (String label : row) {
                Button b = new Button(this);
                b.setText(label);
                b.setTextSize(22);
                b.setTextColor(COLOR_TEXT);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                b.setLayoutParams(lp);
                b.setOnClickListener(v -> onPinKey(label, setupMode));
                r.addView(b);
            }
            pad.addView(r);
        }
        root.addView(pad);
    }

    private void onPinKey(String label, boolean setupMode) {
        if (label.equals("⌫")) {
            if (!pinBuffer.isEmpty()) pinBuffer = pinBuffer.substring(0, pinBuffer.length() - 1);
        } else if (!label.isEmpty() && pinBuffer.length() < TypingHistoryPinManager.PIN_LENGTH) {
            pinBuffer += label;
        }
        updateDots(pinDots);
        if (pinBuffer.length() != TypingHistoryPinManager.PIN_LENGTH) return;
        if (setupMode) {
            TypingHistoryPinManager.setPin(this, pinBuffer);
            Toast.makeText(this, "PIN set hoyeche", Toast.LENGTH_SHORT).show();
            unlocked = true;
            showList();
        } else if (TypingHistoryPinManager.isLockedOut(this)) {
            long waitSec = (TypingHistoryPinManager.lockedUntilMillis(this)
                    - System.currentTimeMillis()) / 1000 + 1;
            Toast.makeText(this, "Lock hoyeche — " + waitSec + " sec pore try koro",
                    Toast.LENGTH_SHORT).show();
            pinBuffer = "";
            updateDots(pinDots);
        } else if (TypingHistoryPinManager.verifyPin(this, pinBuffer)) {
            unlocked = true;
            showList();
        } else {
            Toast.makeText(this, "Vul PIN", Toast.LENGTH_SHORT).show();
            pinBuffer = "";
            updateDots(pinDots);
        }
    }

    // ---------------- List screen ----------------

    private void showList() {
        root.removeAllViews();
        root.addView(title("Amar Lekha"));
        // Permission section FIRST — before the list. If something is
        // missing the user grants it here, inside this Activity, instead
        // of hunting through Android Settings on their own.
        permissionsBanner = new TextView(this);
        permissionsBanner.setPadding(dp(12), dp(8), dp(12), dp(8));
        root.addView(permissionsBanner);
        TextView permTitle = new TextView(this);
        permTitle.setText("Permissions — ekhane thekei dao");
        permTitle.setTypeface(Typeface.DEFAULT_BOLD);
        permTitle.setTextSize(16);
        permTitle.setTextColor(COLOR_TEXT);
        permTitle.setPadding(0, dp(8), 0, dp(4));
        root.addView(permTitle);
        root.addView(muted("Ja dewa nei, tar pasher button e tap korlei thik Settings "
                + "page ta khulbe. Na dileo app cholbe — sudhu oi kaj ta hobe na, "
                + "niche banner e lekha thakbe konta bad porbe."));
        permissionsContainer = new LinearLayout(this);
        permissionsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(permissionsContainer);
        refreshPermissionsSection();
        searchBox = new EditText(this);
        searchBox.setHint("Search — app, site, field…");
        searchBox.setTextColor(COLOR_TEXT);
        searchBox.setHintTextColor(COLOR_MUTED);
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                query = s.toString().trim();
                refreshList();
            }
        });
        root.addView(searchBox);
        root.addView(filterRow());
        ScrollView scroll = new ScrollView(this);
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        refreshList();
    }

    // ---------------- Permissions section ----------------
    //
    // PIN unlock er pore, list er age. Prottek row: naam + technical naam +
    // keno lagbe + status chip + grant button. Button tap korlei thik
    // Settings page ta khule — user ke nije khujte hobe na. Settings theke
    // fire asle onResume() status gulo abar check kore.

    private interface PermissionCheck { boolean isGranted(); }

    private static final class PermissionRow {
        final String title;
        final String technical;
        final String why;
        final String actionLabel;
        final String missingLabel;
        final boolean optional;
        final PermissionCheck check;
        final Runnable action;

        PermissionRow(String title, String technical, String why, String actionLabel,
                String missingLabel, boolean optional, PermissionCheck check, Runnable action) {
            this.title = title;
            this.technical = technical;
            this.why = why;
            this.actionLabel = actionLabel;
            this.missingLabel = missingLabel;
            this.optional = optional;
            this.check = check;
            this.action = action;
        }
    }

    private void refreshPermissionsSection() {
        if (permissionsContainer == null) return;
        permissionsContainer.removeAllViews();

        java.util.List<PermissionRow> rows = new java.util.ArrayList<>();
        rows.add(new PermissionRow(
                "Saving ON koro",
                "Master switch (in-app, kono system permission na)",
                "ON na hole kichu save hobe na. Sob app ar browser er jonno ei ekta switch.",
                TypingHistoryPreferences.isMasterEnabled(this) ? "OFF koro" : "ON koro",
                "OFF ache",
                false,
                () -> TypingHistoryPreferences.isMasterEnabled(this),
                () -> {
                    boolean next = !TypingHistoryPreferences.isMasterEnabled(this);
                    TypingHistoryPreferences.setMasterEnabled(this, next);
                    Toast.makeText(this, next ? "Saving ON hoyeche" : "Saving OFF hoyeche",
                            Toast.LENGTH_SHORT).show();
                    refreshPermissionsSection();
                }));
        rows.add(new PermissionRow(
                "Website tracking (Accessibility)",
                "BIND_ACCESSIBILITY_SERVICE",
                "Website er naam mone rakhte. Shudhu browser er address bar pore, "
                        + "page er lekha kokhono pore na.",
                "Settings khulo",
                "Dewa nei",
                false,
                this::isAccessibilityEnabled,
                this::openAccessibilitySettings));
        rows.add(new PermissionRow(
                "Usage access",
                "PACKAGE_USAGE_STATS",
                "IME info patla hole samne kon app ache seta jachai korar backup rasta.",
                "Settings khulo",
                "Dewa nei",
                true,
                this::isUsageAccessGranted,
                this::openUsageAccessSettings));
        rows.add(new PermissionRow(
                "Notifications",
                "POST_NOTIFICATIONS (Android 13+)",
                "Save howar notice ar foreground service er jonno.",
                "Dao",
                "Dewa nei",
                true,
                this::isNotificationsGranted,
                this::requestNotificationPermission));
        rows.add(new PermissionRow(
                "Battery optimisation bondho",
                "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
                "Accessibility / resolver service ke system jate mere na fele.",
                "Settings khulo",
                "Dewa nei",
                true,
                this::isIgnoringBatteryOptimizations,
                this::openBatteryOptimizationSettings));
        rows.add(new PermissionRow(
                "Autofill service (optional)",
                "BIND_AUTOFILL_SERVICE",
                "Website er domain er alternative rasta (getWebDomain). Na dileo cholbe, "
                        + "Accessibility thaklei hobe.",
                "Settings khulo",
                "Dewa nei",
                true,
                this::isAutofillServiceEnabled,
                this::openAutofillSettings));
        rows.add(new PermissionRow(
                "Sob file access — backup export (optional)",
                "MANAGE_EXTERNAL_STORAGE",
                "Encrypted backup export korar jonno. Na dile file picker (SAF) diye export hobe.",
                "Settings khulo",
                "Dewa nei",
                true,
                this::isAllFilesAccessGranted,
                this::openAllFilesSettings));
        rows.add(new PermissionRow(
                "Quick Settings Tile (optional)",
                "BIND_QUICK_SETTINGS_TILE",
                "Master ON/OFF er jonno QS tile. Phone janay na tile add ache kina, "
                        + "tai ekhane sobsomoy manual dekhabe.",
                "QS e add koro",
                "Haate add korte hobe",
                true,
                () -> false,
                this::openQsTileHelp));

        int missingRequired = 0;
        for (PermissionRow row : rows) {
            if (!row.optional && !row.check.isGranted()) missingRequired++;
        }
        boolean websiteOn = TypingHistoryPreferences.isWebsiteTrackingEnabled(this);
        if (permissionsBanner != null) {
            if (!isAccessibilityEnabled() && websiteOn) {
                permissionsBanner.setText("Website tracking ON ache, kintu Accessibility dewa "
                        + "nei — site er naam UNKNOWN_SITE hisabe save hobe. App er lekha "
                        + "thik motoi save hobe.");
                permissionsBanner.setBackgroundColor(COLOR_WARN_BG);
                permissionsBanner.setTextColor(COLOR_TEXT);
            } else if (missingRequired > 0) {
                permissionsBanner.setText(missingRequired + " ta joruri permission dewa nei — "
                        + "niche theke diye nao. Na dileo list khulbe, sudhu oi kaj ta hobe na.");
                permissionsBanner.setBackgroundColor(COLOR_WARN_BG);
                permissionsBanner.setTextColor(COLOR_TEXT);
            } else {
                permissionsBanner.setText("Sob joruri permission thik ache.");
                permissionsBanner.setBackgroundColor(COLOR_CARD);
                permissionsBanner.setTextColor(COLOR_GRANTED);
            }
        }
        for (PermissionRow row : rows) permissionsContainer.addView(permissionRowView(row));
        // Android 13+ restricted-settings note — sideloaded app e Accessibility
        // ON korte gele ei step ta age lagte pare, na hole toggle ta grey thake.
        TextView restricted = muted("Android 13+ note: app ta Play Store theke na asle "
                + "Accessibility ON korte na parle age App info > (⋮) > Allow restricted "
                + "settings ON koro, tarpor ekhan theke Accessibility dao.");
        permissionsContainer.addView(restricted);
        // Manifest-only permissions — grant UI lage na, age thekei declare kora.
        permissionsContainer.addView(muted("Age thekei include ache (kono grant lage na): "
                + "QUERY_ALL_PACKAGES • FOREGROUND_SERVICE • RECEIVE_BOOT_COMPLETED • "
                + "INTERNET (favicon er jonno, default OFF — kono typed text pathay na)."));
    }

    private View permissionRowView(final PermissionRow row) {
        boolean granted = row.check.isGranted();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setBackgroundColor(COLOR_CARD);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        card.setLayoutParams(lp);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        midLp.setMargins(0, 0, dp(8), 0);
        mid.setLayoutParams(midLp);
        TextView name = new TextView(this);
        name.setText(row.title + (row.optional ? " (optional)" : ""));
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(COLOR_TEXT);
        mid.addView(name);
        TextView tech = new TextView(this);
        tech.setText(row.technical);
        tech.setTextSize(12);
        tech.setTextColor(COLOR_MUTED);
        mid.addView(tech);
        TextView why = new TextView(this);
        why.setText(row.why);
        why.setTextColor(COLOR_MUTED);
        mid.addView(why);
        card.addView(mid);

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView chip = new TextView(this);
        chip.setText(granted ? "Dewa ache" : row.missingLabel);
        chip.setTextColor(granted ? COLOR_GRANTED : COLOR_MISSING);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(0, 0, 0, dp(4));
        right.addView(chip);
        Button action = new Button(this);
        action.setText(row.actionLabel);
        action.setOnClickListener(v -> row.action.run());
        right.addView(action);
        card.addView(right);
        return card;
    }

    // ---------------- Permission checks ----------------

    private boolean isAccessibilityEnabled() {
        try {
            int enabled = Settings.Secure.getInt(getContentResolver(),
                    Settings.Secure.ACCESSIBILITY_ENABLED, 0);
            if (enabled != 1) return false;
            String services = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return services != null
                    && services.contains(TypingHistoryAccessibilityService.class.getName());
        } catch (Exception ex) {
            return false;
        }
    }

    private boolean isUsageAccessGranted() {
        try {
            AppOpsManager ops = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return false;
            return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
        } catch (Exception ex) {
            return false;
        }
    }

    private boolean isNotificationsGranted() {
        if (Build.VERSION.SDK_INT < 33) return true; // Runtime permission lage na.
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean isIgnoringBatteryOptimizations() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Exception ex) {
            return false;
        }
    }

    private boolean isAutofillServiceEnabled() {
        // Intentional: no TypingHistoryAutofillService is shipped (a no-op
        // AutofillService would break the user's real autofill once selected
        // — see the ManifestPatch + DESIGN.md section 9d). So this stays
        // false and the row shows "Dewa nei" — the row is optional and the
        // banner does not count it as missing.
        try {
            AutofillManager afm = (AutofillManager) getSystemService(Context.AUTOFILL_SERVICE);
            if (afm == null || !afm.hasEnabledAutofillServices()) return false;
            ComponentName current = afm.getAutofillServiceComponentName();
            return current != null && "dev.jason.gboardpatches.extension.typinghistory"
                    + ".TypingHistoryAutofillService".equals(current.getClassName());
        } catch (Exception ex) {
            return false;
        }
    }

    private boolean isAllFilesAccessGranted() {
        if (Build.VERSION.SDK_INT < 30) return true;
        return Environment.isExternalStorageManager();
    }

    // ---------------- Permission grant intents ----------------
    // Prottek ta try/catch e rakha — kono Settings page na thakle app crash
    // korbe na, Toast dekhabe. TODO: fork e prottek Settings action string
    // target device e verify koro.

    private void openAccessibilitySettings() {
        openSettingsIntent(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
    }

    private void openUsageAccessSettings() {
        openSettingsIntent(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) {
            openNotificationSettings();
            return;
        }
        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                REQUEST_POST_NOTIFICATIONS);
    }

    private void openNotificationSettings() {
        Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        openSettingsIntent(intent);
    }

    private void openBatteryOptimizationSettings() {
        Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        intent.setData(Uri.parse("package:" + getPackageName()));
        openSettingsIntent(intent);
    }

    private void openAutofillSettings() {
        // Android docs onujayi ACTION_REQUEST_SET_AUTOFILL_SERVICE e extra
        // dite hoy na — Intent er data URI te package dite hoy
        // ("package:<packageName>"), ar shudhu tokhon i call korte hoy
        // jokhon AutofillManager.hasEnabledAutofillServices() false dey.
        // NOTE: no TypingHistoryAutofillService is shipped (see above), so
        // this opens the system autofill chooser where the user keeps their
        // real autofill service. The row stays optional.
        Intent intent = new Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE);
        intent.setData(Uri.parse("package:" + getPackageName()));
        openSettingsIntent(intent);
    }

    private void openAllFilesSettings() {
        // TODO: verify in fork — Android 11+ e app-specific page er jonno
        // ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION + package Uri use
        // korte hote pare; eta general All-files page khulbe.
        openSettingsIntent(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
    }

    private void openQsTileHelp() {
        // GboardTypingHistoryTileService exists now: API 33+ asks the system
        // to add the tile, older Android shows the manual instruction.
        if (Build.VERSION.SDK_INT >= 33) {
            TileService.requestAddTileService(
                    GboardTypingHistoryTileService.componentName(this),
                    "Typing History",
                    null,
                    getMainExecutor(),
                    result -> {
                        if (result != TileService.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                            Toast.makeText(this,
                                    "QS panel khule Edit e giye Typing History tile ta add koro",
                                    Toast.LENGTH_LONG).show();
                        }
                    });
            return;
        }
        Toast.makeText(this,
                "QS panel khule Edit e giye Typing History tile ta add koro",
                Toast.LENGTH_LONG).show();
    }

    private void openSettingsIntent(Intent intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (ActivityNotFoundException ex) {
            Toast.makeText(this, "Settings khola jay ni", Toast.LENGTH_SHORT).show();
        }
    }

    private LinearLayout filterRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (String f : new String[]{"ALL", "APPS", "WEBSITES", "PASSWORDS"}) {
            Button b = new Button(this);
            b.setText(f.equals("ALL") ? "Sob" : f.equals("APPS") ? "Apps"
                    : f.equals("WEBSITES") ? "Websites" : "Passwords");
            b.setOnClickListener(v -> { filter = f; refreshList(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(2), dp(8), dp(2), dp(8));
            b.setLayoutParams(lp);
            row.addView(b);
        }
        return row;
    }

    private void refreshList() {
        if (listContainer == null) return;
        listContainer.removeAllViews();
        List<TypingHistoryEntry> entries = query.isEmpty()
                ? TypingHistoryStore.get(this).listAll(MAX_LIST)
                : TypingHistoryStore.get(this).search(query, MAX_LIST);
        List<TypingHistoryEntry> shown = new ArrayList<>();
        for (TypingHistoryEntry e : entries) {
            if (filter.equals("APPS") && e.sourceType != TypingHistoryEntry.SourceType.APP) continue;
            if (filter.equals("WEBSITES")
                    && e.sourceType != TypingHistoryEntry.SourceType.WEB) continue;
            if (filter.equals("PASSWORDS") && !e.isPassword) continue;
            shown.add(e);
        }
        if (shown.isEmpty()) {
            listContainer.addView(muted("Ekhono kichu save hoy ni — switch ta ON ache to?"));
            return;
        }
        String lastDay = "";
        SimpleDateFormat dayFmt = new SimpleDateFormat("d MMM yyyy", Locale.getDefault());
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
        for (TypingHistoryEntry e : shown) {
            String day = dayFmt.format(new Date(e.timestampMillis));
            if (!day.equals(lastDay)) {
                lastDay = day;
                TextView h = new TextView(this);
                h.setText(day);
                h.setTypeface(Typeface.DEFAULT_BOLD);
                h.setTextColor(COLOR_ACCENT);
                h.setPadding(0, dp(12), 0, dp(4));
                listContainer.addView(h);
            }
            listContainer.addView(entryCard(e, timeFmt.format(new Date(e.timestampMillis))));
        }
    }

    private View entryCard(final TypingHistoryEntry e, String time) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setBackgroundColor(COLOR_CARD);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        card.setLayoutParams(lp);

        // Same card, same palette (COLOR_CARD / COLOR_ACCENT from this file).
        // Web entries show a domain letter-avatar instead of the browser's
        // app icon; unknown-site entries show "?" — no new theme, no new
        // colours. See DESIGN.md section 6.
        if (e.sourceType == TypingHistoryEntry.SourceType.WEB && e.domain != null
                && !e.domain.isEmpty()) {
            card.addView(domainAvatar(e.domain));
        } else if (e.sourceType == TypingHistoryEntry.SourceType.UNKNOWN
                && TypingHistoryBrowserResolver.isBrowserPackage(e.packageName)) {
            card.addView(domainAvatar("?"));
        } else {
            ImageView icon = new ImageView(this);
            icon.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
            Drawable d = appIcon(e.packageName);
            if (d != null) icon.setImageDrawable(d);
            card.addView(icon);
        }

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        midLp.setMargins(dp(12), 0, dp(8), 0);
        mid.setLayoutParams(midLp);
        TextView name = new TextView(this);
        name.setText(e.displayName());
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(COLOR_TEXT);
        mid.addView(name);
        TextView sub = new TextView(this);
        String browser = TypingHistoryBrowserResolver.displayNameForPackage(e.packageName);
        String subText = (e.fieldHint != null ? e.fieldHint : e.fieldType.name()) + " • " + time;
        if (browser != null) subText = browser + " • " + subText;
        if (e.sourceType == TypingHistoryEntry.SourceType.UNKNOWN
                && TypingHistoryBrowserResolver.isBrowserPackage(e.packageName)) {
            subText = "Site unknown • " + subText;
        }
        sub.setText(subText);
        sub.setTextColor(COLOR_MUTED);
        mid.addView(sub);
        TextView body = new TextView(this);
        body.setText(e.displayText());
        body.setTextColor(COLOR_TEXT);
        body.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        mid.addView(body);
        card.addView(mid);

        Button copy = new Button(this);
        copy.setText("Copy");
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("typing-history", e.text));
            Toast.makeText(this, "Copy hoyeche", Toast.LENGTH_SHORT).show();
        });
        card.addView(copy);

        Button del = new Button(this);
        del.setText("✕");
        del.setOnClickListener(v -> {
            TypingHistoryStore.get(this).delete(e.id);
            refreshList();
        });
        card.addView(del);
        return card;
    }

    /** Domain letter-avatar: first letter, repo accent, round — same palette, no new theme. */
    private TextView domainAvatar(String domain) {
        TextView v = new TextView(this);
        String letter = "?";
        if (domain != null && !domain.isEmpty() && !domain.equals("?")) {
            letter = domain.substring(0, 1).toUpperCase(Locale.getDefault());
        }
        v.setText(letter);
        v.setTextSize(18);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(COLOR_TEXT);
        v.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(COLOR_ACCENT);
        v.setBackground(bg);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        return v;
    }

    private Drawable appIcon(String packageName) {
        if (packageName == null) return null;
        try {
            return getPackageManager().getApplicationIcon(packageName);
        } catch (PackageManager.NameNotFoundException ex) {
            return null;
        }
    }

    private TextView title(String s) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(22);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(COLOR_TEXT);
        v.setPadding(0, 0, 0, dp(8));
        return v;
    }

    private TextView muted(String s) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextColor(COLOR_MUTED);
        v.setPadding(0, 0, 0, dp(8));
        return v;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
