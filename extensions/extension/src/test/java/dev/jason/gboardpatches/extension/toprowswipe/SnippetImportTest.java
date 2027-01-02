package dev.jason.gboardpatches.extension.toprowswipe;

import static dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings.parseExportedSettings;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.Test;

public final class SnippetImportTest {
    private static final String START = "{\"format\":\"gboardpatches.snippets-scripts\",\"version\":1,";

    private static String pack(int customGroups, int actions) {
        String groups = IntStream.rangeClosed(1, customGroups)
                .mapToObj(i -> "{\"id\":\"g" + i + "\",\"name\":\"Group " + i + "\"}")
                .collect(Collectors.joining(","));
        String action = "{\"groupId\":\"g" + customGroups + "\",\"displayText\":\"Hello\"}";
        return START + "\"groups\":[" + groups + "],\"actions\":["
                + String.join(",", Collections.nCopies(actions, action)) + "]}";
    }

    @Test public void importsAndReexportsAllGroupsAndActionsWithoutTruncation() {
        var library = parseExportedSettings(pack(250, 3000));
        assertEquals(251, library.groups.size());
        assertEquals(3000, library.slots.size());
        assertEquals("g250", library.slots.get(2999).groupId);
        String exported = GboardTopRowSwipeSettingsImportExport.exportLibrary(library.globals,
                library.javaScriptRuntimeLimits, library.groups, library.panelColumns, library.slots);
        var restored = parseExportedSettings(exported);
        assertEquals(3000, restored.slots.size());
        assertEquals(251, restored.groups.size());
        assertEquals("g250", restored.slots.get(2999).groupId);
    }

    @Test public void explicitEmptyListDoesNotCreateDefaultActions() {
        var library = parseExportedSettings("\uFEFF" + pack(1, 0));
        assertTrue(library.slots.isEmpty());
        assertTrue(parseExportedSettings(GboardTopRowSwipeSettingsImportExport.exportLibrary(
                library.globals, library.javaScriptRuntimeLimits, library.groups,
                library.panelColumns, library.slots)).slots.isEmpty());
        assertTrue(error(START + "\"groups\":[]}").contains("actions"));
    }

    @Test public void authoritativeArrayIgnoresStaleLegacyField() {
        assertTrue(parseExportedSettings(START
                + "\"globalScripts\":[],\"globalJavaScript\":null,\"actions\":[]}").globals.scripts.isEmpty());
        assertTrue(error(START + "\"globalJavaScript\":null,\"actions\":[]}").contains("globalJavaScript"));
    }

    @Test public void invalidBudgetsIdentifyFieldAndRangeBeforeApplying() {
        for (String field : new String[]{"timeoutMaxMs", "memoryLimitBytes", "responseBodyLimitBytes",
                "maxStackBytes", "storageLimitBytes"}) {
            for (String number : new String[]{"0", "-1", "2147483648"}) {
                String reason = error(START + "\"javaScriptRuntimeLimits\":{\"" + field
                        + "\":" + number + "},\"actions\":[]}");
                assertTrue(reason, reason.contains("javaScriptRuntimeLimits." + field)
                        && reason.contains("2147483647"));
            }
        }
    }

    private static String error(String text) {
        return assertThrows(IllegalArgumentException.class,
                () -> parseExportedSettings(text)).getMessage();
    }

    @Test public void identifiesTypesAndSyntaxWithoutEchoingInput() {
        String field = error(START + "\"actions\":[{}, {\"timeoutMs\":\"private data\"}]}");
        assertTrue(field, field.contains("actions[1].timeoutMs") && field.contains("integer"));
        assertFalse(field.contains("private data"));
        String global = error(START + "\"globalScripts\":[{\"id\":\"x\",\"name\":\"X\","
                + "\"scriptText\":\"secret\",\"enabled\":42}],\"actions\":[{}]}");
        assertTrue(global, global.contains("globalScripts[0].enabled") && global.contains("boolean"));
        assertFalse(global.contains("secret"));
        String syntax = error(START + "\r\n\"actions\":[?]}");
        assertTrue(syntax, syntax.contains("line 2") && syntax.contains("column 12"));
    }

    @Test public void rejectsInvalidGroupsAndNamesBeforeSilentTruncation() {
        String tab = "{\"id\":\"tools\",\"name\":\"Tools\"}";
        String script = "{\"id\":\"a\",\"name\":\"Helper\",\"enabled\":true,\"scriptText\":\"\"}";
        String actions = ",\"actions\":[{}]}";
        assertTrue(error(START + "\"groups\":[" + tab + "," + tab + "]" + actions)
                .contains("groups[1].id"));
        assertTrue(error(START + "\"globalScripts\":[" + script + "," + script + "]" + actions)
                .contains("globalScripts[1].id"));
        assertTrue(error(START + "\"globalScripts\":[" + script.replace("Helper", "x".repeat(81))
                + "]" + actions).contains("globalScripts[0].name"));
        assertTrue(error(START + "\"javaScriptRuntimeLimits\":{\"memoryLimitBytes\":false}" + actions)
                .contains("javaScriptRuntimeLimits.memoryLimitBytes"));
        assertEquals("", parseExportedSettings(START + "\"globalScripts\":[]" + actions).globalJavaScript);
    }
}
