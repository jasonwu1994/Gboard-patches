package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "en-w375dp-h667dp-port-night-mdpi")
public class QuickJsGuideTest {
    private Activity activity;
    private FeatureHost host;
    private Feature opened;

    @Before public void setup() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        host = new FeatureHost() {
            @Override public Context getContext() { return activity; }
            @Override public void submit(GboardPatchesSettingsContract.Intent intent) {
                intent.apply((Host) Proxy.newProxyInstance(Host.class.getClassLoader(),
                        new Class<?>[]{Host.class}, (proxy, method, args) -> {
                            if ("openFeature".equals(method.getName())) opened = (Feature) args[0];
                            else if (!"refresh".equals(method.getName())) throw new AssertionError(method.getName());
                            return null;
                        }));
            }
        };
    }

    @After public void close() { activity.finish(); }

    private View render(Feature feature) {
        var row = (CustomViewRow) feature.buildScreen(host).getRows().get(0);
        View view = row.getViewFactory().create(host);
        activity.setContentView(view);
        shadowOf(Looper.getMainLooper()).idle();
        return view;
    }

    private static <T extends View> List<T> views(View root, Class<T> type) {
        List<T> found = new ArrayList<>();
        if (root.getVisibility() != View.VISIBLE) return found;
        if (type.isInstance(root)) found.add(type.cast(root));
        if (root instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) found.addAll(views(group.getChildAt(i), type));
        }
        return found;
    }

    private static TextView find(View view, String text) {
        return views(view, TextView.class).stream().filter(v -> text.contentEquals(v.getText()))
                .findFirst().orElseThrow(() -> new AssertionError("Missing " + text));
    }

    @Test public void failedGuideNavigationAndCopyActionsLeaveTheHostUsable() {
        var ui = new QuickJsGuideUi(activity, new QuickJsGuideUi.State());
        var button = ui.button("Open", false, () -> { throw new LinkageError("window detached"); });
        assertTrue(button.performClick());
        assertFalse(activity.isFinishing());
        assertNotNull(render(new GboardTopRowHostApiDocsFeature(activity, "requestChoice")));
    }

    @Test public void categoryAndQuerySurviveRoundTripThroughLinkedApiAndTemplate() {
        var library = new GboardTopRowExamplesFeature(activity);
        View root = render(library);
        find(root, "Quick replies (2)").performClick();
        views(root, EditText.class).get(0).setText("emoji");
        assertEquals(1, views(root, TextView.class).stream().filter(v -> "Try".contentEquals(v.getText())).count());
        assertEquals(1, views(root, HorizontalScrollView.class).size());
        find(root, "+   Code & APIs").performClick();
        assertEquals(2, views(root, HorizontalScrollView.class).size());
        find(root, "requestChoice   ›").performClick();
        assertTrue(opened instanceof GboardTopRowHostApiDocsFeature);
        View api = render(opened);
        assertNotNull(find(api, "requestChoice(items, options?)"));
        assertNotNull(find(api, "Parameters · ? optional"));
        find(api, "Change letter case   ›").performClick();
        View linked = render(opened);
        assertNotNull(find(linked, "Change letter case"));
        assertNotNull(find(linked, "previewChanges   ›"));
        assertEquals(1, views(linked, HorizontalScrollView.class).size());
        root = render(library);
        assertEquals("emoji", views(root, EditText.class).get(0).getText().toString());
        assertTrue(find(root, "Quick replies (2)").isSelected());
        assertNotNull(find(root, "requestChoice   ›"));
    }

    @Test public void referenceHasTypedArgumentsAndCopiesOnlyTheUsage() {
        var page = new GboardTopRowHostApiDocsFeature(activity, "httpFetch");
        View api = render(page);
        find(api, "Copy usage").performClick();
        String code = activity.getSystemService(ClipboardManager.class).getPrimaryClip()
                .getItemAt(0).getText().toString();
        assertTrue(code.contains("timeoutMs: 800"));
        assertTrue(code.contains("res.durationMs"));
        assertTrue(code.contains("res.retryAfterMs"));
        assertTrue(code.contains("err.code"));
        var entries = GboardTopRowHostApiDocsFeature.buildCatalog(GboardTopRowSwipeStrings.from(activity));
        for (String option : List.of("connectTimeoutMs", "readTimeoutMs", "responseBodyLimitBytes", "params")) {
            assertEquals(option, 2, GboardTopRowHostApiDocsFeature.filterCatalog(entries, "http", option).size());
        }
        assertTrue(views(api, TextView.class).stream().anyMatch(v ->
                v.getText().toString().contains("timeoutMs?")));
        assertNotNull(find(api, "HTTP timeout and fallback   ›"));
    }

    @Test public void httpStatusAndConfirmationOptionsAreDiscoverableWithCopyableUsage() {
        var entries = GboardTopRowHostApiDocsFeature.buildCatalog(GboardTopRowSwipeStrings.from(activity));
        var statuses = GboardTopRowHostApiDocsFeature.filterCatalog(entries, "http", "HTTP_STATUS");
        assertEquals(3, statuses.size());
        for (var entry : entries) {
            assertTrue(entry.name(), entry.snippet.contains(entry.name().equals("input")
                    ? "input" : entry.name() + "("));
            if (entry.name().equals("httpRequest")) {
                assertTrue(entry.snippet.contains("HTTP_STATUS"));
                assertTrue(entry.snippet.contains("err.retryAfterMs"));
                assertFalse(entry.snippet.contains("api.example.com"));
            }
        }
        var confirm = GboardTopRowHostApiDocsFeature.filterCatalog(entries, "interaction", "confirmText");
        assertEquals(1, confirm.size());
        assertTrue(confirm.get(0).snippet.contains("await requestConfirmation("));
        assertTrue(confirm.get(0).snippet.contains("cancelText"));
    }

    @Test public void pickerExamplesUseItemsFirstAndRangeLabelsDescribeTheirUnits() {
        var entries = GboardTopRowHostApiDocsFeature.buildCatalog(GboardTopRowSwipeStrings.from(activity));
        var byName = entries.stream().collect(Collectors.toMap(
                GboardTopRowHostApiDocsFeature.ApiDocEntry::name, entry -> entry));
        for (String name : List.of("requestChoice", "showResultPicker")) {
            var entry = byName.get(name);
            assertEquals(name + "(items, options?)", entry.signature);
            assertTrue(entry.parameters().contains("title?"));
            assertTrue(entry.snippet.contains(name + "(["));
            assertTrue(entry.snippet.contains("{title:"));
        }
        assertEquals("text : string\nrelativeStart : number\nrelativeEnd : number",
                byName.get("insertTextAndSelect").parameters());
        assertEquals("originalInput : string\nrevisedText : string\ntitle? : string",
                byName.get("previewChanges").parameters());
        assertEquals("start : number\nend : number", byName.get("setSelection").parameters());
    }

    @Test public void networkTrialRequiresAnExplicitRunAndCanBeDismissed() {
        var t = QuickJsTemplate.all(activity).stream().filter(item -> item.title.equals("Current IP"))
                .findFirst().orElseThrow();
        View root = render(new GboardTopRowExamplesFeature(activity, t.id));
        find(root, "Try").performClick();
        var dialog = ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(dialog.isShowing());
        assertTrue(views(dialog.getWindow().getDecorView(), TextView.class).stream()
                .anyMatch(view -> view.getText().toString().contains("real requests")));
        assertTrue(dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled());
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(dialog.isShowing());
    }

    @Test public void savingAddsOneActionAndCancelPreservesTheEntireLibrary() {
        GboardTopRowSwipeSettings.ensureDefaults(activity);
        var before = GboardTopRowSwipeSettings.readActions(activity);
        var library = new GboardTopRowExamplesFeature(activity);
        View root = render(library);
        var template = QuickJsTemplate.all(activity).get(0);
        for (boolean save : new boolean[]{false, true}) {
            find(root, "Add as action").performClick();
            AlertDialog group = ShadowAlertDialog.getLatestAlertDialog();
            var choices = group.getListView();
            choices.performItemClick(choices.getAdapter().getView(0, null, choices), 0, 0);
            shadowOf(Looper.getMainLooper()).idle();
            AlertDialog editor = ShadowAlertDialog.getLatestAlertDialog();
            assertNotSame(group, editor);
            assertNotNull(find(editor.getWindow().getDecorView(), template.code));
            editor.getButton(save ? AlertDialog.BUTTON_POSITIVE : AlertDialog.BUTTON_NEGATIVE).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            var after = GboardTopRowSwipeSettings.readActions(activity);
            assertEquals(before.size() + (save ? 1 : 0), after.size());
            for (int i = 0; i < before.size(); i++) {
                assertEquals(before.get(i).id, after.get(i).id);
                assertEquals(before.get(i).displayText, after.get(i).displayText);
            }
            if (save) assertEquals(template.code, after.get(before.size()).scriptText);
        }
    }

    @Test @Config(qualifiers = "en-w960dp-h600dp-land-notnight-mdpi")
    public void tabletAndNarrowLayoutHaveScrollableCodeAndReachableControls() {
        for (Feature page : List.of(new GboardTopRowExamplesFeature(activity),
                new GboardTopRowHostApiDocsFeature(activity))) {
            var root = render(page);
            for (int width : new int[]{320, 960}) {
                root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                root.layout(0, 0, width, root.getMeasuredHeight());
                var button = find(root, page instanceof GboardTopRowExamplesFeature ? "Try" : "Copy usage");
                assertTrue(button.getMeasuredHeight() >= 48);
                assertTrue(button.getMeasuredWidth() > 0);
                assertTrue(button.getRight() <= width);
            }
        }
    }
}
