package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.DialogInterface;
import android.util.Log;
import android.view.View;
import android.widget.CompoundButton;

/**
 * Crash boundary for Snippets &amp; Scripts settings UI callbacks. The settings screens run inside
 * the keyboard process, so a failing dialog or view callback is logged and dropped instead of
 * taking the keyboard down with it.
 */
public final class GboardTopRowSwipeUiSafety {
    private static final String TAG = "GboardPatches";

    private GboardTopRowSwipeUiSafety() {
    }

    public static void run(String operation, Runnable action) {
        if (action == null) {
            return;
        }
        try {
            action.run();
        } catch (Throwable failure) {
            logFailure(operation, failure);
        }
    }

    public static Runnable runnable(String operation, Runnable action) {
        return action == null ? null : () -> run(operation, action);
    }

    public static View.OnClickListener click(String operation, View.OnClickListener listener) {
        return listener == null ? null : view -> run(operation, () -> listener.onClick(view));
    }

    public static CompoundButton.OnCheckedChangeListener checkedChange(
            String operation, CompoundButton.OnCheckedChangeListener listener) {
        return listener == null ? null
                : (button, checked) -> run(operation, () -> listener.onCheckedChanged(button, checked));
    }

    public static View.OnLongClickListener longClick(
            String operation, View.OnLongClickListener listener) {
        return listener == null ? null : view -> {
            try {
                return listener.onLongClick(view);
            } catch (Throwable failure) {
                logFailure(operation, failure);
                return false;
            }
        };
    }

    public static View.OnTouchListener touch(String operation, View.OnTouchListener listener) {
        return listener == null ? null : (view, event) -> {
            try {
                return listener.onTouch(view, event);
            } catch (Throwable failure) {
                logFailure(operation, failure);
                return false;
            }
        };
    }

    public static DialogInterface.OnClickListener dialogClick(
            String operation, DialogInterface.OnClickListener listener) {
        return listener == null ? null
                : (dialog, which) -> run(operation, () -> listener.onClick(dialog, which));
    }

    public static DialogInterface.OnShowListener show(
            String operation, DialogInterface.OnShowListener listener) {
        return listener == null ? null : dialog -> run(operation, () -> listener.onShow(dialog));
    }

    public static DialogInterface.OnDismissListener dismiss(
            String operation, DialogInterface.OnDismissListener listener) {
        return listener == null ? null
                : dialog -> run(operation, () -> listener.onDismiss(dialog));
    }

    static android.view.MenuItem.OnMenuItemClickListener menu(
            String operation, android.view.MenuItem.OnMenuItemClickListener listener) {
        return item -> {
            try {
                return listener.onMenuItemClick(item);
            } catch (Throwable failure) {
                logFailure(operation, failure);
                return false;
            }
        };
    }

    static android.widget.TextView.OnEditorActionListener editorAction(
            String operation, android.widget.TextView.OnEditorActionListener listener) {
        return (view, action, event) -> {
            try {
                return listener.onEditorAction(view, action, event);
            } catch (Throwable failure) {
                logFailure(operation, failure);
                return false;
            }
        };
    }

    static View.OnFocusChangeListener focus(String operation, View.OnFocusChangeListener listener) {
        return (view, focused) -> run(operation, () -> listener.onFocusChange(view, focused));
    }

    static android.widget.AdapterView.OnItemClickListener itemClick(
            String operation, android.widget.AdapterView.OnItemClickListener listener) {
        return (parent, view, index, id) -> run(operation,
                () -> listener.onItemClick(parent, view, index, id));
    }

    private static void logFailure(String operation, Throwable failure) {
        try {
            Log.w(TAG, "Snippets & Scripts UI callback failed: " + operation, failure);
        } catch (Throwable ignored) {
        }
    }
}
