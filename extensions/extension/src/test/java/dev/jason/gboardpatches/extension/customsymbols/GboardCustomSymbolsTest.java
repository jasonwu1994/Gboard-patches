package dev.jason.gboardpatches.extension.customsymbols;

import static org.junit.Assert.*;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.*;
import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.EditText;
import org.robolectric.Robolectric;
import org.robolectric.shadows.ShadowAlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;

import dev.jason.gboardpatches.extension.keyboard.GboardKeyboardLayoutSettingsGroupFeature;
import dev.jason.gboardpatches.extension.keyboard.GboardKeyboardToolsSettingsGroupFeature;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GboardCustomSymbolsTest {
    @Test
    public void presetFilesRoundTripBothFormatsThroughSettings() throws Exception {
        try (var controller = org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup()) {
            var activity = controller.get();
            var feature = new GboardCustomSymbolsSettingsFeature(activity, owner -> true,
                    owner -> true, (owner, names, save) -> {});
            for (String preset : List.of("""
                    {"version":1,"enabled":true,"columns":6,
                     "groups":[{"name":"Math","symbols":"≤ ≥ ±"}]}
                    """, """
                    {"version":2,"enabled":true,"columns":8,
                     "groups":[{"name":"Keys","items":["😂","€","↑"]}],
                     "labels":{"↑":"Up","😂":"Laugh"}}
                    """, """
                    {"version":2,"enabled":true,"columns":4,
                     "groups":[{"name":"Spaces","items":[" ","a b","\\u00a0"]}]}
                    """)) {
                var exported = new java.util.ArrayList<String>();
                Host adapter = (Host) java.lang.reflect.Proxy.newProxyInstance(
                        getClass().getClassLoader(), new Class<?>[]{Host.class}, (proxy, method, args) -> {
                            switch (method.getName()) {
                                case "openBinaryDocument" -> ((BinaryDocumentConsumer) args[2]).accept(
                                        new BinaryDocument("symbols.json", "application/json",
                                                preset.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                                case "showManagedDialog" -> ((ManagedDialogAction) args[0]).show(() -> {});
                                case "createTextDocument" -> exported.add((String) args[2]);
                            }
                            return null;
                        });
                var host = new FeatureHost() {
                    public Context getContext() { return activity; }
                    public void submit(Intent intent) { intent.apply(adapter); }
                };
                var files = feature.buildScreen(host).getSections().get(2);
                ((ActionRow) files.getItems().get(0)).getAction().run();
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
                var confirm = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
                assertTrue(preset, confirm != null && confirm.isShowing());
                confirm.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
                files = feature.buildScreen(host).getSections().get(2);
                ((ActionRow) files.getItems().get(1)).getAction().run();
                assertEquals(1, exported.size());
                assertEquals(new org.json.JSONObject(preset).getInt("version"),
                        new org.json.JSONObject(exported.get(0)).getInt("version"));
                assertEquals(GboardCustomSymbolsConfig.parse(preset).json(),
                        GboardCustomSymbolsConfig.parse(exported.get(0)).json());
            }
        }
    }

    @Test
    public void firstColumnChoiceAfterPreviewRefreshPreservesTheDraggedOrder() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        var prefs = context.getSharedPreferences("gboard_patches_settings", 0);
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("Letters", "A B");
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY, config.json()).commit();
        Host adapter = (Host) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{Host.class}, (proxy, method, args) -> {
                    if ("showChoiceDialog".equals(method.getName())) {
                        ((StringValueConsumer) args[6]).accept("4");
                    }
                    if ("showMessage".equals(method.getName())) fail("Unexpected error: " + args[0]);
                    return null;
                });
        var host = new FeatureHost() {
            public Context getContext() { return context; }
            public void submit(Intent intent) { intent.apply(adapter); }
        };
        var feature = new GboardCustomSymbolsSettingsFeature(context, owner -> true,
                owner -> true, (owner, names, save) -> {});
        var before = feature.buildScreen(host);
        assertTrue(GboardCustomSymbolsConfig.persistMove(prefs, "user:Letters", List.of("A", "B"), 0, 1));
        assertTrue("Closing the keyboard preview must refresh the page", feature.updatesDuringKeyboardPreview());
        var refreshed = feature.buildScreen(host);
        assertEquals("A  B", ((ActionRow) before.getSections().get(1).getItems().get(0)).getSummary());
        assertEquals("B  A", ((ActionRow) refreshed.getSections().get(1).getItems().get(0)).getSummary());
        ((ActionRow) refreshed.getSections().get(0).getItems().get(1)).getAction().run();
        var saved = GboardCustomSymbolsConfig.read(prefs);
        assertEquals(4, saved.columns);
        assertEquals(List.of("B", "A"), saved.symbols("user:Letters"));

        // The background drag can finish after the settings rows have already been rebuilt.
        var current = saved.copy();
        current.columns = 8;
        assertTrue(saved.save(prefs, current, () -> true));
        var pending = feature.buildScreen(host);
        assertTrue(GboardCustomSymbolsConfig.persistMove(prefs, "user:Letters", List.of("B", "A"), 0, 1));
        ((ActionRow) pending.getSections().get(0).getItems().get(1)).getAction().run();
        var merged = GboardCustomSymbolsConfig.read(prefs);
        assertEquals(4, merged.columns);
        assertEquals(List.of("A", "B"), merged.symbols("user:Letters"));
    }

    @Test
    public void editorFitsTheVisibleFrameAndReturnsToContentHeightWhenKeyboardHides() {
        try (var controller = Robolectric.buildActivity(android.app.Activity.class).setup()) {
            var activity = controller.get();
            var body = new android.widget.ScrollView(activity);
            body.addView(new View(activity));
            var dialog = new AlertDialog.Builder(activity).setTitle("Group").setView(body)
                    .setPositiveButton("Save", null).show();
            var window = dialog.getWindow();
            window.getDecorView().layout(0, 0, 1159, 1521);
            body.layout(0, 0, 1159, 971);
            body.getChildAt(0).layout(0, 0, 1159, 971);
            GboardCustomSymbolsSettingsFeature.fitEditor(window, body, 1354);
            assertEquals(1354, window.getAttributes().height);
            window.getDecorView().layout(0, 0, 1159, 1354);
            body.layout(0, 0, 1159, 804);
            body.getChildAt(0).layout(0, 0, 1159, 971);
            GboardCustomSymbolsSettingsFeature.fitEditor(window, body, 1354);
            assertEquals(1354, window.getAttributes().height);
            GboardCustomSymbolsSettingsFeature.fitEditor(window, body, 2500);
            assertEquals(ViewGroup.LayoutParams.WRAP_CONTENT, window.getAttributes().height);
            dialog.dismiss();
        }
    }

    @Test
    public void labelsFollowTheValueUntilItsLastGroupIsRemoved() throws Exception {
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("A", "x \u200b");
        config.add("B", "\u200b");
        assertEquals(1, new org.json.JSONObject(config.json()).getInt("version"));
        var edit = config.copy();
        edit.setLabel("\u200b", "Break here");
        assertEquals("ZWSP", config.display("\u200b"));
        edit.groups.remove(0);
        var copy = GboardCustomSymbolsConfig.parse(edit.json());
        assertEquals("Break here", copy.display("\u200b"));
        copy.setLabel("\u200b", "");
        assertEquals("ZWSP", copy.display("\u200b"));
        edit.groups.remove(0);
        assertFalse(edit.json().contains("Break here"));
        assertEquals("NBSP", edit.display("\u00a0"));
        assertEquals("ZWJ", edit.display("\u200d"));
        assertEquals("ZWNJ", edit.display("\u200c"));
        assertEquals("U+2009", edit.display("\u2009"));
    }

    @Test
    public void mixedPresetVersionsAndAmbiguousKeysCannotSilentlyDropData() throws Exception {
        String v2 = """
                {"groups":[{"name":"A","items":["x"]}],"labels":{"x":"One"},
                 "enabled":true,"columns":8,"version":2}
                """;
        assertEquals("One", GboardCustomSymbolsConfig.parse(v2).display("x"));
        String mixed = v2.replace("\"items\"", "\"symbols\":\"y\",\"items\"");
        assertThrows(Exception.class, () -> GboardCustomSymbolsConfig.parse(mixed));
        assertThrows(Exception.class, () -> GboardCustomSymbolsConfig.parse(
                mixed.replace("2}", "1}").replace(",\"items\":[\"x\"]", "")));
        assertThrows(Exception.class, () -> GboardCustomSymbolsConfig.parse(
                v2.replace("\"One\"", "\"One\",\"\\u0078\":\"Two\"")));
        assertThrows(Exception.class, () -> GboardCustomSymbolsConfig.parse(
                v2.replace("\"version\"", "\"version\":1,\"version\"")));
        assertThrows(Exception.class, () -> GboardCustomSymbolsConfig.parse(v2 + '\0' + "junk"));
    }

    @Test
    public void invisibleKeyNamesCannotHideKeysOrBreakGroupRows() {
        var config = GboardCustomSymbolsConfig.defaults();
        for (String name : List.of("\u200b", "\u200e\u200f", "A\u2028B", "\ufe0f")) {
            assertThrows(IllegalArgumentException.class, () -> config.add(name, "x"));
            assertThrows(IllegalArgumentException.class, () -> config.setLabel("x", name));
        }
        assertEquals("U+FE0F", GboardCustomSymbolsConfig.defaultDisplay("\ufe0f"));
        assertEquals("❤️", GboardCustomSymbolsConfig.defaultDisplay("❤️"));
    }

    @Test
    public void invalidNamedPresetsFailBeforeReplacingAnySettings() throws Exception {
        String preset = """
                {"version":2,"enabled":true,"columns":8,
                 "groups":[{"name":"Keys","items":["x"]}],"labels":{"x":"Key"}}
                """;
        for (String invalid : List.of("a".repeat(33), "  ", "\\u200b", "\\ud800", "\\u2028x")) {
            assertThrows(invalid, IllegalArgumentException.class,
                    () -> GboardCustomSymbolsConfig.parse(preset.replace("Key\"", invalid + "\"")));
        }
        for (String items : List.of("[]", "[\"x\",\"x\"]", "[\"\\u0001\"]", "[null]")) {
            assertThrows(Exception.class, () -> GboardCustomSymbolsConfig.parse(
                    preset.replace("[\"x\"]", items)));
        }
        assertThrows(IllegalArgumentException.class, () -> GboardCustomSymbolsConfig.parse(
                preset.replace("\"x\":\"Key\"", "\"y\":\"Key\"")));
        var config = GboardCustomSymbolsConfig.defaults();
        config.edit(0, "Keys", List.of("a b", "\u00a0", " "));
        assertEquals(List.of("a b", "\u00a0", " "),
                GboardCustomSymbolsConfig.parse(config.json()).symbols("user:Keys"));
    }

    @Test
    public void editingAGroupMixesBulkTextAndNamedCodePointsWithoutSavingCancelledChanges() {
        try (var controller = Robolectric.buildActivity(android.app.Activity.class).setup()) {
            var context = controller.get();
            Host adapter = (Host) java.lang.reflect.Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[]{Host.class}, (proxy, method, args) -> {
                        if ("showManagedDialog".equals(method.getName())) {
                            ((ManagedDialogAction) args[0]).show(() -> {});
                        }
                        return null;
                    });
            var host = new FeatureHost() {
                public Context getContext() { return context; }
                public void submit(Intent intent) { intent.apply(adapter); }
            };
            var feature = new GboardCustomSymbolsSettingsFeature(context, owner -> true,
                    owner -> true, (owner, names, save) -> {});
            var prefs = context.getSharedPreferences("gboard_patches_settings", 0);
            var groups = feature.buildScreen(host).getSections().get(1);
            ((ActionRow) groups.getItems().get(0)).getAction().run();
            AlertDialog group = ShadowAlertDialog.getLatestAlertDialog();
            var fields = controls(group, EditText.class);
            fields.get(0).setText("Special");
            assertFalse(button(group, "Add 0 symbols").isEnabled());
            String invalidBatch = "x".repeat(65);
            fields.get(1).setText(invalidBatch);
            assertNotNull(fields.get(1).getError());
            click(group, "Add one symbol");
            AlertDialog cancelled = ShadowAlertDialog.getLatestAlertDialog();
            assertNotSame(group, cancelled);
            cancelled.cancel();
            assertEquals(invalidBatch, fields.get(1).getText().toString());
            fields.get(1).setText("≤ ≥ U+200B");
            assertNull(fields.get(1).getError());
            assertTrue(button(group, "Add 3 symbols").isEnabled());
            click(group, "Add one symbol");
            assertEquals("≤ ≥ U+200B", fields.get(1).getText().toString());
            AlertDialog item = ShadowAlertDialog.getLatestAlertDialog();
            click(item, "Unicode code point");
            assertTrue(controls(item, RadioButton.class).get(1).isChecked());
            var edit = controls(item, EditText.class);
            edit.get(0).setText("U+D800");
            item.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertTrue(item.isShowing());
            edit.get(0).setText("U+00A0");
            assertTrue(hasText(item, "NBSP"));
            edit.get(1).setText("Glue");
            assertTrue(hasText(item, "Glue"));
            assertTrue(hasText(item, "U+00A0"));
            click(item, "Direct input");
            edit.get(0).setText("U+200B");
            assertTrue(hasText(item, "U+0055"));
            click(item, "Unicode code point");
            assertEquals("U+00A0", edit.get(0).getText().toString());
            item.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertFalse(item.isShowing());
            assertEquals("≤ ≥ U+200B", fields.get(1).getText().toString());
            fields.get(1).setText("≤ ≥ U+200B ≤");
            click(group, "Add 3 symbols");
            assertEquals("", fields.get(1).getText().toString());
            fields.get(1).setText("≤ ≥");
            assertFalse(button(group, "Add 0 symbols").isEnabled());
            fields.get(1).setText("≤ ≥ ±");
            assertTrue(button(group, "Add 1 symbol").isEnabled());
            assertFalse(prefs.contains(GboardCustomSymbolsConfig.KEY));
            group.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertFalse(group.isShowing());
            assertEquals(List.of("\u00a0", "≤", "≥", "U+200B", "±"),
                    GboardCustomSymbolsConfig.read(prefs).symbols("user:Special"));
            var saved = prefs.getString(GboardCustomSymbolsConfig.KEY, "");
            groups = feature.buildScreen(host).getSections().get(1);
            ActionRow row = (ActionRow) groups.getItems().get(0);
            assertTrue(row.getSummary().contains("Glue"));
            row.getAction().run();
            group = ShadowAlertDialog.getLatestAlertDialog();
            click(group, "Glue");
            item = ShadowAlertDialog.getLatestAlertDialog();
            edit = controls(item, EditText.class);
            assertEquals("\u00a0", edit.get(0).getText().toString());
            click(item, "Unicode code point");
            assertEquals("U+00A0", edit.get(0).getText().toString());
            edit.get(1).setText("Changed");
            item.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            group.cancel();
            assertEquals(saved, prefs.getString(GboardCustomSymbolsConfig.KEY, ""));
        }
    }

    private static void click(AlertDialog dialog, String text) {
        button(dialog, text).performClick();
    }

    private static android.widget.Button button(AlertDialog dialog, String text) {
        return controls(dialog, android.widget.Button.class).stream()
                .filter(b -> b.getText().toString().startsWith(text))
                .findFirst().orElseThrow(() -> new AssertionError("Missing button " + text));
    }

    private static boolean hasText(AlertDialog dialog, String text) {
        return controls(dialog, TextView.class).stream().anyMatch(view ->
                !(view instanceof EditText) && view.getText().toString().contains(text));
    }

    static <T extends View> List<T> controls(AlertDialog dialog, Class<T> type) {
        var result = new java.util.ArrayList<T>();
        collect(dialog.getWindow().getDecorView(), type, result);
        return result;
    }

    private static <T extends View> void collect(View view, Class<T> type, List<T> result) {
        if (type.isInstance(view)) result.add(type.cast(view));
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), type, result);
        }
    }

    @Test
    public void namedKeysKeepRawValuesAndLabelsThroughExportAndDrag() throws Exception {
        String source = """
                {"version":2,"enabled":true,"columns":8,
                 "groups":[{"name":"Marks","items":["\\u00a0","\\u200b","👩‍💻","U+200B"]}],
                 "labels":{"\\u00a0":"No break","\\u200b":"Zero"}}
                """;
        var config = GboardCustomSymbolsConfig.parse(source);
        var prefs = RuntimeEnvironment.getApplication().getSharedPreferences("named", 0);
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY, config.json()).commit();
        assertTrue(GboardCustomSymbolsConfig.persistMove(prefs, "user:Marks",
                List.of("\u00a0", "\u200b", "👩‍💻", "U+200B"), 0, 2));
        var result = GboardCustomSymbolsConfig.read(prefs);
        assertEquals(List.of("\u200b", "👩‍💻", "\u00a0", "U+200B"), result.symbols("user:Marks"));
        var labels = new org.json.JSONObject(result.json()).getJSONObject("labels");
        assertEquals("No break", labels.getString("\u00a0"));
        assertEquals("Zero", labels.getString("\u200b"));
    }

    @Test
    public void invisibleSymbolsSurviveHistoryAndFavoritesWithoutChangingTheirValues() {
        var prefs = RuntimeEnvironment.getApplication().getSharedPreferences("invisible", 0);
        var store = new GboardCustomSymbolsStorage(prefs, () -> {});
        var symbols = List.of("\u200b", "\u00a0", "\u200e", "\u200f", " ", "\u3000");
        for (String value : symbols) {
            store.record(value);
            assertTrue(store.favorite(value));
        }
        var reopened = new GboardCustomSymbolsStorage(prefs, () -> {});
        var expected = new java.util.ArrayList<>(symbols);
        java.util.Collections.reverse(expected);
        assertEquals(expected, reopened.favorites());
        assertEquals(expected, reopened.recents());
        for (String invalid : List.of("", "\n", "\u0001", "\ud800", "\u2028", "\u2029")) {
            assertFalse(reopened.favorite(invalid));
        }
    }

    @Test
    public void brokenStoredLayoutStaysDisabledUntilExplicitReplacement() throws Exception {
        var prefs = RuntimeEnvironment.getApplication().getSharedPreferences("damaged-layout", 0);
        String raw = "{\"enabled\":false,\"groups\":[";
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY, raw).commit();
        var config = GboardCustomSymbolsConfig.read(prefs);
        assertFalse(config.enabled());
        assertFalse(config.save(prefs, config.copy(), () -> true));
        assertEquals(raw, prefs.getString(GboardCustomSymbolsConfig.KEY, null));
        var imported = GboardCustomSymbolsConfig.parse(GboardCustomSymbolsConfig.defaults().json());
        assertTrue(config.save(prefs, imported, () -> true));
        prefs.edit().putInt(GboardCustomSymbolsConfig.KEY, 7).commit();
        var invalidType = GboardCustomSymbolsConfig.read(prefs);
        assertFalse(invalidType.enabled());
        assertFalse(invalidType.save(prefs, imported, () -> false));
        assertEquals(7, prefs.getInt(GboardCustomSymbolsConfig.KEY, 0));
        assertTrue(invalidType.save(prefs, imported, () -> true));
        assertTrue(GboardCustomSymbolsConfig.read(prefs).enabled());
    }

    @Test
    public void presetImportRequestsABoundedStreamAndRejectsMalformedUtf8() {
        Context context = RuntimeEnvironment.getApplication();
        var calls = new java.util.ArrayList<String>();
        Host adapter = (Host) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{Host.class}, (proxy, method, args) -> {
                    calls.add(method.getName());
                    if ("openBinaryDocument".equals(method.getName()) && args.length == 3) {
                        calls.add(String.valueOf(args[1]));
                        var reader = (BinaryDocumentConsumer) args[2];
                        byte[] bytes = ("{\"version\":1,\"enabled\":true,\"columns\":8,\"groups\":"
                                + "[{\"name\":\"X\",\"symbols\":\"a\"}]}").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                        bytes[bytes.length - 5] = (byte) 0xff;
                        reader.accept(new BinaryDocument("symbols.json", "application/json", bytes));
                    }
                    return null;
                });
        var host = new FeatureHost() {
            public Context getContext() { return context; }
            public void submit(Intent intent) { intent.apply(adapter); }
        };
        var feature = new GboardCustomSymbolsSettingsFeature(context, owner -> true,
                owner -> true, (owner, names, save) -> {});
        var files = feature.buildScreen(host).getSections().get(2);
        ((ActionRow) files.getItems().get(0)).getAction().run();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertEquals(List.of("openBinaryDocument", "49152", "showMessage"), calls);
    }

    @Test
    public void invalidUnicodeCannotCorruptPresetsOrReachTheEditorFromBackups() throws Exception {
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("Math", "≠ ≤");
        String original = config.json();
        assertThrows(IllegalArgumentException.class, () ->
                GboardCustomSymbolsConfig.parse(original.replace("Math", "\\ud800")));
        assertThrows(IllegalArgumentException.class, () -> config.add("Bad", "A\udc00"));
        assertThrows(IllegalArgumentException.class, () -> config.add("\u3000", "A"));
        assertEquals(original, config.json());
        var prefs = RuntimeEnvironment.getApplication().getSharedPreferences("broken-history", 0);
        prefs.edit().putString(GboardCustomSymbolsStorage.RECENTS, "a\nb\u0001👩‍💻")
                .putString(GboardCustomSymbolsStorage.FAVORITES, "a\tb\u0001≠").apply();
        var store = new GboardCustomSymbolsStorage(prefs, () -> {});
        assertEquals(List.of("👩‍💻"), store.recents());
        assertEquals(List.of("≠"), store.favorites());
        assertFalse(store.favorite("A\u0001B"));
        store.record("\ud800");
        assertEquals(List.of("👩‍💻"), store.recents());
    }

    @Test
    public void customSymbolsAppearsOnceAtTheEndOfLayoutAndSymbols() {
        Context context = RuntimeEnvironment.getApplication();
        var layout = new GboardKeyboardLayoutSettingsGroupFeature(context).getNavigationChildren();
        var tools = new GboardKeyboardToolsSettingsGroupFeature(context).getNavigationChildren();
        var symbols = layout.get(layout.size() - 1);
        assertTrue(symbols instanceof GboardCustomSymbolsSettingsFeature);
        context.getApplicationInfo().metaData = new Bundle();
        assertFalse(symbols.isAvailable(context));
        context.getApplicationInfo().metaData.putBoolean(
                GboardPatchesFeatureAvailability.FEATURE_TOP_ROW_SWIPE, true);
        assertFalse(symbols.isAvailable(context));
        context.getApplicationInfo().metaData.clear();
        context.getApplicationInfo().metaData.putBoolean(
                GboardPatchesFeatureAvailability.FEATURE_CUSTOM_SYMBOLS, true);
        assertTrue(symbols.isAvailable(context));
        assertEquals(1, layout.stream().filter(GboardCustomSymbolsSettingsFeature.class::isInstance).count());
        assertFalse(tools.stream().anyMatch(GboardCustomSymbolsSettingsFeature.class::isInstance));
    }

    @Test
    public void staleFavoriteDragNeverReordersRestoredValues() {
        var prefs = RuntimeEnvironment.getApplication().getSharedPreferences("stale-stars", 0);
        var storage = new GboardCustomSymbolsStorage(prefs, () -> {});
        storage.favorite("A");
        storage.favorite("B");
        List<String> before = storage.favorites();
        prefs.edit().putString("symbol_favorites", "C\u0001D").commit();
        assertFalse(storage.moveFavorite(before, 0, 1));
        assertEquals(List.of("C", "D"), storage.favorites());
    }

    @Test
    public void staleColumnChoiceCannotOverwriteAnImportOrAnotherColumnChange() throws Exception {
        var prefs = RuntimeEnvironment.getApplication().getSharedPreferences("changed-layout", 0);
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("Set", "A B");
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY, config.json()).commit();
        var screen = GboardCustomSymbolsConfig.read(prefs);
        for (String replacement : List.of(config.json().replace("A B", "B C"),
                config.json().replace("Set", "New"), config.json().replace("8", "6"), "{")) {
            prefs.edit().putString(GboardCustomSymbolsConfig.KEY, replacement).commit();
            assertFalse(screen.saveColumns(prefs, 4, () -> true));
            assertEquals(replacement, prefs.getString(GboardCustomSymbolsConfig.KEY, null));
        }
    }

    @Test
    public void staleSettingsCannotUndoDragAndSyncFailureRollsBackOnlyLayout() throws Exception {
        var prefs = RuntimeEnvironment.getApplication().getSharedPreferences("stale-settings", 0);
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("Letters", "A B");
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY, config.json()).commit();
        var screen = GboardCustomSymbolsConfig.read(prefs);
        assertTrue(GboardCustomSymbolsConfig.persistMove(prefs, "user:Letters", List.of("A", "B"), 0, 1));
        var updated = screen.copy();
        updated.columns = 9;
        assertFalse(screen.save(prefs, updated, () -> true));
        var current = GboardCustomSymbolsConfig.read(prefs);
        assertEquals(List.of("B", "A"), current.symbols("user:Letters"));
        assertFalse(current.save(prefs, updated, () -> {
            prefs.edit().putString("other", "kept").apply();
            throw new AssertionError("mirror unavailable");
        }));
        assertEquals(current.json(), prefs.getString(GboardCustomSymbolsConfig.KEY, ""));
        assertEquals("kept", prefs.getString("other", ""));
    }

    @Test
    public void sensitiveEditorsNeverContributeToHistory() {
        android.view.inputmethod.EditorInfo info = new android.view.inputmethod.EditorInfo();
        info.inputType = android.text.InputType.TYPE_CLASS_TEXT;
        assertFalse(GboardCustomSymbolsPanel.sensitive(info));
        info.imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING;
        assertTrue(GboardCustomSymbolsPanel.sensitive(info));
        info.imeOptions = 0;
        info.inputType |= android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
        assertTrue(GboardCustomSymbolsPanel.sensitive(info));
        info.inputType = android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        assertTrue(GboardCustomSymbolsPanel.sensitive(info));
    }

    @Test
    public void malformedPresetsCannotReplaceTheCurrentGroups() throws Exception {
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("Math", "≠ ≤");
        String original = config.json();
        assertThrows(Exception.class, () -> GboardCustomSymbolsConfig.parse(original + "{}"));
        assertThrows(Exception.class, () -> GboardCustomSymbolsConfig.parse(
                original.replace("\"columns\":8", "\"columns\":0")));
        assertThrows(Exception.class, () -> config.edit(0, "New", "a".repeat(65)));
        assertEquals(original, config.json());
    }

    @Test
    public void staleDragCannotReplaceAnEditedGroup() throws Exception {
        var prefs = RuntimeEnvironment.getApplication().getSharedPreferences("drag", 0);
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("Pair", "() []");
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY, config.json()).commit();
        assertTrue(GboardCustomSymbolsConfig.persistMove(prefs, "user:Pair", List.of("()", "[]"), 0, 1));
        assertFalse(GboardCustomSymbolsConfig.persistMove(prefs, "user:Pair", List.of("()", "[]"), 0, 1));
        assertEquals(List.of("[]", "()"), GboardCustomSymbolsConfig.read(prefs).symbols("user:Pair"));
    }

    @Test
    public void onlyCustomGroupOrderPersistsAndLegacyStockOrdersAreIgnored() throws Exception {
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("Math", "≤ ≥ ≠");
        config.reorder("user:Math", 2, 0);
        var original = List.copyOf(GboardCustomSymbolsDataset.symbolsFor("POPULAR"));
        assertThrows(IllegalArgumentException.class, () -> config.reorder("POPULAR", 0, 5));
        var prefs = RuntimeEnvironment.getApplication().getSharedPreferences("built-ins", 0);
        assertFalse(GboardCustomSymbolsConfig.persistMove(prefs, "POPULAR", original, 0, 1));
        assertFalse(prefs.contains(GboardCustomSymbolsConfig.KEY));
        var legacy = new org.json.JSONObject(config.json());
        var reversed = new org.json.JSONArray();
        for (int i = original.size() - 1; i >= 0; i--) reversed.put(i);
        legacy.put("order", new org.json.JSONObject().put("POPULAR", reversed));
        var reopened = GboardCustomSymbolsConfig.parse(legacy.toString());
        assertEquals(List.of("≠", "≤", "≥"), reopened.symbols("user:Math"));
        assertEquals(original, reopened.symbols("POPULAR"));
        assertFalse(new org.json.JSONObject(reopened.json()).has("order"));
        assertEquals(original, GboardCustomSymbolsDataset.symbolsFor("POPULAR"));
        assertFalse(config.json().contains("\"size\""));
        assertThrows(IllegalArgumentException.class, () -> config.reorder("unknown", 0, 1));
    }

    @Test
    public void configRoundTripPreservesOrderedTokensAndRejectsIncompatibleFiles() throws Exception {
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("Math", "≤ ≥ ≈ ≤");
        config.add("Pairs", "() [] 「」 👩‍💻");
        assertThrows(IllegalArgumentException.class, () -> config.withGroupOrder(List.of("Pairs", "Pairs")));
        assertThrows(IllegalArgumentException.class, () -> config.withGroupOrder(List.of("Math")));
        var sorted = config.withGroupOrder(List.of("Pairs", "Math"));
        assertEquals("Math", config.groups.get(0).name());
        var copy = GboardCustomSymbolsConfig.parse(sorted.json());
        assertEquals("Pairs", copy.groups.get(0).name());
        assertEquals(List.of("()", "[]", "「」", "👩‍💻"), copy.groups.get(0).items());
        assertEquals(List.of("≤", "≥", "≈"), copy.groups.get(1).items());
        assertThrows(Exception.class, () -> copy.add("Pairs", "a"));
        assertThrows(Exception.class, () -> copy.add("empty", "  "));
        assertThrows(Exception.class, () -> GboardCustomSymbolsConfig.parse("{}"));
        assertThrows(Exception.class, () -> GboardCustomSymbolsConfig.parse(
                "{\"version\":2,\"groups\":[]}"));
    }

    @Test
    public void opensLegacyHistoryAndKeepsFavoritesAcrossReopen() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences old = context.getSharedPreferences(
                "gboardpatches_gboard_symbol_recents", Context.MODE_PRIVATE);
        old.edit().putString("jasondev_symbol_recents", "€\u0001→\u0001€")
                .putString("jasondev_symbol_last_category", "CURRENCY").commit();
        GboardCustomSymbolsStorage storage = new GboardCustomSymbolsStorage(old, () -> {});
        assertEquals(List.of("€", "→"), storage.recents());
        assertEquals("CURRENCY", storage.last());
        storage.record("→");
        storage.favorite("👩‍💻");
        GboardCustomSymbolsStorage reopened = new GboardCustomSymbolsStorage(old, () -> {});
        assertEquals(List.of("→", "€"), reopened.recents());
        assertEquals(List.of("👩‍💻"), reopened.favorites());
        reopened.favorite("👩‍💻");
        assertTrue(reopened.favorites().isEmpty());
        for (int i = 0; i < 60; i++) storage.record(String.valueOf(i));
        assertEquals(48, storage.recents().size());
        assertEquals("59", storage.recents().get(0));
    }
}
