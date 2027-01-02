package dev.jason.gboardpatches.extension.quickjs;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;

import javax.net.SocketFactory;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeStorage;
import dev.jason.gboardpatches.extension.toprowswipe.QuickJsSession;

public final class QuickJsNgBridge {
    private static final int DEFAULT_HTTP_RESPONSE_LIMIT_BYTES =
            GboardTopRowSwipeSettings.DEFAULT_RESPONSE_BODY_LIMIT_BYTES;
    private static final int DEFAULT_MEMORY_LIMIT_BYTES =
            GboardTopRowSwipeSettings.DEFAULT_MEMORY_LIMIT_BYTES;
    private static final int DEFAULT_MAX_STACK_BYTES =
            GboardTopRowSwipeSettings.DEFAULT_MAX_STACK_BYTES;
    private static final int MAX_REQUEST_HEADERS = 128;
    private static final String DEFAULT_ACCEPT_HEADER = "*/*";
    private static final String DEFAULT_USER_AGENT = "GboardPatches-QuickJS/1";
    private static final String DEFAULT_TEXT_BODY_CONTENT_TYPE = "text/plain; charset=utf-8";
    private static final ThreadLocal<HostEnvironment> CURRENT_HOST =
            new ThreadLocal<HostEnvironment>();

    public interface HostEnvironment {
        default QuickJsSession session() { return null; }
        String getClipboard();
        boolean setClipboard(String text);
        String getTextBeforeCursor(int maxChars);
        String getTextAfterCursor(int maxChars);
        boolean deleteBeforeCursor(int count);
        boolean deleteAfterCursor(int count);
        boolean moveCursor(int offset);
        boolean commitText(String text);
        String storageGet(String key);
        void storageSet(String key, String value);
        boolean storageRemove(String key);
        void storageClear();
        String[] storageKeys();
        int[] storageInfo();

        default boolean showToast(String message) {
            throw new IllegalStateException("showToast host unavailable");
        }

        default String getEditorInfoJson() {
            throw new IllegalStateException("getEditorInfo host unavailable");
        }

        default String getAllText() {
            throw new IllegalStateException("getAllText host unavailable");
        }

        default boolean replaceAllText(String text) {
            throw new IllegalStateException("replaceAllText host unavailable");
        }

        default boolean performEditorAction(int actionId) {
            throw new IllegalStateException("performEditorAction host unavailable");
        }

        default boolean selectAll() {
            throw new IllegalStateException("selectAll host unavailable");
        }

        default boolean openUrl(String url) {
            throw new IllegalStateException("openUrl host unavailable");
        }
    }

    private QuickJsNgBridge() {
    }

    public static NativeEvalResult nativeEvaluate(String script, long timeoutMs) {
        return nativeEvaluate(script, timeoutMs,
                DEFAULT_MEMORY_LIMIT_BYTES,
                DEFAULT_MAX_STACK_BYTES,
                DEFAULT_HTTP_RESPONSE_LIMIT_BYTES,
                null);
    }

    public static NativeEvalResult nativeEvaluate(String script, long timeoutMs,
            long memoryLimitBytes, long maxStackBytes, int responseBodyLimitBytes) {
        return nativeEvaluate(script, timeoutMs, memoryLimitBytes, maxStackBytes,
                responseBodyLimitBytes, null);
    }

    public static NativeEvalResult nativeEvaluate(String script, long timeoutMs,
            long memoryLimitBytes, long maxStackBytes, int responseBodyLimitBytes,
            HostEnvironment hostEnvironment) {
        try (Execution execution = new Execution()) {
            NativeEvalResult result = execution.step(script, timeoutMs, memoryLimitBytes,
                    maxStackBytes, responseBodyLimitBytes, hostEnvironment, -1);
            if (execution.waiting()) {
                throw new IllegalStateException("Interactive host unavailable");
            }
            return result;
        }
    }

    /** Owns a suspended native context. Only one worker can enter it at a time. */
    public static final class Execution implements AutoCloseable {
        private final long[] suspended = new long[1];
        private boolean started;
        private boolean closed;

        public synchronized NativeEvalResult step(String script, long timeoutMs, long memoryLimitBytes,
                long maxStackBytes, int responseBodyLimitBytes, HostEnvironment host, int answer) {
            if (closed || (started && !waiting())) throw new IllegalStateException("Execution ended");
            started = true;
            QuickJsNgLibraryLoader.load();
            HostEnvironment previous = CURRENT_HOST.get();
            CURRENT_HOST.set(host);
            try {
                return nativeEvaluateLoaded(script, timeoutMs, memoryLimitBytes, maxStackBytes,
                        responseBodyLimitBytes, suspended, answer);
            } finally {
                if (previous == null) CURRENT_HOST.remove();
                else CURRENT_HOST.set(previous);
            }
        }

        public synchronized boolean waiting() { return suspended[0] != 0; }

        @Override public synchronized void close() {
            closed = true;
            if (waiting()) {
                nativeDispose(suspended[0]);
                suspended[0] = 0;
            }
        }
    }

    // Called by the native interrupt handler. Keep the flag set for the worker's cleanup.
    private static boolean isExecutionInterrupted() {
        return Thread.currentThread().isInterrupted();
    }

    /** Compiles source in an isolated context without a host or evaluation. */
    public static NativeEvalResult checkSyntax(String script, long timeoutMs, long memoryLimitBytes,
            long maxStackBytes) {
        QuickJsNgLibraryLoader.load();
        return nativeCheckSyntaxLoaded(script, timeoutMs, memoryLimitBytes, maxStackBytes);
    }

    private static native NativeEvalResult nativeCheckSyntaxLoaded(String script, long timeoutMs,
            long memoryLimitBytes, long maxStackBytes);

