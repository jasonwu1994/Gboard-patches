package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

/**
 * Mobile-first interactive reference screen for Custom Top Row QuickJS Host APIs.
 * Provides live keyword search, category filter chips, signature + return-type cards,
 * parameter/error notes, and one-tap copyable usage snippets designed to scale as
 * more Host APIs are added.
 */
public final class GboardTopRowHostApiDocsFeature
        implements GboardPatchesSettingsContract.Feature {
    static final String CATEGORY_ALL = "all";
    static final String CATEGORY_IO = "io";
    static final String CATEGORY_HTTP = "http";
    static final String CATEGORY_CLIPBOARD = "clipboard";
    static final String CATEGORY_CURSOR = "cursor";
    static final String CATEGORY_STORAGE = "storage";
    static final String CATEGORY_UTILS = "utils";

    private final GboardTopRowSwipeStrings entryStrings;

    public GboardTopRowHostApiDocsFeature() {
        this(null);
    }

    public GboardTopRowHostApiDocsFeature(Context context) {
        this.entryStrings = GboardTopRowSwipeStrings.from(context);
    }

    @Override
    public String getEntryTitle() {
        return entryStrings.javaScriptGuideHttpTitle;
    }

    @Override
    public String getEntrySummary() {
        return entryStrings.javaScriptGuideHttpSummary;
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
        List<ApiDocEntry> entries = buildCatalog(strings);
        List<GboardPatchesSettingsContract.Row> rows = Collections.singletonList(
                new GboardPatchesSettingsContract.CustomViewRow(
                        viewHost -> buildInteractiveDocsView(
                                viewHost != null ? viewHost.getContext() : context,
                                strings,
                                entries)));
        return new GboardPatchesSettingsContract.Screen(
                strings.javaScriptGuideHttpTitle,
                strings.headerBadge,
                strings.javaScriptGuideHttpTitle,
                strings.hostApiDocsHeaderSummary,
                Collections.emptyList(),
                Collections.singletonList(new GboardPatchesSettingsContract.Section(
                        null,
                        null,
                        GboardPatchesSettingsContract.SectionStyle.FULL_BLEED,
                        rows)),
                GboardPatchesSettingsContract.RefreshPolicy.none(),
                GboardPatchesSettingsContract.PanelStyle.FLAT);
    }

    static List<ApiDocEntry> buildCatalog(GboardTopRowSwipeStrings strings) {
        GboardTopRowSwipeStrings s = strings != null
                ? strings : GboardTopRowSwipeStrings.from(null);
        List<ApiDocEntry> list = new ArrayList<ApiDocEntry>();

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
                "setClipboard(input.toUpperCase());\nshowToast(\"Copied \" + input.length + \" chars\");\nreturn null;"));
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
                "commitText(\"On my way!\");\nperformEditorAction();\nreturn null;"));
        list.add(new ApiDocEntry(
                CATEGORY_IO,
                "openUrl(url)",
                "boolean",
                s.hostApiDescOpenUrl,
                s.hostApiNoteOpenUrl,
                "const q = encodeURIComponent(input.trim());\nif (q) openUrl(\"https://www.google.com/search?q=\" + q);\nreturn null;"));

        // HTTP
        list.add(new ApiDocEntry(
                CATEGORY_HTTP,
                "httpGet(url)",
                "string",
                s.hostApiDescHttpGet,
                s.hostApiNoteHttpCommon,
                "const data = JSON.parse(httpGet(\"https://api.ipify.org?format=json\"));\nreturn data.ip || \"\";"));
        list.add(new ApiDocEntry(
                CATEGORY_HTTP,
                "httpPost(url, body)",
                "string",
                s.hostApiDescHttpPost,
                s.hostApiNoteHttpCommon,
                "const res = httpPost(\"https://httpbin.org/post\", JSON.stringify({ q: input }));\nreturn res;"));
        list.add(new ApiDocEntry(
                CATEGORY_HTTP,
                "httpRequest(options)",
                "string",
                s.hostApiDescHttpRequest,
                s.hostApiNoteHttpRequest,
                "const res = httpRequest({\n"
                        + "  method: \"POST\",\n"
                        + "  url: \"https://api.example.com/v1/run\",\n"
                        + "  headers: { \"Content-Type\": \"application/json\" },\n"
                        + "  body: JSON.stringify({ text: input })\n"
                        + "});\nreturn res;"));
        list.add(new ApiDocEntry(
                CATEGORY_HTTP,
                "httpFetch(options)",
                "object",
                s.hostApiDescHttpFetch,
                s.hostApiNoteHttpFetch,
                "const res = httpFetch({ method: \"GET\", url: \"https://httpbin.org/status/200\" });\n"
                        + "showToast(\"HTTP \" + res.status);\n"
                        + "return res.ok ? res.body : null;"));

        // Clipboard
        list.add(new ApiDocEntry(
                CATEGORY_CLIPBOARD,
                "getClipboard()",
                "string",
                s.hostApiDescGetClipboard,
                s.hostApiNoteClipboard,
                "const clip = getClipboard();\nreturn clip ? clip.trim() : \"\";"));
        list.add(new ApiDocEntry(
                CATEGORY_CLIPBOARD,
                "setClipboard(text)",
                "boolean",
                s.hostApiDescSetClipboard,
                s.hostApiNoteClipboard,
                "setClipboard(input.toUpperCase());\nreturn null;"));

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
                "const prev = getTextBeforeCursor(3);\nif (prev === \"btw\") {\n  deleteBeforeCursor(3);\n  return \"by the way\";\n}"));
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
                "commitText(\"()\");\nmoveCursor(-1);"));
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
                "const count = Number(storage.get(\"count\") || \"0\") + 1;\nstorage.set(\"count\", String(count));\nreturn \"#\" + count;"));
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

    private View buildInteractiveDocsView(
            Context context,
            GboardTopRowSwipeStrings strings,
            List<ApiDocEntry> allEntries) {
        dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.Palette palette =
                dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.Palette.from(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        final String[] selectedCategory = { CATEGORY_ALL };
        final String[] currentQuery = { "" };
        final Runnable[] renderHolder = new Runnable[1];

        // 1. Search bar pill
        LinearLayout searchBox = dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi
                .buildSearchBar(context, strings.hostApiSearchHint, "", palette, query -> {
                    currentQuery[0] = query;
                    if (renderHolder[0] != null) {
                        renderHolder[0].run();
                    }
                });
        root.addView(searchBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 2. Category filter chips
        HorizontalScrollView chipsScroll =
                dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi
                        .createChipScrollView(context);
        LinearLayout chipsRow = new LinearLayout(context);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        chipsRow.setGravity(Gravity.CENTER_VERTICAL);
        chipsScroll.addView(chipsRow, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams chipsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsParams.topMargin = dp(context, 12);
        root.addView(chipsScroll, chipsParams);

        // 3. Results count caption
        TextView countLabel =
                dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi
                        .buildCountCaption(context, palette);
        LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countParams.topMargin = dp(context, 10);
        countParams.bottomMargin = dp(context, 6);
        countParams.setMarginStart(dp(context, 4));
        root.addView(countLabel, countParams);

        // 4. Cards container
        LinearLayout cardsContainer = new LinearLayout(context);
        cardsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(cardsContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        List<dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.FilterTab> categories =
                Arrays.asList(
                        new dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.FilterTab(
                                CATEGORY_ALL, strings.hostApiCatAll),
                        new dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.FilterTab(
                                CATEGORY_IO, strings.hostApiCatIo),
                        new dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.FilterTab(
                                CATEGORY_HTTP, strings.hostApiCatHttp),
                        new dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.FilterTab(
                                CATEGORY_CLIPBOARD, strings.hostApiCatClipboard),
                        new dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.FilterTab(
                                CATEGORY_CURSOR, strings.hostApiCatCursor),
                        new dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.FilterTab(
                                CATEGORY_STORAGE, strings.hostApiCatStorage),
                        new dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.FilterTab(
                                CATEGORY_UTILS, strings.examplesCatUtils));

        renderHolder[0] = () -> {
            dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.populateFilterChips(
                    context,
                    chipsScroll,
                    chipsRow,
                    categories,
                    selectedCategory[0],
                    palette,
                    tabId -> {
                        selectedCategory[0] = tabId;
                        renderHolder[0].run();
                    });
            List<ApiDocEntry> visible = filterCatalog(
                    allEntries, selectedCategory[0], currentQuery[0]);
            countLabel.setText(strings.hostApiCountLabel(visible.size()));
            renderApiCards(context, cardsContainer, visible, strings, palette);
        };

        renderHolder[0].run();
        return root;
    }

    private static void renderApiCards(
            Context context,
            LinearLayout container,
            List<ApiDocEntry> entries,
            GboardTopRowSwipeStrings strings,
            dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.Palette palette) {
        container.removeAllViews();
        if (entries.isEmpty()) {
            container.addView(
                    dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi
                            .buildEmptyState(context, strings.hostApiNoMatches, palette),
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }
        for (int index = 0; index < entries.size(); index++) {
            ApiDocEntry entry = entries.get(index);
            LinearLayout card = buildApiCard(context, entry, strings, palette);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (index > 0) {
                params.topMargin = dp(context, 10);
            }
            container.addView(card, params);
        }
    }

    private static LinearLayout buildApiCard(
            Context context,
            ApiDocEntry entry,
            GboardTopRowSwipeStrings strings,
            dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.Palette palette) {
        LinearLayout card =
                dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi
                        .buildCard(context, palette);

        // Header: Signature + Return type badge
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView signatureView = new TextView(context);
        signatureView.setText(entry.signature);
        signatureView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        signatureView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        signatureView.setTextColor(palette.accent);
        signatureView.setTextIsSelectable(true);
        headerRow.addView(signatureView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView returnBadge =
                dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.buildBadge(
                        context,
                        "\u2192 " + entry.returnType,
                        palette.accentContainer,
                        palette.onAccentContainer,
                        true);
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeParams.setMarginStart(dp(context, 8));
        headerRow.addView(returnBadge, badgeParams);
        card.addView(headerRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Description
        TextView descView = new TextView(context);
        descView.setText(entry.description);
        descView.setTextColor(palette.primaryText);
        descView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        descView.setLineSpacing(0f, 1.18f);
        LinearLayout.LayoutParams descParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descParams.topMargin = dp(context, 8);
        card.addView(descView, descParams);

        if (!TextUtils.isEmpty(entry.notes)) {
            TextView notesView = new TextView(context);
            notesView.setText(entry.notes);
            notesView.setTextColor(palette.secondaryText);
            notesView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            notesView.setLineSpacing(0f, 1.15f);
            LinearLayout.LayoutParams notesParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            notesParams.topMargin = dp(context, 4);
            card.addView(notesView, notesParams);
        }

        // Code block
        HorizontalScrollView codeScroll =
                dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi
                        .buildCodeBlock(context, entry.snippet, palette, null);
        LinearLayout.LayoutParams codeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        codeParams.topMargin = dp(context, 10);
        card.addView(codeScroll, codeParams);

        // Action row: Copy snippet pill
        LinearLayout footerRow = new LinearLayout(context);
        footerRow.setOrientation(LinearLayout.HORIZONTAL);
        footerRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        TextView copyPill =
                dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi
                        .buildActionPill(context, strings.hostApiCopySnippet, true, palette);
        copyPill.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowHostApiDocsFeature setOnClickListener", view -> {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.copyToClipboard(
                    context,
                    entry.signature,
                    entry.snippet,
                    String.format(strings.javaScriptGuideExamplesCopiedFormat, entry.signature),
                    strings.javaScriptGuideExamplesClipboardUnavailable);
        }));
        footerRow.addView(copyPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(context, 10);
        card.addView(footerRow, footerParams);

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

        boolean matches(String lowerQuery) {
            return signature.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || description.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || notes.toLowerCase(Locale.ROOT).contains(lowerQuery)
                    || category.toLowerCase(Locale.ROOT).contains(lowerQuery);
        }
    }

    private static int dp(Context context, int value) {
        return dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi.dp(context, value);
    }
}
