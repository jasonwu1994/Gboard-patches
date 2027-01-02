package dev.jason.gboardpatches.extension.toprowswipe;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Assert;
import org.junit.Test;

/**
 * Snippets &amp; Scripts and Second Toolbar settings run inside the keyboard process, so every
 * dialog and view listener they register must go through the feature-owned crash boundary.
 */
public final class GboardTopRowSwipeDialogSafetySourceTest {
    private static final Pattern LISTENER_CALL = Pattern.compile(
            "\\.(setOnClickListener|setOnLongClickListener|setOnTouchListener"
                    + "|setOnCheckedChangeListener"
                    + "|setPositiveButton|setNegativeButton|setNeutralButton"
                    + "|setOnShowListener|setOnDismissListener|setItems|setSingleChoiceItems)\\(");

    @Test
    public void snippetsSettingsListenersUseTheCrashBoundary() throws Exception {
        assertGuarded("GboardTopRowSwipeUiSafety.",
                "toprowswipe/QuickJsErrorHistoryDialog.java",
                "toprowswipe/QuickJsGlobalEditor.java",
                "toprowswipe/QuickJsGlobalManager.java",
                "toprowswipe/QuickJsGuideUi.java",
                "toprowswipe/QuickJsTemplateTrial.java",
                "toprowswipe/QuickJsTestReport.java",
                "toprowswipe/QuickJsSyntaxCheck.java",
                "toprowswipe/GboardTopRowExamplesFeature.java",
                "toprowswipe/GboardTopRowHostApiDocsFeature.java",
                "toprowswipe/GboardTopRowSwipeActionsFeature.java",
                "toprowswipe/GboardTopRowSwipeReorderDialog.java",
                "toprowswipe/GboardTopRowSwipeScreenBuilder.java",
                "toprowswipe/GboardTopRowSwipeSettingsFeature.java",
                "toprowswipe/GboardTopRowSwipeSettingsImportExport.java",
                "toprowswipe/GboardTopRowSwipeSlotActions.java",
                "toprowswipe/GboardTopRowSwipeSlotEditorDialog.java",
                "toprowswipe/GboardTopRowSwipeSlotRows.java");
    }

    @Test
    public void secondToolbarSettingsListenersUseTheCrashBoundary() throws Exception {
        assertGuarded("GboardSecondToolbarUiSafety.",
                "secondtoolbar/GboardSecondToolbarEditorDialog.java",
                "secondtoolbar/GboardSecondToolbarSettingsFeature.java");
    }

    @Test
    public void scannerFlagsAnUnguardedListener() {
        Assert.assertEquals(1, unguardedListeners(
                "button.setOnClickListener(v -> run());", "Helper.").size());
        Assert.assertEquals(0, unguardedListeners(
                "builder.setNegativeButton(text, null);", "Helper.").size());
        Assert.assertEquals(0, unguardedListeners(
                "builder.setPositiveButton(label(a, b), Helper.dialogClick(\"x\", (d, w) -> go()));",
                "Helper.").size());
    }

    private static void assertGuarded(String helperPrefix, String... relativePaths)
            throws Exception {
        List<String> violations = new ArrayList<>();
        for (String relativePath : relativePaths) {
            String source = new String(Files.readAllBytes(Path.of(
                    "src/main/java/dev/jason/gboardpatches/extension", relativePath)),
                    StandardCharsets.UTF_8);
            for (String call : unguardedListeners(source, helperPrefix)) {
                violations.add(relativePath + ": " + call);
            }
        }
        Assert.assertTrue("UI listeners without crash boundary: " + violations,
                violations.isEmpty());
    }

    private static List<String> unguardedListeners(String source, String helperPrefix) {
        List<String> unguarded = new ArrayList<>();
        Matcher matcher = LISTENER_CALL.matcher(source);
        while (matcher.find()) {
            String lastArgument = lastArgument(source, matcher.end()).trim();
            if (!lastArgument.equals("null") && !lastArgument.startsWith(helperPrefix)) {
                unguarded.add(matcher.group(1) + "(" + abbreviate(lastArgument) + ")");
            }
        }
        return unguarded;
    }

    private static String lastArgument(String source, int start) {
        int depth = 0;
        int argumentStart = start;
        for (int index = start; index < source.length(); index++) {
            char current = source.charAt(index);
            if (current == '"' || current == '\'') {
                index = skipLiteral(source, index, current);
            } else if (current == '(' || current == '[' || current == '{') {
                depth++;
            } else if (current == ')' || current == ']' || current == '}') {
                if (depth == 0) {
                    return source.substring(argumentStart, index);
                }
                depth--;
            } else if (current == ',' && depth == 0) {
                argumentStart = index + 1;
            }
        }
        throw new AssertionError("Unterminated listener call");
    }

    private static int skipLiteral(String source, int start, char quote) {
        for (int index = start + 1; index < source.length(); index++) {
            char current = source.charAt(index);
            if (current == '\\') {
                index++;
            } else if (current == quote) {
                return index;
            }
        }
        throw new AssertionError("Unterminated literal");
    }

    private static String abbreviate(String text) {
        String singleLine = text.replaceAll("\\s+", " ");
        return singleLine.length() > 60 ? singleLine.substring(0, 60) + "..." : singleLine;
    }
}