    private static native NativeEvalResult nativeEvaluateLoaded(String script, long timeoutMs,
            long memoryLimitBytes, long maxStackBytes, int responseBodyLimitBytes,
            long[] suspended, int answer);
    private static native void nativeDispose(long handle);

    private static QuickJsSession session() {
        HostEnvironment env = CURRENT_HOST.get();
        return env == null ? null : env.session();
    }

    public static String inputInfoJsonForScript() {
        QuickJsSession current = session();
        return current == null ? QuickJsSession.EMPTY_INFO : current.inputInfo();
    }

    public static String selectionJsonForScript() {
        QuickJsSession current = session();
        return current == null ? "null" : current.selectionJson();
    }

    public static boolean editRangeForScript(String json) throws org.json.JSONException {
        QuickJsSession current = session();
        return current != null && current.editRange(json);
    }

    public static boolean replaceUnchangedForScript(String text) {
        QuickJsSession current = session();
        return current != null && current.replaceUnchanged(text);
    }

    public static boolean panelForScript(String json) throws org.json.JSONException {
        QuickJsSession current = session();
        return current != null && current.queuePanel(json);
    }

    public static boolean traceForScript(String line) {
        QuickJsSession current = session();
        return current != null && current.trace(line);
    }

    public static String getClipboardForScript() {
        HostEnvironment env = requireHost("getClipboard");
        String value = env.getClipboard();
        return value != null ? value : "";
    }

    public static boolean setClipboardForScript(String text) {
        HostEnvironment env = requireHost("setClipboard");
        return env.setClipboard(text != null ? text : "");
    }

    public static String getTextBeforeCursorForScript(int maxChars) {
        HostEnvironment env = requireHost("getTextBeforeCursor");
        String value = env.getTextBeforeCursor(clampEditorCount(maxChars, 1000));
        return value != null ? value : "";
    }

    public static String getTextAfterCursorForScript(int maxChars) {
        HostEnvironment env = requireHost("getTextAfterCursor");
        String value = env.getTextAfterCursor(clampEditorCount(maxChars, 1000));
        return value != null ? value : "";
    }

    public static boolean deleteBeforeCursorForScript(int count) {
        HostEnvironment env = requireHost("deleteBeforeCursor");
        return env.deleteBeforeCursor(clampEditorCount(count, 0));
    }

    public static boolean deleteAfterCursorForScript(int count) {
        HostEnvironment env = requireHost("deleteAfterCursor");
        return env.deleteAfterCursor(clampEditorCount(count, 0));
    }

    public static boolean moveCursorForScript(int offset) {
        HostEnvironment env = requireHost("moveCursor");
        int clamped = Math.max(-16384, Math.min(16384, offset));
        return env.moveCursor(clamped);
    }

    public static boolean commitTextForScript(String text) {
        HostEnvironment env = requireHost("commitText");
        return env.commitText(text != null ? text : "");
    }

    public static String storageGetForScript(String key) {
        HostEnvironment env = requireHost("storage.get");
        return env.storageGet(key);
    }

    public static void storageSetForScript(String key, String value) {
        HostEnvironment env = requireHost("storage.set");
        env.storageSet(key, value != null ? value : "");
    }

    public static boolean storageRemoveForScript(String key) {
        HostEnvironment env = requireHost("storage.remove");
        return env.storageRemove(key);
    }

    public static void storageClearForScript() {
        HostEnvironment env = requireHost("storage.clear");
        env.storageClear();
    }

    public static String[] storageKeysForScript() {
        HostEnvironment env = requireHost("storage.keys");
        String[] keys = env.storageKeys();
        return keys != null ? keys : new String[0];
    }

    public static int[] storageInfoForScript() {
        HostEnvironment env = requireHost("storage.info");
        int[] info = env.storageInfo();
        return info != null && info.length >= 3 ? info : new int[] {0, 0, 0};
    }

    public static boolean showToastForScript(String message) {
        HostEnvironment env = requireHost("showToast");
        return env.showToast(message != null ? message : "");
    }

    public static String getEditorInfoJsonForScript() {
        HostEnvironment env = requireHost("getEditorInfo");
        String json = env.getEditorInfoJson();
        return json != null && !json.isEmpty() ? json : "{}";
    }

    public static String getAllTextForScript() {
        HostEnvironment env = requireHost("getAllText");
        String text = env.getAllText();
        return text != null ? text : "";
    }

    public static boolean replaceAllTextForScript(String text) {
        HostEnvironment env = requireHost("replaceAllText");
        return env.replaceAllText(text != null ? text : "");
    }

    public static boolean performEditorActionForScript(int actionId) {
        HostEnvironment env = requireHost("performEditorAction");
        return env.performEditorAction(actionId);
    }

    public static boolean selectAllForScript() {
        HostEnvironment env = requireHost("selectAll");
        return env.selectAll();
    }

    public static boolean openUrlForScript(String url) {
        validateExternalUrl(url);
        HostEnvironment env = requireHost("openUrl");
        return env.openUrl(url.trim());
    }

    public static String formatDateForScript(
            boolean hasTimestamp,
            long timestampMs,
            String pattern,
            String timeZoneId) {
        long epochMs = hasTimestamp ? timestampMs : System.currentTimeMillis();
        String effectivePattern = (pattern != null && !pattern.isEmpty())
                ? pattern : "yyyy-MM-dd HH:mm:ss";
        SimpleDateFormat formatter = new SimpleDateFormat(effectivePattern, Locale.US);
        TimeZone tz = (timeZoneId != null && !timeZoneId.trim().isEmpty())
                ? TimeZone.getTimeZone(timeZoneId.trim())
                : TimeZone.getDefault();
        formatter.setTimeZone(tz);
        return formatter.format(new Date(epochMs));
    }

