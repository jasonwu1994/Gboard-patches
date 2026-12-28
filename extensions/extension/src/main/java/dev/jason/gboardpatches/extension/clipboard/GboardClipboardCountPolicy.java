package dev.jason.gboardpatches.extension.clipboard;

import java.util.List;

/** Max count applies only to recent clips. Pinned and special clips have separate sections. */
public final class GboardClipboardCountPolicy {
    private GboardClipboardCountPolicy() {
    }

    @FunctionalInterface
    public interface RecentCheck {
        boolean isRecent(Object clip) throws Throwable;
    }

    @FunctionalInterface
    public interface Removal {
        void notifyRemoved(int index) throws Throwable;
    }

    @FunctionalInterface
    public interface Refresh {
        void recount() throws Throwable;
    }

    // Pin/unpin updates the live adapter before storage. Validate the complete tail
    // before mutating it, even if the header positions alone look correct.
    public static void trimRecent(List<?> items, int recent, int maxCount,
            Object recentHeader, Object pinnedHeader, Object specialHeader,
            RecentCheck check, Removal removal, Refresh refresh) throws Throwable {
        int keep = recentLimit(recent, maxCount);
        if (keep >= recent || items == null || recent > items.size() - 3
                || items.get(0) != recentHeader || items.indexOf(pinnedHeader) != recent + 1
                || items.indexOf(specialHeader) <= recent + 1) {
            return;
        }
        for (int index = recent; index > keep; index--) {
            Object clip = items.get(index);
            if (clip == null || clip == recentHeader || !check.isRecent(clip)) {
                return;
            }
        }
        try {
            for (int index = recent; index > keep; index--) {
                items.remove(index);
                removal.notifyRemoved(index);
            }
        } finally {
            refresh.recount();
        }
    }

    public static int recentLimit(int recentCount, int maxCount) {
        return maxCount < 0 ? recentCount : Math.min(recentCount, maxCount);
    }
}
