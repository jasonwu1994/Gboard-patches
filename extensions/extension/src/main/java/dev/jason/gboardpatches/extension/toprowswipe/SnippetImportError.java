package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** Only schema paths, counts and parser diagnostics are safe to show or copy. */
final class SnippetImportError extends IllegalArgumentException {
    private final int template;
    private final Object[] arguments;

    private SnippetImportError(int template, Object... arguments) {
        this.template = template;
        this.arguments = arguments;
    }

    @Override public String getMessage() {
        return String.format(Locale.US, GboardSettingsText.getInLanguage(template, "en"), arguments);
    }

    String describe(Context context) {
        return GboardSettingsText.format(context, template, arguments);
    }

    static SnippetImportError expected(String path, Object expected) {
        return new SnippetImportError(R.string.gboard_snippets_expected, path, expected);
    }

    static SnippetImportError type(String path, String expected, Object value) {
        String actual = value == null ? "null" : value instanceof String ? "string"
                : value instanceof Boolean ? "boolean" : value instanceof List ? "array"
                : value instanceof Map ? "object" : "number";
        return new SnippetImportError(R.string.gboard_snippets_type, path, expected, actual);
    }

    static SnippetImportError duplicate(String path) {
        return new SnippetImportError(R.string.gboard_snippets_duplicate, path);
    }

    static SnippetImportError invalidName(String path, int limit) {
        return new SnippetImportError(R.string.gboard_snippets_name, path, limit);
    }

    static SnippetImportError syntax(String text, int position, String reason) {
        int line = 1;
        int column = 1;
        for (int i = 0; i < position; i++) {
            char c = text.charAt(i);
            if (c == '\r' || c == '\n') {
                if (c != '\n' || i == 0 || text.charAt(i - 1) != '\r') line++;
                column = 1;
            } else {
                column++;
            }
        }
        return new SnippetImportError(R.string.gboard_snippets_syntax, line, column, reason);
    }
}
