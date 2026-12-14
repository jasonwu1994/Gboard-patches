package dev.jason.gboardpatches.extension.webclipboard;

import org.junit.Assert;
import org.junit.Test;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public final class WebClipboardPairingGuardTest {
    private static final String CODE = "1234";

    @Test
    public void fifthDifferentWrongCodeBlocksTheSourceForOneMinute() throws Exception {
        FakeClock clock = new FakeClock();
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        InetAddress source = ipv4(192, 168, 1, 20);

        for (int attempt = 0; attempt < 4; attempt++) {
            Assert.assertEquals(WebClipboardPairingGuard.Verdict.REJECTED,
                    guard.authorize(source, CODE, "900" + attempt).verdict);
        }
        WebClipboardPairingGuard.Decision fifth = guard.authorize(source, CODE, "9004");

        Assert.assertTrue(fifth.isBlocked());
        Assert.assertEquals(60_000L, fifth.retryAfterMs);
        Assert.assertEquals(60, fifth.retryAfterSeconds());
    }

    @Test
    public void correctCodeIsRefusedWhileBlockedAndAcceptedOnceTheBlockEnds() throws Exception {
        FakeClock clock = new FakeClock();
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        InetAddress source = ipv4(192, 168, 1, 20);
        block(guard, source);

        clock.advance(59_999L);
        WebClipboardPairingGuard.Decision lastMillisecond = guard.authorize(source, CODE, CODE);
        Assert.assertTrue(lastMillisecond.isBlocked());
        Assert.assertEquals(1L, lastMillisecond.retryAfterMs);
        Assert.assertEquals(1, lastMillisecond.retryAfterSeconds());

        clock.advance(1L);
        Assert.assertTrue(guard.authorize(source, CODE, CODE).isAuthorized());
    }

    @Test
    public void guessesWhileBlockedDoNotExtendTheBlock() throws Exception {
        FakeClock clock = new FakeClock();
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        InetAddress source = ipv4(192, 168, 1, 20);
        block(guard, source);

        clock.advance(30_000L);
        Assert.assertEquals(30_000L, guard.authorize(source, CODE, "7777").retryAfterMs);
        clock.advance(30_000L);

        Assert.assertEquals(WebClipboardPairingGuard.Verdict.REJECTED,
                guard.authorize(source, CODE, "7777").verdict);
    }

    @Test
    public void sourceGetsFiveFreshAttemptsAfterABlockEnds() throws Exception {
        FakeClock clock = new FakeClock();
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        InetAddress source = ipv4(192, 168, 1, 20);
        block(guard, source);
        clock.advance(WebClipboardPairingGuard.BLOCK_DURATION_MS);

        for (int attempt = 0; attempt < 4; attempt++) {
            Assert.assertEquals(WebClipboardPairingGuard.Verdict.REJECTED,
                    guard.authorize(source, CODE, "800" + attempt).verdict);
        }
        Assert.assertTrue(guard.authorize(source, CODE, "8004").isBlocked());
    }

    @Test
    public void repeatingOneWrongCodeCountsAsASingleAttempt() throws Exception {
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(new FakeClock());
        InetAddress source = ipv4(192, 168, 1, 20);

        for (int attempt = 0; attempt < 50; attempt++) {
            Assert.assertEquals(WebClipboardPairingGuard.Verdict.REJECTED,
                    guard.authorize(source, CODE, "9999").verdict);
        }

        Assert.assertTrue(guard.authorize(source, CODE, CODE).isAuthorized());
    }

    @Test
    public void emptyOrMissingCodeIsRefusedWithoutCounting() throws Exception {
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(new FakeClock());
        InetAddress source = ipv4(192, 168, 1, 20);

        for (int attempt = 0; attempt < 20; attempt++) {
            Assert.assertEquals(WebClipboardPairingGuard.Verdict.REJECTED,
                    guard.authorize(source, CODE, attempt % 2 == 0 ? null : "   ").verdict);
        }

        Assert.assertTrue(guard.authorize(source, CODE, CODE).isAuthorized());
    }

    @Test
    public void malformedAndOversizedCodesCountAsWrongAttempts() throws Exception {
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(new FakeClock());
        InetAddress source = ipv4(192, 168, 1, 20);
        String oversized = "9".repeat(5_000);

        guard.authorize(source, CODE, "12");
        guard.authorize(source, CODE, "12 34");
        guard.authorize(source, CODE, "12é34");
        guard.authorize(source, CODE, oversized);
        // A second oversized value is the same attempt, however long it is.
        guard.authorize(source, CODE, oversized + "9");
        Assert.assertEquals(WebClipboardPairingGuard.Verdict.REJECTED,
                guard.authorize(source, CODE, oversized).verdict);

        Assert.assertTrue(guard.authorize(source, CODE, "0000").isBlocked());
    }

    @Test
    public void correctCodeDoesNotClearEarlierWrongAttempts() throws Exception {
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(new FakeClock());
        InetAddress source = ipv4(192, 168, 1, 20);

        // A paired browser behind the same address keeps sending the correct code. That must
        // not hand the guesser next to it a fresh set of attempts.
        for (int attempt = 0; attempt < 4; attempt++) {
            Assert.assertEquals(WebClipboardPairingGuard.Verdict.REJECTED,
                    guard.authorize(source, CODE, "900" + attempt).verdict);
            Assert.assertTrue(guard.authorize(source, CODE, CODE).isAuthorized());
        }

        Assert.assertTrue(guard.authorize(source, CODE, "9004").isBlocked());
        Assert.assertTrue(guard.authorize(source, CODE, CODE).isBlocked());
    }

    @Test
    public void wrongAttemptsAreKeptUntilTheSourceHasBeenQuietForTheMemoryTime()
            throws Exception {
        FakeClock clock = new FakeClock();
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        InetAddress source = ipv4(192, 168, 1, 20);

        for (int attempt = 0; attempt < 4; attempt++) {
            guard.authorize(source, CODE, "900" + attempt);
        }
        clock.advance(WebClipboardPairingGuard.FAILURE_MEMORY_MS - 1L);

        Assert.assertTrue(guard.authorize(source, CODE, "9004").isBlocked());
    }

    @Test
    public void wrongAttemptsAreForgottenAfterTheMemoryTimeWithoutAnotherOne() throws Exception {
        FakeClock clock = new FakeClock();
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        InetAddress source = ipv4(192, 168, 1, 20);

        for (int attempt = 0; attempt < 4; attempt++) {
            guard.authorize(source, CODE, "900" + attempt);
        }
        clock.advance(WebClipboardPairingGuard.FAILURE_MEMORY_MS);

        for (int attempt = 0; attempt < 4; attempt++) {
            Assert.assertEquals(WebClipboardPairingGuard.Verdict.REJECTED,
                    guard.authorize(source, CODE, "800" + attempt).verdict);
        }
        Assert.assertTrue(guard.authorize(source, CODE, "8004").isBlocked());
    }

    @Test
    public void eachWrongAttemptRestartsTheMemoryTime() throws Exception {
        FakeClock clock = new FakeClock();
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        InetAddress source = ipv4(192, 168, 1, 20);

        // One guess shortly before the memory time ends keeps every earlier guess counted.
        for (int attempt = 0; attempt < 4; attempt++) {
            guard.authorize(source, CODE, "900" + attempt);
            clock.advance(WebClipboardPairingGuard.FAILURE_MEMORY_MS - 1L);
        }

        Assert.assertTrue(guard.authorize(source, CODE, "9004").isBlocked());
    }

    @Test
    public void clockSteppingBackwardsDoesNotForgetWrongAttempts() throws Exception {
        FakeClock clock = new FakeClock();
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        InetAddress source = ipv4(192, 168, 1, 20);

        for (int attempt = 0; attempt < 4; attempt++) {
            guard.authorize(source, CODE, "900" + attempt);
        }
        clock.advance(-5_000L);

        Assert.assertTrue(guard.authorize(source, CODE, "9004").isBlocked());
    }

    @Test
    public void surroundingWhitespaceIsIgnoredButTheCodeIsCaseSensitive() throws Exception {
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(new FakeClock());
        InetAddress source = ipv4(192, 168, 1, 20);

        Assert.assertTrue(guard.authorize(source, "AbCd12", "  AbCd12\n").isAuthorized());
        Assert.assertFalse(guard.authorize(source, "AbCd12", "abcd12").isAuthorized());
    }

    @Test
    public void malformedExpectedCodeNeverAuthorizes() throws Exception {
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(new FakeClock());
        InetAddress source = ipv4(192, 168, 1, 20);

        Assert.assertFalse(guard.authorize(source, "", "").isAuthorized());
        Assert.assertFalse(guard.authorize(source, "12", "12").isAuthorized());
        Assert.assertFalse(guard.authorize(source, null, "1234").isAuthorized());
    }

    @Test
    public void oneBlockedSourceDoesNotAffectAnother() throws Exception {
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(new FakeClock());
        block(guard, ipv4(192, 168, 1, 20));

        Assert.assertTrue(guard.authorize(ipv4(192, 168, 1, 21), CODE, CODE).isAuthorized());
        Assert.assertEquals(1, guard.activeBlocks().size());
        Assert.assertEquals("192.168.1.20", guard.activeBlocks().get(0).source);
        Assert.assertEquals(60, guard.activeBlocks().get(0).remainingSeconds());
    }

    @Test
    public void ipv6AddressesInOneSlash64ShareTheirAttempts() throws Exception {
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(new FakeClock());

        for (int attempt = 0; attempt < 5; attempt++) {
            guard.authorize(
                    InetAddress.getByName("2001:db8:1:2::" + Integer.toHexString(attempt + 1)),
                    CODE,
                    "900" + attempt);
        }

        Assert.assertTrue(
                guard.authorize(InetAddress.getByName("2001:db8:1:2:ffff::9"), CODE, CODE)
                        .isBlocked());
        Assert.assertTrue(
                guard.authorize(InetAddress.getByName("2001:db8:1:3::1"), CODE, CODE)
                        .isAuthorized());
    }

    @Test
    public void sourceKeyNamesIpv4AddressesAndIpv6Networks() throws Exception {
        Assert.assertEquals("192.168.1.20",
                WebClipboardPairingGuard.sourceKey(ipv4(192, 168, 1, 20)));
        Assert.assertEquals("2001:db8:1:2::/64",
                WebClipboardPairingGuard.sourceKey(InetAddress.getByName("2001:db8:1:2:3:4:5:6")));
        Assert.assertEquals("fe80:0:0:0::/64",
                WebClipboardPairingGuard.sourceKey(InetAddress.getByName("fe80::1")));
        byte[] mapped = new byte[16];
        mapped[10] = (byte) 0xFF;
        mapped[11] = (byte) 0xFF;
        mapped[12] = (byte) 192;
        mapped[13] = (byte) 168;
        mapped[14] = 1;
        mapped[15] = 20;
        Assert.assertEquals("192.168.1.20",
                WebClipboardPairingGuard.sourceKey(InetAddress.getByAddress(mapped)));
        Assert.assertEquals("unknown", WebClipboardPairingGuard.sourceKey(null));
    }

    @Test
    public void requestsWithoutAnAddressShareOneSource() throws Exception {
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(new FakeClock());

        for (int attempt = 0; attempt < 5; attempt++) {
            guard.authorize(null, CODE, "900" + attempt);
        }

        Assert.assertTrue(guard.authorize(null, CODE, CODE).isBlocked());
    }

    @Test
    public void listenerIsToldOncePerBlockWithTheWallClockTime() throws Exception {
        FakeClock clock = new FakeClock();
        clock.wallMs = 1_700_000_000_000L;
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        List<String> events = new ArrayList<>();
        guard.setBlockListener((source, blockedAtWallMs) ->
                events.add(source + "@" + blockedAtWallMs));
        InetAddress source = ipv4(10, 0, 0, 7);

        block(guard, source);
        guard.authorize(source, CODE, "7777");
        guard.authorize(source, CODE, CODE);

        Assert.assertEquals(List.of("10.0.0.7@1700000000000"), events);
    }

    @Test
    public void failingListenerDoesNotLiftTheBlock() throws Exception {
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(new FakeClock());
        guard.setBlockListener((source, blockedAtWallMs) -> {
            throw new IllegalStateException("storage unavailable");
        });
        InetAddress source = ipv4(10, 0, 0, 7);

        block(guard, source);

        Assert.assertTrue(guard.authorize(source, CODE, CODE).isBlocked());
    }

    @Test
    public void clockSteppingBackwardsNeverHoldsABlockLongerThanItsDuration() throws Exception {
        FakeClock clock = new FakeClock();
        clock.monotonicMs = 10_000_000L;
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        InetAddress source = ipv4(10, 0, 0, 7);
        block(guard, source);

        clock.monotonicMs = 1_000L;
        Assert.assertEquals(WebClipboardPairingGuard.BLOCK_DURATION_MS,
                guard.authorize(source, CODE, CODE).retryAfterMs);
        clock.advance(WebClipboardPairingGuard.BLOCK_DURATION_MS);

        Assert.assertTrue(guard.authorize(source, CODE, CODE).isAuthorized());
    }

    @Test
    public void parallelGuessesFromOneSourceNeverGetMoreThanTheLimit() throws Exception {
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(new FakeClock());
        InetAddress source = ipv4(192, 168, 1, 20);
        int guesses = 200;
        ExecutorService executor = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<WebClipboardPairingGuard.Decision>> results = new ArrayList<>();
            for (int index = 0; index < guesses; index++) {
                // The correct code is one of the guesses, well past the first five.
                String guess = index == 150 ? CODE : String.valueOf(5_000 + index);
                results.add(executor.submit(() -> {
                    start.await();
                    return guard.authorize(source, CODE, guess);
                }));
            }
            start.countDown();

            int rejected = 0;
            int authorized = 0;
            for (Future<WebClipboardPairingGuard.Decision> result : results) {
                WebClipboardPairingGuard.Decision decision = result.get(10, TimeUnit.SECONDS);
                if (decision.verdict == WebClipboardPairingGuard.Verdict.REJECTED) {
                    rejected++;
                } else if (decision.isAuthorized()) {
                    authorized++;
                }
            }

            // Either the correct code was among the first evaluated guesses, or exactly four
            // guesses were rejected before the fifth one blocked the source.
            Assert.assertTrue("rejected=" + rejected, rejected <= 2 * 4);
            Assert.assertTrue("authorized=" + authorized, authorized <= 1);
            if (authorized == 0) {
                Assert.assertEquals(4, rejected);
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void sourcesBeyondTheTrackingLimitShareOneRecord() throws Exception {
        FakeClock clock = new FakeClock();
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        for (int index = 0; index < WebClipboardPairingGuard.MAX_TRACKED_SOURCES; index++) {
            guard.authorize(ipv4(10, 1, index / 256, index % 256), CODE, "9000");
        }

        // Untracked sources are still counted: four guesses spread over four new addresses,
        // then the fifth blocks every untracked source, including one with the correct code.
        for (int attempt = 0; attempt < 4; attempt++) {
            Assert.assertEquals(WebClipboardPairingGuard.Verdict.REJECTED,
                    guard.authorize(ipv4(10, 2, 0, attempt), CODE, "800" + attempt).verdict);
        }
        Assert.assertTrue(guard.authorize(ipv4(10, 2, 0, 4), CODE, "8004").isBlocked());
        Assert.assertTrue(guard.authorize(ipv4(10, 2, 0, 5), CODE, CODE).isBlocked());

        // A tracked source keeps its own record and is not affected.
        Assert.assertTrue(guard.authorize(ipv4(10, 1, 0, 0), CODE, CODE).isAuthorized());
    }

    @Test
    public void recordsWithRememberedAttemptsAreNotDroppedToMakeRoom() throws Exception {
        FakeClock clock = new FakeClock();
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        for (int index = 0; index < WebClipboardPairingGuard.MAX_TRACKED_SOURCES; index++) {
            guard.authorize(ipv4(10, 1, index / 256, index % 256), CODE, "9000");
        }
        clock.advance(WebClipboardPairingGuard.FAILURE_MEMORY_MS - 1L);

        // The table is still full, so a newcomer is counted on the shared record: it never
        // shows up as a tracked block, and the next untracked source is blocked with it.
        block(guard, ipv4(10, 2, 0, 1));

        Assert.assertTrue(guard.activeBlocks().isEmpty());
        Assert.assertTrue(guard.authorize(ipv4(10, 2, 0, 2), CODE, CODE).isBlocked());
        // Dropping nothing means the first source still has its one wrong attempt.
        InetAddress first = ipv4(10, 1, 0, 0);
        for (int attempt = 0; attempt < 3; attempt++) {
            Assert.assertEquals(WebClipboardPairingGuard.Verdict.REJECTED,
                    guard.authorize(first, CODE, "700" + attempt).verdict);
        }
        Assert.assertTrue(guard.authorize(first, CODE, "7003").isBlocked());
    }

    @Test
    public void forgottenRecordsMakeRoomForNewSources() throws Exception {
        FakeClock clock = new FakeClock();
        WebClipboardPairingGuard guard = new WebClipboardPairingGuard(clock);
        for (int index = 0; index < WebClipboardPairingGuard.MAX_TRACKED_SOURCES; index++) {
            guard.authorize(ipv4(10, 1, index / 256, index % 256), CODE, "9000");
        }
        clock.advance(WebClipboardPairingGuard.FAILURE_MEMORY_MS);

        InetAddress newcomer = ipv4(10, 2, 0, 1);
        block(guard, newcomer);

        Assert.assertEquals(1, guard.activeBlocks().size());
        Assert.assertEquals("10.2.0.1", guard.activeBlocks().get(0).source);
        Assert.assertTrue(guard.authorize(ipv4(10, 2, 0, 2), CODE, CODE).isAuthorized());
    }

    private static void block(WebClipboardPairingGuard guard, InetAddress source) {
        for (int attempt = 0; attempt < WebClipboardPairingGuard.MAX_FAILED_ATTEMPTS; attempt++) {
            guard.authorize(source, CODE, "900" + attempt);
        }
    }

    private static InetAddress ipv4(int first, int second, int third, int fourth)
            throws Exception {
        return InetAddress.getByAddress(new byte[] {
                (byte) first, (byte) second, (byte) third, (byte) fourth});
    }

    private static final class FakeClock implements WebClipboardPairingGuard.Clock {
        private long monotonicMs = 1_000L;
        private long wallMs = 1_600_000_000_000L;

        @Override
        public synchronized long monotonicMs() {
            return monotonicMs;
        }

        @Override
        public synchronized long wallMs() {
            return wallMs;
        }

        private synchronized void advance(long deltaMs) {
            monotonicMs += deltaMs;
            wallMs += deltaMs;
        }
    }
}
