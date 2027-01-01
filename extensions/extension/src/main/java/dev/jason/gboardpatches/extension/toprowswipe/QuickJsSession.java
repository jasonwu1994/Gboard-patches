package dev.jason.gboardpatches.extension.toprowswipe;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** One execution. Neither test diagnostics nor pending results are persisted. */
public final class QuickJsSession {
    interface Editor {
        String selectionJson();
        boolean editRange(String template, int start, int end);
        boolean replaceUnchanged(String text);
    }

    public static final String EMPTY_INFO =
            "{\"source\":\"empty\",\"hasSelection\":false,\"length\":0,\"isTest\":false}";
    private final Editor editor;
    private final String inputInfo;
    private final String input;
    private final StringBuilder console;
    private static final int HTTP_DETAIL_LIMIT = 24;
    private final StringBuilder httpLog;
    private int httpCount;
    private String pendingHttp;
    private int pendingTimeout;
    private long pendingStartNs;
    private java.util.function.IntSupplier pendingBytes;
    private volatile Panel panel;

    QuickJsSession(Editor editor, String source, String input, boolean test) {
        this.editor = editor;
        this.input = input;
        console = test ? new StringBuilder() : null;
        httpLog = test ? new StringBuilder() : null;
        inputInfo = "{\"source\":\"" + source + "\",\"hasSelection\":"
                + "selection".equals(source) + ",\"length\":" + input.length() + ",\"isTest\":" + test + "}";
    }

    public String inputInfo() { return inputInfo; }
    public String selectionJson() { return editor.selectionJson(); }
    public boolean replaceUnchanged(String text) { return editor.replaceUnchanged(text); }

    public boolean editRange(String json) throws JSONException {
        JSONArray args = new JSONArray(json);
        String template = args.isNull(0) ? null : args.getString(0);
        int start = args.getInt(1);
        int end = args.getInt(2);
        return start >= 0 && end >= start && (template == null || validRange(template, start, end))
                && editor.editRange(template, start, end);
    }

    static boolean validRange(CharSequence text, int start, int end) {
        return start >= 0 && end >= start && end <= text.length()
                && boundary(text, start) && boundary(text, end);
    }

    private static boolean boundary(CharSequence text, int index) {
        return index == 0 || index == text.length()
                || !Character.isSurrogatePair(text.charAt(index - 1), text.charAt(index));
    }

    static String selectionJson(CharSequence text, int start, int end) {
        if (!validRange(text, start, end)) return "null";
        return "{\"start\":" + start + ",\"end\":" + end + ",\"collapsed\":" + (start == end)
                + ",\"text\":\"" + GboardTopRowSwipeStorage.escapeJson(
                        text.subSequence(start, end).toString()) + "\"}";
    }

    public synchronized boolean trace(String line) {
        if (console == null || console.length() >= 16384) return false;
        if (console.length() > 0) console.append('\n');
        int available = 16384 - console.length();
        int end = Math.min(line.length(), available);
        if (end > 0 && Character.isHighSurrogate(line.charAt(end - 1))) end--;
        console.append(line, 0, end);
        return true;
    }

    // Only validated methods and fixed status/error codes. No URL, headers or body.
    public synchronized void beginHttp(String method, int timeoutMs, java.util.function.IntSupplier bytes) {
        httpCount++;
        if (httpLog == null || httpCount > HTTP_DETAIL_LIMIT) return;
        pendingHttp = "#" + httpCount + "  " + method;
        pendingTimeout = timeoutMs;
        pendingStartNs = System.nanoTime();
        pendingBytes = bytes;
    }

    public synchronized void finishHttp(String outcome, long durationMs) {
        if (pendingHttp == null) return;
        if (httpLog.length() != 0) httpLog.append("\n\n");
        httpLog.append(pendingHttp).append("  ·  ").append(outcome).append('\n')
                .append(durationMs).append(" / ").append(pendingTimeout).append(" ms  ·  ")
                .append(pendingBytes.getAsInt()).append(" B");
        pendingHttp = null;
        pendingBytes = null;
    }

    synchronized String httpDetails() {
        if (httpLog == null) return "";
        // A cancelled run may report before the network worker finishes disconnecting.
        if (pendingHttp != null) {
            finishHttp("HTTP_CANCELLED", (System.nanoTime() - pendingStartNs) / 1_000_000L);
        }
        return httpLog + (httpCount > HTTP_DETAIL_LIMIT ? "\n… +" + (httpCount - HTTP_DETAIL_LIMIT) : "");
    }

    synchronized int httpCount() { return httpCount; }
    synchronized String console() { return console == null ? "" : console.toString(); }
    Panel panel() { return panel; }

    public boolean queuePanel(String json) throws JSONException {
        if (panel != null) return false;
        Panel next = Panel.parse(json, false);
        if (next == null) return false;
        if (next.preview() && !input.equals(next.original())) {
            throw new IllegalArgumentException("previewChanges requires the original input");
        }
        panel = next;
        return true;
    }

    static final class Panel {
        private final String kind;
        private final String title;
        private final String original;
        private final List<String> items;
        private final String confirmText;
        private final String cancelText;

        Panel(String kind, String title, String original, List<String> items,
            String confirmText, String cancelText) {
            this.kind = kind;
            this.title = title;
            this.original = original;
            this.items = List.copyOf(items);
            this.confirmText = confirmText;
            this.cancelText = cancelText;
        }

        String kind() { return kind; }
        String title() { return title; }
        String original() { return original; }
        List<String> items() { return items; }
        String confirmText() { return confirmText; }
        String cancelText() { return cancelText; }

        Panel(String kind, String title, String original, List<String> items) {
            this(kind, title, original, items, "", "");
        }

        boolean preview() { return kind.equals("preview"); }
        boolean picker() { return kind.equals("picker"); }
        boolean choice() { return kind.equals("choice"); }
        boolean confirmation() { return kind.equals("confirmation"); }

        static Panel parse(String json, boolean interactive) throws JSONException {
            if (json == null || json.length() > 400000) return null;
            JSONObject object = new JSONObject(json);
            String kind = object.getString("kind");
            if (interactive ? !List.of("choice", "confirmation").contains(kind)
                    : !List.of("preview", "picker", "result").contains(kind)) return null;
            String title = object.getString("title");
            String original = interactive ? "" : object.getString("original");
            String confirm = object.optString("confirmText", "");
            String cancel = object.optString("cancelText", "");
            JSONArray items = object.getJSONArray("items");
            boolean list = kind.equals("picker") || kind.equals("choice");
            if (title.length() > 120 || items.length() == 0 || items.length() > 50
                    || confirm.length() > 40 || cancel.length() > 40
                    || (!list && items.length() != 1)) return null;
            List<String> choices = new ArrayList<>();
            int length = original.length();
            for (int i = 0; i < items.length(); i++) {
                if (!(items.get(i) instanceof String text)) return null;
                length += text.length();
                if (length > 65536 || ((interactive || list) && text.isBlank())) return null;
                choices.add(text);
            }
            return new Panel(kind, title, original, choices, confirm, cancel);
        }
    }
}
