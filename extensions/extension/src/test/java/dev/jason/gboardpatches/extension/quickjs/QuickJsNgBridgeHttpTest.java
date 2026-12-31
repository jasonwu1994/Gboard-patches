package dev.jason.gboardpatches.extension.quickjs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

import org.junit.Test;

import dev.jason.gboardpatches.extension.quickjs.QuickJsNgBridge;

public final class QuickJsNgBridgeHttpTest {
    private static final char[] TEST_KEYSTORE_PASSWORD = "changeit".toCharArray();
    private static final String HOSTNAME_MISMATCH_PKCS12_BASE64 = """
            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
            dzGHBBRUdPNRHj/viHT2Sd6yPsGSEy1QrgICJxA=
            """.replace("\n", "").replace("\r", "");

    @Test
    public void httpRequestForScriptSendsMethodUrlHeadersAndBody() throws Exception {
        try (TestHttpServer server = TestHttpServer.start(request -> {
            assertEquals("PATCH", request.method);
            assertEquals("/v1/quotes", request.path);
            assertEquals("application/json", request.headers.get("content-type"));
            assertEquals("Bearer token-123", request.headers.get("authorization"));
            assertEquals("trace-xyz", request.headers.get("x-trace-id"));
            assertEquals("{\"price\":100}", request.body);
            return Response.ok("patched");
        })) {
            Map<String, String> headers = new LinkedHashMap<String, String>();
            headers.put("Content-Type", "application/json");
            headers.put("Authorization", "Bearer token-123");
            headers.put("X-Trace-Id", "trace-xyz");

            String response = QuickJsNgBridge.httpRequestForScript(
                    "PATCH",
                    server.url("/v1/quotes"),
                    headers,
                    "{\"price\":100}",
                    1_000L);

            assertEquals("patched", response);
            server.awaitHandled();
        }
    }

    @Test
    public void httpRequestForScriptReturnsResponseBody() throws Exception {
        try (TestHttpServer server = TestHttpServer.start(request -> {
            assertEquals("DELETE", request.method);
            assertEquals("/v1/cache", request.path);
            return Response.ok("{\"deleted\":true}");
        })) {
            String response = QuickJsNgBridge.httpRequestForScript(
                    "DELETE",
                    server.url("/v1/cache"),
                    null,
                    null,
                    1_000L);

            assertEquals("{\"deleted\":true}", response);
            server.awaitHandled();
        }
    }

    @Test
    public void httpGetAndHttpPostWrappersStillWork() throws Exception {
        try (TestHttpServer getServer = TestHttpServer.start(request -> {
            assertEquals("GET", request.method);
            assertEquals("/ip", request.path);
            return Response.ok("203.0.113.10");
        })) {
            String getResponse = QuickJsNgBridge.httpGetForScript(getServer.url("/ip"), 1_000L);

            assertEquals("203.0.113.10", getResponse);
            getServer.awaitHandled();
        }

        try (TestHttpServer postServer = TestHttpServer.start(request -> {
            assertEquals("POST", request.method);
            assertEquals("/echo", request.path);
            assertEquals("price=100", request.body);
            return Response.ok("method=" + request.method + ";body=" + request.body);
        })) {
            String postResponse = QuickJsNgBridge.httpPostForScript(
                    postServer.url("/echo"),
                    "price=100",
                    1_000L);

            assertEquals("method=POST;body=price=100", postResponse);
            postServer.awaitHandled();
        }
    }

