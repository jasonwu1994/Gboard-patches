package dev.jason.gboardpatches.extension.webclipboard;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;


@RunWith(RobolectricTestRunner.class)
public final class ClipboardSyncWebPortalPairingLockoutTest {
    private static final String LOOPBACK_TOKEN = "0123456789abcdef0123456789abcdef";

    @Test
    public void fifthWrongCodeBlocksTheAddressAndRefusesTheCorrectCode() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("1234", null);
        try {
            for (int attempt = 0; attempt < 4; attempt++) {
                HttpResponse wrong = get(portal, "/state?code=900" + attempt);
                Assert.assertEquals(401, wrong.statusCode);
                Assert.assertTrue(wrong.body.contains("\"error\":\"pairing_required\""));
            }

            HttpResponse fifth = get(portal, "/state?code=9004");
            Assert.assertEquals(429, fifth.statusCode);
            Assert.assertTrue(fifth.body.contains("\"error\":\"pairing_blocked\""));
            Assert.assertTrue(fifth.body.contains("\"retryAfterSeconds\":60"));
            Assert.assertTrue(fifth.headers.contains("Retry-After: 60"));

            HttpResponse correct = get(portal, "/state?code=1234");
            Assert.assertEquals(429, correct.statusCode);
            Assert.assertFalse(correct.body.contains("secret phone text"));
        } finally {
            portal.stop();
        }
    }

    @Test
    public void statusReportsTheBlockAndTheWaitTimeEvenWithoutACode() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("1234", null);
        try {
            HttpResponse before = get(portal, "/status");
            Assert.assertFalse(before.body.contains("pairingBlocked"));

            blockLoopback(portal);

            HttpResponse withoutCode = get(portal, "/status");
            Assert.assertEquals(200, withoutCode.statusCode);
            Assert.assertTrue(withoutCode.body.contains("\"pairingVerified\":false"));
            Assert.assertTrue(withoutCode.body.contains("\"pairingBlocked\":true"));
            Assert.assertTrue(withoutCode.body.contains("\"retryAfterSeconds\":"));

            HttpResponse withCorrectCode = get(portal, "/status?code=1234");
            Assert.assertTrue(withCorrectCode.body.contains("\"pairingVerified\":false"));
            Assert.assertTrue(withCorrectCode.body.contains("\"pairingBlocked\":true"));
            Assert.assertTrue(withCorrectCode.body.contains("\"clients\":[]"));
        } finally {
            portal.stop();
        }
    }

    @Test
    public void wrongCodesSentThroughStatusAreCountedToo() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("1234", null);
        try {
            for (int attempt = 0; attempt < 5; attempt++) {
                Assert.assertEquals(200, get(portal, "/status?code=900" + attempt).statusCode);
            }

            Assert.assertEquals(429, get(portal, "/state?code=1234").statusCode);
        } finally {
            portal.stop();
        }
    }

    @Test
    public void wrongCodesInHeadersAndBodiesAreCountedToo() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("1234", null);
        try {
            Assert.assertEquals(401, request(portal,
                    "GET /state HTTP/1.1\r\nHost: 127.0.0.1\r\nX-Pairing-Code: 9000\r\n"
                            + "Connection: close\r\n\r\n").statusCode);
            Assert.assertEquals(401, get(portal, "/state?pairingCode=9001").statusCode);
            Assert.assertEquals(401, post(portal, "/clipboard",
                    "{\"text\":\"x\",\"code\":\"9002\"}").statusCode);
            Assert.assertEquals(401, post(portal, "/clipboard",
                    "{\"text\":\"x\",\"pairingCode\":\"9003\"}").statusCode);
            Assert.assertEquals(429, post(portal, "/clipboard",
                    "text=x&code=9004").statusCode);

            Assert.assertEquals(429, get(portal, "/state?code=1234").statusCode);
        } finally {
            portal.stop();
        }
    }

    @Test
    public void repeatingOneWrongCodeDoesNotBlock() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("1234", null);
        try {
            for (int attempt = 0; attempt < 12; attempt++) {
                Assert.assertEquals(401, get(portal, "/state?code=9999").statusCode);
            }

            Assert.assertEquals(200, get(portal, "/state?code=1234").statusCode);
        } finally {
            portal.stop();
        }
    }

    @Test
    public void requestsWithoutACodeAreNotCounted() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("1234", null);
        try {
            for (int attempt = 0; attempt < 12; attempt++) {
                Assert.assertEquals(401, get(portal, "/state").statusCode);
                Assert.assertEquals(200, get(portal, "/status").statusCode);
            }

            Assert.assertEquals(200, get(portal, "/state?code=1234").statusCode);
        } finally {
            portal.stop();
        }
    }

    @Test
    public void correctCodeDoesNotClearEarlierWrongAttempts() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("1234", null);
        try {
            // A paired browser polling from the same address must not reset the count.
            for (int attempt = 0; attempt < 4; attempt++) {
                Assert.assertEquals(401, get(portal, "/state?code=900" + attempt).statusCode);
                Assert.assertEquals(200, get(portal, "/state?code=1234").statusCode);
            }

            Assert.assertEquals(429, get(portal, "/state?code=9004").statusCode);
            Assert.assertEquals(429, get(portal, "/state?code=1234").statusCode);
        } finally {
            portal.stop();
        }
    }

    @Test
    public void blockEndsAfterOneMinute() throws Exception {
        FakeClock clock = new FakeClock();
        ClipboardSyncWebPortal portal = startPortal("1234", new WebClipboardPairingGuard(clock));
        try {
            blockLoopback(portal);

            clock.advance(59_000L);
            HttpResponse stillBlocked = get(portal, "/state?code=1234");
            Assert.assertEquals(429, stillBlocked.statusCode);
            Assert.assertTrue(stillBlocked.body.contains("\"retryAfterSeconds\":1"));

            clock.advance(1_000L);
            Assert.assertEquals(200, get(portal, "/state?code=1234").statusCode);
            Assert.assertFalse(get(portal, "/status").body.contains("pairingBlocked"));
        } finally {
            portal.stop();
        }
    }

    @Test
    public void restartedPortalStartsWithNoBlocks() throws Exception {
        ClipboardSyncWebPortal first = startPortal("1234", null);
        try {
            blockLoopback(first);
            Assert.assertEquals(1, first.getActivePairingBlocks().size());
        } finally {
            first.stop();
        }

        ClipboardSyncWebPortal second = startPortal("1234", null);
        try {
            Assert.assertTrue(second.getActivePairingBlocks().isEmpty());
            Assert.assertEquals(200, get(second, "/state?code=1234").statusCode);
        } finally {
            second.stop();
        }
    }

    @Test
    public void blockListenerIsToldWhichAddressWasBlocked() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("1234", null);
        List<String> blockedSources = new CopyOnWriteArrayList<>();
        portal.setPairingBlockListener((source, blockedAtWallMs) -> blockedSources.add(source));
        try {
            blockLoopback(portal);
            get(portal, "/state?code=7777");

            Assert.assertEquals(List.of("127.0.0.1"), blockedSources);
            Assert.assertEquals("127.0.0.1", portal.getActivePairingBlocks().get(0).source);
        } finally {
            portal.stop();
        }
    }

    @Test
    public void failingBlockListenerStillAnswersTheRequestAndKeepsThePortalServing()
            throws Exception {
        ClipboardSyncWebPortal portal = startPortal("1234", null);
        portal.setPairingBlockListener((source, blockedAtWallMs) -> {
            throw new IllegalStateException("record unavailable");
        });
        try {
            for (int attempt = 0; attempt < 4; attempt++) {
                Assert.assertEquals(401, get(portal, "/state?code=900" + attempt).statusCode);
            }

            HttpResponse blocked = get(portal, "/state?code=9004");

            Assert.assertEquals(429, blocked.statusCode);
            Assert.assertTrue(blocked.body.contains("\"error\":\"pairing_blocked\""));
            Assert.assertEquals(200, get(portal, "/status").statusCode);
            Assert.assertEquals(1, portal.getActivePairingBlocks().size());
        } finally {
            portal.stop();
        }
    }

    @Test
    public void internalLoopbackIngressKeepsWorkingWhileItsAddressIsBlocked() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("1234", null);
        try {
            blockLoopback(portal);

            String body = "{\"text\":\"from the phone\"}";
            HttpResponse ingress = request(portal,
                    "POST /phone-clipboard HTTP/1.1\r\n"
                            + "Host: 127.0.0.1\r\n"
                            + "Content-Type: application/json\r\n"
                            + "X-Loopback-Ingress-Token: " + LOOPBACK_TOKEN + "\r\n"
                            + "Content-Length: " + body.getBytes(StandardCharsets.UTF_8).length
                            + "\r\n"
                            + "Connection: close\r\n"
                            + "\r\n"
                            + body);

            Assert.assertEquals(200, ingress.statusCode);
        } finally {
            portal.stop();
        }
    }

    @Test
    public void customCodeOfLettersAndDigitsIsCaseSensitiveAndHidesItsLength() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("AbCd1234efGH", null);
        try {
            HttpResponse status = get(portal, "/status");
            Assert.assertTrue(status.body.contains("\"codeLength\":0"));
            Assert.assertFalse(status.body.contains("AbCd1234efGH"));

            Assert.assertEquals(401, get(portal, "/state?code=abcd1234efgh").statusCode);
            Assert.assertEquals(401, get(portal, "/state?code=AbCd1234efG").statusCode);
            Assert.assertEquals(401, get(portal, "/state?code=AbCd1234efGHx").statusCode);
            Assert.assertEquals(200, get(portal, "/state?code=AbCd1234efGH").statusCode);
        } finally {
            portal.stop();
        }
    }

    @Test
    public void generatedFormatCodeStillAdvertisesFourDigits() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("0042", null);
        try {
            Assert.assertTrue(get(portal, "/status").body.contains("\"codeLength\":4"));
        } finally {
            portal.stop();
        }
    }

    @Test
    public void suppliedCodeIsNotReducedToItsDigitsOrLastFourCharacters() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("1234", null);
        try {
            Assert.assertEquals(401, get(portal, "/state?code=99991234").statusCode);
            Assert.assertEquals(401, get(portal, "/state?code=a1b2c3d4").statusCode);
            Assert.assertEquals(401, get(portal, "/state?code=12-34").statusCode);
            Assert.assertEquals(200, get(portal, "/state?code=1234").statusCode);
        } finally {
            portal.stop();
        }
    }

    @Test
    public void valueWithoutDigitsDoesNotMatchAnAllZeroCode() throws Exception {
        ClipboardSyncWebPortal portal = startPortal("0000", null);
        try {
            Assert.assertEquals(401, get(portal, "/state?code=abc").statusCode);
            Assert.assertEquals(401, get(portal, "/state?code=-").statusCode);
            Assert.assertEquals(200, get(portal, "/state?code=0000").statusCode);
        } finally {
            portal.stop();
        }
    }

    @Test
    public void malformedConfiguredCodeAuthorizesNobody() throws Exception {
        for (String configured : new String[] {"12", "", "12 34", "A".repeat(21)}) {
            ClipboardSyncWebPortal portal = startPortal(configured, null);
            try {
                Assert.assertEquals(401, get(portal, "/state?code=0000").statusCode);
                Assert.assertEquals(401, get(portal, "/state?code=12").statusCode);
                Assert.assertEquals(401, get(portal, "/state").statusCode);
            } finally {
                portal.stop();
            }
        }
    }

    @Test
    public void wrongCodesAreNotCountedWhenPairingIsOff() throws Exception {
        ClipboardSyncWebPortal portal = new ClipboardSyncWebPortal(
                0,
                0,
                text -> { },
                ClipboardSyncWebPortal.WebAssets.empty(),
                new ClipboardSyncWebPortal.SecurityConfig(false, "1234", LOOPBACK_TOKEN));
        portal.start();
        try {
            for (int attempt = 0; attempt < 10; attempt++) {
                Assert.assertEquals(200, get(portal, "/state?code=90" + (10 + attempt)).statusCode);
            }

            Assert.assertTrue(portal.getActivePairingBlocks().isEmpty());
        } finally {
            portal.stop();
        }
    }

    private static ClipboardSyncWebPortal startPortal(String pairingCode,
            WebClipboardPairingGuard guard) throws Exception {
        ClipboardSyncWebPortal portal = new ClipboardSyncWebPortal(
                0,
                0,
                text -> { },
                ClipboardSyncWebPortal.WebAssets.empty(),
                new ClipboardSyncWebPortal.SecurityConfig(true, pairingCode, LOOPBACK_TOKEN),
                null,
                guard);
        portal.start();
        portal.publishPhoneClipboard("secret phone text");
        return portal;
    }

    private static void blockLoopback(ClipboardSyncWebPortal portal) throws Exception {
        for (int attempt = 0; attempt < WebClipboardPairingGuard.MAX_FAILED_ATTEMPTS; attempt++) {
            get(portal, "/state?code=900" + attempt);
        }
    }

    private static HttpResponse get(ClipboardSyncWebPortal portal, String pathAndQuery)
            throws Exception {
        return request(portal,
                "GET " + pathAndQuery + " HTTP/1.1\r\n"
                        + "Host: 127.0.0.1\r\n"
                        + "Connection: close\r\n"
                        + "\r\n");
    }

    private static HttpResponse post(ClipboardSyncWebPortal portal, String path, String body)
            throws Exception {
        return request(portal,
                "POST " + path + " HTTP/1.1\r\n"
                        + "Host: 127.0.0.1\r\n"
                        + "Content-Length: " + body.getBytes(StandardCharsets.UTF_8).length
                        + "\r\n"
                        + "Connection: close\r\n"
                        + "\r\n"
                        + body);
    }

    private static HttpResponse request(ClipboardSyncWebPortal portal, String rawRequest)
            throws Exception {
        try (Socket socket = new Socket("127.0.0.1", portal.getPort());
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                     socket.getOutputStream(), StandardCharsets.UTF_8));
             BufferedReader reader = new BufferedReader(new InputStreamReader(
                     socket.getInputStream(), StandardCharsets.UTF_8))) {
            socket.setSoTimeout(10_000);
            writer.write(rawRequest);
            writer.flush();

            String statusLine = reader.readLine();
            List<String> headers = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                headers.add(line);
            }
            StringBuilder body = new StringBuilder();
            while ((line = reader.readLine()) != null) {
                body.append(line).append('\n');
            }
            Assert.assertNotNull("no response for: " + rawRequest, statusLine);
            return new HttpResponse(
                    Integer.parseInt(statusLine.split(" ")[1]), headers, body.toString());
        }
    }

    private static final class HttpResponse {
        final int statusCode;
        final List<String> headers;
        final String body;

        HttpResponse(int statusCode, List<String> headers, String body) {
            this.statusCode = statusCode;
            this.headers = headers;
            this.body = body;
        }
    }

    private static final class FakeClock implements WebClipboardPairingGuard.Clock {
        private long nowMs = 1_000L;

        @Override
        public synchronized long monotonicMs() {
            return nowMs;
        }

        @Override
        public synchronized long wallMs() {
            return 1_700_000_000_000L + nowMs;
        }

        synchronized void advance(long deltaMs) {
            nowMs += deltaMs;
        }
    }
}
