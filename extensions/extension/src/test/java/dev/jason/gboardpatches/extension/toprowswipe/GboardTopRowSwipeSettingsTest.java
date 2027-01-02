package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

public final class GboardTopRowSwipeSettingsTest {
    @Test
    public void defaultSlotsUseTenPlainEmojiConfigs() {
        List<GboardTopRowSwipeSettings.SlotText> slots =
                GboardTopRowSwipeSettings.defaultSlots();

        assertEquals(10, slots.size());
        assertEquals("😀", slots.get(0).displayText);
        assertEquals("😀", slots.get(0).commitText);
        assertFalse(slots.get(0).isJavaScript);
        assertEquals("", slots.get(0).scriptText);
        assertEquals(1000, slots.get(0).timeoutMs);
        assertEquals("😊", slots.get(9).displayText);
        assertEquals("😊", slots.get(9).commitText);
        assertFalse(slots.get(9).isJavaScript);
        assertEquals("", slots.get(9).scriptText);
        assertEquals(1000, slots.get(9).timeoutMs);
    }

    @Test
    public void defaultsUseCanonicalSnippetsScriptsPrefixAndMigrateLegacyKeys() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();

        GboardTopRowSwipeSettings.ensureDefaults(preferences);

        assertTrue(preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_ENABLED));
        assertTrue(preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_TOOLBAR_PANEL_ENABLED));
        assertTrue(preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_GROUPS_JSON));
        assertTrue(preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_ACTIONS_JSON));
        assertTrue(preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_GLOBAL_SCRIPTS));
        assertTrue(preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_JS_RESPONSE_BODY_LIMIT_BYTES));
        assertTrue(preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_JS_TIMEOUT_MAX_MS));
        assertTrue(preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_JS_MEMORY_LIMIT_BYTES));
        assertTrue(preferences.contains(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_JS_MAX_STACK_BYTES));
        assertFalse(preferences.contains("pref_top_row_swipe_gesture_enabled"));
        assertFalse(preferences.contains("pref_top_row_swipe_zhuyin_enabled"));
        assertFalse(preferences.contains("pref_top_row_swipe_english_qwerty_enabled"));

        // Verify legacy pref_top_row_swipe_* keys migrate cleanly into pref_snippets_scripts_*
        InMemorySharedPreferences legacy = new InMemorySharedPreferences();
        legacy.edit()
                .putBoolean("pref_top_row_swipe_enabled", false)
                .putBoolean("pref_top_row_swipe_gesture_enabled", true)
                .putBoolean("pref_top_row_swipe_zhuyin_enabled", true)
                .putBoolean("pref_top_row_swipe_toolbar_panel_enabled", true)
                .putInt("pref_top_row_swipe_panel_columns", 3)
                .putString("pref_top_row_swipe_global_java_script", "const migrated = 1;")
                .apply();
        GboardTopRowSwipeSettings.ensureDefaults(legacy);
        assertFalse(GboardTopRowSwipeSettings.readEnabled(legacy));
        assertEquals(3, GboardTopRowSwipeSettings.readPanelColumns(legacy));
        assertEquals("const migrated = 1;", GboardTopRowSwipeSettings.readGlobalJavaScript(legacy));
        assertFalse(legacy.contains("pref_top_row_swipe_enabled"));
        assertFalse(legacy.contains("pref_top_row_swipe_gesture_enabled"));
        assertFalse(legacy.contains("pref_top_row_swipe_zhuyin_enabled"));
    }

    @Test
    public void migratesGlobalCodeOnceAndMirrorsOnlyEnabledScripts() {
        var prefs = new InMemorySharedPreferences();
        var remote = new InMemorySharedPreferences();
        String code = "function a() {}\r\nfunction b() { return a(); }\n";
        GboardTopRowSwipeSettings.writeGlobalJavaScript(prefs, code);
        GboardTopRowSwipeSettings.ensureDefaults(prefs);
        GboardTopRowSwipeSettings.ensureDefaults(prefs);
        var globals = GboardTopRowSwipeSettingsStore.readGlobals(prefs);
        assertEquals(1, globals.scripts.size());
        assertTrue(globals.find("default").enabled);
        assertEquals(code, globals.find("default").code);
        assertFalse(prefs.contains(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT));
        var extra = new QuickJsGlobals.Script("other", "second", "const disabled = ;", false);
        var editor = prefs.edit();
        GboardTopRowSwipeSettingsStore.putGlobals(editor, globals.with(extra));
        editor.apply();
        assertTrue(GboardTopRowSwipeSettings.copyToRemotePreferences(prefs, remote));
        assertEquals(code, GboardTopRowSwipeSettings.readStrictRuntimeSettings(remote).globalJavaScript);
        assertNull(GboardTopRowSwipeSettingsStore.readGlobals(remote).find("other"));
        assertEquals(extra.code, GboardTopRowSwipeSettingsStore.readGlobals(prefs).find("other").code);
        editor = prefs.edit();
        GboardTopRowSwipeSettingsStore.putGlobals(editor, globals.with(globals.find("default").enabled(false)));
        editor.apply();
        assertTrue(GboardTopRowSwipeSettings.copyToRemotePreferences(prefs, remote));
        assertEquals("", GboardTopRowSwipeSettings.readStrictRuntimeSettings(remote).globalJavaScript);
        assertTrue(GboardTopRowSwipeSettingsStore.readGlobals(remote).scripts.isEmpty());
        prefs.edit().putString(GboardTopRowSwipeSettings.PREF_KEY_GLOBAL_SCRIPTS, "{").apply();
        assertFalse(GboardTopRowSwipeSettings.readStrictRuntimeSettings(prefs).available);
    }

    @Test
    public void writesIndividualLayoutToggles() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(preferences);

        GboardTopRowSwipeSettings.writeZhuyinEnabled(preferences, false);
        GboardTopRowSwipeSettings.writeEnglishQwertyEnabled(preferences, false);

        assertFalse(GboardTopRowSwipeSettings.readZhuyinEnabled(preferences));
        assertFalse(GboardTopRowSwipeSettings.readEnglishQwertyEnabled(preferences));
    }

    @Test
    public void readsAndWritesGlobalJavaScript() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(preferences);

        assertEquals("", GboardTopRowSwipeSettings.readGlobalJavaScript(preferences));

        String globalJavaScript = "function helper(value) {\n  return value.toUpperCase();\n}";
        GboardTopRowSwipeSettings.writeGlobalJavaScript(preferences, globalJavaScript);

        assertEquals(globalJavaScript,
                GboardTopRowSwipeSettings.readGlobalJavaScript(preferences));
    }

    @Test public void explicitEmptyActionsSurviveSettingsAndRemoteSync() {
        var settings = new InMemorySharedPreferences();
        var remote = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(settings);
        GboardTopRowSwipeSettings.writeImportedSettings(settings,
                GboardTopRowSwipeSettings.parseExportedSettings(
                        "{\"format\":\"gboardpatches.snippets-scripts\",\"version\":1,\"actions\":[]}"));
        assertTrue(GboardTopRowSwipeSettings.readActions(settings).isEmpty());
        assertTrue(GboardTopRowSwipeSettingsStore.copyToRemotePreferences(settings, remote));
        var runtime = GboardTopRowSwipeSettings.readStrictRuntimeSettings(remote);
        assertTrue(runtime.available);
        assertTrue(runtime.actions.isEmpty());
    }

    @Test public void importedByteQuotasHaveExactHumanReadableUnits() {
        for (int unit : new int[]{1024, 1024 * 1024}) {
            for (int bytes : new int[]{1, 1023, 1024, 1048577, Integer.MAX_VALUE}) {
                String displayed = QuickJsLimitField.display(bytes, unit);
                assertEquals(bytes, new java.math.BigDecimal(displayed)
                        .multiply(java.math.BigDecimal.valueOf(unit)).intValueExact());
            }
        }
    }

    @Test public void largeRuntimeBudgetsSurviveImportAndKeyboardSync() {
        var settings = new InMemorySharedPreferences();
        var remote = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(settings);
        var imported = GboardTopRowSwipeSettings.parseExportedSettings("""
                {"format":"gboardpatches.snippets-scripts","version":1,
                 "actions":[{"isJavaScript":true,"timeoutMs":120000,"scriptText":"return input;"}],
                 "javaScriptRuntimeLimits":{"responseBodyLimitBytes":2147483647,"timeoutMaxMs":90000,
                   "memoryLimitBytes":134217728,"maxStackBytes":8388608,"storageLimitBytes":4194304}}
                """);
        GboardTopRowSwipeSettings.writeImportedSettings(settings, imported);
        assertTrue(GboardTopRowSwipeSettingsStore.copyToRemotePreferences(settings, remote));
        var runtime = GboardTopRowSwipeSettings.readStrictRuntimeSettings(remote);
        var limits = runtime.javaScriptRuntimeLimits;
        assertEquals(Integer.MAX_VALUE, limits.responseBodyLimitBytes);
        assertEquals(90000, limits.timeoutMaxMs);
        assertEquals(134217728, limits.memoryLimitBytes);
        assertEquals(8388608, limits.maxStackBytes);
        assertEquals(4194304, limits.storageLimitBytes);
        assertEquals(90000, runtime.actions.get(0).timeoutMs);
    }

    @Test
    public void readsAndWritesJavaScriptRuntimeLimits() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(preferences);

        GboardTopRowSwipeSettings.JavaScriptRuntimeLimits defaults =
                GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(preferences);
        assertEquals(GboardTopRowSwipeSettings.DEFAULT_RESPONSE_BODY_LIMIT_BYTES,
                defaults.responseBodyLimitBytes);
        assertEquals(GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS,
                defaults.timeoutMaxMs);
        assertEquals(GboardTopRowSwipeSettings.DEFAULT_MEMORY_LIMIT_BYTES,
                defaults.memoryLimitBytes);
        assertEquals(GboardTopRowSwipeSettings.DEFAULT_MAX_STACK_BYTES,
                defaults.maxStackBytes);

        GboardTopRowSwipeSettings.JavaScriptRuntimeLimits updated =
                new GboardTopRowSwipeSettings.JavaScriptRuntimeLimits(
                        2 * 1024 * 1024,
                        12_000,
                        16 * 1024 * 1024,
                        1024 * 1024);
        GboardTopRowSwipeSettings.writeJavaScriptRuntimeLimits(preferences, updated);

        GboardTopRowSwipeSettings.JavaScriptRuntimeLimits stored =
                GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(preferences);
        assertEquals(updated.responseBodyLimitBytes, stored.responseBodyLimitBytes);
        assertEquals(updated.timeoutMaxMs, stored.timeoutMaxMs);
        assertEquals(updated.memoryLimitBytes, stored.memoryLimitBytes);
        assertEquals(updated.maxStackBytes, stored.maxStackBytes);
    }

    @Test
    public void defaultSlotReturnsMatchingDefaultTextForIndex() {
        GboardTopRowSwipeSettings.SlotText first =
                GboardTopRowSwipeSettings.defaultSlot(0);
        GboardTopRowSwipeSettings.SlotText last =
                GboardTopRowSwipeSettings.defaultSlot(9);

        assertEquals("😀", first.displayText);
        assertEquals("😀", first.commitText);
        assertEquals("😊", last.displayText);
        assertEquals("😊", last.commitText);
    }

    @Test
    public void sanitizesPlainSlotsToDefaultsAndDropsJavaScriptBehavior() {
        List<GboardTopRowSwipeSettings.SlotText> slots =
                GboardTopRowSwipeSettings.sanitizeSlots(
                        Arrays.asList("", "A"),
                        Arrays.asList("ignored", ""),
                        Arrays.asList(Boolean.FALSE, Boolean.FALSE),
                        Arrays.asList(" return 'no'; ", " return 'still no'; "),
                        Arrays.asList(Integer.valueOf(0), Integer.valueOf(6000)));

        assertEquals(10, slots.size());
        assertEquals("😀", slots.get(0).displayText);
        assertEquals("ignored", slots.get(0).commitText);
        assertFalse(slots.get(0).isJavaScript);
        assertEquals("", slots.get(0).scriptText);
        assertEquals(1000, slots.get(0).timeoutMs);
        assertEquals("A", slots.get(1).displayText);
        assertEquals("A", slots.get(1).commitText);
        assertFalse(slots.get(1).isJavaScript);
        assertEquals("", slots.get(1).scriptText);
        assertEquals(1000, slots.get(1).timeoutMs);
        assertEquals("😂", slots.get(2).displayText);
        assertEquals("😂", slots.get(2).commitText);
    }

    @Test
    public void sanitizesJavaScriptSlotsWithTrimmedScriptAndClampedTimeout() {
        List<GboardTopRowSwipeSettings.SlotText> slots =
                GboardTopRowSwipeSettings.sanitizeSlots(
                        Arrays.asList(" JS ", ""),
                        Arrays.asList("ignored commit", "fallback commit"),
                        Arrays.asList(Boolean.TRUE, Boolean.TRUE),
                        Arrays.asList(" return input; ", "   "),
                        Arrays.asList(Integer.valueOf(6000), Integer.valueOf(0)));

        assertEquals("JS", slots.get(0).displayText);
        assertEquals("ignored commit", slots.get(0).commitText);
        assertTrue(slots.get(0).isJavaScript);
        assertEquals("return input;", slots.get(0).scriptText);
        assertEquals(6000, slots.get(0).timeoutMs);
        assertEquals("😁", slots.get(1).displayText);
        assertEquals("fallback commit", slots.get(1).commitText);
        assertTrue(slots.get(1).isJavaScript);
        assertEquals("", slots.get(1).scriptText);
        assertEquals(1, slots.get(1).timeoutMs);
    }

    @Test
    public void malformedTimeoutFallsBackToDefault() {
        List<GboardTopRowSwipeSettings.SlotText> slots =
                GboardTopRowSwipeSettings.sanitizeSlots(
                        Arrays.asList("JS"),
                        Arrays.asList("unused"),
                        Arrays.asList(Boolean.TRUE),
                        Arrays.asList("return 1;"),
                        Arrays.asList((Integer) null));

        assertEquals(1000, slots.get(0).timeoutMs);
    }

    @Test
    public void changingDisplayAutoFillsCommitWhenCommitWasStillMirrored() {
        GboardTopRowSwipeSettings.SlotText edited =
                GboardTopRowSwipeSettings.resolveEditedSlot(
                        "😀",
                        "😀",
                        "哈",
                        "😀",
                        false);

        assertEquals("哈", edited.displayText);
        assertEquals("哈", edited.commitText);
    }

    @Test
    public void manuallyEditedCommitCanMatchOldMirroredDisplay() {
        GboardTopRowSwipeSettings.SlotText edited =
                GboardTopRowSwipeSettings.resolveEditedSlot(
                        "😀",
                        "😀",
                        "哈",
                        "😀",
                        true);

        assertEquals("哈", edited.displayText);
        assertEquals("😀", edited.commitText);
    }

    @Test
    public void changingDisplayDoesNotOverwriteCustomizedCommit() {
        GboardTopRowSwipeSettings.SlotText edited =
                GboardTopRowSwipeSettings.resolveEditedSlot(
                        "😀",
                        "custom sentence",
                        "哈",
                        "custom sentence",
                        true);

        assertEquals("哈", edited.displayText);
        assertEquals("custom sentence", edited.commitText);
    }

    @Test
    public void blankCommitSavesCurrentDisplayText() {
        GboardTopRowSwipeSettings.SlotText edited =
                GboardTopRowSwipeSettings.resolveEditedSlot(
                        "😀",
                        "custom sentence",
                        "哈",
                        "",
                        false);

        assertEquals("哈", edited.displayText);
        assertEquals("哈", edited.commitText);
    }

    @Test
    public void dialogTreatsBlankCommitEditAsAutoFillAgain() {
        assertTrue(GboardTopRowSwipeSlotEditorDialog.commitManuallyEditedAfterUserEdit(
                "custom sentence"));
        assertFalse(GboardTopRowSwipeSlotEditorDialog.commitManuallyEditedAfterUserEdit(""));
        assertFalse(GboardTopRowSwipeSlotEditorDialog.commitManuallyEditedAfterUserEdit("   "));
    }

    @Test
    public void dialogPlainSaveDropsJavaScriptFieldsAndKeepsAutoFillBehavior() {
        GboardTopRowSwipeSettings.SlotText current =
                new GboardTopRowSwipeSettings.SlotText(
                        "JS",
                        "fallback",
                        true,
                        "return 1;",
                        2000);

        GboardTopRowSwipeSettings.SlotText edited =
                GboardTopRowSwipeSlotEditorDialog.slotFromEditorFields(
                        current,
                        false,
                        "Plain",
                        "fallback",
                        "return input;",
                        "3000",
                        false);

        assertEquals("Plain", edited.displayText);
        assertEquals("fallback", edited.commitText);
        assertFalse(edited.isJavaScript);
        assertEquals("", edited.scriptText);
        assertEquals(1000, edited.timeoutMs);
    }

    @Test
    public void dialogJavaScriptSaveUsesScriptFieldsWithoutPrefixContractAndClampsTimeout() {
        GboardTopRowSwipeSettings.SlotText current =
                new GboardTopRowSwipeSettings.SlotText("A", "A");

        GboardTopRowSwipeSettings.SlotText edited =
                GboardTopRowSwipeSlotEditorDialog.slotFromEditorFields(
                        current,
                        true,
                        "JS",
                        "ignored",
                        "return input + '!';",
                        "7500",
                        true);

        assertEquals("JS", edited.displayText);
        assertEquals("ignored", edited.commitText);
        assertTrue(edited.isJavaScript);
        assertEquals("return input + '!';", edited.scriptText);
        assertEquals(7500, edited.timeoutMs);

        GboardTopRowSwipeSettings.SlotText minEdited =
                GboardTopRowSwipeSlotEditorDialog.slotFromEditorFields(
                        current,
                        true,
                        "JS",
                        "ignored",
                        "return input;",
                        "0",
                        true);

        assertEquals(1, minEdited.timeoutMs);
    }

    @Test
    public void dialogJavaScriptTestInputUsesSelectedRangeWhenAvailable() {
        assertEquals("500", GboardTopRowSwipeSlotEditorDialog.testInputFromSelection(
                "500USD", 0, 3));
        assertEquals("500", GboardTopRowSwipeSlotEditorDialog.testInputFromSelection(
                "500USD", 0, 3));
        assertEquals("", GboardTopRowSwipeSlotEditorDialog.testInputFromSelection(
                "500USD", 2, 2));
        assertEquals("", GboardTopRowSwipeSlotEditorDialog.testInputFromSelection(
                "500USD", 2, 2));
        assertEquals("", GboardTopRowSwipeSlotEditorDialog.testInputFromSelection(
                "500USD", -1, 3));
    }

    @Test
    public void dialogJavaScriptTestResultMessageShowsOutputStatus() {
        assertEquals("Output: hello",
                GboardTopRowSwipeSlotEditorDialog.testResultMessage(
                        true, false, true, "hello", null));
        assertEquals("Finished: no output",
                GboardTopRowSwipeSlotEditorDialog.testResultMessage(
                        true, false, false, null, null));
        assertEquals("Timed out",
                GboardTopRowSwipeSlotEditorDialog.testResultMessage(
                        false, true, false, null, "timeout"));
        assertEquals("Failed: boom",
                GboardTopRowSwipeSlotEditorDialog.testResultMessage(
                        false, false, false, null, "boom"));
    }

    @Test
    public void slotSummarySeparatesPlainAndJavaScriptSlots() {
        assertEquals(
                "Display: 哈\nInput: 輸入",
                GboardTopRowSwipeSettingsFeature.slotSummary(
                        new GboardTopRowSwipeSettings.SlotText("哈", "輸入")));

        String summary = GboardTopRowSwipeSettingsFeature.slotSummary(
                new GboardTopRowSwipeSettings.SlotText(
                        "JS",
                        "fallback",
                        true,
                        "return input + '!';\nreturn 'unused';",
                        2500));

        assertTrue(summary.contains("Display: JS"));
        assertTrue(summary.contains("JavaScript"));
        assertTrue(summary.contains("Timeout: 2500 ms"));
        assertFalse(summary.contains("Uses selected text input"));
        assertFalse(summary.contains("No input required"));
        assertTrue(summary.contains("Script: return input + '!'; return 'unused';"));
        assertFalse(summary.contains("js:"));
    }

    @Test
    public void buildScreenUsesSectionedLayoutAndDisablesSubordinateRowsWhenMasterSwitchIsOff() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(preferences);
        GboardTopRowSwipeSettings.writeEnabled(preferences, false);

        GboardTopRowSwipeSettingsFeature feature = new GboardTopRowSwipeSettingsFeature();
        GboardPatchesSettingsContract.Screen screen = feature.buildScreen(
                new TestHost(preferences));

        assertEquals(5, screen.getSections().size());
        assertEquals("General", screen.getSections().get(0).getTitle());
        assertEquals("Floating panel", screen.getSections().get(1).getTitle());
        assertEquals("JavaScript", screen.getSections().get(2).getTitle());
        assertEquals("Transfer", screen.getSections().get(3).getTitle());
        assertEquals("JavaScript Guide", screen.getSections().get(4).getTitle());
        assertNull(screen.getSections().get(4).getDescription());
        assertEquals("Enabled", screen.getRows().get(0).getTitle());
        assertTrue(screen.getRows().get(0).isEnabled());
        assertEquals("Manage actions & groups", screen.getRows().get(1).getTitle());
        assertTrue(screen.getRows().get(1) instanceof GboardPatchesSettingsContract.NavigationRow);
        assertEquals("Toolbar panel button", screen.getRows().get(2).getTitle());
        assertTrue(screen.getRows().get(2).isRestartRequired());
        assertEquals(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_TOOLBAR_PANEL_ENABLED,
                screen.getRows().get(2).getRestartKey());
        assertEquals("Auto-close panel after tap", screen.getRows().get(3).getTitle());
        assertEquals("Panel columns", screen.getRows().get(4).getTitle());
        assertEquals("Script persistent storage", screen.getRows().get(7).getTitle());
        assertEquals("Show JavaScript errors", screen.getRows().get(8).getTitle());
        assertEquals("JavaScript error history", screen.getRows().get(9).getTitle());
        for (int index = 1; index < 12; index++) {
            assertFalse("Row should be disabled when master switch is off: "
                    + screen.getRows().get(index).getTitle(),
                    screen.getRows().get(index).isEnabled());
        }
        assertEquals("Import format & limits", screen.getRows().get(12).getTitle());
        assertTrue(screen.getRows().get(12).getSummary().contains("No fixed limit"));
        assertEquals("Script templates", screen.getRows().get(13).getTitle());
        assertTrue(screen.getRows().get(13) instanceof GboardPatchesSettingsContract.NavigationRow);
        assertEquals("Host API reference", screen.getRows().get(14).getTitle());
        assertTrue(screen.getRows().get(14) instanceof GboardPatchesSettingsContract.NavigationRow);
        assertEquals("Execution Model", screen.getRows().get(15).getTitle());
        assertEquals(
                "Use input for selected text. Return a string to commit it. Each tap starts a fresh QuickJS runtime.",
                screen.getRows().get(15).getSummary());
        assertEquals("Return & Commit", screen.getRows().get(16).getTitle());
        assertEquals("Limits & Fail-Closed", screen.getRows().get(17).getTitle());
        assertEquals("QuickJS-NG Documentation", screen.getRows().get(18).getTitle());
        for (int index = 12; index <= 18; index++) {
            assertTrue("Guide row should stay readable when master switch is off: "
                    + screen.getRows().get(index).getTitle(),
                    screen.getRows().get(index).isEnabled());
        }
        assertTrue(screen.getRows().get(5) instanceof GboardPatchesSettingsContract.NavigationRow);
        assertEquals(4, feature.getNavigationChildren().size());
        assertTrue(feature.getNavigationChildren().get(3) instanceof QuickJsGlobalManager);
        assertTrue(feature.getNavigationChildren().get(0) instanceof GboardTopRowSwipeActionsFeature);
        assertTrue(feature.getNavigationChildren().get(1) instanceof GboardTopRowExamplesFeature);
        assertTrue(feature.getNavigationChildren().get(2) instanceof GboardTopRowHostApiDocsFeature);
    }

    @Test
    public void templatesFilterByTaskAndEveryDeclaredApiHasAReference() {
        var items = QuickJsTemplate.all(null);
        assertEquals(26, items.size());
        var entries = GboardTopRowHostApiDocsFeature.buildCatalog(GboardTopRowSwipeStrings.from(null));
        Set<String> names = new HashSet<>();
        for (var api : entries) assertTrue(api.name(), names.add(api.name()));
        Set<Integer> ids = new HashSet<>();
        Set<String> used = new HashSet<>();
        for (var item : items) {
            assertTrue(item.title, ids.add(item.id));
            assertFalse(item.title.isBlank() || item.summary.isBlank() || item.code.isBlank());
            assertEquals(item.apis.size(), new HashSet<>(item.apis).size());
            for (String api : item.apis) {
                assertTrue(item.title + " " + api, names.contains(api));
                assertTrue(item.title + " " + api, item.code.contains(api));
            }
            for (String api : names) {
                if (item.code.contains(api + "(")) assertTrue(item.title + " " + api, item.apis.contains(api));
            }
            used.addAll(item.apis);
            assertTrue(GboardTopRowExamplesFeature.filterExamples(items,
                    String.valueOf(item.category), item.title).contains(item));
        }
        assertTrue(used.containsAll(List.of("getInputInfo", "getRuntimeInfo", "getRemainingTimeMs",
                "getSelection", "setSelection", "insertTextAndSelect", "replaceInputIfUnchanged",
                "requestChoice", "requestConfirmation", "showResultPicker", "showResult",
                "previewChanges", "console.log", "console.info", "console.warn", "console.error",
                "console.time", "console.timeEnd", "httpFetch")));
        assertEquals(2, GboardTopRowExamplesFeature.filterExamples(items, "all", "ipify").size());
        assertEquals(2, GboardTopRowExamplesFeature.filterExamples(items, "all", "storage.set").size());
        assertEquals(1, GboardTopRowExamplesFeature.filterExamples(items, "all", "moveCursor").size());
        assertTrue(GboardTopRowExamplesFeature.filterExamples(items, "all", "no_match_326").isEmpty());
    }

    @Test
    public void hostApiDocsCatalogCoversAllNewApisAndUtilitiesCategory() {
        List<GboardTopRowHostApiDocsFeature.ApiDocEntry> catalog =
                GboardTopRowHostApiDocsFeature.buildCatalog(GboardTopRowSwipeStrings.from(null));
        assertEquals(50, catalog.size());
        assertEquals(11, GboardTopRowHostApiDocsFeature.buildCategoryTabs(catalog, GboardTopRowSwipeStrings.from(null)).size());
        assertEquals(6, GboardTopRowHostApiDocsFeature.filterCatalog(
                catalog, GboardTopRowHostApiDocsFeature.CATEGORY_IO, "").size());
        assertEquals(3, GboardTopRowHostApiDocsFeature.filterCatalog(catalog, "results", "").size());
        assertEquals(2, GboardTopRowHostApiDocsFeature.filterCatalog(catalog, "interaction", "").size());
        for (String name : new String[] {"getRemainingTimeMs", "insertTextAndSelect",
                "requestChoice", "requestConfirmation", "showResultPicker"}) {
            assertEquals(name, 1, GboardTopRowHostApiDocsFeature.filterCatalog(catalog, "all", name).size());
        }
        assertEquals(4, GboardTopRowHostApiDocsFeature.filterCatalog(
                catalog, GboardTopRowHostApiDocsFeature.CATEGORY_HTTP, "").size());
        assertEquals(12, GboardTopRowHostApiDocsFeature.filterCatalog(
                catalog, GboardTopRowHostApiDocsFeature.CATEGORY_CURSOR, "").size());
        assertEquals(3, GboardTopRowHostApiDocsFeature.filterCatalog(catalog, "runtime", "").size());
        assertEquals(6, GboardTopRowHostApiDocsFeature.filterCatalog(catalog, "console", "").size());
        assertEquals(6, GboardTopRowHostApiDocsFeature.filterCatalog(
                catalog, GboardTopRowHostApiDocsFeature.CATEGORY_UTILS, "").size());
        assertEquals(1, GboardTopRowHostApiDocsFeature.filterCatalog(
                catalog, GboardTopRowHostApiDocsFeature.CATEGORY_ALL, "httpFetch").size());
        assertEquals(1, GboardTopRowHostApiDocsFeature.filterCatalog(
                catalog, GboardTopRowHostApiDocsFeature.CATEGORY_ALL, "formatDate").size());
        assertEquals(1, GboardTopRowHostApiDocsFeature.filterCatalog(
                catalog, GboardTopRowHostApiDocsFeature.CATEGORY_ALL, "getEditorInfo").size());
    }

    @Test
    public void errorDetailsAreOptInAndMirroredToTheKeyboard() {
        var local = new InMemorySharedPreferences();
        var remote = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(local);
        assertFalse(GboardTopRowSwipeSettings.readStrictRuntimeSettings(local).debugErrors);
        for (boolean enabled : new boolean[] {true, false}) {
            local.edit().putBoolean(GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_DEBUG_ERRORS,
                    enabled).apply();
            assertTrue(GboardTopRowSwipeSettings.copyToRemotePreferences(local, remote));
            assertEquals(enabled,
                    GboardTopRowSwipeSettings.readStrictRuntimeSettings(remote).debugErrors);
        }
    }

    @Test
    public void groupColumnsSurviveStorageAndExport() {
        String json = """
                [{"id":"default","name":""},{"id":"tools","name":"Tools","columns":3}]
                """;
        var groups = GboardTopRowSwipeSettingsPreviewData.parseGroupsJson(json);
        String stored = GboardTopRowSwipeSettingsPreviewData.serializeGroupsJson(groups);
        assertTrue(stored, stored.contains("\"columns\":3"));
        String exported = GboardTopRowSwipeSettings.exportSettings("",
                GboardTopRowSwipeSettings.defaultJavaScriptRuntimeLimits(),
                groups, 6, GboardTopRowSwipeSettings.defaultSlots());
        var restored = GboardTopRowSwipeSettings.parseExportedSettings(exported);
        assertEquals(stored, GboardTopRowSwipeSettingsPreviewData.serializeGroupsJson(
                restored.groups));
        assertEquals(6, restored.panelColumns);
        var state = new GboardTopRowFloatingPanelRuntime.PanelState(true, true, 6,
                Arrays.asList(new GboardTopRowFloatingPanelRuntime.GroupEntry("default", ""),
                        new GboardTopRowFloatingPanelRuntime.GroupEntry("tools", "Tools",
                                restored.groups.get(1).columns)), Collections.emptyList(), "");
        assertEquals(3, state.columnsForGroup("tools"));
        assertEquals(6, state.columnsForGroup("default"));
        assertEquals(6, state.columnsForGroup("deleted"));
        assertEquals(0, GboardTopRowSwipeSettingsPreviewData.parseGroupsJson(
                json.replace(":3", ":4294967299")).get(1).columns);
    }

    @Test
    public void panelColumnsSupportOneToTenRangeForTablets() {
        assertEquals(1, GboardTopRowSwipeSettings.sanitizePanelColumns(0));
        assertEquals(1, GboardTopRowSwipeSettings.sanitizePanelColumns(1));
        assertEquals(5, GboardTopRowSwipeSettings.sanitizePanelColumns(5));
        assertEquals(8, GboardTopRowSwipeSettings.sanitizePanelColumns(8));
        assertEquals(10, GboardTopRowSwipeSettings.sanitizePanelColumns(10));
        assertEquals(10, GboardTopRowSwipeSettings.sanitizePanelColumns(99));

        GboardTopRowFloatingPanelRuntime.PanelState tabletState =
                new GboardTopRowFloatingPanelRuntime.PanelState(
                        true, true, 10, Collections.emptyList(), Collections.emptyList(), "");
        assertEquals(10, tabletState.columnsPerRow);
    }

    @Test
    public void hostApiCategoryTabsCountTheProvidedCatalogIncludingEmptyCategories() {
        var strings = GboardTopRowSwipeStrings.from(null);
        var entries = GboardTopRowHostApiDocsFeature.buildCatalog(strings);
        var tabs = GboardTopRowHostApiDocsFeature.buildCategoryTabs(entries, strings);
        assertEquals(11, tabs.size());
        assertEquals(String.format(java.util.Locale.ROOT, strings.javaScriptGuideHttpSummaryFormat,
                entries.size()), GboardTopRowHostApiDocsFeature.guideSummary(strings));
        assertEquals(strings.hostApiCatAll + " (" + entries.size() + ")", tabs.get(0).label);
        for (var tab : tabs) {
            int total = GboardTopRowHostApiDocsFeature.filterCatalog(entries, tab.id, "").size();
            assertTrue(tab.label, tab.label.endsWith(" (" + total + ")"));
        }
        var subset = GboardTopRowHostApiDocsFeature.filterCatalog(entries,
                GboardTopRowHostApiDocsFeature.CATEGORY_HTTP, "httpFetch");
        var small = GboardTopRowHostApiDocsFeature.buildCategoryTabs(subset, strings);
        assertEquals(strings.hostApiCatAll + " (1)", small.get(0).label);
        assertEquals(strings.hostApiCatIo + " (0)", small.get(1).label);
        assertEquals(strings.hostApiCatHttp + " (1)", small.get(4).label);
    }

    @Test
    public void hostApiDocsCatalogFiltersByCategoryAndKeyword() {
        List<GboardTopRowHostApiDocsFeature.ApiDocEntry> all =
                GboardTopRowHostApiDocsFeature.buildCatalog(GboardTopRowSwipeStrings.from(null));
        assertTrue(all.size() >= 18);

        List<GboardTopRowHostApiDocsFeature.ApiDocEntry> storageApis =
                GboardTopRowHostApiDocsFeature.filterCatalog(
                        all, GboardTopRowHostApiDocsFeature.CATEGORY_STORAGE, "");
        assertEquals(6, storageApis.size());

        List<GboardTopRowHostApiDocsFeature.ApiDocEntry> cursorMatches =
                GboardTopRowHostApiDocsFeature.filterCatalog(
                        all, GboardTopRowHostApiDocsFeature.CATEGORY_ALL, "moveCursor");
        assertEquals(1, cursorMatches.size());
        assertEquals("moveCursor(offset)", cursorMatches.get(0).signature);
    }

    @Test
    public void templateCreatesNewDraftWithSelectedGroupAndClampedTimeoutWithoutChangingActions() {
        var original = GboardTopRowSwipeSettings.defaultSlots();
        var before = new ArrayList<>(original);
        for (var item : QuickJsTemplate.all(null)) {
            var draft = GboardTopRowSwipeSlotActions.draftFor(original, "work", item, 3000);
            assertEquals(before, original);
            assertTrue(original.stream().noneMatch(slot -> slot.id.equals(draft.id)));
            assertEquals("work", draft.groupId);
            assertEquals(item.title, draft.displayText);
            assertEquals(item.code, draft.scriptText);
            assertEquals(item.autoInput, draft.autoUseAllInput);
            assertEquals(Math.min(item.timeoutMs, 3000), draft.timeoutMs);
            assertTrue(draft.isJavaScript);
            assertFalse(draft.showInToolbar);
        }
    }

    @Test
    public void reorderingGroupsSyncsActionsAndTopTenSwipeSlots() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(preferences);
        List<GboardTopRowSwipeSettings.ActionGroup> groups = Arrays.asList(
                new GboardTopRowSwipeSettings.ActionGroup("default", ""),
                new GboardTopRowSwipeSettings.ActionGroup("work", "Work"));
        GboardTopRowSwipeSettings.writeGroups(preferences, groups);

        List<GboardTopRowSwipeSettings.SlotText> actions = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            actions.add(new GboardTopRowSwipeSettings.SlotText(
                    "d" + i, "default", "D" + i, "D" + i, false, "", 1000));
        }
        for (int i = 0; i < 4; i++) {
            actions.add(new GboardTopRowSwipeSettings.SlotText(
                    "w" + i, "work", "W" + i, "W" + i, false, "", 1000));
        }
        GboardTopRowSwipeSettings.writeActions(preferences, actions);

        // Move "work" ahead of "default".
        GboardTopRowSwipeSettings.writeGroups(preferences, Arrays.asList(
                new GboardTopRowSwipeSettings.ActionGroup("work", "Work"),
                new GboardTopRowSwipeSettings.ActionGroup("default", "")));

        List<GboardTopRowSwipeSettings.SlotText> updatedActions =
                GboardTopRowSwipeSettings.readActions(preferences);
        assertEquals(12, updatedActions.size());
        assertEquals("W0", updatedActions.get(0).displayText);
        assertEquals("W3", updatedActions.get(3).displayText);
        assertEquals("D0", updatedActions.get(4).displayText);

        List<GboardTopRowSwipeSettings.SlotText> topTen =
                GboardTopRowSwipeSettings.readSlots(preferences);
        assertEquals(10, topTen.size());
        assertEquals("W0", topTen.get(0).displayText);
        assertEquals("W3", topTen.get(3).displayText);
        assertEquals("D0", topTen.get(4).displayText);
        assertEquals("D5", topTen.get(9).displayText);
    }

    @Test
    public void reorderActionsByGroupOrdersOnlyReordersTargetGroup() {
        List<GboardTopRowSwipeSettings.ActionGroup> groups = Arrays.asList(
                new GboardTopRowSwipeSettings.ActionGroup("default", ""),
                new GboardTopRowSwipeSettings.ActionGroup("work", "Work"));
        List<GboardTopRowSwipeSettings.SlotText> actions = Arrays.asList(
                new GboardTopRowSwipeSettings.SlotText("d1", "default", "D1", "D1", false, "", 1000),
                new GboardTopRowSwipeSettings.SlotText("d2", "default", "D2", "D2", false, "", 1000),
                new GboardTopRowSwipeSettings.SlotText("w1", "work", "W1", "W1", false, "", 1000),
                new GboardTopRowSwipeSettings.SlotText("w2", "work", "W2", "W2", false, "", 1000));
        Map<String, List<String>> orders = new HashMap<>();
        orders.put("work", Arrays.asList("w2", "w1"));

        List<GboardTopRowSwipeSettings.SlotText> reordered =
                GboardTopRowSwipeSettings.reorderActionsByGroupOrders(actions, groups, orders);
        assertEquals(4, reordered.size());
        assertEquals("d1", reordered.get(0).id);
        assertEquals("d2", reordered.get(1).id);
        assertEquals("w2", reordered.get(2).id);
        assertEquals("w1", reordered.get(3).id);
    }

    @Test
    public void actionsSubScreenFiltersActionsBySelectedGroup() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(preferences);
        GboardTopRowSwipeSettings.writeGroups(preferences, Arrays.asList(
                new GboardTopRowSwipeSettings.ActionGroup("default", ""),
                new GboardTopRowSwipeSettings.ActionGroup("ai", "AI")));
        GboardTopRowSwipeSettings.writeActions(preferences, Arrays.asList(
                new GboardTopRowSwipeSettings.SlotText("d1", "default", "😀", "😀", false, "", 1000),
                new GboardTopRowSwipeSettings.SlotText("a1", "ai", "Sum", "Sum", false, "", 1000),
                new GboardTopRowSwipeSettings.SlotText("a2", "ai", "Fix", "Fix", false, "", 1000)));

        GboardTopRowSwipeActionsFeature subFeature = new GboardTopRowSwipeActionsFeature();
        GboardPatchesSettingsContract.Screen defaultScreen =
                subFeature.buildScreen(new TestHost(preferences));
        assertEquals(3, defaultScreen.getSections().size());
        assertEquals(4, defaultScreen.getSections().get(1).getItems().size());
        assertEquals("Reset slots", defaultScreen.getSections().get(1).getItems().get(3).getTitle());
        assertEquals(1, defaultScreen.getSections().get(2).getItems().size());
        assertEquals("#1", defaultScreen.getSections().get(2).getItems().get(0)
                .getTitle().toString());
        assertTrue(defaultScreen.getSections().get(2).getItems().get(0)
                .getSummary().contains("😀"));

        subFeature.setSelectedGroupId("ai");
        GboardPatchesSettingsContract.Screen aiScreen =
                subFeature.buildScreen(new TestHost(preferences));
        assertEquals(2, aiScreen.getSections().get(2).getItems().size());
        assertEquals("#1", aiScreen.getSections().get(2).getItems().get(0)
                .getTitle().toString());
        assertTrue(aiScreen.getSections().get(2).getItems().get(0)
                .getSummary().contains("Sum"));
        assertEquals("#2", aiScreen.getSections().get(2).getItems().get(1)
                .getTitle().toString());
        assertTrue(aiScreen.getSections().get(2).getItems().get(1)
                .getSummary().contains("Fix"));
    }

    @Test
    public void toolbarPanelRowIncludesImagePreviewAndNoSwipeSectionExists() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(preferences);

        GboardTopRowSwipeSettingsFeature feature = new GboardTopRowSwipeSettingsFeature();
        GboardPatchesSettingsContract.Screen screen = feature.buildScreen(
                new TestHost(preferences));

        GboardPatchesSettingsContract.Row enabledRow = screen.getSections().get(0).getItems().get(0);
        assertEquals("Enabled", enabledRow.getTitle());
        assertNull(enabledRow.getPreviewSpec());

        GboardPatchesSettingsContract.Row toolbarPanelRow =
                screen.getSections().get(1).getItems().get(0);
        assertEquals("Toolbar panel button", toolbarPanelRow.getTitle());
        assertNotNull(toolbarPanelRow.getPreviewSpec());
        assertEquals("Toolbar panel button", toolbarPanelRow.getPreviewSpec().getTitle());
        assertEquals(1, toolbarPanelRow.getPreviewSpec().getMediaItems().size());
        assertTrue(toolbarPanelRow.getPreviewSpec().getMediaItems().get(0)
                instanceof GboardPatchesSettingsContract.PreviewImage);
        GboardPatchesSettingsContract.PreviewImage panelPreviewImage =
                (GboardPatchesSettingsContract.PreviewImage)
                        toolbarPanelRow.getPreviewSpec().getMediaItems().get(0);
        assertEquals("settings-previews/keyboard/gboard_top_row_toolbar_panel_preview.png",
                panelPreviewImage.getAssetPath());
        assertEquals("", panelPreviewImage.getCaption());

        assertEquals("JavaScript", screen.getSections().get(2).getTitle());
    }

    @Test
    public void toolbarPanelPreviewAssetExists() {
        assertTrue(Files.exists(java.nio.file.Path.of(
                "../../patches/src/main/resources/settings-previews/keyboard/"
                        + "gboard_top_row_toolbar_panel_preview.png")));
    }

    @Test
    public void slotPreferenceKeysAreOneBasedAndZeroPadded() {
        assertEquals("pref_top_row_swipe_slot_01_display",
                GboardTopRowSwipeSettings.displayPreferenceKey(0));
        assertEquals("pref_top_row_swipe_slot_10_commit",
                GboardTopRowSwipeSettings.commitPreferenceKey(9));
        assertEquals("pref_top_row_swipe_slot_01_is_js",
                GboardTopRowSwipeSettings.isJavaScriptPreferenceKey(0));
        assertEquals("pref_top_row_swipe_slot_10_script",
                GboardTopRowSwipeSettings.scriptPreferenceKey(9));
        assertEquals("pref_top_row_swipe_slot_01_timeout",
                GboardTopRowSwipeSettings.timeoutPreferenceKey(0));
    }

    @Test
    public void nullSlotListsFallBackToDefaults() {
        List<GboardTopRowSwipeSettings.SlotText> slots =
                GboardTopRowSwipeSettings.sanitizeSlots(null, Collections.emptyList());

        assertEquals(10, slots.size());
        assertEquals("😀", slots.get(0).displayText);
        assertEquals("😊", slots.get(9).commitText);
    }

    @Test
    public void resetSlotRestoresOnlyTheSelectedSlot() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.writeSlots(preferences, customSlots());

        GboardTopRowSwipeSettings.resetSlot(preferences, 2);

        List<GboardTopRowSwipeSettings.SlotText> slots =
                GboardTopRowSwipeSettings.readSlots(preferences);
        assertEquals("D1", slots.get(0).displayText);
        assertEquals("C1", slots.get(0).commitText);
        assertEquals("😂", slots.get(2).displayText);
        assertEquals("😂", slots.get(2).commitText);
        assertEquals("D4", slots.get(3).displayText);
        assertEquals("C4", slots.get(3).commitText);
    }

    @Test
    public void exportedSlotsRoundTripExplicitSlotConfigs() {
        List<GboardTopRowSwipeSettings.SlotText> slots =
                Arrays.asList(
                        new GboardTopRowSwipeSettings.SlotText("哈", "輸入一句話"),
                        new GboardTopRowSwipeSettings.SlotText(
                                "JS",
                                "commit ignored",
                                true,
                                " return input + '!'; ",
                                6000),
                        new GboardTopRowSwipeSettings.SlotText("B", "Beta"),
                        new GboardTopRowSwipeSettings.SlotText("C", "Gamma"),
                        new GboardTopRowSwipeSettings.SlotText("D", "Delta"),
                        new GboardTopRowSwipeSettings.SlotText("E", "Line 1\nLine 2"),
                        new GboardTopRowSwipeSettings.SlotText("F", "value=with=equals"),
                        new GboardTopRowSwipeSettings.SlotText("G", "value:with:colon"),
                        new GboardTopRowSwipeSettings.SlotText("H", "value\\with\\slash"),
                        new GboardTopRowSwipeSettings.SlotText("I", "Final"));

        String exported = GboardTopRowSwipeSettings.exportSlots(slots);
        List<GboardTopRowSwipeSettings.SlotText> parsed =
                GboardTopRowSwipeSettings.parseExportedSlots(exported);

        assertTrue(exported.trim().startsWith("{"));
        assertTrue(exported.contains("\"format\": \"gboardpatches.snippets-scripts\""));
        assertTrue(exported.contains("\"version\": 1"));
        assertTrue(exported.contains("\"displayText\""));
        assertTrue(exported.contains("\"commitText\""));
        assertTrue(exported.contains("\"isJavaScript\""));
        assertTrue(exported.contains("\"scriptText\""));
        assertTrue(exported.contains("\"timeoutMs\""));
        assertFalse(exported.contains("\"requiresInput\""));
        assertTrue(exported.contains("\"actions\""));
        assertFalse(exported.contains("\"slots\""));
        assertEquals(10, parsed.size());
        assertEquals("哈", parsed.get(0).displayText);
        assertEquals("輸入一句話", parsed.get(0).commitText);
        assertFalse(parsed.get(0).isJavaScript);
        assertEquals("", parsed.get(0).scriptText);
        assertEquals(1000, parsed.get(0).timeoutMs);
        assertEquals("JS", parsed.get(1).displayText);
        assertEquals("commit ignored", parsed.get(1).commitText);
        assertTrue(parsed.get(1).isJavaScript);
        assertEquals("return input + '!';", parsed.get(1).scriptText);
        assertEquals(6000, parsed.get(1).timeoutMs);
        assertEquals("Line 1\nLine 2", parsed.get(5).commitText);
        assertEquals("value=with=equals", parsed.get(6).commitText);
        assertEquals("value:with:colon", parsed.get(7).commitText);
        assertEquals("value\\with\\slash", parsed.get(8).commitText);
    }

    @Test
    public void importSupportsLegacyCustomTopRowExportFormat() {
        String legacyExport = """
                {
                  "format": "gboardpatches.top-row-swipe.slots",
                  "version": 3,
                  "panelColumns": 4,
                  "globalJavaScript": "const legacyHelper = 42;",
                  "groups": [
                    {"id": "default", "name": ""},
                    {"id": "work", "name": "Work"}
                  ],
                  "slots": [
                    {"id": "slot_01", "groupId": "default", "displayText": "Hi", "commitText": "Hello", "isJavaScript": false, "scriptText": "", "timeoutMs": 1000, "autoUseAllInput": false},
                    {"id": "slot_02", "groupId": "work", "displayText": "JS", "commitText": "JS", "isJavaScript": true, "scriptText": "return 'ok';", "timeoutMs": 2000, "autoUseAllInput": true}
                  ]
                }
                """;
        GboardTopRowSwipeSettings.ExportedSettings parsed =
                GboardTopRowSwipeSettings.parseExportedSettings(legacyExport);
        assertEquals(4, parsed.panelColumns);
        assertEquals("const legacyHelper = 42;", parsed.globalJavaScript);
        assertEquals(2, parsed.groups.size());
        assertEquals(2, parsed.slots.size());
        assertEquals("Hi", parsed.slots.get(0).displayText);
        assertEquals("Hello", parsed.slots.get(0).commitText);
        assertEquals("work", parsed.slots.get(1).groupId);
        assertTrue(parsed.slots.get(1).isJavaScript);
        assertTrue(parsed.slots.get(1).autoUseAllInput);
    }

    @Test
    public void exportedJavaScriptScriptTextEscapesAndRoundTripsSpecialCharacters() {
        String script = "const text = \"quote=\\\" backslash=\\\\\";\n"
                + "const tab = \"\t\";\r"
                + "const separators = \"\u2028\u2029\";\n"
                + "return input + text + tab + separators;";
        List<GboardTopRowSwipeSettings.SlotText> slots =
                new ArrayList<GboardTopRowSwipeSettings.SlotText>(
                        GboardTopRowSwipeSettings.defaultSlots());
        slots.set(1, new GboardTopRowSwipeSettings.SlotText(
                "JS",
                "fallback",
                true,
                script,
                1234));

        String exported = GboardTopRowSwipeSettings.exportSlots(slots);
        List<GboardTopRowSwipeSettings.SlotText> parsed =
                GboardTopRowSwipeSettings.parseExportedSlots(exported);

        assertTrue(exported.contains("quote=\\\\\\\""));
        assertTrue(exported.contains("backslash=\\\\\\\\"));
        assertTrue(exported.contains("\\n"));
        assertTrue(exported.contains("\\r"));
        assertTrue(exported.contains("\\t"));
        assertTrue(exported.contains("\\u2028"));
        assertTrue(exported.contains("\\u2029"));
        assertEquals(script.trim(), parsed.get(1).scriptText);
        assertTrue(parsed.get(1).isJavaScript);
        assertEquals(1234, parsed.get(1).timeoutMs);
    }

    @Test
    public void exportedSettingsRoundTripGlobalJavaScript() {
        String globalJavaScript = "function oai(prompt) {\n"
                + "  return prompt.toUpperCase();\n"
                + "}";
        GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits =
                new GboardTopRowSwipeSettings.JavaScriptRuntimeLimits(
                        2 * 1024 * 1024,
                        12_000,
                        16 * 1024 * 1024,
                        1024 * 1024);
        List<GboardTopRowSwipeSettings.SlotText> slots =
                new ArrayList<GboardTopRowSwipeSettings.SlotText>(
                        GboardTopRowSwipeSettings.defaultSlots());
        slots.set(0, new GboardTopRowSwipeSettings.SlotText(
                "JS",
                "fallback",
                true,
                "return oai(input);",
                2500));

        String exported = GboardTopRowSwipeSettings.exportSettings(
                globalJavaScript,
                javaScriptRuntimeLimits,
                slots);
        GboardTopRowSwipeSettings.ExportedSettings parsed =
                GboardTopRowSwipeSettings.parseExportedSettings(exported);

        assertFalse(exported.contains("\"globalJavaScript\""));
        assertTrue(exported.contains("\"globalScripts\""));
        assertTrue(exported.contains("\"responseBodyLimitBytes\""));
        assertTrue(exported.contains("\"timeoutMaxMs\""));
        assertTrue(exported.contains("\"memoryLimitBytes\""));
        assertTrue(exported.contains("\"maxStackBytes\""));
        assertEquals(globalJavaScript, parsed.globalJavaScript);
        assertEquals(javaScriptRuntimeLimits.responseBodyLimitBytes,
                parsed.javaScriptRuntimeLimits.responseBodyLimitBytes);
        assertEquals(javaScriptRuntimeLimits.timeoutMaxMs,
                parsed.javaScriptRuntimeLimits.timeoutMaxMs);
        assertEquals(javaScriptRuntimeLimits.memoryLimitBytes,
                parsed.javaScriptRuntimeLimits.memoryLimitBytes);
        assertEquals(javaScriptRuntimeLimits.maxStackBytes,
                parsed.javaScriptRuntimeLimits.maxStackBytes);
        assertEquals(10, parsed.slots.size());
        assertEquals("JS", parsed.slots.get(0).displayText);
        assertTrue(parsed.slots.get(0).isJavaScript);
        assertEquals("return oai(input);", parsed.slots.get(0).scriptText);
        assertEquals(2500, parsed.slots.get(0).timeoutMs);
    }

    @Test
    public void importedLegacySettingsWithoutGlobalJavaScriptDefaultToBlank() {
        String exported = "{\n"
                + "  \"format\": \"gboardpatches.top-row-swipe.slots\",\n"
                + "  \"version\": 3,\n"
                + "  \"slots\": [\n"
                + "    {\"displayText\": \"一\", \"commitText\": \"一\"},\n"
                + "    {\"displayText\": \"二\"},\n"
                + "    {\"displayText\": \"三\"},\n"
                + "    {\"displayText\": \"四\"},\n"
                + "    {\"displayText\": \"五\"},\n"
                + "    {\"displayText\": \"六\"},\n"
                + "    {\"displayText\": \"七\"},\n"
                + "    {\"displayText\": \"八\"},\n"
                + "    {\"displayText\": \"九\"},\n"
                + "    {\"displayText\": \"十\"}\n"
                + "  ]\n"
                + "}";

        GboardTopRowSwipeSettings.ExportedSettings parsed =
                GboardTopRowSwipeSettings.parseExportedSettings(exported);

        assertEquals("", parsed.globalJavaScript);
        assertEquals(GboardTopRowSwipeSettings.DEFAULT_RESPONSE_BODY_LIMIT_BYTES,
                parsed.javaScriptRuntimeLimits.responseBodyLimitBytes);
        assertEquals(GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS,
                parsed.javaScriptRuntimeLimits.timeoutMaxMs);
        assertEquals(10, parsed.slots.size());
        assertEquals("一", parsed.slots.get(0).commitText);
    }

    @Test
    public void parseExportedSettingsRejectsPresentButWrongFieldTypes() {
        String exported = exportedSettingsTextForImportTests();

        assertImportRejected("{\"format\":\"gboardpatches.snippets-scripts\",\"version\":1,"
                + "\"globalJavaScript\":true,\"actions\":[]}");
        assertImportRejected(replaceFirstLiteral(
                exported,
                "\"commitText\": \"commit ignored\"",
                "\"commitText\": false"));
        assertImportRejected(replaceFirstLiteral(
                exported,
                "\"isJavaScript\": true",
                "\"isJavaScript\": \"true\""));
        assertImportRejected(replaceFirstLiteral(
                exported,
                "\"timeoutMs\": 2500",
                "\"timeoutMs\": \"2500\""));
    }

    @Test
    public void importedBlankPlainSlotFallsBackToDisplay() {
        String exported = "{\n"
                + "  \"format\": \"gboardpatches.top-row-swipe.slots\",\n"
                + "  \"version\": 3,\n"
                + "  \"slots\": [\n"
                + "    {\"displayText\": \"一\", \"commitText\": \"\","
                + " \"isJavaScript\": false},\n"
                + "    {\"displayText\": \"二\"},\n"
                + "    {\"displayText\": \"三\"},\n"
                + "    {\"displayText\": \"四\"},\n"
                + "    {\"displayText\": \"五\"},\n"
                + "    {\"displayText\": \"六\"},\n"
                + "    {\"displayText\": \"七\"},\n"
                + "    {\"displayText\": \"八\"},\n"
                + "    {\"displayText\": \"九\"},\n"
                + "    {\"displayText\": \"十\"}\n"
                + "  ]\n"
                + "}";

        List<GboardTopRowSwipeSettings.SlotText> parsed =
                GboardTopRowSwipeSettings.parseExportedSlots(exported);

        assertEquals("一", parsed.get(0).displayText);
        assertEquals("一", parsed.get(0).commitText);
        assertEquals("十", parsed.get(9).commitText);
    }

    @Test
    public void importedSettingsWriteSlotsAndGlobalJavaScriptAtomically() throws Exception {
        FailingApplySharedPreferences preferences = new FailingApplySharedPreferences();
        List<GboardTopRowSwipeSettings.SlotText> initialSlots = customSlots();
        GboardTopRowSwipeSettings.writeSlots(preferences, initialSlots);
        GboardTopRowSwipeSettings.writeGlobalJavaScript(preferences, "old helper");
        preferences.setFailOnApplyNumber(preferences.getApplyCount() + 1);

        GboardTopRowSwipeSettings.ExportedSettings imported =
                GboardTopRowSwipeSettings.parseExportedSettings(
                        exportedSettingsTextForImportTests());
        try {
            invokeWriteImportedSettings(preferences, imported);
            fail("Expected injected apply failure.");
        } catch (RuntimeException expected) {
            assertEquals("Injected apply failure", expected.getMessage());
        }

        List<GboardTopRowSwipeSettings.SlotText> storedSlots =
                GboardTopRowSwipeSettings.readSlots(preferences);
        assertEquals(3, preferences.getApplyCount());
        assertEquals("D1", storedSlots.get(0).displayText);
        assertEquals("C1", storedSlots.get(0).commitText);
        assertEquals("old helper",
                GboardTopRowSwipeSettings.readGlobalJavaScript(preferences));
    }

    @Test(expected = IllegalArgumentException.class)
    public void importRejectsOldVersionFormat() {
        String exported = "{\n"
                + "  \"format\": \"gboardpatches.top-row-swipe.slots\",\n"
                + "  \"version\": 1,\n"
                + "  \"slots\": [\n"
                + "    {\"display\": \"一\", \"commit\": \"一\"},\n"
                + "    {\"display\": \"二\"},\n"
                + "    {\"display\": \"三\"},\n"
                + "    {\"display\": \"四\"},\n"
                + "    {\"display\": \"五\"},\n"
                + "    {\"display\": \"六\"},\n"
                + "    {\"display\": \"七\"},\n"
                + "    {\"display\": \"八\"},\n"
                + "    {\"display\": \"九\"},\n"
                + "    {\"display\": \"十\"}\n"
                + "  ]\n"
                + "}";

        GboardTopRowSwipeSettings.parseExportedSlots(exported);
    }

    @Test(expected = IllegalArgumentException.class)
    public void importRejectsUnknownLegacyFormat() {
        String exported = "{\n"
                + "  \"format\": \"legacy.gboard.top-row-swipe.slots\",\n"
                + "  \"version\": 2,\n"
                + "  \"slots\": [\n"
                + "    {\"displayText\": \"一\"},\n"
                + "    {\"displayText\": \"二\"},\n"
                + "    {\"displayText\": \"三\"},\n"
                + "    {\"displayText\": \"四\"},\n"
                + "    {\"displayText\": \"五\"},\n"
                + "    {\"displayText\": \"六\"},\n"
                + "    {\"displayText\": \"七\"},\n"
                + "    {\"displayText\": \"八\"},\n"
                + "    {\"displayText\": \"九\"},\n"
                + "    {\"displayText\": \"十\"}\n"
                + "  ]\n"
                + "}";

        GboardTopRowSwipeSettings.parseExportedSlots(exported);
    }

    @Test(expected = IllegalArgumentException.class)
    public void importRejectsNonIntegerVersion() {
        String exported = "{\n"
                + "  \"format\": \"gboardpatches.top-row-swipe.slots\",\n"
                + "  \"version\": 1.5,\n"
                + "  \"slots\": [\n"
                + "    {\"displayText\": \"一\"},\n"
                + "    {\"displayText\": \"二\"},\n"
                + "    {\"displayText\": \"三\"},\n"
                + "    {\"displayText\": \"四\"},\n"
                + "    {\"displayText\": \"五\"},\n"
                + "    {\"displayText\": \"六\"},\n"
                + "    {\"displayText\": \"七\"},\n"
                + "    {\"displayText\": \"八\"},\n"
                + "    {\"displayText\": \"九\"},\n"
                + "    {\"displayText\": \"十\"}\n"
                + "  ]\n"
                + "}";

        GboardTopRowSwipeSettings.parseExportedSlots(exported);
    }

    @Test
    public void strictRuntimeSettingsRejectMalformedPersistedValues() {
        Map<String, Object> values = validPersistedRuntimeValues();

        assertTrue(GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values).available);

        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ENABLED, "maybe");
        assertFalse(GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values).available);

        values = validPersistedRuntimeValues();
        values.put(GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_TOOLBAR_PANEL_ENABLED,
                "maybe");
        assertFalse(GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values).available);

        values = validPersistedRuntimeValues();
        values.put(GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_PANEL_COLUMNS, "wide");
        assertFalse(GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values).available);

        values = validPersistedRuntimeValues();
        values.put(GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_GROUPS_JSON, 123);
        assertFalse(GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values).available);

        values = validPersistedRuntimeValues();
        values.put(GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_ACTIONS_JSON, Boolean.TRUE);
        assertFalse(GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values).available);

        values = validPersistedRuntimeValues();
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT,
                Boolean.TRUE);
        assertFalse(GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values).available);

        values = validPersistedRuntimeValues();
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS,
                "slow");
        assertFalse(GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values).available);

        values = validPersistedRuntimeValues();
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES,
                Boolean.TRUE);
        assertFalse(GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values).available);
    }

    @Test
    public void strictRuntimeSettingsExposeSanitizedExplicitSlotConfigs() {
        Map<String, Object> values = validPersistedRuntimeValues();
        values.put(GboardTopRowSwipeSettings.displayPreferenceKey(0), " JS ");
        values.put(GboardTopRowSwipeSettings.commitPreferenceKey(0), "ignored commit");
        values.put(GboardTopRowSwipeSettings.isJavaScriptPreferenceKey(0), Boolean.TRUE);
        values.put(GboardTopRowSwipeSettings.scriptPreferenceKey(0), " return input; ");
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS,
                Integer.valueOf(1500));
        values.put(GboardTopRowSwipeSettings.timeoutPreferenceKey(0), Integer.valueOf(6000));

        GboardTopRowSwipeSettings.RuntimeSettings runtimeSettings =
                GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values);

        assertTrue(runtimeSettings.available);
        assertEquals("JS", runtimeSettings.slots.get(0).displayText);
        assertEquals("ignored commit", runtimeSettings.slots.get(0).commitText);
        assertTrue(runtimeSettings.slots.get(0).isJavaScript);
        assertEquals("return input;", runtimeSettings.slots.get(0).scriptText);
        assertEquals(1500, runtimeSettings.slots.get(0).timeoutMs);
    }

    @Test
    public void strictRuntimeSettingsExposeGlobalJavaScript() {
        Map<String, Object> values = validPersistedRuntimeValues();
        String globalJavaScript = "function helper(value) { return value; }";
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT,
                globalJavaScript);

        GboardTopRowSwipeSettings.RuntimeSettings runtimeSettings =
                GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values);

        assertTrue(runtimeSettings.available);
        assertEquals(globalJavaScript, runtimeSettings.globalJavaScript);
    }

    @Test
    public void strictRuntimeSettingsExposeJavaScriptRuntimeLimits() {
        Map<String, Object> values = validPersistedRuntimeValues();
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES,
                Integer.valueOf(2 * 1024 * 1024));
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS,
                Integer.valueOf(12_000));
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES,
                Integer.valueOf(16 * 1024 * 1024));
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES,
                Integer.valueOf(1024 * 1024));

        GboardTopRowSwipeSettings.RuntimeSettings runtimeSettings =
                GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(values);

        assertTrue(runtimeSettings.available);
        assertEquals(2 * 1024 * 1024,
                runtimeSettings.javaScriptRuntimeLimits.responseBodyLimitBytes);
        assertEquals(12_000, runtimeSettings.javaScriptRuntimeLimits.timeoutMaxMs);
        assertEquals(16 * 1024 * 1024,
                runtimeSettings.javaScriptRuntimeLimits.memoryLimitBytes);
        assertEquals(1024 * 1024,
                runtimeSettings.javaScriptRuntimeLimits.maxStackBytes);
    }

    @Test
    public void copiesLocalMirrorValuesIntoRemotePreferencesGroup() {
        InMemorySharedPreferences localPreferences = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(localPreferences);
        GboardTopRowSwipeSettings.writeEnabled(localPreferences, true);
        GboardTopRowSwipeSettings.writeToolbarPanelEnabled(localPreferences, true);
        GboardTopRowSwipeSettings.writePanelAutoClose(localPreferences, false);
        GboardTopRowSwipeSettings.writeGlobalJavaScript(localPreferences,
                "function helper(value) { return value; }");
        GboardTopRowSwipeSettings.writeJavaScriptRuntimeLimits(localPreferences,
                new GboardTopRowSwipeSettings.JavaScriptRuntimeLimits(
                        2 * 1024 * 1024,
                        20_000,
                        16 * 1024 * 1024,
                        1024 * 1024));
        GboardTopRowSwipeSettings.writeSlot(localPreferences, 0,
                new GboardTopRowSwipeSettings.SlotText(
                        "JS",
                        "commit ignored",
                        true,
                        "return input;",
                        2500));
        InMemorySharedPreferences remotePreferences = new InMemorySharedPreferences();

        assertTrue(GboardTopRowSwipeSettings.copyToRemotePreferences(
                localPreferences,
                remotePreferences));
        assertEquals("true", remotePreferences.getString(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_ENABLED, null));
        assertEquals("true", remotePreferences.getString(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_TOOLBAR_PANEL_ENABLED, null));
        assertEquals("false", remotePreferences.getString(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_PANEL_AUTO_CLOSE, null));
        assertEquals("function helper(value) { return value; }", remotePreferences.getString(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_GLOBAL_JAVA_SCRIPT, null));
        assertEquals(Integer.toString(2 * 1024 * 1024), remotePreferences.getString(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_JS_RESPONSE_BODY_LIMIT_BYTES,
                null));
        assertEquals("20000", remotePreferences.getString(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_JS_TIMEOUT_MAX_MS, null));
        assertEquals(Integer.toString(16 * 1024 * 1024), remotePreferences.getString(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_JS_MEMORY_LIMIT_BYTES,
                null));
        assertEquals(Integer.toString(1024 * 1024), remotePreferences.getString(
                GboardTopRowSwipeSettings.PREF_KEY_SNIPPETS_SCRIPTS_JS_MAX_STACK_BYTES, null));
        assertFalse(remotePreferences.contains("pref_top_row_swipe_zhuyin_enabled"));
        assertFalse(remotePreferences.contains("pref_top_row_swipe_english_qwerty_enabled"));
        GboardTopRowSwipeSettings.RuntimeSettings remote =
                GboardTopRowSwipeSettings.readStrictRuntimeSettings(remotePreferences);
        assertTrue(remote.available);
        assertFalse(remote.panelAutoClose);
        assertEquals("JS", remote.actions.get(0).displayText);
        assertTrue(remote.actions.get(0).isJavaScript);
        assertEquals(2500, remote.actions.get(0).timeoutMs);
    }

    @Test
    public void sourceUsesContextBasedWritersFromSettingsFeature() throws Exception {
        String normalizedSource = readCombinedSettingsSources(
                "GboardTopRowSwipeScreenBuilder.java",
                "GboardTopRowSwipeSlotRows.java",
                "GboardTopRowSwipeSlotActions.java").replaceAll("\\s+", " ");

        assertFalse(normalizedSource.contains("static void markStructure("));
        assertTrue(normalizedSource.contains(
                "GboardTopRowSwipeSettings.writeEnabled(context, value)"));
        assertTrue(normalizedSource.contains(
                "GboardTopRowSwipeSettings.writeToolbarPanelEnabled(context, value)"));
        assertTrue(normalizedSource.contains(
                "GboardTopRowSwipeSettings.writePanelAutoClose(context, value)"));
        assertTrue(normalizedSource.contains(
                "GboardTopRowSwipeSettingsStore.writeGlobals(host.getContext(),"));
        assertTrue(normalizedSource.contains(
                "GboardTopRowSwipeSettings.writeJavaScriptRuntimeLimits(context,"));
        assertTrue(normalizedSource.contains(
                "GboardTopRowSwipeSettingsImportExport.prepareImport(preferences, imported)"));
        assertTrue(normalizedSource.contains(
                "editor.apply(); GboardTopRowSwipeSettingsStore.scheduleLocalMirrorSync(activity)"));
    }

    @Test
    public void settingsFeatureSourceUsesDedicatedJavaScriptSectionAndRuntimeLimitsRow()
            throws Exception {
        String normalizedSource = readCombinedSettingsSources(
                "GboardTopRowSwipeScreenBuilder.java",
                "GboardTopRowSwipeSlotRows.java").replaceAll("\\s+", " ");

        assertFalse(normalizedSource.contains("static void markStructure("));
        assertTrue(normalizedSource.contains("strings.sectionJavaScript"));
        assertTrue(normalizedSource.contains("new ShowJavaScriptRuntimeLimitsAction("));
        assertTrue(normalizedSource.contains(
                "new GboardPatchesSettingsContract.SelectorRow( strings.javaScriptRuntimeLimitsTitle"));
        assertTrue(normalizedSource.contains(
                "new GboardPatchesSettingsContract.Section( strings.sectionJavaScript, javaScriptRows)"));
    }

    @Test
    public void runtimeLimitsDialogSourceAddsContentPadding() throws Exception {
        String source = readMovedTopRowSwipeSettingsSource("GboardTopRowSwipeSlotActions.java");

        assertTrue(source.contains("int dialogHorizontalPadding = dp(activity, 20);"));
        assertTrue(source.contains("int dialogVerticalPadding = dp(activity, 16);"));
        assertTrue(source.contains("content.setPadding(dialogHorizontalPadding, dialogVerticalPadding,"));
    }

    @Test
    public void slotJavaScriptEditorSourceUsesLockedCompactPreviewBehavior()
            throws Exception {
        String source =
                readMovedTopRowSwipeSettingsSource("GboardTopRowSwipeSlotEditorDialog.java");

        assertTrue(source.contains("Typeface.SANS_SERIF"));
        assertTrue(source.contains("setKeyListener(null)"));
        assertTrue(source.contains("setHorizontallyScrolling(true)"));
        assertTrue(source.contains("setHorizontalScrollBarEnabled(true)"));
        assertTrue(source.contains("editorLockedState"));
        assertTrue(source.contains("editorUnlockedState"));
        assertTrue(source.contains("showSoftInputForEditor"));
        assertTrue(source.contains("setShowSoftInputOnFocus("));
        assertTrue(source.contains("setTextIsSelectable(true)"));
        assertTrue(source.contains("setOnFocusChangeListener"));
        assertTrue(source.contains("showSoftInputForEditor(scriptInput, true)"));
        assertTrue(source.contains("showSoftInputForEditor(input, false)"));
        assertFalse(source.contains("editorUnlockButton"));
        assertFalse(source.contains("editorLockButton"));
        assertFalse(source.contains("Typeface.MONOSPACE"));
    }

    @Test
    public void slotJavaScriptEditorSourceAllowsLongPressCopyForTestOutput()
            throws Exception {
        String source =
                readMovedTopRowSwipeSettingsSource("GboardTopRowSwipeSlotEditorDialog.java");

        assertTrue(source.contains("testResult.setTextIsSelectable(true);"));
        assertTrue(source.contains("testResult.setLongClickable(true);"));
    }

    @Test
    public void slotJavaScriptEditorSourceKeepsTestControlsVisibleWithIme()
            throws Exception {
        String source =
                readMovedTopRowSwipeSettingsSource("GboardTopRowSwipeSlotEditorDialog.java");

        assertTrue(source.contains("container.setPadding(dp(24), dp(8), dp(24), dp(24));"));
        assertTrue(source.contains(
                "dialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);"));
        assertTrue(source.contains("dialog.getWindow().setSoftInputMode("));
        assertTrue(source.contains("WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE"));
        assertTrue(source.contains("revealViewNearKeyboard(testButton);"));
        assertTrue(source.contains("revealViewNearKeyboard(testResult);"));
        assertTrue(source.contains("scrollView.smoothScrollTo(0, targetScrollY);"));
    }

    @Test
    public void slotEditorResetButtonOnlyResetsDraftUntilUserSaves()
            throws Exception {
        String source =
                readMovedTopRowSwipeSettingsSource("GboardTopRowSwipeSlotEditorDialog.java");
        String marker =
                "dialog.getButton(AlertDialog.BUTTON_NEUTRAL)";
        int start = source.indexOf(marker);
        assertTrue(start >= 0);
        int end = source.indexOf("});", start);
        assertTrue(end > start);
        String neutralHandler = source.substring(start, end);

        assertTrue(neutralHandler.contains("controller.resetToDefaultSlot(slotIndex);"));
        assertFalse(neutralHandler.contains("saveCallback.onSave"));
        assertFalse(neutralHandler.contains("dialog.dismiss()"));
    }

    @Test
    public void examplesGuideSourceUsesClipboardCopyDialogAndOfficialOpenAiResponsesEndpoint()
            throws Exception {
        String actionsSource = readMovedTopRowSwipeSettingsSource("QuickJsTemplate.java");
        String rowSource = readMovedTopRowSwipeSettingsSource("GboardTopRowSwipeSlotRows.java");

        assertTrue(rowSource.contains("openFeature(host, examplesTarget)"));
        assertTrue(readMovedTopRowSwipeSettingsSource("QuickJsGuideUi.java")
                .contains("copyToClipboard(context, label, source,"));
        assertTrue(actionsSource.contains("https://api.openai.com/v1/responses"));
        assertTrue(actionsSource.contains("gpt-5.5"));
        assertTrue(actionsSource.contains("https://api.ipify.org?format=json"));
        assertTrue(actionsSource.contains(
                "https://timeapi.io/api/Time/current/zone?timeZone=Europe/London"));
    }

    @Test
    public void javaScriptGuideSourceUsesHostApisTitleAndRemovesCommitTextWarning()
            throws Exception {
        String source = readMovedTopRowSwipeSettingsSource("GboardTopRowSwipeStrings.java");
        String english = new String(Files.readAllBytes(
                GboardSourcePaths.settingsStringsPath("values")), StandardCharsets.UTF_8);

        assertTrue(source.contains("R.string.gboard_patches_top_row_js_guide_http_title"));
        assertTrue(english.contains(
                "<string name=\"gboard_patches_top_row_js_guide_http_title\">Host API reference</string>"));
        assertTrue(english.contains(
                "Browse all %1$d built-in Host APIs covering I/O, HTTP, clipboard, cursor, "
                        + "persistent storage, and offline utilities."));
        assertTrue(english.contains(
                "Beyond standard QuickJS features, this patch provides these extra host APIs:"));
        assertFalse(source.contains("JavaScript slot commitText is not the execution result."));
        assertFalse(english.contains("JavaScript slot commitText is not the execution result."));
    }

    @Test
    public void templatesRetainOriginalExamplesAndKeepTrialActionsExplicit() {
        var items = QuickJsTemplate.all(null);
        assertTrue(items.stream().anyMatch(t -> t.title.equals("Hello World")
                && t.code.equals("return \"Hello World!\";")));
        assertTrue(items.stream().anyMatch(t -> t.title.equals("Return Input")
                && t.code.equals("return input;")));
        assertTrue(items.stream().anyMatch(t -> t.title.equals("Current IP") && t.network()));
        assertEquals(2, items.stream().filter(QuickJsTemplate::storage).count());
        assertEquals(3, items.stream().filter(QuickJsTemplate::clipboard).count());
        assertEquals(7, items.stream().filter(QuickJsTemplate::network).count());
    }

    @Test
    public void unitAutoConversionExampleSupportsBidirectionalWeightAndTemperature()
            throws Exception {
        String code = QuickJsTemplate.all(null).stream().filter(item -> item.title.equals("Unit Auto Conversion"))
                .findFirst().orElseThrow().code;

        assertTrue(code.contains("text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*(lbs?)$/i)"));
        assertTrue(code.contains("text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*(kgs?)$/i)"));
        assertTrue(code.contains("text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*°?\\s*F$/i)"));
        assertTrue(code.contains("text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*°?\\s*C$/i)"));
        assertTrue(code.contains("return kg.toFixed(2) + \"kg\";"));
        assertTrue(code.contains("return lbs.toFixed(2) + \"lbs\";"));
        assertTrue(code.contains("return celsius.toFixed(1) + \"C\";"));
        assertTrue(code.contains("return fahrenheit.toFixed(1) + \"F\";"));
    }

    @Test
    public void sourceSplitsSettingsStoreImportExportAndPreviewDataResponsibilities()
            throws Exception {
        String source = readMovedTopRowSwipeSettingsSource("GboardTopRowSwipeSettings.java");
        String normalizedSource = source.replaceAll("\\s+", " ");
        String storeSource = readMovedTopRowSwipeSettingsSource(
                "GboardTopRowSwipeSettingsStore.java").replaceAll("\\s+", " ");
        String importExportSource = readMovedTopRowSwipeSettingsSource(
                "GboardTopRowSwipeSettingsImportExport.java").replaceAll("\\s+", " ");
        String previewDataSource = readMovedTopRowSwipeSettingsSource(
                "GboardTopRowSwipeSettingsPreviewData.java").replaceAll("\\s+", " ");

        assertTrue(source.contains("GboardTopRowSwipeSettingsStore."));
        assertTrue(source.contains("GboardTopRowSwipeSettingsImportExport."));
        assertTrue(source.contains("GboardTopRowSwipeSettingsPreviewData."));
        assertTrue(storeSource.contains("strictRuntimeSettingsFromValues(Map<String, ?> values)"));
        assertTrue(storeSource.contains(
                "copyToRemotePreferences(SharedPreferences localPreferences, SharedPreferences remotePreferences)"));
        assertTrue(importExportSource.contains(
                "exportSettings(String globalJavaScript"));
        assertTrue(importExportSource.contains("parseExportedSettings(String text)"));
        assertTrue(previewDataSource.contains("defaultSlots()"));
        assertTrue(previewDataSource.contains(
                "sanitizeSlots(List<String> displays, List<String> commits, List<Boolean> isJavaScripts, List<String> scripts, List<Integer> timeouts, int timeoutMaxMs)"));
        assertTrue(previewDataSource.contains(
                "resolveEditedSlot(String oldDisplay, String oldCommit, String newDisplay, String requestedCommit, boolean commitManuallyEdited)"));
        assertFalse(normalizedSource.contains("private static final String REMOTE_SYNC_THREAD_NAME"));
        assertFalse(normalizedSource.contains("private static final String EXPORT_FORMAT_KEY"));
        assertFalse(normalizedSource.contains("private static final List<String> DEFAULT_TEXTS"));
        assertFalse(normalizedSource.contains("new JsonParser(text).parse()"));
        assertFalse(normalizedSource.contains(
                "preferences.contains(PREF_KEY_TOP_ROW_SWIPE_ENABLED)"));
        assertFalse(normalizedSource.contains(
                "REMOTE_SYNC_REQUEST_VERSION.incrementAndGet()"));
        assertTrue(Files.exists(GboardSourcePaths.extensionJava("toprowswipe/GboardTopRowSwipeSettingsStore.java")));
        assertTrue(Files.exists(GboardSourcePaths.extensionJava("toprowswipe/GboardTopRowSwipeSettingsImportExport.java")));
        assertTrue(Files.exists(GboardSourcePaths.extensionJava("toprowswipe/GboardTopRowSwipeSettingsPreviewData.java")));
    }

    @Test
    public void sourceSplitsSettingsFeatureScreenBuilderSlotRowsAndSlotActions()
            throws Exception {
        String source = readMovedTopRowSwipeSettingsSource("GboardTopRowSwipeSettingsFeature.java");
        String screenBuilderSource = readMovedTopRowSwipeSettingsSource(
                "GboardTopRowSwipeScreenBuilder.java");
        String slotRowsSource = readMovedTopRowSwipeSettingsSource(
                "GboardTopRowSwipeSlotRows.java");
        String slotActionsSource = readMovedTopRowSwipeSettingsSource(
                "GboardTopRowSwipeSlotActions.java");

        assertTrue(source.contains("GboardTopRowSwipeScreenBuilder."));
        assertTrue(source.contains("GboardTopRowSwipeSlotRows."));
        assertTrue(slotRowsSource.contains("GboardTopRowSwipeSlotActions.ShowGlobalJavaScriptEditorAction"));
        assertTrue(source.replace("\r\n", "\n").contains("return GboardTopRowSwipeScreenBuilder.buildScreen(\n"
                + "                host, actionsFeature, hostApiDocsFeature, examplesFeature, globalScripts);"));
        assertTrue(source.contains("return GboardTopRowSwipeSlotRows.slotSummary(slot);"));
        assertFalse(source.contains("private static final class ShowSlotEditorAction"));
        assertFalse(source.contains("private static final class ShowGlobalJavaScriptEditorAction"));
        assertFalse(source.contains("private static final class ShowJavaScriptRuntimeLimitsAction"));
        assertFalse(source.contains("private static final class ShowJavaScriptGuideDialogAction"));
        assertFalse(source.contains("private static final class ShowJavaScriptExamplesDialogAction"));
        assertFalse(source.contains("private static final class ExportSlotsAction"));
        assertFalse(source.contains("private static final class ImportSlotsAction"));
        assertFalse(source.contains("private static final class ResetSlotsAction"));
        assertFalse(source.contains("showGlobalJavaScriptDialog("));
        assertFalse(source.contains("showJavaScriptRuntimeLimitsDialog("));
        assertFalse(source.contains("buildJavaScriptExamples("));
        assertFalse(source.contains("import android.app.AlertDialog;"));
        assertFalse(source.contains("import android.widget.EditText;"));
        assertFalse(source.contains("import android.widget.HorizontalScrollView;"));
        assertFalse(source.contains("import android.widget.Toast;"));
        assertFalse(screenBuilderSource.contains("markStructure("));
        assertFalse(slotRowsSource.contains("markStructure("));
        assertFalse(slotActionsSource.contains("markStructure("));
        assertTrue(screenBuilderSource.contains(
                "static GboardPatchesSettingsContract.Screen buildScreen("));
        assertTrue(screenBuilderSource.contains("buildErrorScreen("));
        assertTrue(screenBuilderSource.contains("new GboardPatchesSettingsContract.Section("));
        assertTrue(slotRowsSource.contains(
                "static List<GboardPatchesSettingsContract.Row> buildGeneralRows("));
        assertTrue(slotRowsSource.contains(
                "static List<GboardPatchesSettingsContract.Row> buildFloatingPanelRows("));
        assertFalse(slotRowsSource.contains("buildSwipeGestureRows("));
        assertTrue(slotRowsSource.contains("static String slotSummary("));
        assertTrue(slotActionsSource.contains("static final class ShowSlotEditorAction"));
        assertTrue(slotActionsSource.contains(
                "static final class ShowGlobalJavaScriptEditorAction"));
        assertTrue(slotActionsSource.contains(
                "static final class ShowJavaScriptRuntimeLimitsAction"));
        assertTrue(slotActionsSource.contains(
                "static final class ShowJavaScriptGuideDialogAction"));
        assertFalse(slotActionsSource.contains("showApplyExampleToSlotDialog"));
        assertTrue(slotActionsSource.contains("static final class ExportSlotsAction"));
        assertTrue(slotActionsSource.contains("static final class ImportSlotsAction"));
        assertTrue(slotActionsSource.contains("static final class ResetSlotsAction"));
        assertTrue(Files.exists(GboardSourcePaths.extensionJava("toprowswipe/QuickJsTemplate.java")));
        assertTrue(Files.exists(GboardSourcePaths.extensionJava("toprowswipe/GboardTopRowSwipeScreenBuilder.java")));
        assertTrue(Files.exists(GboardSourcePaths.extensionJava("toprowswipe/GboardTopRowSwipeSlotRows.java")));
        assertTrue(Files.exists(GboardSourcePaths.extensionJava("toprowswipe/GboardTopRowSwipeSlotActions.java")));
    }

    @Test
    public void autoUseAllInputPersistsAcrossActionsRemoteSyncImportExportAndEditorHelpers() {
        InMemorySharedPreferences local = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(local);
        List<GboardTopRowSwipeSettings.SlotText> actions = new ArrayList<>(
                GboardTopRowSwipeSettings.readActions(local));
        actions.set(0, new GboardTopRowSwipeSettings.SlotText(
                "slot_01",
                GboardTopRowSwipeSettings.DEFAULT_GROUP_ID,
                "Upper",
                "Upper",
                true,
                "return input.toUpperCase();",
                2000,
                true));
        actions.set(1, new GboardTopRowSwipeSettings.SlotText(
                "slot_02",
                GboardTopRowSwipeSettings.DEFAULT_GROUP_ID,
                "Plain",
                "Plain",
                false,
                "",
                1000,
                true));
        GboardTopRowSwipeSettings.writeActions(local, actions);

        List<GboardTopRowSwipeSettings.SlotText> reread =
                GboardTopRowSwipeSettings.readActions(local);
        assertTrue(reread.get(0).autoUseAllInput);
        assertFalse(reread.get(1).autoUseAllInput);

        InMemorySharedPreferences remote = new InMemorySharedPreferences();
        assertTrue(GboardTopRowSwipeSettings.copyToRemotePreferences(local, remote));
        GboardTopRowSwipeSettings.RuntimeSettings strict =
                GboardTopRowSwipeSettings.readStrictRuntimeSettings(remote);
        assertTrue(strict.available);
        assertTrue(strict.slots.get(0).autoUseAllInput);
        assertTrue(strict.actions.get(0).autoUseAllInput);
        assertFalse(strict.slots.get(1).autoUseAllInput);

        // Legacy persisted maps without auto_all_input keys remain valid and default to false
        GboardTopRowSwipeSettings.RuntimeSettings legacyStrict =
                GboardTopRowSwipeSettings.strictRuntimeSettingsFromValues(
                        validPersistedRuntimeValues());
        assertTrue(legacyStrict.available);
        assertFalse(legacyStrict.slots.get(0).autoUseAllInput);

        String exported = GboardTopRowSwipeSettings.exportSettings(
                "",
                GboardTopRowSwipeSettings.defaultJavaScriptRuntimeLimits(),
                GboardTopRowSwipeSettings.defaultGroups(),
                GboardTopRowSwipeSettings.DEFAULT_PANEL_COLUMNS,
                reread);
        GboardTopRowSwipeSettings.ExportedSettings parsed =
                GboardTopRowSwipeSettings.parseExportedSettings(exported);
        assertTrue(parsed.slots.get(0).autoUseAllInput);
        assertFalse(parsed.slots.get(1).autoUseAllInput);

        GboardTopRowSwipeSettings.SlotText edited =
                GboardTopRowSwipeSlotEditorDialog.slotFromEditorFields(
                        reread.get(0),
                        true,
                        "Upper",
                        "Upper",
                        "return input.toUpperCase();",
                        "2000",
                        false,
                        30_000,
                        true);
        assertTrue(edited.autoUseAllInput);

        assertEquals("hello world",
                GboardTopRowSwipeSlotEditorDialog.testInputFromSelection(
                        "hello world", 5, 5, true));
        assertEquals("world",
                GboardTopRowSwipeSlotEditorDialog.testInputFromSelection(
                        "hello world", 6, 11, true));
        assertEquals("",
                GboardTopRowSwipeSlotEditorDialog.testInputFromSelection(
                        "hello world", 5, 5, false));
    }

    @Test
    public void topRowCopyAndRowPreviewAdjustmentsAreApplied() throws Exception {
        String slotRowsSource = readMovedTopRowSwipeSettingsSource("GboardTopRowSwipeSlotRows.java");
        String actionsFeatureSource =
                readMovedTopRowSwipeSettingsSource("GboardTopRowSwipeActionsFeature.java");
        assertFalse(slotRowsSource.contains("javaScriptRuntimeLimitsCurrentValue("));
        assertFalse(actionsFeatureSource.contains("groupsOverviewSummary("));
        assertTrue(actionsFeatureSource.contains("strings.manageGroupsSummary"));

        String zhHant = new String(Files.readAllBytes(
                GboardSourcePaths.settingsStringsPath("values-b+zh+Hant")),
                StandardCharsets.UTF_8);
        assertFalse(zhHant.contains("適合手機與平板"));
        assertFalse(zhHant.contains("突破 10 格限制"));
        assertTrue(zhHant.contains("gboard_patches_top_row_editor_auto_use_all_input"));
    }

    @Test
    public void resetGroupSlotsPreservesOtherGroupsAndHandlesDefaultAndCustomGroups() {
        InMemorySharedPreferences preferences = new InMemorySharedPreferences();
        GboardTopRowSwipeSettings.ensureDefaults(preferences);
        GboardTopRowSwipeSettings.writeGroups(preferences, Arrays.asList(
                new GboardTopRowSwipeSettings.ActionGroup("default", "My Default"),
                new GboardTopRowSwipeSettings.ActionGroup("work", "Work"),
                new GboardTopRowSwipeSettings.ActionGroup("ai", "AI")));
        GboardTopRowSwipeSettings.writeActions(preferences, Arrays.asList(
                new GboardTopRowSwipeSettings.SlotText(
                        "custom_d1", "default", "Hi", "Hello", false, "", 1000),
                new GboardTopRowSwipeSettings.SlotText(
                        "slot_01", "work", "Sig", "Best regards", false, "", 1000),
                new GboardTopRowSwipeSettings.SlotText(
                        "w2", "work", "Addr", "123 St", false, "", 1000),
                new GboardTopRowSwipeSettings.SlotText(
                        "a1", "ai", "Fix", "Fix", true, "return input;", 2000)));

        // 1. Resetting default group restores 10 default emojis without touching Work/AI or group names.
        GboardTopRowSwipeSettings.resetGroupSlots(preferences, GboardTopRowSwipeSettings.DEFAULT_GROUP_ID);

        List<GboardTopRowSwipeSettings.ActionGroup> groupsAfterDefaultReset =
                GboardTopRowSwipeSettings.readGroups(preferences);
        assertEquals(3, groupsAfterDefaultReset.size());
        assertEquals("My Default", groupsAfterDefaultReset.get(0).name);
        assertEquals("work", groupsAfterDefaultReset.get(1).id);
        assertEquals("ai", groupsAfterDefaultReset.get(2).id);

        List<GboardTopRowSwipeSettings.SlotText> actionsAfterDefaultReset =
                GboardTopRowSwipeSettings.readActions(preferences);
        assertEquals(13, actionsAfterDefaultReset.size());
        assertEquals("😀", actionsAfterDefaultReset.get(0).displayText);
        assertEquals("😊", actionsAfterDefaultReset.get(9).displayText);
        assertEquals("work", actionsAfterDefaultReset.get(10).groupId);
        assertEquals("slot_01", actionsAfterDefaultReset.get(10).id);
        assertEquals("Sig", actionsAfterDefaultReset.get(10).displayText);
        assertEquals("w2", actionsAfterDefaultReset.get(11).id);
        assertEquals("a1", actionsAfterDefaultReset.get(12).id);
        // Ensure all action IDs remain unique despite slot_01 already being used in "work".
        Set<String> uniqueIds = new HashSet<String>();
        for (GboardTopRowSwipeSettings.SlotText action : actionsAfterDefaultReset) {
            assertTrue("Duplicate action id: " + action.id, uniqueIds.add(action.id));
        }

        // 2. Resetting a custom group clears only that group's actions while preserving the group itself.
        GboardTopRowSwipeSettings.resetGroupSlots(preferences, "work");

        List<GboardTopRowSwipeSettings.ActionGroup> groupsAfterCustomReset =
                GboardTopRowSwipeSettings.readGroups(preferences);
        assertEquals(3, groupsAfterCustomReset.size());
        assertEquals("work", groupsAfterCustomReset.get(1).id);

        List<GboardTopRowSwipeSettings.SlotText> actionsAfterCustomReset =
                GboardTopRowSwipeSettings.readActions(preferences);
        assertEquals(11, actionsAfterCustomReset.size());
        for (GboardTopRowSwipeSettings.SlotText action : actionsAfterCustomReset) {
            assertFalse("Work group should have no actions after reset",
                    "work".equals(action.groupId));
        }
        assertEquals("a1", actionsAfterCustomReset.get(10).id);

        // 3. Legacy resetSlots() must never delete custom groups.
        GboardTopRowSwipeSettings.resetSlots(preferences);
        assertEquals(3, GboardTopRowSwipeSettings.readGroups(preferences).size());
        assertEquals(11, GboardTopRowSwipeSettings.readActions(preferences).size());

        // 4. Clearing the only populated custom group keeps all groups and restores default fallback.
        GboardTopRowSwipeSettings.writeActions(preferences, Collections.singletonList(
                new GboardTopRowSwipeSettings.SlotText(
                        "a1", "ai", "Fix", "Fix", true, "return input;", 2000)));
        GboardTopRowSwipeSettings.resetGroupSlots(preferences, "ai");
        assertEquals(3, GboardTopRowSwipeSettings.readGroups(preferences).size());
        List<GboardTopRowSwipeSettings.SlotText> fallbackActions =
                GboardTopRowSwipeSettings.readActions(preferences);
        assertEquals(10, fallbackActions.size());
        for (GboardTopRowSwipeSettings.SlotText action : fallbackActions) {
            assertEquals(GboardTopRowSwipeSettings.DEFAULT_GROUP_ID, action.groupId);
        }

        // 5. Remote sync mirrors the per-group reset accurately.
        InMemorySharedPreferences remote = new InMemorySharedPreferences();
        assertTrue(GboardTopRowSwipeSettings.copyToRemotePreferences(preferences, remote));
        GboardTopRowSwipeSettings.RuntimeSettings runtime =
                GboardTopRowSwipeSettings.readStrictRuntimeSettings(remote);
        assertTrue(runtime.available);
        assertEquals(3, runtime.groups.size());
        assertEquals(10, runtime.actions.size());
    }

    private static Map<String, Object> validPersistedRuntimeValues() {
        Map<String, Object> values = new HashMap<>();
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ENABLED, Boolean.TRUE);
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ZHUYIN_ENABLED,
                Boolean.TRUE);
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_ENGLISH_QWERTY_ENABLED,
                Boolean.TRUE);
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_GLOBAL_JAVA_SCRIPT, "");
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_RESPONSE_BODY_LIMIT_BYTES,
                Integer.valueOf(GboardTopRowSwipeSettings.DEFAULT_RESPONSE_BODY_LIMIT_BYTES));
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_TIMEOUT_MAX_MS,
                Integer.valueOf(GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS));
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MEMORY_LIMIT_BYTES,
                Integer.valueOf(GboardTopRowSwipeSettings.DEFAULT_MEMORY_LIMIT_BYTES));
        values.put(GboardTopRowSwipeSettings.PREF_KEY_TOP_ROW_SWIPE_JS_MAX_STACK_BYTES,
                Integer.valueOf(GboardTopRowSwipeSettings.DEFAULT_MAX_STACK_BYTES));
        List<GboardTopRowSwipeSettings.SlotText> defaults =
                GboardTopRowSwipeSettings.defaultSlots();
        for (int index = 0; index < GboardTopRowSwipeSettings.SLOT_COUNT; index++) {
            GboardTopRowSwipeSettings.SlotText slot = defaults.get(index);
            values.put(GboardTopRowSwipeSettings.displayPreferenceKey(index), slot.displayText);
            values.put(GboardTopRowSwipeSettings.commitPreferenceKey(index), slot.commitText);
            values.put(GboardTopRowSwipeSettings.isJavaScriptPreferenceKey(index),
                    Boolean.valueOf(slot.isJavaScript));
            values.put(GboardTopRowSwipeSettings.scriptPreferenceKey(index), slot.scriptText);
            values.put(GboardTopRowSwipeSettings.timeoutPreferenceKey(index),
                    Integer.valueOf(slot.timeoutMs));
        }
        return values;
    }

    private static String exportedSettingsTextForImportTests() {
        List<GboardTopRowSwipeSettings.SlotText> slots =
                new ArrayList<GboardTopRowSwipeSettings.SlotText>(
                        GboardTopRowSwipeSettings.defaultSlots());
        slots.set(0, new GboardTopRowSwipeSettings.SlotText(
                "JS",
                "commit ignored",
                true,
                "return helper(input);",
                2500));
        return GboardTopRowSwipeSettings.exportSettings(
                "function helper(value) { return value; }",
                slots);
    }

    private static String replaceFirstLiteral(String text, String target, String replacement) {
        int index = text.indexOf(target);
        if (index < 0) {
            fail("Target not found in export text: " + target);
        }
        return text.substring(0, index)
                + replacement
                + text.substring(index + target.length());
    }

    private static void assertImportRejected(String exported) {
        try {
            GboardTopRowSwipeSettings.parseExportedSettings(exported);
            fail("Expected imported settings to be rejected.");
        } catch (IllegalArgumentException expected) {
        }
    }

    private static Context testContext(SharedPreferences preferences) {
        return new ContextWrapper(null) {
            @Override
            public SharedPreferences getSharedPreferences(String name, int mode) {
                return preferences;
            }
        };
    }

    private static void invokeWriteImportedSettings(SharedPreferences preferences,
            GboardTopRowSwipeSettings.ExportedSettings imported) throws Exception {
        Method method =
                dev.jason.gboardpatches.extension.toprowswipe
                        .GboardTopRowSwipeSettings.class.getDeclaredMethod(
                "writeImportedSettings",
                SharedPreferences.class,
                dev.jason.gboardpatches.extension.toprowswipe
                        .GboardTopRowSwipeSettings.ExportedSettings.class);
        method.setAccessible(true);
        try {
            method.invoke(null, preferences, imported);
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getTargetException();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new RuntimeException(cause);
        }
    }

    private static String readMovedTopRowSwipeSettingsSource(String fileName) throws Exception {
        return new String(Files.readAllBytes(GboardSourcePaths.gboardJava(
                        "extension/toprowswipe/" + fileName)),
                StandardCharsets.UTF_8);
    }

    private static String readCombinedSettingsSources(String... fileNames) throws Exception {
        StringBuilder builder = new StringBuilder();
        for (String fileName : fileNames) {
            builder.append(readMovedTopRowSwipeSettingsSource(fileName));
            builder.append('\n');
        }
        return builder.toString();
    }

    private static List<GboardTopRowSwipeSettings.SlotText> customSlots() {
        List<GboardTopRowSwipeSettings.SlotText> slots =
                new ArrayList<GboardTopRowSwipeSettings.SlotText>();
        for (int index = 0; index < GboardTopRowSwipeSettings.SLOT_COUNT; index++) {
            int oneBased = index + 1;
            slots.add(new GboardTopRowSwipeSettings.SlotText(
                    "D" + oneBased,
                    "C" + oneBased));
        }
        return slots;
    }

    private static final class TestHost implements GboardPatchesSettingsContract.Host {
        @Override public void showManagedDialog(
                GboardPatchesSettingsContract.ManagedDialogAction action) {
            if (action != null) {
                action.show(() -> { });
            }
        }
        private final Context context;

        TestHost(SharedPreferences preferences) {
            this.context = testContext(preferences);
        }

        @Override
        public Context getContext() {
            return context;
        }

        @Override
        public void refresh() {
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

    private static final class FailingApplySharedPreferences extends InMemorySharedPreferences {
        private int applyCount;
        private int failOnApplyNumber = Integer.MAX_VALUE;

        void setFailOnApplyNumber(int failOnApplyNumber) {
            this.failOnApplyNumber = failOnApplyNumber;
        }

        int getApplyCount() {
            return applyCount;
        }

        @Override
        protected void onBeforeApply() {
            applyCount++;
            if (applyCount == failOnApplyNumber) {
                throw new RuntimeException("Injected apply failure");
            }
        }
    }

    private static class InMemorySharedPreferences implements SharedPreferences {
        private final Map<String, Object> values = new HashMap<String, Object>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<String, Object>(values);
        }

        @Override
        public String getString(String key, String defValue) {
            Object value = values.get(key);
            return value instanceof String stringValue ? stringValue : defValue;
        }

        @Override
        public Set<String> getStringSet(String key, Set<String> defValues) {
            Object value = values.get(key);
            if (value instanceof Set<?> setValue) {
                Set<String> strings = new HashSet<String>();
                for (Object item : setValue) {
                    if (item instanceof String stringItem) {
                        strings.add(stringItem);
                    }
                }
                return strings;
            }
            return defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object value = values.get(key);
            return value instanceof Integer intValue ? intValue.intValue() : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            Object value = values.get(key);
            return value instanceof Long longValue ? longValue.longValue() : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            Object value = values.get(key);
            return value instanceof Float floatValue ? floatValue.floatValue() : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object value = values.get(key);
            return value instanceof Boolean booleanValue ? booleanValue.booleanValue() : defValue;
        }

        @Override
        public boolean contains(String key) {
            return values.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new InMemoryEditor();
        }

        protected void onBeforeApply() {
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(
                OnSharedPreferenceChangeListener listener) {
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(
                OnSharedPreferenceChangeListener listener) {
        }

        private final class InMemoryEditor implements SharedPreferences.Editor {
            private final Map<String, Object> pendingValues = new HashMap<String, Object>();
            private final Set<String> removals = new HashSet<String>();
            private boolean clearRequested;

            @Override
            public SharedPreferences.Editor putString(String key, String value) {
                pendingValues.put(key, value);
                removals.remove(key);
                return this;
            }

            @Override
            public SharedPreferences.Editor putStringSet(String key, Set<String> value) {
                pendingValues.put(key, value != null ? new HashSet<String>(value) : null);
                removals.remove(key);
                return this;
            }

            @Override
            public SharedPreferences.Editor putInt(String key, int value) {
                pendingValues.put(key, Integer.valueOf(value));
                removals.remove(key);
                return this;
            }

            @Override
            public SharedPreferences.Editor putLong(String key, long value) {
                pendingValues.put(key, Long.valueOf(value));
                removals.remove(key);
                return this;
            }

            @Override
            public SharedPreferences.Editor putFloat(String key, float value) {
                pendingValues.put(key, Float.valueOf(value));
                removals.remove(key);
                return this;
            }

            @Override
            public SharedPreferences.Editor putBoolean(String key, boolean value) {
                pendingValues.put(key, Boolean.valueOf(value));
                removals.remove(key);
                return this;
            }

            @Override
            public SharedPreferences.Editor remove(String key) {
                removals.add(key);
                pendingValues.remove(key);
                return this;
            }

            @Override
            public SharedPreferences.Editor clear() {
                clearRequested = true;
                pendingValues.clear();
                removals.clear();
                return this;
            }

            @Override
            public boolean commit() {
                apply();
                return true;
            }

            @Override
            public void apply() {
                onBeforeApply();
                if (clearRequested) {
                    values.clear();
                }
                for (String key : removals) {
                    values.remove(key);
                }
                values.putAll(pendingValues);
            }
        }
    }

    /** Source locations of this extension module (tests run from the module directory). */
    private static final class GboardSourcePaths {
        private static final java.nio.file.Path JAVA_ROOT =
                java.nio.file.Path.of("src/main/java/dev/jason/gboardpatches/extension");

        static java.nio.file.Path gboardJava(String relativePath) {
            String extensionPrefix = "extension/";
            return extensionJava(relativePath.startsWith(extensionPrefix)
                    ? relativePath.substring(extensionPrefix.length()) : relativePath);
        }

        static java.nio.file.Path extensionJava(String relativePath) {
            return JAVA_ROOT.resolve(relativePath);
        }

        static java.nio.file.Path settingsStringsPath(String qualifier) {
            return java.nio.file.Path.of("src/main/settings-text", qualifier,
                    "gboard_settings_strings.xml");
        }
    }
}
