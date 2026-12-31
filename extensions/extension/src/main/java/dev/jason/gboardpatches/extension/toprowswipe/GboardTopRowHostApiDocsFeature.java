package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.FilterTab;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.FeatureHost;

public final class GboardTopRowHostApiDocsFeature
        implements GboardPatchesSettingsContract.Feature {
    static final String CATEGORY_ALL = "all";
    static final String CATEGORY_RESULTS = "results";
    static final String CATEGORY_INTERACTION = "interaction";
    static final String CATEGORY_IO = "io";
    static final String CATEGORY_HTTP = "http";
    static final String CATEGORY_CLIPBOARD = "clipboard";
    static final String CATEGORY_CURSOR = "cursor";
    static final String CATEGORY_STORAGE = "storage";
    static final String CATEGORY_RUNTIME = "runtime";
    static final String CATEGORY_CONSOLE = "console";
    static final String CATEGORY_UTILS = "utils";

    private final GboardTopRowSwipeStrings entryStrings;
    private final String focus;
    private final QuickJsGuideUi.State state = new QuickJsGuideUi.State();

    public GboardTopRowHostApiDocsFeature() {
        this(null);
    }

    public GboardTopRowHostApiDocsFeature(Context context) {
        this(context, null);
    }

    GboardTopRowHostApiDocsFeature(Context context, String focus) {
        this.entryStrings = GboardTopRowSwipeStrings.from(context);
        this.focus = focus;
        if (focus != null) state.expanded.add(focus);
    }

    @Override
    public String getEntryTitle() {
        return entryStrings.javaScriptGuideHttpTitle;
    }

    @Override
    public String getEntrySummary() {
        // Settings search needs a fixed summary. The navigation row also shows the live total.
        return entryStrings.hostApiDocsHeaderSummary;
    }

    static String guideSummary(GboardTopRowSwipeStrings strings) {
        return String.format(Locale.ROOT, strings.javaScriptGuideHttpSummaryFormat,
                buildCatalog(strings).size());
    }

    @Override
    public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(
                context,
                GboardPatchesFeatureAvailability.FEATURE_TOP_ROW_SWIPE);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context context = host != null ? host.getContext() : null;
        GboardTopRowSwipeStrings strings = GboardTopRowSwipeStrings.from(context);
        if (context == null) {
            return GboardTopRowSwipeScreenBuilder.buildErrorScreen(strings);
        }
        return QuickJsGuideUi.screen(strings.javaScriptGuideHttpTitle, strings.headerBadge,
                focus == null ? strings.hostApiDocsHeaderSummary : "",
                owner -> buildView(owner != null ? owner : host, strings));
    }

    static List<ApiDocEntry> buildCatalog(GboardTopRowSwipeStrings strings) {
        GboardTopRowSwipeStrings s = strings != null
                ? strings : GboardTopRowSwipeStrings.from(null);
        List<ApiDocEntry> list = new ArrayList<ApiDocEntry>();

        list.add(new ApiDocEntry(CATEGORY_RUNTIME, "getInputInfo()", "object", s.jsInfo,
                "source ∈ {selection, extracted, surrounding, empty} · hasSelection · length · isTest",
                "return JSON.stringify(getInputInfo());"));
        list.add(new ApiDocEntry(CATEGORY_CURSOR, "replaceInputIfUnchanged(text)", "boolean", s.jsSafe,
                "selection · extracted · empty",
                "if (!replaceInputIfUnchanged(input.toUpperCase())) showToast(\"⚠\");\nreturn null;"));
        list.add(new ApiDocEntry(CATEGORY_RESULTS, "showResult(value)", "null", s.jsResultDesc,
                s.jsPanel, "return showResult({title: \"ABC\", text: input.toUpperCase()});"));
        list.add(new ApiDocEntry(CATEGORY_RESULTS, "previewChanges(originalInput, revisedText, title?)", "null",
                s.jsPreviewDesc, s.jsPanel,
                "return previewChanges(input, input.trim().replace(/ +/g, \" \"));"));
        list.add(new ApiDocEntry(CATEGORY_RESULTS, "showResultPicker(items, options?)", "null", s.jsPickerDesc,
                s.jsPanel, "return showResultPicker([\n  \"Yes\", \"No\", \"Maybe\"\n], {title: \"Reply\"});"));
        list.add(new ApiDocEntry(CATEGORY_INTERACTION, "requestChoice(items, options?)",
                "string | number | boolean | null",
                s.jsChoiceDesc, s.jsAwait,
                "const style = await requestChoice([\n"
                        + "  {label: \"ABC\", value: \"upper\"},\n  {label: \"abc\", value: \"lower\"}\n"
                        + "], {title: \"Aa\"});\nif (style === null) return null;\n"
                        + "return style === \"upper\"\n  ? input.toUpperCase()\n  : input.toLowerCase();"));
        list.add(new ApiDocEntry(CATEGORY_INTERACTION, "requestConfirmation(message)", "boolean",
                s.jsConfirmationDesc, s.jsAwait,
                """
                const ok = await requestConfirmation({
                  title: "ABC",
                  message: "abc → ABC?",
                  confirmText: "OK",
                  cancelText: "Cancel"
                });
                if (!ok) return null;
                return input.toUpperCase();"""));
        list.add(new ApiDocEntry(CATEGORY_CURSOR, "getSelection()", "object | null", s.jsSelection,
                "start · end · text · collapsed", "return showResult(JSON.stringify(getSelection()));"));
        list.add(new ApiDocEntry(CATEGORY_CURSOR, "setSelection(start, end)", "boolean", s.jsSelect,
                "0 ≤ start ≤ end", "setSelection(0, 0);\nreturn null;"));
        list.add(new ApiDocEntry(CATEGORY_CURSOR, "insertTextAndSelect(text, relativeStart, relativeEnd)", "boolean",
                s.jsTemplate, "0 ≤ relativeStart ≤ relativeEnd ≤ text.length",
                "insertTextAndSelect(\"[title](url)\", 1, 6);\nreturn null;"));
        list.add(new ApiDocEntry(CATEGORY_RUNTIME, "getRuntimeInfo()", "object", s.jsRuntime,
                "engine · engineVersion · hostApiVersion · capabilities · isTest",
                "return showResult(JSON.stringify(getRuntimeInfo(), null, 2));"));
        list.add(new ApiDocEntry(CATEGORY_RUNTIME, "getRemainingTimeMs()", "number", s.jsRemaining,
                "", "return String(getRemainingTimeMs());"));
        for (String method : List.of("log", "info", "warn", "error", "time", "timeEnd")) {
            boolean timer = method.startsWith("time");
            list.add(new ApiDocEntry(CATEGORY_CONSOLE,
                    "console." + method + (timer ? "(label?)" : "(...args)"), "undefined",
                    s.jsConsole, timer ? s.jsTimer : "",
                    timer ? "console.time(\"test\");\nconsole.timeEnd(\"test\");"
                            : "console." + method + "(\"length\", input.length);"));
        }

        // Input / Output
        list.add(new ApiDocEntry(
                CATEGORY_IO,
                "input",
                "string",
                s.hostApiDescInput,
                s.hostApiNoteInput,
                "const text = input.trim();\nreturn text ? text.toUpperCase() : \"\";"));
        list.add(new ApiDocEntry(
                CATEGORY_IO,
                "commitText(text)",
                "boolean",
                s.hostApiDescCommitText,
                s.hostApiNoteCommitText,
                "commitText(\"Hello \");\ncommitText(\"World!\");"));
        list.add(new ApiDocEntry(
                CATEGORY_IO,
                "showToast(message)",
                "boolean",
                s.hostApiDescShowToast,
                s.hostApiNoteShowToast,
                "showToast(\"Hello!\");\nreturn null;"));
        list.add(new ApiDocEntry(
                CATEGORY_IO,
                "getEditorInfo()",
                "object",
                s.hostApiDescGetEditorInfo,
                s.hostApiNoteGetEditorInfo,
                "const info = getEditorInfo();\nif (info.isPassword) return null;\nreturn info.packageName;"));
        list.add(new ApiDocEntry(
                CATEGORY_IO,
                "performEditorAction(actionId?)",
                "boolean",
                s.hostApiDescPerformEditorAction,
                s.hostApiNotePerformEditorAction,
                "performEditorAction();\nreturn null;"));
        list.add(new ApiDocEntry(
                CATEGORY_IO,
                "openUrl(url)",
                "boolean",
                s.hostApiDescOpenUrl,
                s.hostApiNoteOpenUrl,
                "const q = encodeURIComponent(input.trim());\nif (q) openUrl(\"https://www.google.com/search?q=\" + q);\nreturn null;"));

        // HTTP
        String networkErrors = "err.code · HTTP_TIMEOUT / HTTP_DNS / HTTP_CONNECT / HTTP_TLS / "
                + "HTTP_RESPONSE_TOO_LARGE / HTTP_BUSY / HTTP_NETWORK\nerr.durationMs";
        String requestErrors = s.hostApiNoteHttpCommon + "\n" + networkErrors
                + "\nHTTP_STATUS · err.status · err.retryAfterMs";
        list.add(new ApiDocEntry(
                CATEGORY_HTTP,
                "httpGet(url)",
                "string",
                s.hostApiDescHttpGet,
                requestErrors,
                "return httpGet(\"https://example.com/\");"));
        list.add(new ApiDocEntry(
                CATEGORY_HTTP,
                "httpPost(url, body)",
                "string",
                s.hostApiDescHttpPost,
                requestErrors,
                "return httpPost(\"https://httpbin.org/post\", \"demo\");"));
        list.add(new ApiDocEntry(
                CATEGORY_HTTP,
                "httpRequest(options)",
                "string",
                s.hostApiDescHttpRequest,
                s.hostApiNoteHttpRequest + "\n" + requestErrors,
                """
                try {
                  return httpRequest({
                    method: "POST",
                    url: "https://httpbin.org/post",
                    timeoutMs: 3000,
                    json: {text: "Hello"}
                  });
                } catch (err) {
                  if (err.code !== "HTTP_STATUS") throw err;
                  console.warn(err.status, err.durationMs, err.retryAfterMs);
                  return showResult("HTTP " + err.status);
                }"""));
        list.add(new ApiDocEntry(
                CATEGORY_HTTP,
                "httpFetch(options)",
                "object",
                s.hostApiDescHttpFetch,
                s.hostApiNoteHttpRequest + "\n" + s.hostApiNoteHttpFetch + "\n" + networkErrors,
                "try {\n  const res = httpFetch({\n"
                        + "    url: \"https://api.ipify.org/\",\n"
                        + "    params: {format: \"json\"},\n    timeoutMs: 800,\n"
                        + "    connectTimeoutMs: 500,\n    readTimeoutMs: 600,\n"
                        + "    responseBodyLimitBytes: 4096\n  });\n"
                        + "  console.log(res.durationMs);\n"
                        + "  if (res.retryAfterMs != null)\n"
                        + "    console.info(res.retryAfterMs);\n"
                        + "  return res.ok ? res.body : null;\n"
                        + "} catch (err) {\n  console.warn(err.code, err.durationMs);\n  throw err;\n}"));

        // Clipboard
        list.add(new ApiDocEntry(
                CATEGORY_CLIPBOARD,
                "getClipboard()",
                "string",
                s.hostApiDescGetClipboard,
                s.hostApiNoteClipboard,
                "return getClipboard();"));
        list.add(new ApiDocEntry(
                CATEGORY_CLIPBOARD,
                "setClipboard(text)",
                "boolean",
                s.hostApiDescSetClipboard,
                s.hostApiNoteClipboard,
                "setClipboard(\"Hello\");\nreturn null;"));

        // Cursor & Surrounding Text
        list.add(new ApiDocEntry(
                CATEGORY_CURSOR,
                "getTextBeforeCursor(n)",
                "string",
                s.hostApiDescTextBefore,
                s.hostApiNoteCursorRange,
                "const prev = getTextBeforeCursor(20);\nreturn prev.endsWith(\" \") ? \"—\" : \" —\";"));
        list.add(new ApiDocEntry(
                CATEGORY_CURSOR,
                "getTextAfterCursor(n)",
                "string",
                s.hostApiDescTextAfter,
                s.hostApiNoteCursorRange,
                "const next = getTextAfterCursor(10);\nreturn next;"));
        list.add(new ApiDocEntry(
                CATEGORY_CURSOR,
                "deleteBeforeCursor(n)",
                "boolean",
                s.hostApiDescDeleteBefore,
                s.hostApiNoteCursorRange,
                "deleteBeforeCursor(1);\nreturn null;"));
        list.add(new ApiDocEntry(
                CATEGORY_CURSOR,
                "deleteAfterCursor(n)",
                "boolean",
                s.hostApiDescDeleteAfter,
                s.hostApiNoteCursorRange,
                "deleteAfterCursor(1);"));
        list.add(new ApiDocEntry(
                CATEGORY_CURSOR,
                "moveCursor(offset)",
                "boolean",
                s.hostApiDescMoveCursor,
                s.hostApiNoteMoveCursor,
                "moveCursor(-1);\nreturn null;"));
        list.add(new ApiDocEntry(
                CATEGORY_CURSOR,
                "getAllText()",
                "string",
                s.hostApiDescGetAllText,
                s.hostApiNoteAllText,
                "const all = getAllText();\nshowToast(all.length + \" chars\");\nreturn null;"));
        list.add(new ApiDocEntry(
                CATEGORY_CURSOR,
                "replaceAllText(text)",
                "boolean",
                s.hostApiDescReplaceAllText,
                s.hostApiNoteAllText,
                "const all = getAllText().trim();\nreplaceAllText(all.toUpperCase());\nreturn null;"));
        list.add(new ApiDocEntry(
                CATEGORY_CURSOR,
                "selectAll()",
                "boolean",
                s.hostApiDescSelectAll,
                "",
                "selectAll();\nreturn null;"));

        // Persistent Storage
        list.add(new ApiDocEntry(
                CATEGORY_STORAGE,
                "storage.get(key)",
                "string | null",
                s.hostApiDescStorageGet,
                s.hostApiNoteStorage,
                "return storage.get(\"signature\") ?? \"\";"));
        list.add(new ApiDocEntry(
                CATEGORY_STORAGE,
                "storage.set(key, value)",
                "void",
                s.hostApiDescStorageSet,
                s.hostApiNoteStorage,
                "storage.set(\"signature\", \"Best regards,\");"));
        list.add(new ApiDocEntry(
                CATEGORY_STORAGE,
                "storage.remove(key)",
                "boolean",
                s.hostApiDescStorageRemove,
                s.hostApiNoteStorage,
                "storage.remove(\"temp_key\");"));
        list.add(new ApiDocEntry(
                CATEGORY_STORAGE,
                "storage.clear()",
                "void",
                s.hostApiDescStorageClear,
                s.hostApiNoteStorage,
                "storage.clear();"));
        list.add(new ApiDocEntry(
                CATEGORY_STORAGE,
                "storage.keys()",
                "string[]",
                s.hostApiDescStorageKeys,
                s.hostApiNoteStorage,
                "return storage.keys().join(\", \");"));
        list.add(new ApiDocEntry(
                CATEGORY_STORAGE,
                "storage.info()",
                "object",
                s.hostApiDescStorageInfo,
                s.hostApiNoteStorage,
                "const info = storage.info();\nreturn info.count + \" keys (\" + info.usedBytes + \"/\" + info.limitBytes + \" B)\";"));

        // Utilities (Date, Base64, Hash, UUID)
        list.add(new ApiDocEntry(
                CATEGORY_UTILS,
                "formatDate(ms?, pattern?, tz?)",
                "string",
                s.hostApiDescFormatDate,
                s.hostApiNoteFormatDate,
                "return formatDate(\"yyyy-MM-dd HH:mm\", \"Europe/London\");"));
        list.add(new ApiDocEntry(
                CATEGORY_UTILS,
                "base64Encode(text)",
                "string",
                s.hostApiDescBase64Encode,
                s.hostApiNoteEncoding,
                "return base64Encode(input || \"hello\");"));
        list.add(new ApiDocEntry(
                CATEGORY_UTILS,
                "base64Decode(encoded)",
                "string",
                s.hostApiDescBase64Decode,
                s.hostApiNoteEncoding,
                "return base64Decode(input);"));
        list.add(new ApiDocEntry(
                CATEGORY_UTILS,
                "sha256(text)",
                "string",
                s.hostApiDescSha256,
                s.hostApiNoteHash,
                "return sha256(input || \"hello\");"));
        list.add(new ApiDocEntry(
                CATEGORY_UTILS,
                "md5(text)",
                "string",
                s.hostApiDescMd5,
                s.hostApiNoteHash,
                "return md5(input || \"hello\");"));
        list.add(new ApiDocEntry(
                CATEGORY_UTILS,
                "uuid()",
                "string",
                s.hostApiDescUuid,
                "",
                "return uuid();"));

        return Collections.unmodifiableList(list);
    }

    static List<ApiDocEntry> filterCatalog(
            List<ApiDocEntry> entries,
            String category,
            String query) {
        if (entries == null || entries.isEmpty()) {
            return Collections.emptyList();
        }
        String normalizedCategory = category != null ? category : CATEGORY_ALL;
        String normalizedQuery = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        List<ApiDocEntry> filtered = new ArrayList<ApiDocEntry>();
        for (ApiDocEntry entry : entries) {
            if (!CATEGORY_ALL.equals(normalizedCategory)
                    && !normalizedCategory.equals(entry.category)) {
                continue;
            }
            if (!normalizedQuery.isEmpty() && !entry.matches(normalizedQuery)) {
                continue;
            }
            filtered.add(entry);
        }
        return filtered;
    }

    static List<FilterTab> buildCategoryTabs(List<ApiDocEntry> entries, GboardTopRowSwipeStrings strings) {
        Map<String, Integer> counts = new HashMap<>();
        for (ApiDocEntry entry : entries) {
            counts.merge(entry.category, 1, Integer::sum);
        }
        counts.put(CATEGORY_ALL, entries.size());
        return List.of(
                countedTab(CATEGORY_ALL, strings.hostApiCatAll, counts),
                countedTab(CATEGORY_IO, strings.hostApiCatIo, counts),
                countedTab(CATEGORY_RESULTS, strings.jsResults, counts),
                countedTab(CATEGORY_INTERACTION, strings.jsInteraction, counts),
                countedTab(CATEGORY_HTTP, strings.hostApiCatHttp, counts),
                countedTab(CATEGORY_CLIPBOARD, strings.hostApiCatClipboard, counts),
                countedTab(CATEGORY_CURSOR, strings.hostApiCatCursor, counts),
                countedTab(CATEGORY_STORAGE, strings.hostApiCatStorage, counts),
                countedTab(CATEGORY_RUNTIME, strings.jsEnvironment, counts),
                countedTab(CATEGORY_CONSOLE, strings.jsDebug, counts),
                countedTab(CATEGORY_UTILS, strings.jsUtilities, counts));
    }

    private static FilterTab countedTab(String id, String label, Map<String, Integer> counts) {
        return new FilterTab(id, label + " (" + counts.getOrDefault(id, 0) + ")");
    }

    View buildView(FeatureHost host, GboardTopRowSwipeStrings s) {
        var ui = new QuickJsGuideUi(host.getContext(), state);
        var entries = buildCatalog(s);
        var templates = QuickJsTemplate.all(ui.context);
        if (focus != null) {
            for (var entry : entries) {
                if (focus.equals(entry.name())) return card(host, ui, s, entry, templates);
            }
        }
        return ui.list(s.hostApiSearchHint, buildCategoryTabs(entries, s), s.hostApiNoMatches,
                s::hostApiCountLabel, (category, query) -> filterCatalog(entries, category, query),
                entry -> card(host, ui, s, entry, templates));
    }

    private LinearLayout card(FeatureHost host, QuickJsGuideUi ui, GboardTopRowSwipeStrings s,
            ApiDocEntry entry, List<QuickJsTemplate> templates) {
        var card = ui.card(entry.signature, entry.description, true);
        String usage = CATEGORY_INTERACTION.equals(entry.category) ? "await   "
                : CATEGORY_RESULTS.equals(entry.category) ? "return   " : "";
        var badge = dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.buildBadge(
                ui.context, usage + "→ " + entry.returnType,
                ui.palette.accentContainer, ui.palette.onAccentContainer, true);
        badge.setTextSize(12);
        badge.setSingleLine(false);
        var size = ui.space(8);
        size.width = LinearLayout.LayoutParams.WRAP_CONTENT;
        card.addView(badge, size);
        String name = entry.name();
        ui.disclosure(card, name, ui.text(R.string.gboard_js_usage),
                entry.snippet, entry.signature, s.hostApiCopySnippet, details -> {
            String parameters = entry.parameters();
            if (!parameters.isEmpty()) {
                ui.section(details, R.string.gboard_js_parameters);
                var text = ui.label(parameters, 13, ui.palette.primaryText);
                text.setTypeface(android.graphics.Typeface.MONOSPACE);
                text.setTextIsSelectable(true);
                details.addView(text, ui.space(4));
            }
            if (!entry.notes.isEmpty()) {
                details.addView(ui.label(entry.notes, 14, ui.palette.secondaryText), ui.space(8));
            }
            ui.code(details, entry.snippet);
            boolean first = true;
            for (var item : templates) {
                if (!item.apis.contains(name)) continue;
                if (first) ui.section(details, R.string.gboard_js_related);
                first = false;
                ui.link(details, item.title, () -> GboardPatchesSettingsContract.openFeature(
                        host, new GboardTopRowExamplesFeature(ui.context, item.id)));
            }
        });
        return card;
    }

    static final class ApiDocEntry {
        final String category;
        final String signature;
        final String returnType;
        final String description;
        final String notes;
        final String snippet;

        ApiDocEntry(String category, String signature, String returnType,
                String description, String notes, String snippet) {
            this.category = category;
            this.signature = signature;
            this.returnType = returnType;
            this.description = description != null ? description : "";
            this.notes = notes != null ? notes : "";
            this.snippet = snippet != null ? snippet : "";
        }

        String name() {
            int paren = signature.indexOf('(');
            return paren < 0 ? signature : signature.substring(0, paren);
        }

        String parameters() {
            String api = name();
            return switch (api) {
                case "requestChoice", "showResultPicker" -> (api.equals("requestChoice")
                        ? "items : Array · 1–50\nitem : string | {label, value}\nvalue : string | number | boolean"
                        : "items : string[] · 1–50")
                        + "\noptions? : {title? : string}\noptions.title.length ≤ 120";
                case "requestConfirmation" -> "message : string | {title?, message, confirmText?, cancelText?}"
                        + "\nmessage.length ≤ 65536\ntitle?.length ≤ 120"
                        + "\nconfirmText?.length ≤ 40\ncancelText?.length ≤ 40";
                case "showResult" -> "value : string | {title?, text}";
                case "httpRequest", "httpFetch" -> (api.equals("httpFetch")
                        ? "string | options\nmethod? : string = GET"
                        : "options\nmethod : string")
                        + "\nurl : string\nheaders? : object · ≤ 128"
                        + "\nparams? : Record<string, string | number | boolean>"
                        + "\nbody? : string | json? : JSON"
                        + "\ntimeoutMs? : number\nconnectTimeoutMs? : number\nreadTimeoutMs? : number"
                        + "\nresponseBodyLimitBytes? : number";
                default -> {
                    if (!signature.contains("(") || signature.endsWith("()")) yield "";
                    String args = signature.substring(signature.indexOf('(') + 1, signature.length() - 1);
                    List<String> rows = new ArrayList<>();
                    for (String arg : args.split(", ")) {
                        String type = switch (arg.replace("?", "")) {
                            case "start", "end", "relativeStart", "relativeEnd",
                                    "ms", "offset", "actionId", "n" -> "number";
                            case "...args" -> "any[]";
                            default -> "string";
                        };
                        rows.add(arg + " : " + type);
                    }
                    yield String.join("\n", rows);
                }
            };
        }

        boolean matches(String lowerQuery) {
            return signature.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || description.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || notes.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || parameters().toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || category.toLowerCase(Locale.ROOT).contains(lowerQuery);
        }
    }

}
