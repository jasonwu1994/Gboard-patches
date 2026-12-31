package dev.jason.gboardpatches.extension.toprowswipe;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Serializes execution, UI replies and cancellation. No worker is parked while a panel is open. */
final class QuickJsRun<T> {
    static final int CANCEL = -1;
    static final int ABORT = -2;
    static final long INTERACTION_MS = 60_000L;

    static final class Step<T> {
        private final T result;
        private final QuickJsSession.Panel question;

        Step(T result, QuickJsSession.Panel question) {
            this.result = result;
            this.question = question;
        }

        T result() { return result; }
        QuickJsSession.Panel question() { return question; }
    }

    interface Program<T> {
        Step<T> step(int answer) throws Exception;
        void close();
    }

    interface Presenter {
        Runnable show(QuickJsSession.Panel question, IntConsumer reply);
    }

    static final class Clock {
        private final long start = System.nanoTime();
        private long pausedAt;
        private long waited;
        synchronized void pause() { pausedAt = System.nanoTime(); }
        synchronized void resume() {
            if (pausedAt != 0) waited += System.nanoTime() - pausedAt;
            pausedAt = 0;
        }
        synchronized long elapsed() {
            return (pausedAt == 0 ? System.nanoTime() : pausedAt) - start - waited;
        }
    }

    final CompletableFuture<T> result = new CompletableFuture<>();
    private final ExecutorService workers;
    private final ScheduledExecutorService timers;
    private final Consumer<Runnable> ui;
    private final Presenter presenter;
    private final Program<T> program;
    private final Clock clock;
    private final long budgetNs;
    private final long waitMs;
    private long ticket;
    private long replyDeadlineNs;
    private Future<?> worker;
    private ScheduledFuture<?> alarm;
    private Runnable dismiss;
    private boolean running;

    QuickJsRun(ExecutorService workers, ScheduledExecutorService timers, Consumer<Runnable> ui,
            Presenter presenter, Program<T> program, Clock clock, long budgetMs, long waitMs) {
        this.workers = workers;
        this.timers = timers;
        this.ui = ui;
        this.presenter = presenter;
        this.program = program;
        this.clock = clock;
        budgetNs = TimeUnit.MILLISECONDS.toNanos(budgetMs);
        this.waitMs = waitMs;
    }

    synchronized void start() {
        if (ticket == 0) submit(CANCEL);
    }

    private void submit(int answer) {
        long token = ++ticket;
        try {
            long remaining = budgetNs - clock.elapsed();
            if (remaining <= 0) {
                expire(token);
                return;
            }
            alarm = timers.schedule(() -> expire(token), remaining, TimeUnit.NANOSECONDS);
            worker = workers.submit(() -> execute(token, answer));
        } catch (Throwable unavailable) {
            end(null, unavailable);
        }
    }

    private void execute(long token, int answer) {
        synchronized (this) {
            if (ticket != token) return;
            running = true;
        }
        Step<T> next = null;
        Throwable failure = null;
        try {
            next = program.step(answer);
        } catch (Throwable error) {
            failure = error;
        }
        synchronized (this) {
            running = false;
            if (ticket != token) {
                // A timeout interrupted a worker. Only that worker can release its context.
                closeProgram(null);
                return;
            }
            worker = null;
            alarm.cancel(false);
            if (failure != null || next == null) {
                end(null, failure != null ? failure : new IllegalStateException("No script result"));
            } else if (clock.elapsed() >= budgetNs) {
                expire(token);
            } else if (next.question() == null) {
                end(next.result(), null);
            } else if (presenter == null) {
                end(null, new IllegalStateException("Interactive host unavailable"));
            } else {
                waitForReply(next.question());
            }
        }
    }

    private void waitForReply(QuickJsSession.Panel question) {
        clock.pause();
        replyDeadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(waitMs);
        long token = ++ticket;
        try {
            alarm = timers.schedule(() -> expire(token), waitMs, TimeUnit.MILLISECONDS);
            ui.accept(() -> present(token, question));
        } catch (Throwable unavailable) {
            end(null, unavailable);
        }
    }

    private synchronized void present(long token, QuickJsSession.Panel question) {
        if (token != ticket) return;
        if (System.nanoTime() - replyDeadlineNs >= 0) {
            expire(token);
            return;
        }
        try {
            Runnable close = presenter.show(question, index -> reply(token, index));
            if (token != ticket) {
                if (close != null) close.run();
            } else if (close == null) {
                cancel();
            } else {
                dismiss = close;
            }
        } catch (Throwable unavailable) {
            // This callback runs on the keyboard thread. Do not leave a suspended context behind.
            if (ticket == token) end(null, unavailable);
        }
    }

    private synchronized void reply(long token, int index) {
        if (token != ticket) return;
        // The panel closes itself on reply. Never remove a view again from its detach callback.
        dismiss = null;
        if (index == ABORT) {
            cancel();
            return;
        }
        // A delayed timer callback must not extend the interaction window.
        if (System.nanoTime() - replyDeadlineNs >= 0) {
            expire(token);
            return;
        }
        alarm.cancel(false);
        clock.resume();
        submit(index);
    }

    private synchronized void expire(long token) {
        if (ticket == token) end(null, new TimeoutException("QuickJS execution timed out"));
    }

    synchronized void cancel() {
        if (!result.isDone()) end(null, new java.util.concurrent.CancellationException());
    }

    // A release failure must not strand an awaiting editor or keep the slot busy.
    private Throwable closeProgram(Throwable failure) {
        try {
            program.close();
        } catch (Throwable cleanup) {
            if (failure == null) return cleanup;
        }
        return failure;
    }

    private void end(T value, Throwable failure) {
        ticket++;
        clock.resume();
        if (alarm != null) alarm.cancel(false);
        if (worker != null) worker.cancel(true);
        if (dismiss != null) {
            Runnable close = dismiss;
            dismiss = null;
            GboardTopRowSwipeUiSafety.run("Schedule script dismissal", () ->
                    ui.accept(GboardTopRowSwipeUiSafety.runnable("Dismiss script", close)));
        }
        if (!running) failure = closeProgram(failure);
        if (failure == null) result.complete(value);
        else result.completeExceptionally(failure);
    }
}
