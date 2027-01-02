package dev.jason.gboardpatches.extension.customsymbols;

import android.content.Context;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.FeatureHost;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Host;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Intent;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.ManagedDialogAction;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class GboardSymbolsFailureBoundaryTest {
    @After public void reset() { GboardPatchesSettings.setStorage(null); }

    @Test public void failedModeChangeCannotReinterpretLiteralTextAsACodePoint() {
        try (var controller = org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup()) {
            var editor = new GboardCustomSymbolsEditor(controller.get());
            var item = editor.new Symbol(GboardCustomSymbolsConfig.defaults(), "200B");
            var attempts = new AtomicInteger();
            item.input.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                    attempts.incrementAndGet();
                    throw new AssertionError("input detached");
                }
                public void onTextChanged(CharSequence s, int start, int before, int count) {}
                public void afterTextChanged(android.text.Editable s) {}
            });
            android.widget.RadioButton unicode = ReflectionHelpers.getField(item, "unicode");
            unicode.performClick();
            assertEquals(1, attempts.get());
            assertEquals("200B", item.input.getText().toString());
            assertNull(item.value());
        }
    }

    @Test public void failedItemRefreshDoesNotLeaveAnUnconfirmedLabelInTheGroup() {
        try (var controller = org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup()) {
            var activity = controller.get();
            var feature = new GboardCustomSymbolsSettingsFeature(activity, owner -> true,
                    owner -> true, (owner, names, save) -> {});
            var adapter = (Host) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[]{Host.class}, (proxy, method, args) -> {
                        if ("showManagedDialog".equals(method.getName())) {
                            ((ManagedDialogAction) args[0]).show(() -> {});
                        }
                        return null;
                    });
            var host = new FeatureHost() {
                public Context getContext() { return activity; }
                public void submit(Intent intent) { intent.apply(adapter); }
            };
            var values = new java.util.ArrayList<>(List.of("A"));
            var draft = GboardCustomSymbolsConfig.defaults();
            draft.setLabel("A", "First");
            var attempts = new AtomicInteger();
            ReflectionHelpers.callInstanceMethod(feature, "editItem", ClassParameter.from(FeatureHost.class, host),
                    ClassParameter.from(GboardCustomSymbolsConfig.class, draft), ClassParameter.from(List.class, values),
                    ClassParameter.from(int.class, 0), ClassParameter.from(Runnable.class, () -> {
                        attempts.incrementAndGet();
                        throw new AssertionError("group detached");
                    }));
            var dialog = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            var fields = GboardCustomSymbolsTest.controls(dialog, android.widget.EditText.class);
            fields.get(0).setText("B");
            fields.get(1).setText("Second");
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
            assertEquals(1, attempts.get());
            assertTrue(dialog.isShowing());
            assertEquals(List.of("A"), values);
            assertEquals("First", draft.label("A"));
            assertEquals("", draft.label("B"));
            dialog.cancel();
        }
    }

    @Test public void detachedViewportDoesNotEscapeTheLayoutListener() {
        try (var controller = org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup()) {
            var activity = controller.get();
            var attempts = new AtomicInteger();
            var viewport = new android.widget.ScrollView(activity) {
                boolean detached;
                @Override public android.view.View getChildAt(int index) {
                    if (detached) {
                        attempts.incrementAndGet();
                        throw new AssertionError("view detached");
                    }
                    return super.getChildAt(index);
                }
            };
            viewport.addView(new android.view.View(activity));
            android.app.AlertDialog dialog = ReflectionHelpers.callStaticMethod(
                    GboardCustomSymbolsSettingsFeature.class, "showEditor",
                    ClassParameter.from(android.app.AlertDialog.Builder.class,
                            new android.app.AlertDialog.Builder(activity).setView(viewport)),
                    ClassParameter.from(android.widget.ScrollView.class, viewport));
            viewport.layout(0, 0, 500, 400);
            int height = dialog.getWindow().getAttributes().height;
            viewport.detached = true;
            activity.getWindow().getDecorView().getViewTreeObserver().dispatchOnGlobalLayout();
            viewport.detached = false;
            assertEquals(1, attempts.get());
            assertEquals(height, dialog.getWindow().getAttributes().height);
            dialog.dismiss();
        }
    }

    @Test public void detachedEditorDoesNotPropagateFailedBatchCallback() {
        try (var controller = org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup()) {
            var editor = new GboardCustomSymbolsEditor(controller.get());
            var values = new java.util.ArrayList<String>();
            var batch = editor.new Batch(values);
            var attempts = new AtomicInteger();
            batch.onAppend(() -> {
                attempts.incrementAndGet();
                throw new AssertionError("host gone");
            });
            android.widget.EditText input = org.robolectric.util.ReflectionHelpers.getField(batch, "input");
            android.widget.Button append = org.robolectric.util.ReflectionHelpers.getField(batch, "append");
            input.setText("A B");
            assertTrue(append.isEnabled());
            append.performClick();
            assertEquals(1, attempts.get());
            assertTrue(values.isEmpty());
            assertEquals("A B", input.getText().toString());
        }
    }

    @Test public void lockedStorageNeverOpensHistoryAndDisabledPanelStaysClosed() {
        Context context = RuntimeEnvironment.getApplication();
        AtomicInteger historyReads = new AtomicInteger();
        var guarded = new android.content.ContextWrapper(context) {
            @Override public android.content.SharedPreferences getSharedPreferences(String name, int mode) {
                historyReads.incrementAndGet();
                return null;
            }
        };
        GboardPatchesSettings.setStorage(owner -> null);
        assertFalse(GboardSymbolsAccessPoint.toggle(guarded));
        GboardPatchesSettings.setStorage(null);
        var prefs = GboardPatchesSettings.preferencesOrNull(context);
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY,
                "{\"version\":1,\"columns\":8,\"enabled\":false,\"groups\":[]}").commit();
        assertFalse(GboardSymbolsAccessPoint.toggle(guarded));
        assertEquals(0, historyReads.get());
    }

    @Test public void missingDescriptorPreservesOriginalCatalog() {
        Context context = RuntimeEnvironment.getApplication();
        Object stock = List.of("clipboard");
        assertSame(stock, GboardSymbolsAccessPoint.extendOrderCatalog(context, stock));
        GboardSymbolsAccessPoint.register(new Object(), context);
    }

    @Test public void failedReadKeepsTheOriginalCatalogAndDoesNotOpenAPanel() {
        Context context = RuntimeEnvironment.getApplication();
        GboardPatchesSettings.setStorage(owner -> { throw new AssertionError("unavailable"); });
        Object stock = List.of("clipboard");
        assertSame(stock, GboardSymbolsAccessPoint.extendOrderCatalog(context, stock));
        GboardSymbolsAccessPoint.register(new Object(), context);
        assertFalse(GboardSymbolsAccessPoint.toggle(context));
    }

    @Test public void rejectedAndStaleMovesCannotEscapeOrOverwriteSettings() throws Exception {
        var prefs = RuntimeEnvironment.getApplication().getSharedPreferences("orders", 0);
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("G", "A B");
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY, config.json()).commit();
        AtomicInteger rejected = new AtomicInteger();
        GboardSymbolsAccessPoint.move(task -> { throw new RejectedExecutionException(); },
                prefs, "user:G", List.of("A", "B"), 0, 1, rejected::incrementAndGet);
        GboardSymbolsAccessPoint.move(Runnable::run, prefs, "user:G", List.of("B", "A"), 0, 1,
                () -> { rejected.incrementAndGet(); throw new AssertionError("detached"); });
        assertEquals(2, rejected.get());
        assertEquals(config.json(), prefs.getString(GboardCustomSymbolsConfig.KEY, null));
    }

    @Test public void missingFeatureAndDestroyedHostFailClosed() {
        Context context = RuntimeEnvironment.getApplication();
        var feature = new GboardCustomSymbolsSettingsFeature(context,
                owner -> { throw new AssertionError("marker"); }, owner -> true,
                (owner, names, save) -> {});
        assertFalse(feature.isAvailable(context));
        assertNotNull(feature.buildScreen(new FeatureHost() {
            public Context getContext() { throw new AssertionError("destroyed"); }
            public void submit(Intent intent) { throw new AssertionError("destroyed"); }
        }));
    }
}
