package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import dev.jason.gboardpatches.extension.toprowswipe.QuickJsGlobals.Script;

public final class QuickJsGlobalsTest {
    private static final Script FIRST = new Script("a", "工具", "const n=1\r\n// comment", true);
    private static final Script BAD = new Script("b", "Invalid", "const = 2", false);
    private static final Script LAST = new Script("c", "翻譯", "function go(){\n missing();\n}", true);
    private static final QuickJsGlobals GLOBALS = new QuickJsGlobals(List.of(FIRST, BAD, LAST));

    @Test
    public void filtersDisabledSourcesAndSeparatesLineComments() {
        assertEquals(2, GLOBALS.enabledCount);
        assertEquals(FIRST.code + "\n;\n" + LAST.code, GLOBALS.source);
        assertFalse(GLOBALS.json(true).contains(BAD.code));
        assertEquals(GLOBALS.source, QuickJsGlobals.parse(GLOBALS.json(true)).source);
        assertEquals("", GLOBALS.with(FIRST.enabled(false)).with(LAST.enabled(false)).source);
        assertEquals(LAST.code + "\n;\n" + FIRST.code,
                GLOBALS.reordered(List.of("c", "b", "a")).source);
        assertTrue(FIRST.matches(" 工具 "));
        assertTrue(LAST.matches("GO("));
        assertFalse(BAD.matches("go("));
    }

    @Test
    public void mapsStackFramesAcrossEnabledFilesAndActionUsingStableIds() {
        var result = GboardQuickJsFeature.evaluateWithGlobals(script -> {
            assertFalse(script.contains(BAD.code));
            throw new RuntimeException("Error: test\ntop-row-slot.js:6:2\ntop-row-slot.js:2:3"
                    + "\ntop-row-slot.js:9:1");
        }, "go()", "", 1500, GLOBALS);
        assertFalse(result.success);
        assertEquals("c", result.globalId);
        assertEquals("翻譯.js:2:2\nError: test\n工具.js:1:3\nAction.js:1:1", result.errorMessage);
        Script moved = new Script("c", "Renamed", LAST.code, false);
        assertEquals("Renamed", GLOBALS.with(moved).find(result.globalId).name);
        var reordered = GLOBALS.reordered(List.of("c", "a", "b"));
        assertEquals("工具.js:2:4\nError", QuickJsErrorDetails.format(
                "Error\ntop-row-slot.js:7:4", reordered, "", "").message);
    }

    @Test
    public void fullExportPreservesOrderNamesAndInactiveCode() {
        Script special = new Script("q", "A \"B\" 👋", "// comment\nconst v = '\\\\'\u2028", false);
        QuickJsGlobals library = GLOBALS.with(special);
        String json = GboardTopRowSwipeSettingsImportExport.exportLibrary(library,
                GboardTopRowSwipeSettings.defaultJavaScriptRuntimeLimits(),
                GboardTopRowSwipeSettings.defaultGroups(), 5, GboardTopRowSwipeSettings.defaultSlots());
        var restored = GboardTopRowSwipeSettings.parseExportedSettings(json);
        assertEquals(library.json(false), restored.globals.json(false));
        assertEquals(GLOBALS.source, restored.globalJavaScript);
        Script copy = restored.globals.copyAsDraft(restored.globals.find("a"));
        assertFalse(copy.enabled);
        assertNotEquals(FIRST.id, copy.id);
        assertEquals(FIRST.code, copy.code);
        assertEquals(FIRST.name + " (2)", copy.name);
        assertThrows(IllegalArgumentException.class, () -> GboardTopRowSwipeSettings
                .parseExportedSettings(json.replace(library.json(false), "null")));
        assertThrows(IllegalArgumentException.class, () -> QuickJsGlobals.parse(
                "[" + FIRST.json() + "," + FIRST.json() + "]"));
        assertThrows(IllegalArgumentException.class, () -> QuickJsGlobals.parse(
                GLOBALS.json(false).replace("false", "\"false\"")));
    }

    @Test
    public void legacyBackupIsOneEnabledDefaultAndEmptyLibraryDoesNotRestoreStaleCode() {
        String old = "{\"format\":\"gboardpatches.snippets-scripts\",\"version\":1,"
                + "\"globalJavaScript\":\"function a(){}\\nfunction b(){}\","
                + "\"actions\":[{\"displayText\":\"one\",\"commitText\":\"1\"}]}";
        var parsed = GboardTopRowSwipeSettingsImportExport.parseExportedSettings(old, "預設");
        assertEquals(1, parsed.globals.enabledCount);
        assertEquals("預設", parsed.globals.scripts.get(0).name);
        assertEquals("function a(){}\nfunction b(){}", parsed.globals.source);
        var empty = GboardTopRowSwipeSettings.parseExportedSettings(
                old.replace("\"actions\"", "\"globalScripts\":[],\"actions\""));
        assertEquals("", empty.globalJavaScript);
        assertTrue(empty.globals.scripts.isEmpty());
    }

    @Test
    public void twentyEntriesCanBeEditedAndTestedWithoutChangingSavedState() {
        List<Script> scripts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            scripts.add(new Script("id" + i, "item" + i, "const v" + i + " = 0;", i % 2 == 0));
        }
        var saved = new QuickJsGlobals(scripts);
        var draft = saved.with(new Script("id1", "change", "const v1 = 9;", true));
        assertEquals(10, saved.enabledCount);
        assertEquals(11, draft.enabledCount);
        assertEquals(20, draft.scripts.size());
        assertFalse(saved.source.contains("const v1 ="));
        assertTrue(draft.source.indexOf("v1 = 9") < draft.source.indexOf("v2 = 0"));
        assertNull(draft.find("removed"));
    }
}
