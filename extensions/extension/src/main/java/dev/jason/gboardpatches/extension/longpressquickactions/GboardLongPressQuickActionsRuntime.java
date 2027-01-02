package dev.jason.gboardpatches.extension.longpressquickactions;

import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.util.Log;
import android.view.View;
import android.view.inputmethod.InputConnection;
import dev.jason.gboardpatches.extension.core.input.GboardEditorActions;
import dev.jason.gboardpatches.extension.toprowswipe.GboardQuickJsFeature;
import dev.jason.gboardpatches.extension.toprowswipe.GboardScriptUndoStack;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSettings;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class GboardLongPressQuickActionsRuntime {
    private static final String TAG = "GboardPatches";
    private static final String LOG_PREFIX = "[gboard-long-press-quick-actions] ";

    private static final Map<ClassLoader,
            WeakReference<GboardLongPressQuickActionsReflectionHandles>>
            HANDLES_BY_CLASS_LOADER = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Object, Object> PATCHED_METADATA_BY_ORIGINAL =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Object, WeakReference<Object>> ORIGINAL_METADATA_BY_PATCHED =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Object, Boolean> UNPATCHED_METADATA_MARKERS =
            Collections.synchronizedMap(new WeakHashMap<>());
    /** Patched metadata mapped to its shortcut placement: true when the shortcut is first. */
    private static final Map<Object, Boolean> PATCHED_METADATA_MARKERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static final AtomicInteger PATCH_LOG_COUNT = new AtomicInteger();
    private static final AtomicInteger SCHEDULE_LOG_COUNT = new AtomicInteger();
    private static final AtomicInteger ACTION_LOG_COUNT = new AtomicInteger();
    private static final AtomicInteger ERROR_LOG_COUNT = new AtomicInteger();

    private GboardLongPressQuickActionsRuntime() {
    }

    public static GboardLongPressQuickActionsReflectionHandles reflectionHandles(
            ClassLoader classLoader) throws Throwable {
        if (classLoader == null) {
            throw new IllegalArgumentException("Target ClassLoader is required");
        }
        synchronized (HANDLES_BY_CLASS_LOADER) {
            WeakReference<GboardLongPressQuickActionsReflectionHandles> reference =
                    HANDLES_BY_CLASS_LOADER.get(classLoader);
            GboardLongPressQuickActionsReflectionHandles cached =
                    reference == null ? null : reference.get();
            if (cached != null) {
                return cached;
            }
            GboardLongPressQuickActionsReflectionHandles created =
                    new GboardLongPressQuickActionsReflectionHandles(classLoader);
            HANDLES_BY_CLASS_LOADER.put(classLoader, new WeakReference<>(created));
            return created;
        }
    }

    public static Object maybePatchMetadata(Object metadata, View softKeyView) {
        Object candidateMetadata = metadata;
        try {
            Object globePatched = GboardGlobeDragRuntime.maybePatchMetadata(metadata, softKeyView);
            if (globePatched != null) {
                candidateMetadata = globePatched;
            }
        } catch (Throwable throwable) {
            logError("globe drag metadata patch failed", throwable);
        }
        return maybePatchMetadataWithPatcher(candidateMetadata, (candidate, shortcutFirst) -> {
            ClassLoader classLoader = candidate.getClass().getClassLoader();
            GboardLongPressQuickActionsReflectionHandles handles =
                    reflectionHandles(classLoader);
            Context context = softKeyView == null ? null : softKeyView.getContext();
            
            Object currentMetadata = candidate;
            
            // Detection for Top Row slots 1-4 (Q, W, E, R)
            String pressText = handles.extractPressText(candidate);
            int topRowIndex = -1;
            if (pressText != null && pressText.length() == 1) {
                char c = Character.toLowerCase(pressText.charAt(0));
                if (c == 'q') topRowIndex = 0;
                else if (c == 'w') topRowIndex = 1;
                else if (c == 'e') topRowIndex = 2;
                else if (c == 'r') topRowIndex = 3;
            }

            if (topRowIndex != -1) {
                // Q (index 0) gets Switch Top Row button
                if (topRowIndex == 0) {
                    GboardLongPressQuickActionsPolicy.QuickAction switchAction = 
                        new GboardLongPressQuickActionsPolicy.QuickAction(-0x27f0, 0x7f08022a, "Switch top row", 0);
                    currentMetadata = handles.insertLongPressAction(context, currentMetadata, switchAction, shortcutFirst);
                }
                
                // All 1-4 get their corresponding Slot action
                GboardLongPressQuickActionsPolicy.QuickAction slotAction = 
                    GboardLongPressQuickActionsPolicy.getSlotAction(topRowIndex);
                
                if (slotAction != null) {
                    String slotLabel = getSlotLabel(context, topRowIndex);
                    slotAction.label = slotLabel;
                    currentMetadata = handles.insertLongPressAction(context, currentMetadata, slotAction, shortcutFirst);
                }
                
                return currentMetadata != candidate ? currentMetadata : null;
            }

            if (shouldHaveToggleQuotes(candidate, handles)) {
                GboardLongPressQuickActionsPolicy.QuickAction quotesAction =
                        GboardLongPressQuickActionsPolicy.TOGGLE_QUOTES;
                Object quotesPatched = handles.insertLongPressAction(context, currentMetadata, quotesAction, shortcutFirst);
                if (quotesPatched != null) {
                    currentMetadata = quotesPatched;
                }
            }

            GboardLongPressQuickActionsPolicy.QuickAction action =
                    GboardLongPressQuickActionsPolicy.plan(
                            handles.extractKeyId(candidate),
                            handles.extractPressText(candidate),
                            handles.extractLongPressCodes(candidate));

            if (action != null) {
                Object actionPatched = handles.insertLongPressAction(context, currentMetadata, action, shortcutFirst);
                if (actionPatched != null) {
                    currentMetadata = actionPatched;
                }
            }

            if (currentMetadata != candidate) {
                logInfo(PATCH_LOG_COUNT, 30,
                        "patched longpress quick actions for keyId=0x"
                                + Integer.toHexString(handles.extractKeyId(candidate)));
                return currentMetadata;
            }
            return null;
        });
    }

    private static String getSlotLabel(Context context, int slotIndex) {
        if (context != null) {
            try {
                List<GboardTopRowSwipeSettings.SlotText> slots =
                        GboardTopRowSwipeSettings.readSlots(context);
                if (slotIndex >= 0 && slotIndex < slots.size()) {
                    String display = slots.get(slotIndex).displayText;
                    if (display != null && !display.isEmpty()) {
                        return display;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return "J" + (slotIndex + 1);
    }

    static Object maybePatchMetadataWithPatcher(Object metadata, MetadataPatcher patcher) {
        Object fallbackMetadata = metadata;
        try {
            boolean enabled = GboardLongPressQuickActionsRuntimeSettings.isEnabled();
            boolean shortcutFirst = GboardLongPressQuickActionsRuntimeSettings.isShortcutFirst();
            metadata = metadataForBind(enabled, shortcutFirst, metadata);
            fallbackMetadata = metadata != null ? metadata : fallbackMetadata;
            if (!enabled || patcher == null || metadata == null || isPatchedMetadata(metadata)
                    || Boolean.TRUE.equals(UNPATCHED_METADATA_MARKERS.get(metadata))) {
                return metadata;
            }
            synchronized (PATCHED_METADATA_BY_ORIGINAL) {
                Object cached = PATCHED_METADATA_BY_ORIGINAL.get(metadata);
                if (cached != null && hasPlacement(cached, shortcutFirst)) {
                    return cached;
                }
                Object patched = patcher.patch(metadata, shortcutFirst);
                if (patched == null) {
                    UNPATCHED_METADATA_MARKERS.put(metadata, Boolean.TRUE);
                    return metadata;
                }
                rememberPatchedMetadata(metadata, patched, shortcutFirst);
                return patched;
            }
        } catch (Throwable throwable) {
            markUnpatchedSafely(fallbackMetadata);
            logError("metadata patch failed", throwable);
            return fallbackMetadata;
        }
    }

    interface MetadataPatcher {
        Object patch(Object metadata, boolean shortcutFirst) throws Throwable;
    }

    public static boolean maybeHandleInputEvent(
            InputMethodService service,
            Object event) {
        if (service == null || event == null) {
            return false;
        }
        try {
            if (GboardGlobeDragRuntime.isDispatchingNativeAction()) {
                return false;
            }
            if (GboardGlobeDragRuntime.maybeHandleInputEvent(service, event)) {
                return true;
            }
            GboardLongPressQuickActionsReflectionHandles handles =
                    reflectionHandles(service.getClass().getClassLoader());
            Object metadata = handles.extractEventMetadata(event);
            String actionTypeName = handles.extractEventActionTypeName(event);
            int keyId = handles.extractKeyId(metadata);
            String pressText = handles.extractPressText(metadata);
            int selectedCode = handles.extractSelectedEventCode(event);
            Log.i(TAG, LOG_PREFIX + "Handling input event, selectedCode=" + selectedCode + " (0x" + Integer.toHexString(selectedCode) + ")");
            
            boolean enabled = GboardLongPressQuickActionsRuntimeSettings.isEnabled();
            boolean quickActionEvent = GboardLongPressQuickActionsPolicy
                    .isQuickActionEvent(keyId, pressText, actionTypeName, selectedCode);
            
            // Check for custom codes
            if (selectedCode == -0x27f0) { // SWITCH_TOP_ROW
                Log.i(TAG, LOG_PREFIX + "Triggering manual row switch via code -0x27f0");
                dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarRuntime.toggleLive();
                return true;
            }
            if (selectedCode >= -0x27f5 && selectedCode <= -0x27f2) { // SLOTS 0-3
                int slotIndex = -0x27f2 - selectedCode;
                Log.i(TAG, LOG_PREFIX + "Triggering slot " + slotIndex + " via code " + selectedCode);
                triggerSlotExecution(service, slotIndex);
                return true;
            }

            if (shouldConsumeDisabledInjectedEvent(enabled, metadata, quickActionEvent)) {
                logInfo(ACTION_LOG_COUNT, 30, "suppressed disabled injected action");
                return true;
            }
            if (!quickActionEvent && isNativeUndoRedoActionType(actionTypeName)) {
                GboardEditingShortcutPolicy.Shortcut nativeShortcut =
                        GboardLongPressQuickActionsPolicy.nativeUndoRedoShortcut(selectedCode);
                if (nativeShortcut != null) {
                    return maybeHandleScriptUndoRedo(service, nativeShortcut);
                }
            }
            if (!enabled) {
                return false;
            }
            Integer contextMenuAction =
                    GboardLongPressQuickActionsPolicy.contextMenuActionFor(
                            keyId, pressText, actionTypeName, selectedCode);
            if (contextMenuAction == null) {
                if (selectedCode == -0x27f1) { // TOGGLE_CASE
                    return attemptToggleCaseAction(service.getCurrentInputConnection());
                }
                if (selectedCode == -0x27f6) { // TOGGLE_QUOTES
                    return attemptToggleQuotesAction(service.getCurrentInputConnection());
                }
                if (quickActionEvent) {
                    GboardEditingShortcutPolicy.Shortcut shortcut =
                            GboardLongPressQuickActionsPolicy.shortcutForLongPress(
                                    keyId, pressText, selectedCode);
                    if (shortcut != null) {
                        return maybeHandleScriptUndoRedo(service, shortcut);
                    }
                }
                return false;
            }
            return consumeRecognizedContextMenuAction(
                    service::getCurrentInputConnection, contextMenuAction.intValue(),
                    GboardLongPressQuickActionsRuntimeSettings.isSelectAllWhenUnselectedEnabled(), service);
        } catch (Throwable throwable) {
            logError("input event handling failed", throwable);
            return false;
        }
    }

    private static void triggerSlotExecution(InputMethodService service, int slotIndex) {
        if (service == null) {
            return;
        }
        try {
            List<GboardTopRowSwipeSettings.SlotText> slots =
                    GboardTopRowSwipeSettings.readSlots(service);
            if (slotIndex >= 0 && slotIndex < slots.size()) {
                GboardTopRowSwipeSettings.SlotText slot = slots.get(slotIndex);
                if (slot != null) {
                    if (slot.isJavaScript) {
                        GboardQuickJsFeature.QuickJsSlotConfig config =
                                new GboardQuickJsFeature.QuickJsSlotConfig(
                                        slotIndex,
                                        slot.scriptText,
                                        slot.timeoutMs,
                                        slot.autoUseAllInput);
                        GboardQuickJsFeature.consumePanelScript(service, service, config);
                    } else if (slot.commitText != null && !slot.commitText.isEmpty()) {
                        InputConnection ic = service.getCurrentInputConnection();
                        if (ic != null) {
                            ic.commitText(slot.commitText, 1);
                        }
                    }
                }
            }
        } catch (Throwable throwable) {
            logError("triggerSlotExecution failed", throwable);
        }
    }

    private static boolean isNativeUndoRedoActionType(String actionTypeName) {
        return actionTypeName == null || "PRESS".equals(actionTypeName);
    }

    static boolean maybeHandleScriptUndoRedo(
            InputMethodService service,
            GboardEditingShortcutPolicy.Shortcut shortcut) {
        try {
            if (shortcut == GboardEditingShortcutPolicy.Shortcut.UNDO
                    && GboardScriptUndoStack.tryUndo(service)) {
                logInfo(ACTION_LOG_COUNT, 30, "applied script undo");
                return true;
            }
            if (shortcut == GboardEditingShortcutPolicy.Shortcut.REDO
                    && GboardScriptUndoStack.tryRedo(service)) {
                logInfo(ACTION_LOG_COUNT, 30, "applied script redo");
                return true;
            }
        } catch (Throwable throwable) {
            logError("script undo/redo failed", throwable);
        }
        return false;
    }

    public static void maybeEnsureLongPressScheduled(
            Object pointerTracker,
            View softKeyView) {
        try {
            GboardGlobeDragRuntime.onPointerOwner(pointerTracker, softKeyView);
            if (pointerTracker == null || softKeyView == null
                    || !GboardLongPressQuickActionsRuntimeSettings.isEnabled()) {
                return;
            }
            GboardLongPressQuickActionsReflectionHandles handles =
                    reflectionHandles(pointerTracker.getClass().getClassLoader());
            Object metadata = handles.extractSoftKeyMetadata(softKeyView);
            if (metadata == null) {
                return;
            }
            int keyId = handles.extractKeyId(metadata);
            String pressText = handles.extractPressText(metadata);
            int[] longPressCodes = handles.extractLongPressCodes(metadata);
            if (!GboardLongPressQuickActionsPolicy.containsAssignedAction(
                    keyId, pressText, longPressCodes)) {
                return;
            }
            handles.scheduleLongPress(pointerTracker);
            logInfo(SCHEDULE_LOG_COUNT, 30,
                    "ensured long-press schedule keyId=0x" + Integer.toHexString(keyId));
        } catch (Throwable throwable) {
            logError("long-press schedule failed", throwable);
        }
    }

    static boolean attemptContextMenuAction(InputConnection connection, int actionId) {
        return attemptContextMenuAction(connection, actionId, false);
    }

    static boolean attemptContextMenuAction(InputConnection connection, int actionId,
            boolean selectAllWhenUnselected) {
        return GboardEditorActions.perform(connection, actionId, selectAllWhenUnselected, () -> true);
    }

    static boolean consumeRecognizedContextMenuAction(InputConnection connection, int actionId) {
        return consumeRecognizedContextMenuAction(() -> connection, actionId);
    }

    static boolean consumeRecognizedContextMenuAction(InputConnectionSupplier supplier, int actionId) {
        return consumeRecognizedContextMenuAction(supplier, actionId, false);
    }

    static boolean consumeRecognizedContextMenuAction(InputConnectionSupplier supplier, int actionId,
            boolean selectAllWhenUnselected) {
        return consumeRecognizedContextMenuAction(supplier, actionId, selectAllWhenUnselected, null);
    }

    private static boolean consumeRecognizedContextMenuAction(InputConnectionSupplier supplier,
            int actionId, boolean selectAllWhenUnselected, InputMethodService service) {
        try {
            InputConnection connection = supplier == null ? null : supplier.get();
            boolean dispatched = service == null
                    ? attemptContextMenuAction(connection, actionId, selectAllWhenUnselected)
                    : GboardEditorActions.perform(service, actionId, selectAllWhenUnselected,
                            () -> service.getCurrentInputConnection() == connection);
            logInfo(ACTION_LOG_COUNT, 30,
                    (dispatched ? "dispatched" : "suppressed unavailable")
                            + " editorAction=0x" + Integer.toHexString(actionId));
        } catch (Throwable throwable) {
            logError("editor connection or action failed", throwable);
        }
        return true;
    }

    interface InputConnectionSupplier {
        InputConnection get() throws Throwable;
    }

    static boolean attemptToggleCaseAction(InputConnection connection) {
        if (connection == null) {
            return false;
        }
        CharSequence selectedText = connection.getSelectedText(0);
        if (selectedText != null && selectedText.length() > 0) {
            String toggled = toggleCase(selectedText.toString());
            connection.commitText(toggled, 1);
            return true;
        }

        CharSequence before = connection.getTextBeforeCursor(64, 0);
        if (before == null || before.length() == 0) {
            return false;
        }

        String text = before.toString();
        int end = text.length();
        while (end > 0 && Character.isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        if (end == 0) {
            return false;
        }

        int start = end;
        while (start > 0 && !Character.isWhitespace(text.charAt(start - 1))) {
            start--;
        }

        String lastWord = text.substring(start, end);
        String suffix = text.substring(end);
        String toggledWord = toggleCase(lastWord);

        connection.beginBatchEdit();
        connection.deleteSurroundingText(text.length() - start, 0);
        connection.commitText(toggledWord + suffix, 1);
        connection.endBatchEdit();
        return true;
    }

    private static String toggleCase(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        boolean hasUppercase = false;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isUpperCase(text.charAt(i))) {
                hasUppercase = true;
                break;
            }
        }
        if (hasUppercase) {
            return text.toLowerCase();
        } else {
            return Character.toUpperCase(text.charAt(0)) + text.substring(1);
        }
    }

    private static boolean shouldHaveToggleQuotes(
            Object metadata,
            GboardLongPressQuickActionsReflectionHandles handles) {
        try {
            int keyId = handles.extractKeyId(metadata);
            if (keyId == 0x7f0b1abf || keyId == 0x7f0b1964 || keyId == 0x7f0b2975) {
                return true;
            }
            String pressText = handles.extractPressText(metadata);
            if (pressText != null && pressText.length() == 1) {
                char c = Character.toLowerCase(pressText.charAt(0));
                return c == 'x' || c == '"' || c == '\'' || c == '”' || c == '“' || c == '„';
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    static boolean attemptToggleQuotesAction(InputConnection connection) {
        if (connection == null) {
            return false;
        }
        CharSequence selectedText = connection.getSelectedText(0);
        if (selectedText != null && selectedText.length() > 0) {
            String text = selectedText.toString();
            int leadingLen = 0;
            while (leadingLen < text.length()
                    && Character.isWhitespace(text.charAt(leadingLen))) {
                leadingLen++;
            }
            int trailingLen = 0;
            while (trailingLen < (text.length() - leadingLen)
                    && Character.isWhitespace(
                            text.charAt(text.length() - 1 - trailingLen))) {
                trailingLen++;
            }

            String leadingSpaces = text.substring(0, leadingLen);
            String inner = text.substring(leadingLen, text.length() - trailingLen);
            String trailingSpaces = text.substring(text.length() - trailingLen);

            if (inner.isEmpty()) {
                String quoted = "\"" + text + "\"";
                connection.commitText(quoted, 1);
                return true;
            }

            if (inner.length() >= 2 && isQuoteChar(inner.charAt(0))
                    && isQuoteChar(inner.charAt(inner.length() - 1))) {
                String unquoted = inner.substring(1, inner.length() - 1);
                connection.commitText(leadingSpaces + unquoted + trailingSpaces, 1);
            } else {
                String quoted = "\"" + inner + "\"";
                connection.commitText(leadingSpaces + quoted + trailingSpaces, 1);
            }
            return true;
        }

        CharSequence before = connection.getTextBeforeCursor(64, 0);
        CharSequence after = connection.getTextAfterCursor(64, 0);

        String beforeText = before != null ? before.toString() : "";
        String afterText = after != null ? after.toString() : "";

        if (beforeText.isEmpty() && afterText.isEmpty()) {
            return false;
        }

        int startBefore = beforeText.length();
        while (startBefore > 0 && !Character.isWhitespace(beforeText.charAt(startBefore - 1))) {
            startBefore--;
        }
        String wordBefore = beforeText.substring(startBefore);

        int endAfter = 0;
        while (endAfter < afterText.length() && !Character.isWhitespace(afterText.charAt(endAfter))) {
            endAfter++;
        }
        String wordAfter = afterText.substring(0, endAfter);

        String fullWord = wordBefore + wordAfter;
        if (fullWord.isEmpty()) {
            return false;
        }

        connection.beginBatchEdit();
        connection.deleteSurroundingText(beforeText.length() - startBefore, endAfter);

        if (fullWord.length() >= 2 && isQuoteChar(fullWord.charAt(0))
                && isQuoteChar(fullWord.charAt(fullWord.length() - 1))) {
            String unquoted = fullWord.substring(1, fullWord.length() - 1);
            connection.commitText(unquoted, 1);
        } else {
            String quoted = "\"" + fullWord + "\"";
            connection.commitText(quoted, 1);
        }
        connection.endBatchEdit();
        return true;
    }

    private static boolean isQuoteChar(char c) {
        return c == '"' || c == '\'' || c == '“' || c == '”' || c == '„'
                || c == '‘' || c == '’' || c == '«' || c == '»';
    }

    static void rememberPatchedMetadata(Object original, Object patched,
            boolean shortcutFirst) {
        if (original == null || patched == null) {
            return;
        }
        PATCHED_METADATA_BY_ORIGINAL.put(original, patched);
        ORIGINAL_METADATA_BY_PATCHED.put(patched, new WeakReference<>(original));
        PATCHED_METADATA_MARKERS.put(patched, Boolean.valueOf(shortcutFirst));
    }

    /**
     * Returns the stock metadata for a patched key that is disabled or was built for the other
     * shortcut placement, so the next bind restores it or rebuilds it in the current order.
     */
    static Object metadataForBind(boolean enabled, boolean shortcutFirst, Object metadata) {
        if (metadata == null || (enabled
                && (!isPatchedMetadata(metadata) || hasPlacement(metadata, shortcutFirst)))) {
            return metadata;
        }
        WeakReference<Object> originalReference = ORIGINAL_METADATA_BY_PATCHED.get(metadata);
        Object original = originalReference == null ? null : originalReference.get();
        return original == null ? metadata : original;
    }

    static boolean shouldConsumeDisabledInjectedEvent(boolean enabled, Object metadata,
            boolean quickActionEvent) {
        return !enabled && quickActionEvent && isPatchedMetadata(metadata);
    }

    private static boolean isPatchedMetadata(Object metadata) {
        return metadata != null && PATCHED_METADATA_MARKERS.get(metadata) != null;
    }

    private static boolean hasPlacement(Object patched, boolean shortcutFirst) {
        return Boolean.valueOf(shortcutFirst).equals(PATCHED_METADATA_MARKERS.get(patched));
    }

    private static void markUnpatchedSafely(Object metadata) {
        try {
            if (metadata != null) {
                UNPATCHED_METADATA_MARKERS.put(metadata, Boolean.TRUE);
            }
        } catch (Throwable ignored) {
            // Cache cleanup must not affect the keyboard path.
        }
    }

    private static void logInfo(AtomicInteger counter, int limit, String message) {
        try {
            if (counter.getAndIncrement() >= limit) {
                return;
            }
            Log.i(TAG, LOG_PREFIX + message);
        } catch (Throwable ignored) {
            // Logging must not affect the keyboard path.
        }
    }

    private static void logError(String message, Throwable failure) {
        try {
            if (ERROR_LOG_COUNT.getAndIncrement() >= 8) {
                return;
            }
            Log.w(TAG, LOG_PREFIX + message, failure);
        } catch (Throwable ignored) {
            // Logging must not affect the keyboard path.
        }
    }
}