    @Test
    public void httpsPatchFailsClosedWhenTrustedCertificateHostnameDoesNotMatch()
            throws Exception {
        try (TestHttpsServer server = TestHttpsServer.start(request -> Response.ok("patched"))) {
            SSLContext previousDefaultContext = SSLContext.getDefault();
            SSLSocketFactory previousFactory =
                    HttpsURLConnection.getDefaultSSLSocketFactory();
            HostnameVerifier previousHostnameVerifier =
                    HttpsURLConnection.getDefaultHostnameVerifier();
            SSLContext trustedContext = trustedClientContext();
            try {
                SSLContext.setDefault(trustedContext);
                HttpsURLConnection.setDefaultSSLSocketFactory(
                        trustedContext.getSocketFactory());

                expectIOExceptionContainingAny(new String[] {
                        "hostname verification",
                        "No subject alternative",
                        "No name matching",
                        "No subjectAltNames on the certificate match"
                }, () -> QuickJsNgBridge.httpRequestForScript(
                        "PATCH",
                        server.url("/v1/quotes"),
                        null,
                        "{\"price\":100}",
                        1_000L));
            } finally {
                HttpsURLConnection.setDefaultHostnameVerifier(previousHostnameVerifier);
                HttpsURLConnection.setDefaultSSLSocketFactory(previousFactory);
                SSLContext.setDefault(previousDefaultContext);
            }

            assertFalse(server.wasHandled());
        }
    }

    @Test
    public void non2xxResponsesFailClosed() throws Exception {
        try (TestHttpServer server = TestHttpServer.start(request ->
                Response.of(503, "temporarily unavailable"))) {
            expectIOExceptionContaining("HTTP 503", () ->
                    QuickJsNgBridge.httpRequestForScript(
                            "GET",
                            server.url("/v1/down"),
                            null,
                            null,
                            1_000L));
            server.awaitHandled();
        }
    }

    @Test
    public void responseBodyLimitCanBeConfiguredPerRuntime() throws Exception {
        try (TestHttpServer server = TestHttpServer.start(request ->
                Response.ok("x".repeat(5000)))) {
            expectIOExceptionContaining("HTTP response exceeded", () ->
                    QuickJsNgBridge.httpRequestForScript(
                            "GET",
                            server.url("/v1/large"),
                            null,
                            null,
                            1_000L,
                            4096));
            server.awaitHandled();
        }
    }

    @Test
    public void unsupportedSchemeFailsClosed() throws Exception {
        expectIOExceptionContaining("Unsupported HTTP URL scheme", () ->
                QuickJsNgBridge.httpRequestForScript(
                        "GET",
                        "ftp://example.com/resource",
                        null,
                        null,
                        1_000L));
    }

    @Test
    public void invalidHeaderNamesFailClosed() throws Exception {
        expectIOExceptionContaining("Invalid HTTP header name", () ->
                QuickJsNgBridge.httpRequestForScript(
                        "GET",
                        "https://example.com",
                        new String[] { "X-Good", "X-Bad\nName" },
                        new String[] { "ok", "bad" },
                        null,
                        1_000L));
    }

    @Test
    public void headerNamesWithHttpSeparatorCharactersFailClosed() throws Exception {
        expectIOExceptionContaining("Invalid HTTP header name", () ->
                QuickJsNgBridge.httpRequestForScript(
                        "GET",
                        "https://example.com",
                        new String[] { "Bad Header" },
                        new String[] { "value" },
                        null,
                        1_000L));
    }

    @Test
    public void invalidHeaderValuesFailClosed() throws Exception {
        Map<String, String> headers = new LinkedHashMap<String, String>();
        headers.put("X-Good", "ok");
        headers.put("X-Bad", "evil\r\nInjected: yes");

        expectIOExceptionContaining("Invalid HTTP header value", () ->
                QuickJsNgBridge.httpRequestForScript(
                        "GET",
                        "https://example.com",
                        headers,
                        null,
                        1_000L));
    }

    @Test
    public void missingMethodOrUrlFailsClosed() throws Exception {
        expectIOExceptionContaining("HTTP method must not be empty", () ->
                QuickJsNgBridge.httpRequestForScript(
                        "",
                        "https://example.com",
                        null,
                        null,
                        1_000L));
        expectIOExceptionContaining("HTTP URL must not be empty", () ->
                QuickJsNgBridge.httpRequestForScript(
                        "GET",
                        "   ",
                        null,
                        null,
                        1_000L));
    }

