package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

import org.junit.After;
import org.junit.Test;

public class QuickJsRunTest {
    private final java.util.concurrent.ExecutorService workers = Executors.newSingleThreadExecutor();
    private final java.util.concurrent.ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private final BlockingQueue<IntConsumer> questions = new LinkedBlockingQueue<>();
    private final QuickJsRun.Clock clock = new QuickJsRun.Clock();
    private final AtomicInteger closed = new AtomicInteger();
    private final AtomicInteger dismissed = new AtomicInteger();
    private final List<Integer> steps = new ArrayList<>();
    private final QuickJsRun.Program<String> program = new QuickJsRun.Program<>() {
        @Override public QuickJsRun.Step<String> step(int answer) {
            steps.add(answer);
            if (steps.size() == 3) return new QuickJsRun.Step<>("done", null);
            return new QuickJsRun.Step<>(null,
                    new QuickJsSession.Panel("choice", "", "", List.of("A", "B")));
        }
        @Override public void close() { closed.incrementAndGet(); }
    };

    @Test public void cleanupFailuresCannotStrandAnAbortedScript() throws Exception {
        var broken = new QuickJsRun.Program<String>() {
            @Override public QuickJsRun.Step<String> step(int answer) throws Exception {
                return program.step(answer);
            }
            @Override public void close() {
                closed.incrementAndGet();
                throw new LinkageError("dispose unavailable");
            }
        };
        var run = new QuickJsRun<>(workers, timer, Runnable::run, (data, reply) -> {
            questions.add(reply);
            return () -> { throw new AssertionError("detached window"); };
        }, broken, clock, 2000, 5000);
        run.start();
        var reply = questions.poll(3, TimeUnit.SECONDS);
        assertNotNull(reply);
        run.cancel();
        reply.accept(1);
        assertTrue(run.result.isCancelled());
        assertEquals(1, closed.get());
        assertEquals(List.of(-1), steps);
    }

    @Test public void failedDisposalStillCompletesTheResult() throws Exception {
        var broken = new QuickJsRun.Program<String>() {
            @Override public QuickJsRun.Step<String> step(int answer) {
                return new QuickJsRun.Step<>("done", null);
            }
            @Override public void close() { throw new LinkageError("dispose unavailable"); }
        };
        var run = new QuickJsRun<>(workers, timer, Runnable::run, null, broken, clock, 2000, 5000);
        run.start();
        var failure = assertThrows(ExecutionException.class, () -> run.result.get(2, TimeUnit.SECONDS));
        assertTrue(failure.getCause() instanceof LinkageError);
    }

    @After public void shutdown() {
        workers.shutdownNow();
        timer.shutdownNow();
    }

    private QuickJsRun<String> start(long waitMs) {
        var run = new QuickJsRun<>(workers, timer, Runnable::run, (data, reply) -> {
            questions.add(reply);
            return dismissed::incrementAndGet;
        }, program, clock, 2000, waitMs);
        run.start();
        return run;
    }

    @Test public void repliesResumeOnceAndDoNotHoldTheOnlyWorkerOrSpendScriptTime() throws Exception {
        var run = start(5000);
        var first = questions.poll(3, TimeUnit.SECONDS);
        assertNotNull(first);
        long paused = clock.elapsed();
        assertTrue(workers.submit(() -> true).get(1, TimeUnit.SECONDS));
        assertEquals(paused, clock.elapsed());
        first.accept(1);
        var second = questions.poll(3, TimeUnit.SECONDS);
        assertNotNull(second);
        first.accept(0);
        second.accept(QuickJsRun.CANCEL);
        assertEquals("done", run.result.get(3, TimeUnit.SECONDS));
        second.accept(1);
        run.cancel();
        assertEquals(List.of(-1, 1, -1), steps);
        assertEquals(1, closed.get());
    }

    @Test public void aDetachedPanelAbortsInsteadOfResumingTheScript() throws Exception {
        var run = start(5000);
        var reply = questions.poll(3, TimeUnit.SECONDS);
        assertNotNull(reply);
        reply.accept(QuickJsRun.ABORT);
        reply.accept(0);
        assertTrue(run.result.isCancelled());
        assertEquals(List.of(-1), steps);
        assertEquals(1, closed.get());
        assertEquals(0, dismissed.get());
    }

    @Test public void unansweredRequestExpiresAndIgnoresLateTaps() throws Exception {
        var run = start(100);
        var reply = questions.poll(3, TimeUnit.SECONDS);
        assertNotNull(reply);
        var error = assertThrows(ExecutionException.class, () -> run.result.get(3, TimeUnit.SECONDS));
        assertTrue(error.getCause() instanceof TimeoutException);
        reply.accept(0);
        assertEquals(List.of(-1), steps);
        assertEquals(1, closed.get());
        assertEquals(1, dismissed.get());
    }

    @Test public void lateTapCannotBeatAnOverdueAlarmOnABusyTimerThread() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        timer.submit(() -> { release.await(); return null; });
        try {
            var run = start(50);
            var reply = questions.poll(3, TimeUnit.SECONDS);
            assertNotNull(reply);
            Thread.sleep(90);
            reply.accept(0);
            assertTrue(run.result.isCompletedExceptionally());
            assertTrue(assertThrows(ExecutionException.class, run.result::get).getCause() instanceof TimeoutException);
            assertEquals(List.of(-1), steps);
        } finally {
            release.countDown();
        }
    }

    @Test public void cancellationNeverFreesAnExecutingContext() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        var blocked = new QuickJsRun.Program<String>() {
            @Override public QuickJsRun.Step<String> step(int answer) {
                entered.countDown();
                while (true) {
                    try { release.await(); break; }
                    catch (InterruptedException interrupted) { /* simulate an in-flight native call */ }
                }
                return new QuickJsRun.Step<>("late", null);
            }
            @Override public void close() { closed.incrementAndGet(); }
        };
        var run = new QuickJsRun<>(workers, timer, Runnable::run, null, blocked, clock, 2000, 1000);
        run.start();
        try {
            assertTrue(entered.await(3, TimeUnit.SECONDS));
            run.cancel();
            assertEquals(0, closed.get());
        } finally {
            release.countDown();
        }
        assertTrue(run.result.isCancelled());
        assertEquals(1, (int) workers.submit(closed::get).get(3, TimeUnit.SECONDS));
    }
}
