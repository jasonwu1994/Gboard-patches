package dev.jason.gboardpatches.extension.clipboard;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

final class GboardClipboardPruneHookAdapter {
    private final GboardClipboardRuntimeSupport support;
    private final GboardClipboardRetentionFeature retentionFeature;

    GboardClipboardPruneHookAdapter(GboardClipboardRuntimeSupport support,
            GboardClipboardRetentionFeature retentionFeature) {
        this.support = support;
        this.retentionFeature = retentionFeature;
    }

    boolean handleCustomPrune(Object receiver) {
        if (receiver == null) {
            return false;
        }
        // Stock cleanup can delete pinned rows. Never retry it on a failed query,
        // cursor close or partial write. Only an explicit opt-out uses stock.
        return support.runSafely("run custom clipboard prune", () -> {
            GboardClipboardRuntimeSupport.ReflectionHandles handles =
                    support.reflectionHandles(receiver.getClass().getClassLoader());
            Context context = support.pruneContext(handles, receiver);
            if (context == null) {
                return Boolean.TRUE;
            }
            support.registerApplicationContext(context);
            GboardClipboardRuntimeSupport.RuntimeSettings settings = support.runtimeSettings();
            if (!settings.enabled) {
                return Boolean.FALSE;
            }
            if (!handles.dataHandlerDisabledField.getBoolean(receiver)) {
                runCustomPrune(handles, receiver, context, settings);
            }
            return Boolean.TRUE;
        }, Boolean.TRUE);
    }

    private void runCustomPrune(GboardClipboardRuntimeSupport.ReflectionHandles handles,
            Object dataHandler, Context context,
            GboardClipboardRuntimeSupport.RuntimeSettings settings) throws Throwable {
        Uri clipboardUri = support.createClipboardUri(handles, context);
        if (clipboardUri == null) {
            return;
        }

        long primaryTimestamp = support.readPrimaryTimestamp(handles, context);
        List<Long> expiredIds = new ArrayList<>();
        List<Long> overflowIds = new ArrayList<>();
        if (settings.clipboardTtlMs >= 0L) {
            long cutoff = System.currentTimeMillis() - settings.clipboardTtlMs;
            try (Cursor cursor = support.queryItemTypeCursor(handles, dataHandler, clipboardUri, 0)) {
                retentionFeature.collectExpiredUnpinnedIds(handles, dataHandler, cursor,
                        cutoff, primaryTimestamp, expiredIds);
            }
            deleteClipIds(handles, context, expiredIds);
        }
        if (settings.clipboardMaxCount >= 0) {
            try (Cursor cursor = support.queryItemTypeCursor(handles, dataHandler, clipboardUri, 0)) {
                int count = support.requireCursorCount(cursor);
                int keep = GboardClipboardCountPolicy.recentLimit(count, settings.clipboardMaxCount);
                if (keep < count) {
                    collectOverflowUnpinnedIds(handles, dataHandler, cursor, keep,
                            primaryTimestamp, overflowIds);
                }
            }
            deleteClipIds(handles, context, overflowIds);
        }

        int totalCountAfter = support.queryCursorCount(context, clipboardUri);
        Object countField = handles.dataHandlerCountField.get(dataHandler);
        if (countField instanceof AtomicInteger) {
            ((AtomicInteger) countField).set(totalCountAfter);
        }
        support.logInfo(GboardClipboardRuntimeSupport.LOG_PREFIX + " prune#"
                + support.pruneInvocationCount.incrementAndGet()
                + " maxRecent=" + settings.clipboardMaxCount
                + ", expired=" + expiredIds.size()
                + ", overflow=" + overflowIds.size()
                + ", total=" + totalCountAfter);
    }

    private void collectOverflowUnpinnedIds(
            GboardClipboardRuntimeSupport.ReflectionHandles handles,
            Object dataHandler,
            Cursor cursor,
            int retainCount,
            long primaryTimestamp,
            List<Long> out) throws Throwable {
        int idColumn = cursor.getColumnIndexOrThrow("_id");
        int timestampColumn = cursor.getColumnIndexOrThrow("timestamp");
        cursor.moveToFirst();
        int kept = 0;
        while (!cursor.isAfterLast()) {
            long timestamp = cursor.getLong(timestampColumn);
            if (kept < retainCount || timestamp == primaryTimestamp) {
                kept++;
            } else {
                handles.dataHandlerCleanupCursorMethod.invoke(dataHandler, cursor);
                out.add(Long.valueOf(cursor.getLong(idColumn)));
            }
            cursor.moveToNext();
        }
    }

    private void deleteClipIds(GboardClipboardRuntimeSupport.ReflectionHandles handles,
            Context context, List<Long> ids) throws Throwable {
        if (ids.isEmpty()) {
            return;
        }
        handles.deleteClipsMethod.invoke(null, context, ids);
    }
}