    public static String base64EncodeForScript(String text) {
        byte[] bytes = (text != null ? text : "").getBytes(StandardCharsets.UTF_8);
        return Base64.getEncoder().encodeToString(bytes);
    }

    public static String base64DecodeForScript(String encoded) {
        String trimmed = encoded != null ? encoded.trim() : "";
        if (trimmed.isEmpty()) {
            return "";
        }
        try {
            return new String(Base64.getDecoder().decode(trimmed), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException standardFailure) {
            return new String(Base64.getUrlDecoder().decode(trimmed), StandardCharsets.UTF_8);
        }
    }

    public static String sha256ForScript(String text) {
        return hashHex("SHA-256", text);
    }

    public static String md5ForScript(String text) {
        return hashHex("MD5", text);
    }

    public static String uuidForScript() {
        return UUID.randomUUID().toString();
    }

    /** Only expected request failures cross JNI as data. Abort and VM errors stay fatal. */
    public static String httpExchangeForScript(String method, String url, String body, String[] fields,
            long timeoutMs, int connectTimeoutMs, int readTimeoutMs, int responseBodyLimitBytes)
            throws IOException {
        if (fields == null || fields.length % 2 != 0 || fields.length > 2 * MAX_REQUEST_HEADERS)
            throw new IllegalArgumentException("Invalid HTTP header pairs");
        QuickJsHttpCall call = new QuickJsHttpCall(timeoutMillis(timeoutMs), connectTimeoutMs,
                readTimeoutMs, responseBodyLimitBytes);
        LinkedHashMap<String, String> headers = new LinkedHashMap<>();
        for (int i = 0; i < fields.length; i += 2) headers.put(fields[i], fields[i + 1]);
        try {
            return serializeHttpFetchJson(perform(method, url, headers, body, call));
        } catch (InvalidRequest invalid) {
            return QuickJsHttpCall.Failure.HTTP_INVALID_REQUEST.json(call.elapsedMs());
        } catch (IOException failure) {
            if (Thread.currentThread().isInterrupted()) throw failure;
            return QuickJsHttpCall.Failure.classify(failure).json(call.elapsedMs());
        }
    }

    public static String httpFetchJsonForScript(String method, String url, String[] headerNames,
            String[] headerValues, String body, long timeoutMs, int responseBodyLimitBytes) throws IOException {
        return serializeHttpFetchJson(perform(method, url, headersFromArrays(headerNames, headerValues), body,
                new QuickJsHttpCall(timeoutMillis(timeoutMs), 0, 0, sanitizeResponseBodyLimitBytes(responseBodyLimitBytes))));
    }

    public static void validateExternalUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException("URL must not be empty");
        }
        String trimmed = url.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            throw new IllegalArgumentException("Only http:// and https:// URLs are allowed");
        }
        try {
            URL parsed = new URL(trimmed);
            if (parsed.getHost() == null || parsed.getHost().isEmpty()) {
                throw new IllegalArgumentException("URL must include a host");
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid URL: " + e.getMessage(), e);
        }
    }

    public static String serializeEditorInfoJson(
            String packageName,
            int inputType,
            int imeOptions,
            boolean isPassword,
            boolean isMultiLine,
            String hintText) {
        return "{\"packageName\":\"" + GboardTopRowSwipeStorage.escapeJson(packageName)
                + "\",\"inputType\":" + inputType
                + ",\"imeOptions\":" + imeOptions
                + ",\"isPassword\":" + isPassword
                + ",\"isMultiLine\":" + isMultiLine
                + ",\"hintText\":\"" + GboardTopRowSwipeStorage.escapeJson(hintText)
                + "\"}";
    }

    private static final char[] HEX_DIGITS = "0123456789abcdef".toCharArray();
    private static final int MAX_RAW_HTTP_LINE_BYTES = 16 * 1024;
    private static final int MAX_RAW_HTTP_HEADER_COUNT = 128;
    private static final int MAX_RAW_HTTP_HEADER_BYTES = 64 * 1024;

    private static String hashHex(String algorithm, String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            byte[] bytes = digest.digest(
                    (text != null ? text : "").getBytes(StandardCharsets.UTF_8));
            char[] out = new char[bytes.length * 2];
            for (int i = 0; i < bytes.length; i++) {
                int v = bytes[i] & 0xFF;
                out[i * 2] = HEX_DIGITS[v >>> 4];
                out[i * 2 + 1] = HEX_DIGITS[v & 0x0F];
            }
            return new String(out);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(algorithm + " unavailable", e);
        }
    }

    private static void appendEscapedJson(StringBuilder builder, String value) {
        if (value == null || value.isEmpty()) {
            return;
        }
        for (int index = 0; index < value.length(); index++) {
            char ch = value.charAt(index);
            switch (ch) {
                case '"' -> builder.append("\\\"");
                case '\\' -> builder.append("\\\\");
                case '\b' -> builder.append("\\b");
                case '\f' -> builder.append("\\f");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> {
                    if (ch < 0x20 || ch == '\u2028' || ch == '\u2029') {
                        builder.append(String.format(Locale.US, "\\u%04x", (int) ch));
                    } else {
                        builder.append(ch);
                    }
                }
            }
        }
    }

    private static String serializeHttpFetchJson(HttpResponseData data) {
        // Reserve only an initial buffer. The configured quota can be as large as an int.
        int bodyLength = data.body == null ? 0 : data.body.length();
        StringBuilder builder = new StringBuilder(Math.min(bodyLength, 64 * 1024) + 256);
        builder.append("{\"status\":").append(data.statusCode);
        builder.append(",\"ok\":").append(data.statusCode >= 200 && data.statusCode < 300);
        builder.append(",\"headers\":{");
        boolean first = true;
        if (data.headers != null) {
            for (Map.Entry<String, String> entry : data.headers.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isEmpty()) {
                    continue;
                }
                if (!first) {
                    builder.append(',');
                }
                first = false;
                builder.append('"');
                appendEscapedJson(builder, entry.getKey());
                builder.append("\":\"");
                appendEscapedJson(builder, entry.getValue());
                builder.append('"');
            }
        }
        builder.append("},\"durationMs\":").append(data.durationMs);
        builder.append(",\"retryAfterMs\":").append(QuickJsHttpCall.retryAfterMs(
                data.headers.get("retry-after"), System.currentTimeMillis()));
        builder.append(",\"body\":\"");
        appendEscapedJson(builder, data.body);
        builder.append("\"}");
        return builder.toString();
    }

    private static final class HttpResponseData {
        final int statusCode;
        long durationMs;
        final LinkedHashMap<String, String> headers;
        final String body;

        HttpResponseData(int statusCode, LinkedHashMap<String, String> headers, String body) {
            this.statusCode = statusCode;
            this.headers = headers != null ? headers : new LinkedHashMap<String, String>();
            this.body = body != null ? body : "";
        }
    }

    private static HostEnvironment requireHost(String apiName) {
        HostEnvironment env = CURRENT_HOST.get();
        if (env == null) {
            throw new IllegalStateException(apiName + " host unavailable");
        }
        return env;
    }

    private static int clampEditorCount(int value, int defaultIfNegative) {
        if (value < 0) {
            return defaultIfNegative;
        }
        return Math.min(value, 16384);
    }

    public static String httpGetForScript(String url, long timeoutMs) throws IOException {
        return httpGetForScript(url, timeoutMs, DEFAULT_HTTP_RESPONSE_LIMIT_BYTES);
    }

    public static String httpGetForScript(String url, long timeoutMs,
            int responseBodyLimitBytes)
            throws IOException {
        return httpRequestForScript("GET", url, (Map<String, String>) null, null, timeoutMs,
                responseBodyLimitBytes);
    }

    public static String httpPostForScript(String url, String body, long timeoutMs)
            throws IOException {
        return httpPostForScript(url, body, timeoutMs, DEFAULT_HTTP_RESPONSE_LIMIT_BYTES);
    }

    public static String httpPostForScript(String url, String body, long timeoutMs,
            int responseBodyLimitBytes) throws IOException {
        return httpRequestForScript("POST",
                url,
                null,
                body != null ? body : "",
                timeoutMs,
                responseBodyLimitBytes);
    }

    public static String httpRequestForScript(String method,
            String url,
            Map<String, String> headers,
            String body,
            long timeoutMs) throws IOException {
        return httpRequestForScript(method, url, headers, body, timeoutMs,
                DEFAULT_HTTP_RESPONSE_LIMIT_BYTES);
    }

    public static String httpRequestForScript(String method,
            String url,
            Map<String, String> headers,
            String body,
            long timeoutMs,
            int responseBodyLimitBytes) throws IOException {
        return requestBody(method, url, headers, body, timeoutMs,
                sanitizeResponseBodyLimitBytes(responseBodyLimitBytes));
    }

    public static String httpRequestForScript(String method,
            String url,
            String[] headerNames,
            String[] headerValues,
            String body,
            long timeoutMs) throws IOException {
        return httpRequestForScript(method, url, headerNames, headerValues, body, timeoutMs,
                DEFAULT_HTTP_RESPONSE_LIMIT_BYTES);
    }

    public static String httpRequestForScript(String method,
            String url,
            String[] headerNames,
            String[] headerValues,
            String body,
            long timeoutMs,
            int responseBodyLimitBytes) throws IOException {
        return requestBody(method, url,
                headersFromArrays(headerNames, headerValues),
                body,
                timeoutMs,
                sanitizeResponseBodyLimitBytes(responseBodyLimitBytes));
    }

    private static String requestBody(String method,
            String url,
            Map<String, String> headers,
            String body,
            long timeoutMs,
            int responseBodyLimitBytes) throws IOException {
        HttpResponseData data = perform(method, url, headers, body,
                new QuickJsHttpCall(timeoutMillis(timeoutMs), 0, 0, responseBodyLimitBytes));
        if (data.statusCode < 200 || data.statusCode >= 300) {
            throw new IOException("HTTP " + data.statusCode + ": " + data.body);
        }
        return data.body;
    }

    private static final class InvalidRequest extends IOException {
        InvalidRequest(IOException cause) { super(cause.getMessage(), cause); }
    }

    private static HttpResponseData perform(String method, String url, Map<String, String> headers,
            String body, QuickJsHttpCall call) throws IOException {
        String verb;
        URL target;
        LinkedHashMap<String, String> validated;
        try {
            verb = normalizedMethod(method);
            target = validatedHttpUrl(url);
            validated = normalizedHeaders(headers);
            boolean implicitType = body != null && !containsHeader(validated, "Content-Type");
            if (validated != null && validated.size() + (implicitType ? 1 : 0) > MAX_REQUEST_HEADERS) {
                throw new IOException("Too many HTTP request headers");
            }
            if (body != null && "GET".equals(verb)) {
                throw new IOException("HTTP GET request must not include a body");
            }
        } catch (IOException invalid) {
            throw new InvalidRequest(invalid);
        }
        // Only the script thread owns the session. Network workers never access it.
        QuickJsSession current = session();
        if (current != null) current.beginHttp(verb, call.timeoutMs, call::bytesRead);
        String outcome = "HTTP_CANCELLED";
        try {
            HttpResponseData data = QuickJsHttpDeadline.execute(call, deadline ->
                    executeHttpForScript(verb, target, validated, body, call, deadline));
            data.durationMs = call.elapsedMs();
            outcome = Integer.toString(data.statusCode);
            return data;
        } catch (IOException failure) {
            if (!Thread.currentThread().isInterrupted()) {
                outcome = QuickJsHttpCall.Failure.classify(failure).name();
            }
            throw failure;
        } finally {
            if (current != null) current.finishHttp(outcome, call.elapsedMs());
        }
    }

    private static HttpResponseData executeHttpForScript(String normalizedMethod, URL parsedUrl,
            LinkedHashMap<String, String> headers, String body, QuickJsHttpCall call,
            QuickJsHttpDeadline deadline) throws IOException {
        if ("PATCH".equals(normalizedMethod)) {
            return rawHttpRequestForScript(normalizedMethod, parsedUrl, headers, body, call, deadline);
        }
        HttpURLConnection connection = (HttpURLConnection) parsedUrl.openConnection();
        try {
            deadline.onCancel(connection::disconnect);
            connection.setConnectTimeout(call.connectTimeoutMs);
            connection.setReadTimeout(call.readTimeoutMs);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestMethod(normalizedMethod);
            connection.setRequestProperty("Accept", DEFAULT_ACCEPT_HEADER);
            connection.setRequestProperty("User-Agent", DEFAULT_USER_AGENT);

            boolean hasBody = body != null;
            if (hasBody && !containsHeader(headers, "Content-Type")) {
                connection.setRequestProperty("Content-Type", DEFAULT_TEXT_BODY_CONTENT_TYPE);
            }
            applyHeaders(connection, headers);

            if (hasBody) {
                byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(bodyBytes.length);
                try (OutputStream outputStream = connection.getOutputStream()) {
                    outputStream.write(bodyBytes);
                }
            }

            int statusCode = connection.getResponseCode();
            if (statusCode < 100 || statusCode > 599) throw new IOException("Invalid HTTP status");
            String response = readResponseBody(connection, statusCode, call);
            LinkedHashMap<String, String> responseHeaders = extractResponseHeaders(connection);
            return new HttpResponseData(statusCode, responseHeaders, response);
        } finally {
            connection.disconnect();
        }
    }

    private static LinkedHashMap<String, String> extractResponseHeaders(
            HttpURLConnection connection) {
        LinkedHashMap<String, String> out = new LinkedHashMap<String, String>();
        Map<String, List<String>> raw = connection.getHeaderFields();
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (Map.Entry<String, List<String>> entry : raw.entrySet()) {
            String key = entry.getKey();
            if (key == null || key.trim().isEmpty()) {
                continue;
            }
            List<String> values = entry.getValue();
            if (values == null || values.isEmpty()) {
                out.put(key.trim().toLowerCase(Locale.ROOT), "");
            } else if (values.size() == 1) {
                out.put(key.trim().toLowerCase(Locale.ROOT),
                        values.get(0) != null ? values.get(0) : "");
            } else {
                StringBuilder joined = new StringBuilder();
                for (int i = 0; i < values.size(); i++) {
                    if (i > 0) {
                        joined.append(", ");
                    }
                    if (values.get(i) != null) {
                        joined.append(values.get(i));
                    }
                }
                out.put(key.trim().toLowerCase(Locale.ROOT), joined.toString());
            }
        }
        return out;
    }

    private static String normalizedMethod(String value) throws IOException {
        if (value == null || value.trim().isEmpty()) {
            throw new IOException("HTTP method must not be empty");
        }
        String method = value.trim().toUpperCase(Locale.ROOT);
        return switch (method) {
            case "GET", "POST", "PUT", "PATCH", "DELETE" -> method;
            default -> throw new IOException("Unsupported HTTP method: " + method);
        };
    }

    private static URL validatedHttpUrl(String value) throws IOException {
        if (value == null || value.trim().isEmpty()) {
            throw new IOException("HTTP URL must not be empty");
        }
        URL url = new URL(value);
        String protocol = url.getProtocol() != null
                ? url.getProtocol().toLowerCase(Locale.ROOT) : "";
        if (!"http".equals(protocol) && !"https".equals(protocol)) {
            throw new IOException("Unsupported HTTP URL scheme: " + protocol);
        }
        String host = url.getHost();
        if (host == null || host.trim().isEmpty()) {
            throw new IOException("HTTP URL must include a host");
        }
        if (url.getPort() > 65535) throw new IOException("Invalid HTTP port");
        String file = url.getFile();
        if (file != null) {
            for (int i = 0; i < file.length(); i++) {
                char ch = file.charAt(i);
                if (ch <= 0x20 || ch == 0x7F) {
                    throw new IOException("HTTP URL contains invalid whitespace or control character");
                }
            }
        }
        return url;
    }

    private static int timeoutMillis(long timeoutMs) throws IOException {
        if (timeoutMs <= 0L) {
            throw new IOException("HTTP timeout must be positive");
        }
        return timeoutMs > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) timeoutMs;
    }

    private static LinkedHashMap<String, String> headersFromArrays(String[] headerNames,
            String[] headerValues) throws IOException {
        if (headerNames == null && headerValues == null) {
            return null;
        }
        if (headerNames == null || headerValues == null
                || headerNames.length != headerValues.length) {
            throw new IOException("HTTP headers must use matching name/value arrays");
        }
        LinkedHashMap<String, String> headers = new LinkedHashMap<String, String>();
        for (int index = 0; index < headerNames.length; index++) {
            headers.put(headerNames[index], headerValues[index]);
        }
        return headers;
    }

    private static LinkedHashMap<String, String> normalizedHeaders(Map<String, String> headers)
            throws IOException {
        if (headers == null || headers.isEmpty()) {
            return null;
        }
        LinkedHashMap<String, String> normalized = new LinkedHashMap<String, String>();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            String name = entry.getKey();
            if (name == null || name.trim().isEmpty()) {
                throw new IOException("HTTP header name must not be empty");
            }
            String normalizedName = name.trim();
            String value = entry.getValue() != null ? entry.getValue() : "";
            validateHeaderName(normalizedName);
            validateHeaderValue(value);
            normalized.put(normalizedName, value);
        }
        return normalized;
    }

    private static boolean containsHeader(Map<String, String> headers, String name) {
        if (headers == null || headers.isEmpty() || name == null) {
            return false;
        }
        for (String headerName : headers.keySet()) {
            if (name.equalsIgnoreCase(headerName)) {
                return true;
            }
        }
        return false;
    }

    private static void applyHeaders(HttpURLConnection connection, Map<String, String> headers) {
        if (connection == null || headers == null || headers.isEmpty()) {
            return;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            connection.setRequestProperty(entry.getKey(), entry.getValue());
        }
    }

    private static HttpResponseData rawHttpRequestForScript(String method, URL url,
            Map<String, String> headers, String body, QuickJsHttpCall call,
            QuickJsHttpDeadline deadline) throws IOException {
        byte[] bodyBytes = body != null ? body.getBytes(StandardCharsets.UTF_8) : null;
        try (Socket socket = openSocket(url, call, deadline)) {
            writeRawHttpRequest(socket.getOutputStream(), method, url, headers, bodyBytes);
            return readRawHttpResponse(socket.getInputStream(), call);
        }
    }

    private static Socket openSocket(URL url, QuickJsHttpCall call,
            QuickJsHttpDeadline deadline) throws IOException {
        String protocol = url.getProtocol() != null
                ? url.getProtocol().toLowerCase(Locale.ROOT) : "";
        int port = url.getPort() >= 0 ? url.getPort()
                : ("https".equals(protocol) ? 443 : 80);
        if ("https".equals(protocol)) {
            Socket plainSocket = new Socket();
            SSLSocket sslSocket = null;
            try {
                deadline.onCancel(() -> closeQuietly(plainSocket));
                plainSocket.connect(new InetSocketAddress(url.getHost(), port), call.connectTimeoutMs);
                plainSocket.setSoTimeout(call.readTimeoutMs);
                SSLSocketFactory socketFactory = (SSLSocketFactory) SSLSocketFactory.getDefault();
                sslSocket = (SSLSocket) socketFactory.createSocket(
                        plainSocket,
                        url.getHost(),
                        port,
                        true);
                sslSocket.setSoTimeout(call.readTimeoutMs);
                SSLParameters sslParameters = sslSocket.getSSLParameters();
                sslParameters.setEndpointIdentificationAlgorithm("HTTPS");
                sslSocket.setSSLParameters(sslParameters);
                sslSocket.startHandshake();
                return sslSocket;
            } catch (IOException | RuntimeException failure) {
                closeQuietly(sslSocket != null ? sslSocket : plainSocket);
                throw failure;
            }
        }
        Socket socket = new Socket();
        try {
            deadline.onCancel(() -> closeQuietly(socket));
            socket.connect(new InetSocketAddress(url.getHost(), port), call.connectTimeoutMs);
            socket.setSoTimeout(call.readTimeoutMs);
            return socket;
        } catch (IOException | RuntimeException failure) {
            closeQuietly(socket);
            throw failure;
        }
    }

    private static void closeQuietly(Socket socket) {
        if (socket == null) {
            return;
        }
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    private static void validateHeaderName(String name) throws IOException {
        if (name == null || name.isEmpty()) {
            throw new IOException("Invalid HTTP header name");
        }
        for (int index = 0; index < name.length(); index++) {
            if (!isHeaderTokenCharacter(name.charAt(index))) {
                throw new IOException("Invalid HTTP header name");
            }
        }
    }

    private static void validateHeaderValue(String value) throws IOException {
        if (containsInvalidHeaderCharacters(value)) {
            throw new IOException("Invalid HTTP header value");
        }
    }

    private static boolean containsInvalidHeaderCharacters(String value) {
        if (value == null) {
            return false;
        }
        for (int index = 0; index < value.length(); index++) {
            char ch = value.charAt(index);
            if (ch < 0x20 || ch == 0x7F) {
                return true;
            }
        }
        return false;
    }

    private static boolean isHeaderTokenCharacter(char ch) {
        if (ch >= '0' && ch <= '9') {
            return true;
        }
        if (ch >= 'A' && ch <= 'Z') {
            return true;
        }
        if (ch >= 'a' && ch <= 'z') {
            return true;
        }
        return switch (ch) {
            case '!', '#', '$', '%', '&', '\'', '*', '+', '-', '.', '^', '_', '`', '|',
                    '~' -> true;
            default -> false;
        };
    }

    private static void writeRawHttpRequest(OutputStream rawOutput,
            String method,
            URL url,
            Map<String, String> headers,
            byte[] bodyBytes) throws IOException {
        BufferedOutputStream output = new BufferedOutputStream(rawOutput);
        String path = url.getFile();
        if (path == null || path.isEmpty()) {
            path = "/";
        } else if (path.startsWith("?")) {
            path = "/" + path;
        }

        LinkedHashMap<String, String> requestHeaders = new LinkedHashMap<String, String>();
        requestHeaders.put("Host", hostHeaderValue(url));
        requestHeaders.put("Accept", DEFAULT_ACCEPT_HEADER);
        requestHeaders.put("User-Agent", DEFAULT_USER_AGENT);
        requestHeaders.put("Connection", "close");
        if (bodyBytes != null) {
            if (!containsHeader(headers, "Content-Type")) {
                requestHeaders.put("Content-Type", DEFAULT_TEXT_BODY_CONTENT_TYPE);
            }
            requestHeaders.put("Content-Length", Integer.toString(bodyBytes.length));
        }
        if (headers != null) {
            for (Map.Entry<String, String> header : headers.entrySet()) {
                String name = header.getKey();
                if (name == null) {
                    continue;
                }
                if ("connection".equalsIgnoreCase(name)
                        || "content-length".equalsIgnoreCase(name)
                        || "host".equalsIgnoreCase(name)) {
                    continue;
                }
                // Remove any case-variant default header before inserting the caller's value.
                requestHeaders.keySet().removeIf(existing -> existing.equalsIgnoreCase(name));
                requestHeaders.put(name, header.getValue());
            }
        }

        output.write((method + " " + path + " HTTP/1.1\r\n")
                .getBytes(StandardCharsets.ISO_8859_1));
        for (Map.Entry<String, String> header : requestHeaders.entrySet()) {
            output.write((header.getKey() + ": " + header.getValue() + "\r\n")
                    .getBytes(StandardCharsets.ISO_8859_1));
        }
        output.write("\r\n".getBytes(StandardCharsets.ISO_8859_1));
        if (bodyBytes != null) {
            output.write(bodyBytes);
        }
        output.flush();
    }

    private static String hostHeaderValue(URL url) {
        if (url == null || url.getHost() == null) {
            return "";
        }
        int port = url.getPort();
        if (port < 0 || port == url.getDefaultPort()) {
            return url.getHost();
        }
        return url.getHost() + ":" + port;
    }

    private static HttpResponseData readRawHttpResponse(InputStream rawInput,
            QuickJsHttpCall call)
            throws IOException {
        BufferedInputStream input = new BufferedInputStream(rawInput);
        int statusCode;
        int headerCount = 0;
        int totalHeaderBytes = 0;
        LinkedHashMap<String, String> headers = new LinkedHashMap<>();
        // Keep the same byte and header budget across informational responses.
        do {
            String statusLine = readAsciiLine(input);
            if (statusLine == null || statusLine.isEmpty()) {
                throw new IOException("HTTP response missing status line");
            }
            String[] statusParts = statusLine.split(" ", 3);
            if (statusParts.length < 2 || !statusParts[0].matches("HTTP/1\\.[01]")
                    || !statusParts[1].matches("[1-5][0-9]{2}")) {
                throw new IOException("Malformed HTTP status line: " + statusLine);
            }
            statusCode = Integer.parseInt(statusParts[1]);

            headers.clear();
            String line;
            totalHeaderBytes += statusLine.length();
            if (totalHeaderBytes > MAX_RAW_HTTP_HEADER_BYTES) {
                throw new IOException("HTTP response headers exceeded limit");
            }
            while ((line = readAsciiLine(input)) != null && !line.isEmpty()) {
                headerCount++;
                totalHeaderBytes += line.length();
                if (headerCount > MAX_RAW_HTTP_HEADER_COUNT
                        || totalHeaderBytes > MAX_RAW_HTTP_HEADER_BYTES) {
                    throw new IOException("HTTP response headers exceeded limit");
                }
                int colonIndex = line.indexOf(':');
                if (colonIndex <= 0) {
                    continue;
                }
                String key = line.substring(0, colonIndex).trim().toLowerCase(Locale.ROOT);
                String val = line.substring(colonIndex + 1).trim();
                String existing = headers.get(key);
                headers.put(key, existing != null && !existing.isEmpty() ? existing + ", " + val : val);
            }

            if (line == null) throw new IOException("Incomplete HTTP response headers");
            if (statusCode == 101) throw new IOException("Unsupported HTTP protocol switch");
        } while (statusCode < 200);
        byte[] bodyBytes = (statusCode == 204 || statusCode == 304)
                ? new byte[0]
                : readResponseBody(input, headers, call);
        String responseBody = new String(bodyBytes, StandardCharsets.UTF_8);
        return new HttpResponseData(statusCode, headers, responseBody);
    }

    private static String readAsciiLine(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        int current;
        while ((current = input.read()) != -1) {
            if (current == '\r') {
                while (true) {
                    int next = input.read();
                    if (next == '\n') {
                        return output.toString("ISO-8859-1");
                    }
                    if (output.size() + 1 > MAX_RAW_HTTP_LINE_BYTES) {
                        throw new IOException("HTTP header line exceeded limit");
                    }
                    output.write('\r');
                    if (next == -1) {
                        return output.toString("ISO-8859-1");
                    }
                    if (next != '\r') {
                        if (output.size() + 1 > MAX_RAW_HTTP_LINE_BYTES) {
                            throw new IOException("HTTP header line exceeded limit");
                        }
                        output.write(next);
                        break;
                    }
                }
                continue;
            }
            if (current == '\n') {
                return output.toString("ISO-8859-1");
            }
            if (output.size() + 1 > MAX_RAW_HTTP_LINE_BYTES) {
                throw new IOException("HTTP header line exceeded limit");
            }
            output.write(current);
        }
        if (output.size() == 0) {
            return null;
        }
        return output.toString("ISO-8859-1");
    }

    private static byte[] readResponseBody(InputStream input, Map<String, String> headers,
            QuickJsHttpCall call) throws IOException {
        String transferEncoding = headerValue(headers, "transfer-encoding");
        if (transferEncoding != null
                && transferEncoding.toLowerCase(Locale.ROOT).contains("chunked")) {
            return readChunkedBody(input, call);
        }
        String contentLength = headerValue(headers, "content-length");
        if (contentLength != null) {
            try {
                long parsedLength = Long.parseLong(contentLength.trim());
                if (parsedLength < 0L) {
                    throw new IOException("HTTP Content-Length must not be negative");
                }
                call.checkLength(parsedLength);
                return readFixedLengthBody(input, (int) parsedLength, call);
            } catch (NumberFormatException exception) {
                throw new IOException("Malformed HTTP Content-Length: " + contentLength,
                        exception);
            }
        }
        return readUntilEof(input, call);
    }

    private static String headerValue(Map<String, String> headers, String name) {
        if (headers == null || headers.isEmpty() || name == null) {
            return null;
        }
        return headers.get(name.toLowerCase(Locale.ROOT));
    }

    private static byte[] readFixedLengthBody(InputStream input, int contentLength,
            QuickJsHttpCall call) throws IOException {
        if (contentLength < 0) {
            throw new IOException("HTTP Content-Length must not be negative");
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream(Math.min(contentLength, 65536));
        streamFixedLength(input, output, contentLength, call);
        return output.toByteArray();
    }

    private static void streamFixedLength(InputStream input, ByteArrayOutputStream output,
            int contentLength, QuickJsHttpCall call) throws IOException {
        if (contentLength < 0) {
            throw new IOException("HTTP Content-Length must not be negative");
        }
        call.checkLength(contentLength);
        byte[] buffer = new byte[4096];
        int remaining = contentLength;
        while (remaining > 0) {
            int read = input.read(buffer, 0, Math.min(buffer.length, remaining));
            if (read == -1) {
                throw new IOException("HTTP response ended before Content-Length bytes arrived");
            }
            writeLimited(output, buffer, read, call);
            remaining -= read;
        }
    }

    private static byte[] readChunkedBody(InputStream input, QuickJsHttpCall call)
            throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        while (true) {
            String sizeLine = readAsciiLine(input);
            if (sizeLine == null) {
                throw new IOException("HTTP chunked response ended unexpectedly");
            }
            int separatorIndex = sizeLine.indexOf(';');
            String rawSize = separatorIndex >= 0
                    ? sizeLine.substring(0, separatorIndex) : sizeLine;
            long chunkSizeLong;
            try {
                chunkSizeLong = Long.parseLong(rawSize.trim(), 16);
            } catch (NumberFormatException exception) {
                throw new IOException("Malformed HTTP chunk size: " + sizeLine, exception);
            }
            if (chunkSizeLong < 0L) {
                throw new IOException("Malformed HTTP chunk size: " + sizeLine);
            }
            if (chunkSizeLong == 0L) {
                int trailerCount = 0;
                int trailerBytes = 0;
                while (true) {
                    String trailer = readAsciiLine(input);
                    if (trailer == null) throw new IOException("Incomplete HTTP chunked trailers");
                    if (trailer.isEmpty()) return output.toByteArray();
                    trailerCount++;
                    trailerBytes += trailer.length();
                    if (trailerCount > MAX_RAW_HTTP_HEADER_COUNT
                            || trailerBytes > MAX_RAW_HTTP_HEADER_BYTES) {
                        throw new IOException("HTTP chunked trailers exceeded limit");
                    }
                }
            }
            call.checkLength(chunkSizeLong);
            streamFixedLength(input, output, (int) chunkSizeLong, call);
            String lineBreak = readAsciiLine(input);
            if (!"".equals(lineBreak)) {
                throw new IOException("HTTP chunked response missing chunk terminator");
            }
        }
    }

    private static byte[] readUntilEof(InputStream input, QuickJsHttpCall call)
            throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = input.read(buffer)) != -1) {
            writeLimited(output, buffer, read, call);
        }
        return output.toByteArray();
    }

    private static void writeLimited(ByteArrayOutputStream output, byte[] bytes, int count,
            QuickJsHttpCall call) throws IOException {
        if (count <= 0) {
            return;
        }
        call.received(count);
        output.write(bytes, 0, count);
    }

    private static String readResponseBody(HttpURLConnection connection, int statusCode,
            QuickJsHttpCall call) throws IOException {
        if (statusCode == 204 || statusCode == 304) return "";
        // Transfer coding takes precedence. Android removes Content-Length for
        // transparently decoded responses, so count the delivered bytes there.
        long declaredLength = connection.getHeaderField("Transfer-Encoding") == null
                ? connection.getContentLengthLong() : -1;
        call.checkLength(declaredLength);
        InputStream inputStream = statusCode >= 400
                ? connection.getErrorStream() : connection.getInputStream();
        if (inputStream == null) {
            if (declaredLength > 0) throw new IOException("Missing HTTP response body");
            return "";
        }
        try (InputStream stream = inputStream) {
            int initialCapacity = declaredLength > 0 && declaredLength <= call.limitBytes
                    ? (int) Math.min(declaredLength, 64 * 1024)
                    : 4096;
            ByteArrayOutputStream output = new ByteArrayOutputStream(initialCapacity);
            byte[] buffer = new byte[4096];
            int read;
            while ((read = stream.read(buffer)) != -1) {
                call.received(read);
                output.write(buffer, 0, read);
            }
            if (declaredLength >= 0 && output.size() != declaredLength) {
                throw new IOException("Incomplete HTTP response body");
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static int sanitizeResponseBodyLimitBytes(int responseBodyLimitBytes) {
        return Math.max(1, responseBodyLimitBytes);
    }

    public static final class NativeEvalResult {
        public final boolean success;
        final byte[] valueUtf8;
        final byte[] errorUtf8;
        public final boolean timedOut;

        public NativeEvalResult(boolean success, byte[] valueUtf8, byte[] errorUtf8,
                boolean timedOut) {
            this.success = success;
            this.valueUtf8 = valueUtf8;
            this.errorUtf8 = errorUtf8;
            this.timedOut = timedOut;
        }

        public String valueString() {
            return valueUtf8 != null ? new String(valueUtf8, StandardCharsets.UTF_8) : null;
        }

        public String errorString() {
            return errorUtf8 != null ? new String(errorUtf8, StandardCharsets.UTF_8) : null;
        }
    }
}
