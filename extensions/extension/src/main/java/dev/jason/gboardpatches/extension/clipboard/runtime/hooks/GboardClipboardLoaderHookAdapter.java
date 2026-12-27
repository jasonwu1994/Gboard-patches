package dev.jason.gboardpatches.extension.clipboard;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

final class GboardClipboardLoaderHookAdapter {
    private final GboardClipboardRuntimeSupport support;
    private final GboardClipboardRetentionFeature retentionFeature;

    GboardClipboardLoaderHookAdapter(GboardClipboardRuntimeSupport support,
            GboardClipboardRetentionFeature retentionFeature) {
        this.support = support;
        this.retentionFeature = retentionFeature;
    }

    Object maybeBuildLoaderResult(Object receiver) {
        return support.runSafely("build custom clipboard loader result", () -> {
            if (receiver == null) {
                return null;
            }
            GboardClipboardRuntimeSupport.ReflectionHandles handles =
                    support.reflectionHandles(receiver.getClass().getClassLoader());
            Context context = support.loaderContext(handles, receiver);
            if (context == null) {
                return null;
            }
            support.registerApplicationContext(context);
            GboardClipboardRuntimeSupport.RuntimeSettings settings = support.runtimeSettings();
            return settings.enabled ? buildCustomLoaderResult(handles, context, settings) : null;
        }, null);
    }

    private ArrayList<Object> buildCustomLoaderResult(
            GboardClipboardRuntimeSupport.ReflectionHandles handles,
            Context context, GboardClipboardRuntimeSupport.RuntimeSettings settings) throws Throwable {
        long cutoff = retentionFeature.effectiveVisibleCutoff(
                System.currentTimeMillis(), settings.clipboardTtlMs,
                support.readLastVisibleTimestamp(handles, context));
        GboardClipboardRuntimeSupport.ClipSections sections =
                splitClipSections(handles, queryClips(handles, context, cutoff));
        int recentLimit = GboardClipboardCountPolicy.recentLimit(
                sections.recent.size(), settings.clipboardMaxCount);
        List<Object> visibleRecent = new ArrayList<>(sections.recent.subList(0, recentLimit));
        if (!visibleRecent.isEmpty()) {
            support.writeLastVisibleTimestamp(handles, context,
                    support.clipTimestamp(handles, visibleRecent.get(visibleRecent.size() - 1)));
        }

        boolean primaryInserted = false;
        long primaryTimestamp = support.readPrimaryTimestamp(handles, context);
        if (primaryTimestamp > 0L && !containsTimestamp(handles, visibleRecent, primaryTimestamp)) {
            Object primaryClip = firstRecentClip(handles,
                    queryByTimestamp(handles, context, primaryTimestamp));
            if (primaryClip != null) {
                visibleRecent.add(primaryClip);
                primaryInserted = true;
            }
        }

        ArrayList<Object> result = new ArrayList<Object>(
                3 + visibleRecent.size() + sections.pinned.size() + sections.special.size());
        result.add(handles.recentHeader);
        result.addAll(visibleRecent);
        result.add(handles.pinnedHeader);
        result.addAll(sections.pinned);
        result.add(handles.specialHeader);
        result.addAll(sections.special);
        support.logInfo(GboardClipboardRuntimeSupport.LOG_PREFIX + " loader#"
                + support.loaderInvocationCount.incrementAndGet()
                + " cutoff=" + cutoff
                + ", overrideVisibleMax=" + settings.clipboardMaxCount
                + ", overrideRecentCount=" + visibleRecent.size()
                + ", overridePinnedCount=" + sections.pinned.size()
                + ", overrideSpecialCount=" + sections.special.size()
                + ", primaryInserted=" + primaryInserted);
        return result;
    }

    private List<Object> queryClips(GboardClipboardRuntimeSupport.ReflectionHandles handles,
            Context context, long cutoff) throws Throwable {
        String[] selectionArgs = new String[] { Long.toString(cutoff) };
        List<Object> result = (List<Object>) handles.queryClipsMethod.invoke(
                null,
                context,
                GboardClipboardRuntimeSupport.STOCK_SELECTION_RECENT_PINNED_SPECIAL,
                selectionArgs,
                GboardClipboardRuntimeSupport.SORT_TIMESTAMP_DESC);
        return result == null ? new ArrayList<Object>() : new ArrayList<Object>(result);
    }

    private List<Object> queryByTimestamp(GboardClipboardRuntimeSupport.ReflectionHandles handles,
            Context context, long timestamp) throws Throwable {
        List<Object> result = (List<Object>) handles.queryClipsMethod.invoke(
                null,
                context,
                GboardClipboardRuntimeSupport.SELECTION_TIMESTAMP_EQUALS,
                new String[] { Long.toString(timestamp) },
                null);
        return result == null ? new ArrayList<Object>() : new ArrayList<Object>(result);
    }

    // A pinned or special primary clip already shows in its own section; adding it to recent
    // puts the same clip in the list twice.
    private Object firstRecentClip(GboardClipboardRuntimeSupport.ReflectionHandles handles,
            List<Object> clips) throws Throwable {
        for (Object clip : clips) {
            if (clip != null && !support.isPinned(handles, clip)
                    && !support.isSpecial(handles, clip)) {
                return clip;
            }
        }
        return null;
    }

    private GboardClipboardRuntimeSupport.ClipSections splitClipSections(
            GboardClipboardRuntimeSupport.ReflectionHandles handles, List<Object> clips)
            throws Throwable {
        List<Object> recent = new ArrayList<Object>();
        List<Object> pinned = new ArrayList<Object>();
        List<Object> special = new ArrayList<Object>();
        for (Object clip : clips) {
            if (clip == null || clip == handles.recentHeader || clip == handles.pinnedHeader
                    || clip == handles.specialHeader) {
                continue;
            }
            if (support.isPinned(handles, clip)) {
                pinned.add(clip);
            } else if (support.isSpecial(handles, clip)) {
                special.add(clip);
            } else {
                recent.add(clip);
            }
        }
        return new GboardClipboardRuntimeSupport.ClipSections(recent, pinned, special);
    }

    private boolean containsTimestamp(GboardClipboardRuntimeSupport.ReflectionHandles handles,
            List<Object> clips, long timestamp) throws Throwable {
        for (Object clip : clips) {
            if (support.clipTimestamp(handles, clip) == timestamp) {
                return true;
            }
        }
        return false;
    }
}
