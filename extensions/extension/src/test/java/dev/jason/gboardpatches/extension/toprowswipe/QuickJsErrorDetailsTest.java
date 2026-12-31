package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class QuickJsErrorDetailsTest {
    private static String failAt(String global, String message) {
        return GboardQuickJsFeature.evaluateScript(script -> {
            throw new RuntimeException(message);
        }, "const n = 1;\nmissing();", "", 1000, global).errorMessage;
    }

    @Test
    public void mapsLocationsBackToEachEditor() {
        assertEquals("Action.js:2:4\nReferenceError: missing",
                failAt("", "ReferenceError: missing\ntop-row-slot.js:3:4"));
        String global = "// first\r\n// second";
        assertEquals("Action.js:2:4\nError: test",
                failAt(global, "Error: test\ntop-row-slot.js:6:4"));
        assertEquals("Global.js:2:7\nSyntaxError: test",
                failAt(global, "SyntaxError: test\ntop-row-slot.js:3:7"));
        assertEquals("Action.js:2\nSyntaxError: EOF",
                failAt("", "SyntaxError: EOF\ntop-row-slot.js:4:1"));
    }

    @Test
    public void historyShowsMappedCallersWithoutWrapperFramesOrUserInput() {
        String global = "function a() {\n missing();\n}";
        String trace = "ReferenceError: missing\ntop-row-slot.js:3:2"
                + "\ntop-row-slot.js:7:1\ntop-row-slot.js:8:3\ntop-row-slot.js:9:3";
        assertEquals("Global.js:2:2\nReferenceError: missing\nAction.js:2:1",
                failAt(global, trace));
        var result = GboardQuickJsFeature.evaluateScript(script -> {
            throw new RuntimeException("Error: private-selection\ntop-row-slot.js:2:1");
        }, "throw Error(input)", "private-selection", 1000, "");
        assertFalse(result.errorMessage.contains("private-selection"));
    }

    @Test public void truncatedInputPrefixesAndMultilineSecretsDoNotReachHistory() {
        var globals = QuickJsGlobals.legacy("", "Global");
        String input = "private".repeat(400);
        String error = "Error: value=" + input.substring(0, 1522) + "\uFFFD\ntop-row-slot.js:2:1";
        String details = QuickJsErrorDetails.format(error, globals, "throw Error(input)", input).message;
        assertEquals("Action.js:1:1\nError: value=…", details);
        assertFalse(QuickJsErrorDetails.redact("Error: password=x\u2028private", 80).contains("private"));
        assertFalse(QuickJsErrorDetails.format("Error: secret1: secret1",
                globals, "throw Error(input)", "secret1").message.contains("secret1"));
        assertEquals("abc…", QuickJsErrorDetails.redact("abc😃def", 5));
    }

    @Test
    public void limitsUntrustedMessagesAndOmitsHttpResponseBody() {
        assertEquals("Error: plain", failAt("", "Error: plain"));
        assertFalse(failAt("", "InternalError: HTTP 401: private").contains("private"));
        assertFalse(failAt("", "Error: Authorization: Bearer secret").contains("secret"));
        assertTrue(failAt("", "a".repeat(3000)).length() <= 512);
    }
}
