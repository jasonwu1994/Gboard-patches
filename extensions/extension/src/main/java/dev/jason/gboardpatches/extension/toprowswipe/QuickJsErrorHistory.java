package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.os.Bundle;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** The settings process owns the file. The keyboard can only submit individual failures. */
public final class QuickJsErrorHistory {
    public static final String APPEND = "append_snippets_js_error";
    static final long WINDOW_MS = TimeUnit.HOURS.toMillis(24);
    static final int MAX_ENTRIES = 100;
    private static final int VERSION = 2;
    private static final ThreadPoolExecutor IO = new ThreadPoolExecutor(0, 1, 30,
            TimeUnit.SECONDS, new ArrayBlockingQueue<>(MAX_ENTRIES), task -> {
                Thread thread = new Thread(task, "quickjs-diagnostics");
                thread.setDaemon(true);
                return thread;
            });

    private QuickJsErrorHistory() {}

    static boolean execute(Runnable task) {
        try {
            IO.execute(task);
            return true;
        } catch (java.util.concurrent.RejectedExecutionException busy) {
            return false;
        }
    }

    static final class Entry {
        final long time;
        final boolean test;
        final String action;
        final String error;
        final String globalId;
        final long elapsedMs;
        final long timeoutMs;

        Entry(long time, boolean test, String action, String error, long elapsedMs, long timeoutMs) {
            this(time, test, action, error, "", elapsedMs, timeoutMs);
        }

        Entry(long time, boolean test, String action, String error, String globalId,
                long elapsedMs, long timeoutMs) {
            this.globalId = globalId != null && globalId.matches("[a-zA-Z0-9_-]{1,64}")
                    ? globalId : "";
            this.time = time;
            this.test = test;
            this.action = QuickJsErrorDetails.redact(action == null ? "" : action, 96);
            this.error = error.length() > 512 ? error.substring(0, 512) : error;
            this.elapsedMs = Math.max(0, elapsedMs);
            this.timeoutMs = Math.max(0, timeoutMs);
        }

        boolean current(long now) {
            return time <= now && time > now - WINDOW_MS;
        }

        Bundle toBundle() {
            Bundle data = new Bundle();
            data.putLong("time", time);
            data.putString("action", action);
            data.putString("error", error);
            data.putString("globalId", globalId);
            data.putLong("elapsed", elapsedMs);
            data.putLong("timeout", timeoutMs);
            return data;
        }
    }

    public static void appendKeyboardError(Context context, Bundle data) {
        if (data == null) {
            return;
        }
        String error = data.getString("error");
        if (error == null || error.isBlank() || error.length() > 512) {
            return;
        }
        append(context, new Entry(data.getLong("time"), false, data.getString("action"),
                error, data.getString("globalId"), data.getLong("elapsed"), data.getLong("timeout")));
    }

    private static Path file(Context context) {
        return context.getNoBackupFilesDir().toPath().resolve("snippets-errors.bin");
    }

    static synchronized void append(Context context, Entry entry) {
        try {
            long now = System.currentTimeMillis();
            if (!entry.current(now)) {
                return;
            }
            Path file = file(context);
            List<Entry> entries = load(file, now);
            int index = 0;
            while (index < entries.size() && entries.get(index).time > entry.time) {
                index++;
            }
            entries.add(index, entry);
            write(file, entries.subList(0, Math.min(MAX_ENTRIES, entries.size())));
        } catch (IOException | RuntimeException ignored) {
            // Diagnostics must not change the outcome of the script or leak data to logs.
        }
    }

    static synchronized List<Entry> read(Context context) throws IOException {
        return load(file(context), System.currentTimeMillis());
    }

    static synchronized void clear(Context context) throws IOException {
        Path file = file(context);
        Files.deleteIfExists(file);
        Files.deleteIfExists(temporary(file));
    }

    private static Path temporary(Path file) {
        return file.resolveSibling("snippets-errors.tmp");
    }

    private static List<Entry> load(Path file, long now) throws IOException {
        List<Entry> entries = new ArrayList<>();
        int count;
        Files.deleteIfExists(temporary(file));
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(file)))) {
            int version = in.readInt();
            if (version != 1 && version != VERSION) {
                throw new java.io.StreamCorruptedException("Invalid history version");
            }
            count = in.readInt();
            if (count < 0 || count > MAX_ENTRIES) {
                throw new java.io.StreamCorruptedException("Invalid history size");
            }
            for (int i = 0; i < count; i++) {
                Entry entry = new Entry(in.readLong(), in.readBoolean(), in.readUTF(),
                        in.readUTF(), version >= 2 ? in.readUTF() : "", in.readLong(), in.readLong());
                if (entry.current(now)) {
                    entries.add(entry);
                }
            }
        } catch (NoSuchFileException missing) {
            return entries;
        } catch (java.io.EOFException | java.io.UTFDataFormatException
                | java.io.StreamCorruptedException corrupt) {
            Files.deleteIfExists(file);
            return new ArrayList<>();
        }
        if (entries.size() != count) {
            write(file, entries);
        }
        return entries;
    }

    private static void write(Path file, List<Entry> entries) throws IOException {
        if (entries.isEmpty()) {
            Files.deleteIfExists(file);
            return;
        }
        Path temporary = temporary(file);
        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(Files.newOutputStream(temporary)))) {
            out.writeInt(VERSION);
            out.writeInt(entries.size());
            for (Entry entry : entries) {
                out.writeLong(entry.time);
                out.writeBoolean(entry.test);
                out.writeUTF(entry.action);
                out.writeUTF(entry.error);
                out.writeUTF(entry.globalId);
                out.writeLong(entry.elapsedMs);
                out.writeLong(entry.timeoutMs);
            }
        }
        Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING);
    }
}
