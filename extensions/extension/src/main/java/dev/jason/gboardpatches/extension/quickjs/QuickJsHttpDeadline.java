package dev.jason.gboardpatches.extension.quickjs;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

/** A read timeout restarts on each byte. Bound the entire synchronous call. */
final class QuickJsHttpDeadline {
    interface Request<T> {
        T run(QuickJsHttpDeadline deadline) throws IOException;
    }

    // Leave capacity for fallback calls while cancelled connections unwind.
    private static final ThreadPoolExecutor WORKERS = new ThreadPoolExecutor(
            0, 4, 30, TimeUnit.SECONDS, new SynchronousQueue<>(), task -> {
                Thread thread = new Thread(task, "quickjs-http");
                thread.setDaemon(true);
                return thread;
            });
    static final class Busy extends IOException {
        Busy(RejectedExecutionException cause) { super("HTTP workers busy", cause); }
    }

    // disconnect() can block behind an active read. Never run it on the script worker.
    private static final ThreadPoolExecutor CLEANUP = new ThreadPoolExecutor(
            0, 2, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(4), task -> {
                Thread thread = new Thread(task, "quickjs-http-close");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.DiscardPolicy());
    private static final Runnable CANCELLED = () -> {};
    private final AtomicReference<Runnable> disconnect = new AtomicReference<>();

    private QuickJsHttpDeadline() {}

    void onCancel(Runnable close) throws IOException {
        if (!disconnect.compareAndSet(null, close)) {
            close.run();
            throw new SocketTimeoutException("HTTP request cancelled");
        }
    }

    static <T> T execute(QuickJsHttpCall call, Request<T> request) throws IOException {
        if (Thread.currentThread().isInterrupted()) throw new IOException("HTTP request interrupted");
        long end = call.startedNs + TimeUnit.MILLISECONDS.toNanos(call.timeoutMs);
        if (end - System.nanoTime() <= 0) throw new SocketTimeoutException("HTTP request timed out");
        QuickJsHttpDeadline deadline = new QuickJsHttpDeadline();
        Future<T> task;
        try {
            task = WORKERS.submit(() -> {
                if (end - System.nanoTime() <= 0) throw new SocketTimeoutException("HTTP request timed out");
                T result = request.run(deadline);
                if (end - System.nanoTime() <= 0) throw new SocketTimeoutException("HTTP request timed out");
                return result;
            });
        } catch (RejectedExecutionException busy) {
            throw new Busy(busy);
        }
        try {
            return task.get(end - System.nanoTime(), TimeUnit.NANOSECONDS);
        } catch (ExecutionException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof IOException io) {
                throw io;
            }
            if (cause instanceof Error error) throw error;
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IOException("HTTP request failed", cause);
        } catch (InterruptedException interrupted) {
            deadline.cancel(task);
            Thread.currentThread().interrupt();
            throw new IOException("HTTP request interrupted", interrupted);
        } catch (TimeoutException expired) {
            deadline.cancel(task);
            throw new SocketTimeoutException("HTTP request timed out");
        }
    }

    private void cancel(Future<?> task) {
        Runnable close = disconnect.getAndSet(CANCELLED);
        task.cancel(true);
        if (close != null) CLEANUP.execute(close);
    }
}