    @Test public void patchSkipsInterimHeadersAndReportsOnlyTheFinalResponse() throws Exception {
        String headers = "X-Interim: hidden\r\n\r\nHTTP/1.1 103 Early Hints\r\n\r\n"
                + "HTTP/1.1 429 Too Many Requests\r\nRetry-After: 3\r\n";
        try (TestHttpServer server = TestHttpServer.start(request -> new Response(100, "later", 0, headers))) {
            String reply = QuickJsNgBridge.httpExchangeForScript("PATCH", server.url("/wait"),
                    null, new String[0], 2000, 0, 0, 128);
            assertTrue(reply, reply.contains("\"status\":429") && reply.contains("\"body\":\"later\""));
            assertTrue(reply, reply.contains("\"retryAfterMs\":3000"));
            assertFalse(reply, reply.contains("hidden"));
        }
        for (int status : new int[]{101, 103}) {
            try (TestHttpServer server = TestHttpServer.start(request -> new Response(status, "", 0, ""))) {
                String reply = QuickJsNgBridge.httpExchangeForScript("PATCH", server.url("/wait"),
                        null, new String[0], 2000, 0, 0, 128);
                assertTrue(reply, reply.contains("HTTP_NETWORK"));
            }
        }
    }

    @Test public void patchWithOnlyAQueryUsesTheRootPath() throws Exception {
        try (TestHttpServer server = TestHttpServer.start(request -> Response.ok(request.path))) {
            assertEquals("/?q=x", QuickJsNgBridge.httpRequestForScript(
                    "PATCH", server.url("?q=x#ignore"), null, null, 2000));
            server.awaitHandled();
        }
    }

    @Test public void incompleteResponsesNeverBecomeSuccessfulScriptResults() throws Exception {
        for (String method : Arrays.asList("GET", "PATCH")) {
            try (TestHttpServer server = TestHttpServer.start(request ->
                    new Response(200, "partial", 0, "Content-Length: 40\r\n"))) {
                String json = QuickJsNgBridge.httpExchangeForScript(method, server.url("/cut"),
                        null, new String[0], 2000, 0, 0, 128);
                assertTrue(method + " " + json, json.contains("HTTP_NETWORK"));
                assertFalse(json.contains("partial"));
            }
        }
        for (String body : Arrays.asList("2\r\nok\r\n0\r\n", "2\r\nokgarbage\r\n0\r\n\r\n")) {
            try (TestHttpServer server = TestHttpServer.start(request ->
                    new Response(200, body, 0, "Transfer-Encoding: chunked\r\n"))) {
                String json = QuickJsNgBridge.httpExchangeForScript("PATCH", server.url("/cut"),
                        null, new String[0], 2000, 0, 0, 128);
                assertTrue(json, json.contains("HTTP_NETWORK"));
            }
        }
    }

    @Test public void httpExchangeBoundsBothTransportsAndExposesRetryHints() throws Exception {
        for (String method : Arrays.asList("GET", "PATCH")) {
            try (TestHttpServer server = TestHttpServer.start(request -> {
                assertEquals("application/json", request.headers.get("accept"));
                return new Response(429, "稍後", 0, "Retry-After: 3\r\n");
            })) {
                String json = QuickJsNgBridge.httpExchangeForScript(method, server.url("/busy"), null,
                        new String[]{"Accept", "application/json"}, 2000, 1500, 1000, 6);
                server.awaitHandled();
                assertTrue(json, json.contains("\"status\":429"));
                assertTrue(json, json.contains("\"body\":\"稍後\""));
                assertTrue(json, json.contains("\"durationMs\":"));
                assertTrue(json, json.contains("\"retryAfterMs\":3000"));
            }
            for (boolean chunked : new boolean[]{false, true}) {
                try (TestHttpServer server = TestHttpServer.start(request -> chunked
                        ? new Response(200, "2\r\nab\r\n2\r\ncd\r\n0\r\n\r\n", 0, "Transfer-Encoding: chunked\r\n")
                        : Response.ok("abcde"))) {
                    String error = QuickJsNgBridge.httpExchangeForScript(method, server.url("/secret"), null,
                            new String[0], 2000, 0, 0, 3);
                    assertTrue(error, error.contains("HTTP_RESPONSE_TOO_LARGE"));
                    assertFalse(error.contains("secret"));
                }
            }
            try (TestHttpServer server = TestHttpServer.start(r -> new Response(200, "abcdefgh", 140))) {
                String error = QuickJsNgBridge.httpExchangeForScript(method, server.url("/slow"), null,
                        new String[0], 2500, 1000, 50, 128);
                assertTrue(error, error.contains("HTTP_TIMEOUT"));
            }
        }
    }

