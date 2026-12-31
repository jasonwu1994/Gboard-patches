package dev.jason.gboardpatches.extension.customsymbols;

import static org.junit.Assert.*;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.*;
import android.content.Context;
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
