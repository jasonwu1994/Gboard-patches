package dev.jason.gboardpatches.extension.toprowswipe;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Do not let a queued editor, clipboard or intent operation outlive the waiting worker. */
final class QuickJsUiCall {
    private QuickJsUiCall() {}

    static <T> T invoke(QuickJsRun.Clock clock, long timeoutMs, long maxWaitMs, Callable<T> task) {
        Thread worker = Thread.currentThread();
        long remaining = TimeUnit.MILLISECONDS.toNanos(timeoutMs) - clock.elapsed();
        long wait = Math.min(remaining, TimeUnit.MILLISECONDS.toNanos(maxWaitMs));
        long deadline = System.nanoTime() + wait;
        FutureTask<T> pending = new FutureTask<>(() -> {
            if (worker.isInterrupted() || System.nanoTime() - deadline >= 0) {
                throw new IllegalStateException("Host UI call expired");
            }
            return task.call();
        });
        Handler main = new Handler(Looper.getMainLooper());
        try {
            if (wait <= 0) throw new TimeoutException();
            if (worker.isInterrupted()) throw new InterruptedException();
            if (Looper.myLooper() == main.getLooper()) pending.run();
            else if (!main.post(pending)) throw new IllegalStateException("Host UI unavailable");
            return pending.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException expired) {
            throw new IllegalStateException("Host UI call timed out", expired);
        } catch (InterruptedException interrupted) {
            worker.interrupt();
            throw new IllegalStateException("Host UI call interrupted", interrupted);
        } catch (ExecutionException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof RuntimeException error) throw error;
            throw new IllegalStateException("Host UI call failed", cause);
        } finally {
            if (pending.cancel(false)) main.removeCallbacks(pending);
        }
    }
}