    @Test
    public void legacyDeadlineIncludesContinuousResponseData() throws Exception {
        for (String method : Arrays.asList("GET", "PATCH")) {
            try (TestHttpServer server = TestHttpServer.start(r -> new Response(200, "01234567890123", 70))) {
                try {
                    QuickJsNgBridge.httpRequestForScript(method, server.url("/slow"), null, null, 320);
                    throw new AssertionError("No overall deadline: " + method);
                } catch (java.net.SocketTimeoutException expected) {
                    // The server sends a byte every 70 ms, well within the read timeout.
                }
            }
        }
    }

    @Test
    public void httpFetchDeadlineIncludesContinuousResponseData() throws Exception {
        for (String method : Arrays.asList("GET", "PATCH")) {
            CountDownLatch started = new CountDownLatch(1);
            try (TestHttpServer server = TestHttpServer.start(request -> {
                started.countDown();
                return new Response(200, "01234567890123456789", 70);
            })) {
                long start = System.nanoTime();
                try {
                    QuickJsNgBridge.httpFetchJsonForScript(method, server.url("/slow"),
                            null, null, null, 350, 8192);
                    throw new AssertionError(method + " exceeded its deadline");
                } catch (java.net.SocketTimeoutException expected) {
                    assertEquals(0L, started.getCount());
                    assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) < 1100);
                }
            }
        }
    }

    @Test
    public void httpFetchReturnsStatusHeadersAndBodyWithoutThrowingOn4xx() throws Exception {
        try (TestHttpServer server = TestHttpServer.start(
                request -> Response.of(404, "missing resource"))) {
            String json = QuickJsNgBridge.httpFetchJsonForScript(
                    "GET",
                    server.url("/nope"),
                    null,
                    null,
                    null,
                    2_000L,
                    1024 * 1024);
            server.awaitHandled();
            assertTrue(json.contains("\"status\":404"));
            assertTrue(json.contains("\"ok\":false"));
            assertTrue(json.contains("\"body\":\"missing resource\""));
            assertTrue(json.contains("\"content-type\""));
        }
        try (TestHttpServer server = TestHttpServer.start(
                request -> Response.ok("hello fetch"))) {
            String json = QuickJsNgBridge.httpFetchJsonForScript(
                    "GET",
                    server.url("/ok"),
                    null,
                    null,
                    null,
                    2_000L,
                    1024 * 1024);
            server.awaitHandled();
            assertTrue(json.contains("\"status\":200"));
            assertTrue(json.contains("\"ok\":true"));
            assertTrue(json.contains("\"body\":\"hello fetch\""));
        }
    }

    @Test
    public void utilityHostApisFormatDateEncodeHashUuidAndValidateUrl() {
        assertEquals("1970-01-01 00:00:00",
                QuickJsNgBridge.formatDateForScript(true, 0L, "yyyy-MM-dd HH:mm:ss", "UTC"));
        assertEquals("1970-01-01 08:00",
                QuickJsNgBridge.formatDateForScript(true, 0L, "yyyy-MM-dd HH:mm", "Asia/Taipei"));

        String encoded = QuickJsNgBridge.base64EncodeForScript("Hello 台灣!");
        assertEquals("Hello 台灣!", QuickJsNgBridge.base64DecodeForScript(encoded));

        assertEquals(
                "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
                QuickJsNgBridge.sha256ForScript("hello"));
        assertEquals(
                "5d41402abc4b2a76b9719d911017c592",
                QuickJsNgBridge.md5ForScript("hello"));

        String id = QuickJsNgBridge.uuidForScript();
        assertEquals(36, id.length());
        assertEquals('-', id.charAt(8));
        assertEquals('4', id.charAt(14));

        String editorJson = QuickJsNgBridge.serializeEditorInfoJson(
                "com.example.app", 1, 6, true, false, "Password");
        assertTrue(editorJson.contains("\"packageName\":\"com.example.app\""));
        assertTrue(editorJson.contains("\"isPassword\":true"));
        assertTrue(editorJson.contains("\"hintText\":\"Password\""));

        QuickJsNgBridge.validateExternalUrl("https://example.com/path?q=1");
        try {
            QuickJsNgBridge.validateExternalUrl("file:///etc/passwd");
            throw new AssertionError("Expected file:// URL to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("http://"));
        }
    }

    private interface ExchangeHandler {
        Response handle(Request request) throws IOException;
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private static final class Request {
        final String method;
        final String path;
        final Map<String, String> headers;
        final String body;

        Request(String method, String path, Map<String, String> headers, String body) {
            this.method = method;
            this.path = path;
            this.headers = headers;
            this.body = body;
        }
    }

    private static final class Response {
        final int statusCode;
        final String body;

        final int byteDelayMs;
        final String extraHeaders;

        Response(int statusCode, String body) {
            this(statusCode, body, 0);
        }

        Response(int statusCode, String body, int byteDelayMs) {
            this(statusCode, body, byteDelayMs, "");
        }

        Response(int statusCode, String body, int byteDelayMs, String extraHeaders) {
            this.extraHeaders = extraHeaders;
            this.byteDelayMs = byteDelayMs;
            this.statusCode = statusCode;
            this.body = body;
        }

        static Response ok(String body) {
            return of(200, body);
        }

        static Response of(int statusCode, String body) {
            return new Response(statusCode, body);
        }
    }

    private static final class TestHttpsServer implements AutoCloseable {
        private final SSLServerSocket serverSocket;
        private final Thread thread;
        private final CountDownLatch handled = new CountDownLatch(1);
        private final AtomicReference<Throwable> failure = new AtomicReference<>();
        private volatile boolean requestHandled;

        private TestHttpsServer(SSLServerSocket serverSocket, ExchangeHandler handler) {
            this.serverSocket = serverSocket;
            this.thread = new Thread(() -> serveOneRequest(handler), "quickjs-https-test-server");
            this.thread.setDaemon(true);
            this.thread.start();
        }

        static TestHttpsServer start(ExchangeHandler handler) throws Exception {
            SSLServerSocket serverSocket = (SSLServerSocket) serverContext()
                    .getServerSocketFactory()
                    .createServerSocket();
            serverSocket.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0));
            serverSocket.setNeedClientAuth(false);
            return new TestHttpsServer(serverSocket, handler);
        }

        String url(String path) {
            return "https://127.0.0.1:" + serverSocket.getLocalPort() + path;
        }

        boolean wasHandled() throws Exception {
            handled.await(300L, TimeUnit.MILLISECONDS);
            Throwable throwable = failure.get();
            if (throwable != null) {
                throw new AssertionError("HTTPS test server failed", throwable);
            }
            return requestHandled;
        }

        private void serveOneRequest(ExchangeHandler handler) {
            try (Socket socket = serverSocket.accept()) {
                socket.setSoTimeout(2_000);
                InputStream input = socket.getInputStream();
                String header = readHeader(input);
                String[] headerLines = header.split("\\r\\n");
                String[] requestLine = headerLines[0].split(" ", 3);
                Map<String, String> headers = headersByName(headerLines);
                int contentLength = contentLength(headers);
                byte[] bodyBytes = input.readNBytes(contentLength);
                String body = new String(bodyBytes, StandardCharsets.UTF_8);
                requestHandled = true;
                Response response = handler.handle(new Request(
                        requestLine[0],
                        requestLine[1],
                        headers,
                        body));
                writeSocketResponse(socket.getOutputStream(), response);
            } catch (Throwable throwable) {
                if (requestHandled || !(throwable instanceof IOException)) {
                    failure.set(throwable);
                }
            } finally {
                handled.countDown();
            }
        }

        @Override
        public void close() throws IOException {
            serverSocket.close();
        }
    }

    private static final class TestHttpServer implements AutoCloseable {
        private final ServerSocket serverSocket;
        private final Thread thread;
        private final AtomicReference<Throwable> failure = new AtomicReference<>();

        private TestHttpServer(ServerSocket serverSocket, ExchangeHandler handler) {
            this.serverSocket = serverSocket;
            this.thread = new Thread(() -> serveOneRequest(handler), "quickjs-http-test-server");
            this.thread.setDaemon(true);
            this.thread.start();
        }

        static TestHttpServer start(ExchangeHandler handler) throws IOException {
            ServerSocket serverSocket = new ServerSocket();
            serverSocket.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0));
            return new TestHttpServer(serverSocket, handler);
        }

        String url(String path) {
            return "http://127.0.0.1:" + serverSocket.getLocalPort() + path;
        }

        void awaitHandled() throws Exception {
            thread.join(2_000L);
            if (thread.isAlive()) {
                throw new AssertionError("HTTP test server did not finish");
            }
            Throwable throwable = failure.get();
            if (throwable != null) {
                throw new AssertionError("HTTP test server failed", throwable);
            }
        }

        private void serveOneRequest(ExchangeHandler handler) {
            try (Socket socket = serverSocket.accept()) {
                socket.setSoTimeout(2_000);
                InputStream input = socket.getInputStream();
                String header = readHeader(input);
                String[] headerLines = header.split("\\r\\n");
                String[] requestLine = headerLines[0].split(" ", 3);
                Map<String, String> headers = headersByName(headerLines);
                int contentLength = contentLength(headers);
                byte[] bodyBytes = input.readNBytes(contentLength);
                String body = new String(bodyBytes, StandardCharsets.UTF_8);
                Response response = handler.handle(new Request(
                        requestLine[0],
                        requestLine[1],
                        headers,
                        body));
                writeSocketResponse(socket.getOutputStream(), response);
            } catch (Throwable throwable) {
                failure.set(throwable);
            }
        }

        @Override
        public void close() throws IOException {
            serverSocket.close();
        }
    }

    private static String readHeader(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        int previous3 = -1;
        int previous2 = -1;
        int previous1 = -1;
        int current;
        while ((current = input.read()) != -1) {
            output.write(current);
            if (previous3 == '\r' && previous2 == '\n'
                    && previous1 == '\r' && current == '\n') {
                return output.toString(StandardCharsets.ISO_8859_1);
            }
            previous3 = previous2;
            previous2 = previous1;
            previous1 = current;
        }
        throw new IOException("HTTP request header ended unexpectedly");
    }

    private static Map<String, String> headersByName(String[] headerLines) {
        Map<String, String> headers = new LinkedHashMap<String, String>();
        for (int index = 1; index < headerLines.length; index++) {
            String line = headerLines[index];
            int colonIndex = line.indexOf(':');
            if (colonIndex <= 0) {
                continue;
            }
            String name = line.substring(0, colonIndex).trim().toLowerCase();
            String value = line.substring(colonIndex + 1).trim();
            headers.put(name, value);
        }
        return headers;
    }

    private static int contentLength(Map<String, String> headers) {
        String value = headers.get("content-length");
        return value != null ? Integer.parseInt(value) : 0;
    }

    private static void writeSocketResponse(OutputStream output, Response response)
            throws IOException {
        Response safeResponse = response != null ? response : Response.ok("");
        byte[] body = safeResponse.body != null
                ? safeResponse.body.getBytes(StandardCharsets.UTF_8) : new byte[0];
        String header = "HTTP/1.1 " + safeResponse.statusCode + " "
                + reasonPhrase(safeResponse.statusCode) + "\r\n"
                + "Content-Type: text/plain; charset=utf-8\r\n"
                + safeResponse.extraHeaders
                + (safeResponse.extraHeaders.contains("chunked") || safeResponse.extraHeaders.contains("Content-Length:")
                        ? "" : "Content-Length: " + body.length + "\r\n")
                + "Connection: close\r\n"
                + "\r\n";
        output.write(header.getBytes(StandardCharsets.ISO_8859_1));
        if (safeResponse.byteDelayMs == 0) {
            output.write(body);
            output.flush();
            return;
        }
        for (byte b : body) {
            output.write(b);
            output.flush();
            try {
                Thread.sleep(safeResponse.byteDelayMs);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private static String reasonPhrase(int statusCode) {
        return statusCode >= 200 && statusCode < 300 ? "OK" : "ERROR";
    }

    private static void expectIOExceptionContaining(String expectedFragment,
            ThrowingRunnable runnable) throws Exception {
        try {
            runnable.run();
        } catch (IOException exception) {
            assertTrue("Expected error containing '" + expectedFragment + "' but was '"
                    + exception.getMessage() + "'",
                    exception.getMessage() != null
                            && exception.getMessage().contains(expectedFragment));
            return;
        }
        throw new AssertionError("Expected IOException containing: " + expectedFragment);
    }

    private static void expectIOExceptionContainingAny(String[] expectedFragments,
            ThrowingRunnable runnable) throws Exception {
        try {
            runnable.run();
        } catch (IOException exception) {
            String message = exception.getMessage();
            for (String expectedFragment : expectedFragments) {
                if (message != null && message.contains(expectedFragment)) {
                    return;
                }
            }
            throw new AssertionError("Expected error containing one of "
                    + Arrays.toString(expectedFragments)
                    + " but was '" + message + "'", exception);
        }
        throw new AssertionError("Expected IOException containing one of: "
                + Arrays.toString(expectedFragments));
    }

    private static SSLContext serverContext() throws Exception {
        KeyStore keyStore = hostnameMismatchKeyStore();
        KeyManagerFactory keyManagerFactory = KeyManagerFactory.getInstance(
                KeyManagerFactory.getDefaultAlgorithm());
        keyManagerFactory.init(keyStore, TEST_KEYSTORE_PASSWORD);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(keyManagerFactory.getKeyManagers(), null, new SecureRandom());
        return context;
    }

    private static SSLContext trustedClientContext() throws Exception {
        KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
        trustStore.load(null, null);
        KeyStore keyStore = hostnameMismatchKeyStore();
        trustStore.setCertificateEntry("mismatch", keyStore.getCertificate("mismatch"));
        TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(
                TrustManagerFactory.getDefaultAlgorithm());
        trustManagerFactory.init(trustStore);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, trustManagerFactory.getTrustManagers(), new SecureRandom());
        return context;
    }

    private static KeyStore hostnameMismatchKeyStore() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        byte[] bytes = Base64.getDecoder().decode(HOSTNAME_MISMATCH_PKCS12_BASE64);
        try (InputStream input = new ByteArrayInputStream(bytes)) {
            keyStore.load(input, TEST_KEYSTORE_PASSWORD);
        }
        return keyStore;
    }
}
