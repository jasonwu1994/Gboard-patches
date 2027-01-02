package dev.jason.gboardpatches.extension.toprowswipe;

import static dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeStorage.escapeJson;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** An ordered library and the exact source used for one evaluation. */
final class QuickJsGlobals {
    private static final int NAME_LIMIT = 80;

    static final class Script {
        final String id;
        final String name;
        final String code;
        final boolean enabled;

        private static final String ID_PATTERN = "[a-zA-Z0-9_-]{1,64}";

        Script(String id, String name, String code, boolean enabled) {
            this(id, name, code, enabled, "globalScripts");
        }

        private Script(String id, String name, String code, boolean enabled, String path) {
            if (id == null || !id.matches(ID_PATTERN)) {
                throw SnippetImportError.expected(path + ".id", ID_PATTERN);
            }
            if (name == null || name.isBlank() || name.length() > NAME_LIMIT || name.chars().anyMatch(
                    c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029)) {
                throw SnippetImportError.invalidName(path + ".name", NAME_LIMIT);
            }
            if (code == null) throw SnippetImportError.expected(path + ".scriptText", "string");
            this.id = id;
            this.name = name.trim();
            this.code = code;
            this.enabled = enabled;
        }

        Script enabled(boolean value) {
            return new Script(id, name, code, value);
        }

        boolean matches(String query) {
            String key = query.trim().toLowerCase(Locale.ROOT);
            return key.isEmpty() || name.toLowerCase(Locale.ROOT).contains(key)
                    || code.toLowerCase(Locale.ROOT).contains(key);
        }

        String json() {
            return "{\"id\":\"" + id + "\",\"name\":\"" + escapeJson(name)
                    + "\",\"enabled\":" + enabled + ",\"scriptText\":\""
                    + escapeJson(code) + "\"}";
        }

        static Script parse(Object raw, int index) {
            String path = "globalScripts[" + index + "]";
            if (!(raw instanceof Map<?, ?> map)) throw SnippetImportError.type(path, "object", raw);
            String id = field(map, path, "id", String.class, "string");
            String name = field(map, path, "name", String.class, "string");
            boolean enabled = field(map, path, "enabled", Boolean.class, "boolean");
            String code = field(map, path, "scriptText", String.class, "string");
            return new Script(id, name, code, enabled, path);
        }

        private static <T> T field(Map<?, ?> map, String path, String key, Class<T> type, String label) {
            Object value = map.get(key);
            if (!map.containsKey(key)) throw SnippetImportError.expected(path + "." + key, label);
            if (!type.isInstance(value)) throw SnippetImportError.type(path + "." + key, label, value);
            return type.cast(value);
        }
    }

    final List<Script> scripts;
    final String source;
    final int enabledCount;

    QuickJsGlobals(List<Script> entries) {
        Set<String> ids = new HashSet<>();
        StringBuilder out = new StringBuilder();
        int count = 0;
        for (Script script : entries) {
            if (!ids.add(script.id)) {
                throw SnippetImportError.duplicate("globalScripts[" + ids.size() + "].id");
            }
            if (script.enabled) {
                count++;
                if (script.code.isBlank()) continue;
                // End a trailing line comment and prevent an IIFE from joining the previous value.
                if (out.length() > 0) {
                    if (out.charAt(out.length() - 1) == '\r') out.append('\n');
                    out.append("\n;\n");
                }
                out.append(script.code);
            }
        }
        scripts = Collections.unmodifiableList(new ArrayList<>(entries));
        source = out.toString();
        enabledCount = count;
    }

    static QuickJsGlobals legacy(String code, String name) {
        return new QuickJsGlobals(code == null ? List.of()
                : List.of(new Script("default", name, code, true)));
    }

    static QuickJsGlobals parse(String json) {
        return fromArray(new GboardTopRowSwipeStorage.SimpleJsonParser(json).parse());
    }

    static QuickJsGlobals fromArray(Object raw) {
        if (!(raw instanceof List<?> list)) {
            throw SnippetImportError.type("globalScripts", "array", raw);
        }
        List<Script> scripts = new ArrayList<>();
        for (Object value : list) scripts.add(Script.parse(value, scripts.size()));
        return new QuickJsGlobals(scripts);
    }

    String json(boolean enabledOnly) {
        StringBuilder out = new StringBuilder("[");
        for (Script script : scripts) {
            if (enabledOnly && !script.enabled) continue;
            if (out.length() > 1) out.append(',');
            out.append(script.json());
        }
        return out.append(']').toString();
    }

    Script copyAsDraft(Script original) {
        Set<String> names = new HashSet<>();
        for (Script script : scripts) names.add(script.name);
        String name = original.name;
        for (int i = 2; names.contains(name); i++) {
            String suffix = " (" + i + ")";
            int end = Math.min(original.name.length(), NAME_LIMIT - suffix.length());
            if (Character.isHighSurrogate(original.name.charAt(end - 1))) end--;
            name = original.name.substring(0, end) + suffix;
        }
        return new Script(UUID.randomUUID().toString(), name, original.code, false);
    }

    Script find(String id) {
        for (Script script : scripts) {
            if (script.id.equals(id)) return script;
        }
        return null;
    }

    QuickJsGlobals with(Script draft) {
        List<Script> next = new ArrayList<>(scripts);
        Script current = find(draft.id);
        if (current == null) next.add(draft);
        else next.set(next.indexOf(current), draft);
        return new QuickJsGlobals(next);
    }

    QuickJsGlobals reordered(List<String> ids) {
        List<Script> ordered = new ArrayList<>();
        for (String id : ids) {
            Script script = find(id);
            if (script != null && !ordered.contains(script)) ordered.add(script);
        }
        for (Script script : scripts) {
            if (!ordered.contains(script)) ordered.add(script);
        }
        return new QuickJsGlobals(ordered);
    }
}
