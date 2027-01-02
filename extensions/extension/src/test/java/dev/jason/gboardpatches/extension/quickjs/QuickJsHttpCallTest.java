package dev.jason.gboardpatches.extension.quickjs;

import static org.junit.Assert.*;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.SSLHandshakeException;
import org.junit.Test;

public class QuickJsHttpCallTest {
    @Test public void retryAfterAcceptsSecondsAndHttpDatesOnly() {
        long now = Instant.parse("1994-11-06T08:49:27Z").toEpochMilli();
        assertEquals(Long.valueOf(0), QuickJsHttpCall.retryAfterMs("0", now));
        assertEquals(Long.valueOf(7000), QuickJsHttpCall.retryAfterMs(" 7 ", now));
        for (String date : new String[]{"Sun, 06 Nov 1994 08:49:37 GMT",
                "Sunday, 06-Nov-94 08:49:37 GMT", "Sun Nov  6 08:49:37 1994"}) {
            assertEquals(date, Long.valueOf(10000), QuickJsHttpCall.retryAfterMs(date, now));
            assertEquals(Long.valueOf(0), QuickJsHttpCall.retryAfterMs(date, now + 11000));
        }
        for (String bad : new String[]{null, "2.5", "-2", "3, 4", "garbage",
                "Sun, 99 Nov 1994 08:49:37 GMT", "99999999999999999999"}) {
            assertNull(bad, QuickJsHttpCall.retryAfterMs(bad, now));
        }
    }

    @Test public void alreadyCancelledWorkerDoesNotSubmitARequest() {
        var started = new CountDownLatch(1);
        Thread.currentThread().interrupt();
        try {
            assertThrows(IOException.class, () -> QuickJsHttpDeadline.execute(
                    new QuickJsHttpCall(500, 0, 0, 256), deadline -> {
                        started.countDown();
                        return "sent";
                    }));
            assertTrue(Thread.currentThread().isInterrupted());
            assertEquals(1L, started.getCount());
        } finally {
            Thread.interrupted();
        }
    }

    @Test public void receivedByteCounterCannotWrapAtLargestUserQuota() throws Exception {
        var call = new QuickJsHttpCall(1000, 0, 0, Integer.MAX_VALUE);
        call.received(Integer.MAX_VALUE - 2);
        assertThrows(IOException.class, () -> call.received(4));
        assertTrue(call.bytesRead() > 0);
    }

    @Test public void phaseTimeoutsCannotExtendTotalAndBodyLimitCanBeTiny() throws Exception {
        var call = new QuickJsHttpCall(200, 350, 75, 7);
        assertEquals(200, call.connectTimeoutMs);
        assertEquals(75, call.readTimeoutMs);
        call.received(7);
        var large = assertThrows(IOException.class, () -> call.received(1));
        assertEquals("HTTP_RESPONSE_TOO_LARGE", QuickJsHttpCall.Failure.classify(large).name());
        var defaults = new QuickJsHttpCall(256, 0, 0, 512);
        assertEquals(256, defaults.connectTimeoutMs);
        assertEquals(256, defaults.readTimeoutMs);
    }

    @Test public void transportCodesNeverDependOnOrIncludeTheExceptionMessage() {
        var failures = new IOException[] {new UnknownHostException("secret"), new ConnectException("secret"),
                new SSLHandshakeException("secret"), new SocketTimeoutException("secret"), new IOException("secret")};
        String[] codes = {"HTTP_DNS", "HTTP_CONNECT", "HTTP_TLS", "HTTP_TIMEOUT", "HTTP_NETWORK"};
        for (int i = 0; i < failures.length; i++) {
            var failure = QuickJsHttpCall.Failure.classify(failures[i]);
            assertEquals(codes[i], failure.name());
            assertFalse(failure.json(17).contains("secret"));
        }
    }

    @Test public void saturatedWorkersFailFastWithoutQueuingAnExtraCall() throws Exception {
        var pool = Executors.newFixedThreadPool(4);
        var running = new CountDownLatch(4);
        var release = new CountDownLatch(1);
        try {
            for (int i = 0; i < 4; i++) pool.submit(() -> QuickJsHttpDeadline.execute(new QuickJsHttpCall(5000, 0, 0, 100), deadline -> {
                running.countDown();
                try { release.await(); } catch (InterruptedException e) { throw new IOException(e); }
                return null;
            }));
            assertTrue(running.await(2, TimeUnit.SECONDS));
            var busy = assertThrows(IOException.class, () ->
                    QuickJsHttpDeadline.execute(new QuickJsHttpCall(1000, 0, 0, 100), deadline -> "unexpected"));
            assertEquals("HTTP_BUSY", QuickJsHttpCall.Failure.classify(busy).name());
        } finally {
            release.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(3, TimeUnit.SECONDS));
        }
    }
}
