package dev.jason.gboardpatches.extension.showallemoji;

import android.content.Context;

import java.io.File;
import java.io.IOException;

/**
 * Keeps Gboard's stored emoji lists in step with the setting.
 *
 * <p>Gboard filters its emoji lists once and reuses the stored result. A small marker file records
 * which mode the stored lists were built with; they are dropped when the mode changes. The marker
 * lives in device protected storage, so the mode is also known before the first unlock.
 */
final class GboardEmojiListCache {
    static final String LIST_DIRECTORY_PREFIX = "BundledEmojiListLoader";
    static final String MARKER_FILE = "patches_show_all_emoji";
    private static final int MAX_DIRECTORY_DEPTH = 2;

    private GboardEmojiListCache() {
    }

    static boolean isMarkedShowAll(Context context) {
        return marker(context).isFile();
    }

    /** Returns false when the stored lists could not be replaced; the next start tries again. */
    static boolean applyMode(Context context, boolean showAll) {
        File marker = marker(context);
        if (marker.isFile() == showAll) {
            return true;
        }
        boolean cleared = deleteLists(context.createDeviceProtectedStorageContext().getCacheDir(),
                MAX_DIRECTORY_DEPTH);
        cleared &= deleteLists(context.getCacheDir(), MAX_DIRECTORY_DEPTH);
        if (!cleared) {
            return false;
        }
        if (!showAll) {
            return marker.delete();
        }
        try {
            return marker.createNewFile() || marker.isFile();
        } catch (IOException unavailable) {
            return false;
        }
    }

    private static File marker(Context context) {
        return new File(context.createDeviceProtectedStorageContext().getNoBackupFilesDir(),
                MARKER_FILE);
    }

    /** Deletes only the files directly inside the emoji list directories. */
    private static boolean deleteLists(File directory, int remainingDepth) {
        File[] children = directory == null ? null : directory.listFiles(File::isDirectory);
        if (children == null) {
            return true;
        }
        boolean cleared = true;
        for (File child : children) {
            if (child.getName().startsWith(LIST_DIRECTORY_PREFIX)) {
                File[] lists = child.listFiles(File::isFile);
                if (lists != null) {
                    for (File list : lists) {
                        cleared &= list.delete() || !list.exists();
                    }
                }
            } else if (remainingDepth > 1) {
                cleared &= deleteLists(child, remainingDepth - 1);
            }
        }
        return cleared;
    }
}
