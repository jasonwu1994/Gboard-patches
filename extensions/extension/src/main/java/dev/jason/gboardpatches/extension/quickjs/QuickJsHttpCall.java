package dev.jason.gboardpatches.extension.quickjs;

import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLException;

/** One script call. Keep user data out of diagnostics and never relax a runtime limit. */
final class QuickJsHttpCall {
    final long startedNs = System.nanoTime();
    final int timeoutMs;
    final int connectTimeoutMs;
    final int readTimeoutMs;
    final int limitBytes;
    private volatile int bytes;

    QuickJsHttpCall(int total, int connect, int read, int cap) {
        if (total <= 0 || connect < 0 || read < 0 || cap <= 0)
            throw new IllegalArgumentException("Invalid HTTP limits");
        timeoutMs = total;
        connectTimeoutMs = connect == 0 ? total : Math.min(total, connect);
        readTimeoutMs = read == 0 ? total : Math.min(total, read);
        limitBytes = cap;
    }

    long elapsedMs() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNs);
    }

    int bytesRead() { return bytes; }

    void checkLength(long incoming) throws IOException {
        if (incoming > limitBytes - bytes) throw new TooLarge(limitBytes);
    }

    void received(int count) throws IOException {
        if (Thread.currentThread().isInterrupted()) throw new IOException("HTTP interrupted");
        long total = (long) bytes + count;
        bytes = (int) Math.min(total, Integer.MAX_VALUE);
        if (total > limitBytes) throw new TooLarge(limitBytes);
    }

    private static final class TooLarge extends IOException {
        TooLarge(int limit) { super("HTTP response exceeded " + limit + " bytes"); }
    }

    enum Failure {
        HTTP_TIMEOUT("HTTP request timed out"),
        HTTP_DNS("HTTP name resolution failed"),
        HTTP_CONNECT("HTTP connection failed"),
        HTTP_TLS("HTTP TLS negotiation failed"),
        HTTP_RESPONSE_TOO_LARGE("HTTP response exceeded the byte limit"),
        HTTP_BUSY("HTTP workers busy"),
        HTTP_NETWORK("HTTP network error"),
        HTTP_INVALID_REQUEST("Invalid HTTP method, URL, headers or body");

        final String message;
        Failure(String message) { this.message = message; }

        static Failure classify(IOException failure) {
            if (failure instanceof SocketTimeoutException) return HTTP_TIMEOUT;
            if (failure instanceof UnknownHostException) return HTTP_DNS;
            if (failure instanceof ConnectException || failure instanceof NoRouteToHostException)
                return HTTP_CONNECT;
            if (failure instanceof SSLException) return HTTP_TLS;
            if (failure instanceof TooLarge) return HTTP_RESPONSE_TOO_LARGE;
            if (failure instanceof QuickJsHttpDeadline.Busy) return HTTP_BUSY;
            return HTTP_NETWORK;
        }

        String json(long durationMs) {
            return "{\"code\":\"" + name() + "\",\"message\":\"" + message
                    + "\",\"durationMs\":" + durationMs + "}";
        }
    }

    // Delta seconds or an HTTP date. No sleeps, implicit retries or user locale/time zone.
    static Long retryAfterMs(String value, long now) {
        if (value == null) return null;
        String text = value.trim();
        if (text.isEmpty() || text.length() > 64) return null;
        if (text.matches("[0-9]+")) {
            try {
                long seconds = Long.parseLong(text);
                return seconds <= 9_007_199_254_740L ? seconds * 1000L : null;
            } catch (NumberFormatException invalid) {
                return null;
            }
        }
        String format;
        if (text.matches("[A-Za-z]{3}, [0-9]{2} [A-Za-z]{3} [0-9]{4} ..:..:.. GMT")) {
            format = "EEE, dd MMM yyyy HH:mm:ss 'GMT'";
        } else if (text.matches("[A-Za-z]+, [0-9]{2}-[A-Za-z]{3}-[0-9]{2} ..:..:.. GMT")) {
            format = "EEEE, dd-MMM-yy HH:mm:ss 'GMT'";
        } else if (text.matches("[A-Za-z]{3} [A-Za-z]{3} [ 0-9][0-9] ..:..:.. [0-9]{4}")) {
            format = "EEE MMM d HH:mm:ss yyyy";
        } else {
            return null;
        }
        TimeZone utc = TimeZone.getTimeZone("GMT");
        SimpleDateFormat parser = new SimpleDateFormat(format, Locale.US);
        parser.setTimeZone(utc);
        parser.setLenient(false);
        Calendar window = Calendar.getInstance(utc, Locale.US);
        window.setTimeInMillis(now);
        window.add(Calendar.YEAR, -50);
        parser.set2DigitYearStart(window.getTime());
        ParsePosition pos = new ParsePosition(0);
        Date date = parser.parse(text, pos);
        return date == null || pos.getIndex() != text.length() ? null : Math.max(0L, date.getTime() - now);
    }
}
