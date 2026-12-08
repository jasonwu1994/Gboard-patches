package dev.jason.gboardpatches.extension.clipboard;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.content.res.Resources;

import org.junit.Assert;
import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.webclipboard.WebClipboardPairingBlockHistory;
import dev.jason.gboardpatches.extension.webclipboard.WebClipboardPairingGuard;
import dev.jason.gboardpatches.extension.webclipboard.WebClipboardPreferences;

public final class GboardWebClipboardSettingsFeatureTest {
    @Test
    public void webServerPortRemainsEditableWhenWebClipboardIsDisabled() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        WebClipboardPreferences.ensureDefaults(preferences);
        WebClipboardPreferences.setEnabled(preferences, false);
        CapturingHost host = new CapturingHost(preferences);

        GboardPatchesSettingsContract.Screen screen =
                new GboardWebClipboardSettingsFeature().buildScreen(host);

        GboardPatchesSettingsContract.SelectorRow portRow =
                findSelectorRow(screen, "Web server port");

        Assert.assertTrue("port row should remain editable when feature is off",
                portRow.isEnabled());
    }

    @Test
    public void headerCarriesTileRecommendationAndEnableRowDoesNotRepeatIt() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        WebClipboardPreferences.ensureDefaults(preferences);
        CapturingHost host = new CapturingHost(preferences);

        GboardPatchesSettingsContract.Screen screen =
                new GboardWebClipboardSettingsFeature().buildScreen(host);

        Assert.assertTrue(screen.getHeaderSummary().contains("Quick Settings Tile"));
        Assert.assertTrue(screen.getHeaderSummary().contains("Recommended"));
        Assert.assertEquals("",
                ((GboardPatchesSettingsContract.ToggleRow) screen.getRows().get(0)).getSummary());
    }

    @Test
    public void pairingCodeRowAcceptsACustomCodeOfLettersAndDigits() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        WebClipboardPreferences.setPairingCode(preferences, "1234");
        CapturingHost host = new CapturingHost(preferences);
        GboardPatchesSettingsContract.Screen screen =
                new GboardWebClipboardSettingsFeature().buildScreen(host);
        findSelectorRow(screen, "Pairing code").getAction().run();

        host.textInputConsumer.accept("  AbCd1234efGH5678ijKL ");

        Assert.assertEquals("AbCd1234efGH5678ijKL",
                WebClipboardPreferences.getPairingCode(preferences));
    }

    @Test
    public void pairingCodeRowRejectsCodesOutsideTheAllowedShape() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        WebClipboardPreferences.setPairingCode(preferences, "1234");
        CapturingHost host = new CapturingHost(preferences);
        GboardPatchesSettingsContract.Screen screen =
                new GboardWebClipboardSettingsFeature().buildScreen(host);
        findSelectorRow(screen, "Pairing code").getAction().run();

        for (String rejected : new String[] {
                "", "123", "A".repeat(21), "12 34", "12-34", "pass word", "密碼1234"}) {
            try {
                host.textInputConsumer.accept(rejected);
                Assert.fail("accepted: " + rejected);
            } catch (IllegalArgumentException expected) {
                Assert.assertEquals("Enter 4 to 20 letters or digits.", expected.getMessage());
            }
        }

        Assert.assertEquals("1234", WebClipboardPreferences.getPairingCode(preferences));
        Assert.assertEquals(0, host.refreshCount);
    }

    @Test
    public void securitySectionExplainsTheWrongCodeLimitBelowRegenerate() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        CapturingHost host = new CapturingHost(preferences);

        GboardPatchesSettingsContract.Screen screen =
                new GboardWebClipboardSettingsFeature().buildScreen(host);

        GboardPatchesSettingsContract.Row limitRow = findRow(screen, "Wrong code limit");
        Assert.assertTrue(limitRow instanceof GboardPatchesSettingsContract.DetailRow);
        Assert.assertTrue(limitRow.getSummary().contains("5 wrong pairing codes"));
        Assert.assertTrue(limitRow.getSummary().contains("blocked for 1 minute"));
        Assert.assertTrue(limitRow.getSummary().contains("off and on again clears all blocks"));
        Assert.assertEquals(
                rowIndex(screen, "Regenerate pairing code") + 1,
                rowIndex(screen, "Wrong code limit"));
        Assert.assertEquals(
                rowIndex(screen, "Wrong code limit") + 1,
                rowIndex(screen, "Blocked IP addresses (last 24 hours)"));
    }

    @Test
    public void blockedRecordRowSaysWhenNothingWasBlocked() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        CapturingHost host = new CapturingHost(preferences);

        GboardPatchesSettingsContract.Screen screen =
                new GboardWebClipboardSettingsFeature().buildScreen(host);

        Assert.assertEquals("No IP address was blocked in the last 24 hours.",
                findRow(screen, "Blocked IP addresses (last 24 hours)").getSummary());
    }

    @Test
    public void blockedRecordRowListsSourcesFromTheLastDayOnly() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        long nowMs = System.currentTimeMillis();
        long dayMs = 24L * 60L * 60L * 1_000L;
        WebClipboardPreferences.recordPairingBlock(preferences, "192.168.1.99", nowMs - 2L * dayMs);
        WebClipboardPreferences.recordPairingBlock(preferences, "192.168.1.20", nowMs - 120_000L);
        WebClipboardPreferences.recordPairingBlock(preferences, "192.168.1.20", nowMs - 60_000L);
        WebClipboardPreferences.recordPairingBlock(preferences, "2001:db8:1:2::/64", nowMs - 30_000L);
        CapturingHost host = new CapturingHost(preferences);

        GboardPatchesSettingsContract.Screen screen =
                new GboardWebClipboardSettingsFeature().buildScreen(host);

        String[] lines = findRow(screen, "Blocked IP addresses (last 24 hours)")
                .getSummary().split("\n");
        Assert.assertEquals(2, lines.length);
        Assert.assertTrue(lines[0],
                lines[0].matches("\\d{2}-\\d{2} \\d{2}:\\d{2}  2001:db8:1:2::/64  \u00d71"));
        Assert.assertTrue(lines[1],
                lines[1].matches("\\d{2}-\\d{2} \\d{2}:\\d{2}  192\\.168\\.1\\.20  \u00d72"));
    }

    @Test
    public void unreadableBlockRecordStillRendersTheScreen() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        preferences.edit()
                .putString(WebClipboardPreferences.PREF_KEY_PAIRING_BLOCK_HISTORY,
                        "<b>\t\t\n\tnot-a-number\t1\t2\n" + "x".repeat(40_000))
                .commit();
        CapturingHost host = new CapturingHost(preferences);

        GboardPatchesSettingsContract.Screen screen =
                new GboardWebClipboardSettingsFeature().buildScreen(host);

        Assert.assertEquals("No IP address was blocked in the last 24 hours.",
                findRow(screen, "Blocked IP addresses (last 24 hours)").getSummary());
    }

    @Test
    public void blockedRecordMarksSourcesThatAreStillBlocked() throws Exception {
        long[] nowMs = {1_000L};
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(
                new WebClipboardPairingGuard.Clock() {
                    @Override
                    public long monotonicMs() {
                        return nowMs[0];
                    }

                    @Override
                    public long wallMs() {
                        return 1_700_000_000_000L;
                    }
                });
        java.net.InetAddress recorded = java.net.InetAddress.getByAddress(
                new byte[] {(byte) 192, (byte) 168, 1, 20});
        java.net.InetAddress unrecorded = java.net.InetAddress.getByAddress(
                new byte[] {(byte) 192, (byte) 168, 1, 21});
        for (int attempt = 0; attempt < 5; attempt++) {
            guard.authorize(recorded, "1234", "900" + attempt);
            guard.authorize(unrecorded, "1234", "900" + attempt);
        }
        nowMs[0] += 18_000L;
        String serialized = WebClipboardPairingBlockHistory.recordBlock(
                "", "192.168.1.20", 1_700_000_000_000L);
        serialized = WebClipboardPairingBlockHistory.recordBlock(
                serialized, "10.0.0.7", 1_700_000_000_000L - 60_000L);

        String[] lines = GboardClipboardSyncSettingsSection.forTests().blockedSourcesDetail(
                WebClipboardPairingBlockHistory.parse(serialized, 1_700_000_000_000L),
                guard.activeBlocks()).split("\n");

        Assert.assertEquals(3, lines.length);
        Assert.assertTrue(lines[0], lines[0].matches(
                "\\d{2}-\\d{2} \\d{2}:\\d{2}  192\\.168\\.1\\.20  \u00d71  blocked, 42 s left"));
        Assert.assertTrue(lines[1],
                lines[1].matches("\\d{2}-\\d{2} \\d{2}:\\d{2}  10\\.0\\.0\\.7  \u00d71"));
        Assert.assertEquals("192.168.1.21  blocked, 42 s left", lines[2]);
    }

    @Test
    public void blockedRecordShowsAtMostTwentySourcesAndCountsTheRest() {
        String serialized = "";
        for (int index = 0; index < 25; index++) {
            serialized = WebClipboardPairingBlockHistory.recordBlock(
                    serialized, "10.0.0." + index, 1_700_000_000_000L + index);
        }

        String[] lines = GboardClipboardSyncSettingsSection.forTests().blockedSourcesDetail(
                WebClipboardPairingBlockHistory.parse(serialized, 1_700_000_000_100L),
                Collections.emptyList()).split("\n");

        Assert.assertEquals(21, lines.length);
        Assert.assertTrue(lines[0],
                lines[0].matches("\\d{2}-\\d{2} \\d{2}:\\d{2}  10\\.0\\.0\\.24  \u00d71"));
        Assert.assertEquals("\u2026 +5", lines[20]);
    }

    @Test
    public void blockedRecordHandlesMissingInputs() {
        Assert.assertEquals("No IP address was blocked in the last 24 hours.",
                GboardClipboardSyncSettingsSection.forTests().blockedSourcesDetail(null, null));
    }

    private static int rowIndex(GboardPatchesSettingsContract.Screen screen, String titlePrefix) {
        for (int index = 0; index < screen.getRows().size(); index++) {
            GboardPatchesSettingsContract.Row row = screen.getRows().get(index);
            if (row.getTitle().toString().startsWith(titlePrefix)) {
                return index;
            }
        }
        return -1;
    }

    private static GboardPatchesSettingsContract.Row findRow(
            GboardPatchesSettingsContract.Screen screen,
            String titlePrefix) {
        int index = rowIndex(screen, titlePrefix);
        if (index < 0) {
            throw new AssertionError("Missing row with title prefix: " + titlePrefix);
        }
        return screen.getRows().get(index);
    }

    private static GboardPatchesSettingsContract.SelectorRow findSelectorRow(
            GboardPatchesSettingsContract.Screen screen,
            String titlePrefix) {
        for (GboardPatchesSettingsContract.Row row : screen.getRows()) {
            if (row instanceof GboardPatchesSettingsContract.SelectorRow selectorRow
                    && row.getTitle().toString().startsWith(titlePrefix)) {
                return selectorRow;
            }
        }
        throw new AssertionError("Missing selector row with title prefix: " + titlePrefix);
    }

    private static final class CapturingHost extends dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsTestHost {
        private final SharedPreferences preferences;
        private final Context context;
        private GboardPatchesSettingsContract.TextValueConsumer textInputConsumer;
        private int refreshCount;

        private CapturingHost(SharedPreferences preferences) {
            this.preferences = preferences;
            this.context = new ContextWrapper(null) {
                @Override
                public Context getApplicationContext() {
                    return this;
                }

                @Override
                public SharedPreferences getSharedPreferences(String name, int mode) {
                    return CapturingHost.this.preferences;
                }

                @Override
                public Resources getResources() {
                    return Resources.getSystem();
                }

                @Override
                public ClassLoader getClassLoader() {
                    return CapturingHost.class.getClassLoader();
                }
            };
        }

        @Override
        public Context getContext() {
            return context;
        }

        @Override
        public void refresh() {
            refreshCount++;
        }

        @Override
        public void openFeature(GboardPatchesSettingsContract.Feature feature) {
        }

        @Override
        public void showChoiceDialog(String title, String[] labels, String[] values,
                String currentValue, String customValue, Runnable customAction,
                GboardPatchesSettingsContract.StringValueConsumer valueConsumer) {
        }

        @Override
        public void showPositiveIntegerDialog(String title, String hint, int initialValue,
                GboardPatchesSettingsContract.PositiveIntegerConsumer consumer) {
        }

        @Override
        public void showTextInputDialog(String title, String hint, String initialValue,
                GboardPatchesSettingsContract.TextValueConsumer consumer) {
            textInputConsumer = consumer;
        }

        @Override
        public void showPreviewDialog(GboardPatchesSettingsContract.PreviewSpec previewSpec) {
        }

        @Override
        public void createTextDocument(String fileName, String mimeType, String text,
                Runnable completionAction) {
        }

        @Override
        public void openTextDocument(String[] mimeTypes,
                GboardPatchesSettingsContract.StringValueConsumer valueConsumer) {
        }
    }

    private static final class InMemorySharedPreferences implements SharedPreferences {
        private final Map<String, Object> values = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return Collections.unmodifiableMap(new HashMap<>(values));
        }

        @Override
        public String getString(String key, String defValue) {
            Object value = values.get(key);
            return value instanceof String ? (String) value : defValue;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key, Set<String> defValues) {
            Object value = values.get(key);
            return value instanceof Set ? (Set<String>) value : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object value = values.get(key);
            return value instanceof Number ? ((Number) value).intValue() : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            Object value = values.get(key);
            return value instanceof Number ? ((Number) value).longValue() : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            Object value = values.get(key);
            return value instanceof Number ? ((Number) value).floatValue() : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object value = values.get(key);
            return value instanceof Boolean ? (Boolean) value : defValue;
        }

        @Override
        public boolean contains(String key) {
            return values.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new Editor() {
                private final Map<String, Object> pending = new HashMap<>();
                private boolean clearRequested;

                @Override
                public Editor putString(String key, String value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putStringSet(String key, Set<String> values) {
                    pending.put(key, values);
                    return this;
                }

                @Override
                public Editor putInt(String key, int value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putLong(String key, long value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putFloat(String key, float value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putBoolean(String key, boolean value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor remove(String key) {
                    pending.put(key, null);
                    return this;
                }

                @Override
                public Editor clear() {
                    clearRequested = true;
                    pending.clear();
                    return this;
                }

                @Override
                public boolean commit() {
                    apply();
                    return true;
                }

                @Override
                public void apply() {
                    if (clearRequested) {
                        values.clear();
                    }
                    for (Map.Entry<String, Object> entry : pending.entrySet()) {
                        if (entry.getValue() == null) {
                            values.remove(entry.getKey());
                        } else {
                            values.put(entry.getKey(), entry.getValue());
                        }
                    }
                }
            };
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(
                OnSharedPreferenceChangeListener listener) {
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(
                OnSharedPreferenceChangeListener listener) {
        }
    }
}
