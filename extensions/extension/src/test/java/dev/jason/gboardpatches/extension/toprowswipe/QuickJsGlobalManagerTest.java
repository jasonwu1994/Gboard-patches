package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.EditText;
import android.widget.Switch;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowPopupMenu;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.*;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeSlotActions.ShowGlobalJavaScriptEditorAction;
import dev.jason.gboardpatches.extension.toprowswipe.QuickJsGlobals.Script;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class QuickJsGlobalManagerTest {
    private Activity activity;
    private ShowGlobalJavaScriptEditorAction action;
    private FeatureHost host;
    private Feature opened;
    private QuickJsGlobalManager page;
    private Screen screen;

    @Before
    public void setup() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        host = new FeatureHost() {
            @Override public Context getContext() { return activity; }
            @Override public void submit(GboardPatchesSettingsContract.Intent intent) {
                intent.apply((Host) Proxy.newProxyInstance(Host.class.getClassLoader(),
                        new Class<?>[]{Host.class}, (proxy, method, args) -> {
                            if ("openFeature".equals(method.getName())) opened = (Feature) args[0];
                            else throw new AssertionError(method.getName());
                            return null;
                        }));
            }
        };
        var strings = GboardTopRowSwipeStrings.from(activity);
        action = new ShowGlobalJavaScriptEditorAction(host, strings);
        page = GboardTopRowSwipeSlotActions.globalScriptsPage(strings);
        List<Script> scripts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            scripts.add(new Script("id" + i, "script " + i,
                    "function helper" + i + "(){return " + i + ";}", i % 2 == 0));
        }
        action.save(new QuickJsGlobals(scripts));
    }

    @After
    public void close() {
        activity.finish();
    }

    private View render(Feature feature) {
        screen = feature.buildScreen(host);
        var row = (CustomViewRow) screen.getRows().get(0);
        View view = row.getViewFactory().create(host);
        activity.setContentView(view);
        shadowOf(Looper.getMainLooper()).idle();
        return view;
    }

    @Test
    public void pageSearchFilterToggleAndReopenPreserveAllTwentyItems() {
        View manager = render(page);
        assertEquals("Global JavaScript", screen.getToolbarTitle());
        assertEquals("Add script", screen.getPrimaryAction().getTitle());
        assertEquals(20, views(manager, Switch.class).size());
        EditText search = views(manager, EditText.class).get(0);
        search.setText("HELPER19(");
        List<Switch> matches = views(manager, Switch.class);
        assertEquals(1, matches.size());
        assertEquals("script 19", matches.get(0).getContentDescription());
        assertFalse(matches.get(0).isChecked());
        matches.get(0).performClick();
        assertTrue(action.load().find("id19").enabled);
        search.setText("script 10");
        assertEquals(1, views(manager, Switch.class).size());
        search.setText("");
        click(manager, "Disabled");
        assertEquals(9, views(manager, Switch.class).size());
        manager = render(page);
        assertEquals(9, views(manager, Switch.class).size());
        click(manager, "All");
        List<Switch> reopened = views(manager, Switch.class);
        assertEquals(20, reopened.size());
        assertTrue(reopened.get(19).isChecked());
    }

    @Test
    public void managerOnlyOffersDuplicateAndDeleteAndCopiesIntoDisabledDraft() {
        View manager = render(page);
        views(manager, ImageButton.class).stream().filter(button ->
                button.getContentDescription().toString().endsWith("script 0"))
                .findFirst().orElseThrow().performClick();
        var popup = ShadowPopupMenu.getLatestPopupMenu();
        assertEquals(2, popup.getMenu().size());
        assertNotNull(popup.getMenu().findItem(
                dev.jason.gboardpatches.extension.R.string.gboard_patches_custom_theme_delete));
        assertTrue(popup.getMenu().performIdentifierAction(
                dev.jason.gboardpatches.extension.R.string.gboard_patches_top_row_global_duplicate, 0));
        assertTrue(opened instanceof QuickJsGlobalEditor);
        View editor = render(opened);
        assertFalse(views(editor, Switch.class).get(0).isChecked());
        assertEquals(20, action.load().scripts.size());
        screen.getPrimaryAction().getAction().run();
        var globals = action.load();
        assertEquals(21, globals.scripts.size());
        Script copy = globals.scripts.get(20);
        assertFalse(copy.enabled);
        assertFalse("id0".equals(copy.id));
        assertEquals("script 0 (2)", copy.name);
        assertEquals(globals.find("id0").code, copy.code);
        assertEquals(10, globals.enabledCount);
    }

    public static class MissingWindowActivity extends Activity {
        boolean unavailable;
        @Override public Object getSystemService(String name) {
            if (unavailable && (INPUT_METHOD_SERVICE.equals(name) || WINDOW_SERVICE.equals(name))) {
                throw new AssertionError("window detached");
            }
            return super.getSystemService(name);
        }
    }

    @Test public void backCannotDiscardDraftWhenTheKeyboardOrWindowFails() {
        var window = Robolectric.buildActivity(MissingWindowActivity.class).setup().get();
        var editor = new QuickJsGlobalEditor(window, null, script -> org.junit.Assert.fail("saved"), (s, body) -> null);
        var form = render(editor);
        var name = views(form, EditText.class).get(0);
        name.setText("unsaved");
        window.unavailable = true;
        try {
            assertTrue(editor.interceptBack(host));
            assertEquals("unsaved", name.getText().toString());
        } finally {
            window.unavailable = false;
            window.finish();
        }
    }

    @Test
    public void lockedEditorOnlyClearsDraftAndGuardsUnsavedChanges() {
        action.open("id5");
        View editor = render(opened);
        assertEquals("Save", screen.getPrimaryAction().getTitle());
        var fields = views(editor, EditText.class);
        assertEquals("script 5", fields.get(0).getText().toString());
        EditText code = fields.get(1);
        String original = code.getText().toString();
        assertTrue(code.getKeyListener() == null);
        assertFalse(code.isHorizontallyScrollable());
        assertFalse(code.getShowSoftInputOnFocus());
        assertFalse(((BackHandler) opened).interceptBack(host));
        click(editor, "\uD83D\uDD12 Locked");
        assertNotNull(code.getKeyListener());
        assertTrue(code.getShowSoftInputOnFocus());
        click(editor, "\uD83D\uDD13 Unlocked");
        assertTrue(code.getKeyListener() == null);
        assertFalse(code.getShowSoftInputOnFocus());
        assertEquals(original, code.getText().toString());
        click(editor, "\uD83D\uDD12 Locked");
        click(editor, "Clear");
        assertEquals("", code.getText().toString());
        assertEquals(original, action.load().find("id5").code);
        assertTrue(((BackHandler) opened).interceptBack(host));
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        editor = render(opened);
        assertEquals("", views(editor, EditText.class).get(1).getText().toString());
        assertEquals(original, action.load().find("id5").code);
    }

    @Test
    public void jumpAfterRenameFindsTheCorrectScript() {
        action.open("id5");
        View editor = render(opened);
        var fields = views(editor, EditText.class);
        String original = fields.get(1).getText().toString();
        fields.get(0).setText("renamed");
        views(editor, Switch.class).get(0).performClick();
        screen.getPrimaryAction().getAction().run();
        assertTrue(action.load().find("id5").enabled);
        action.open("id5");
        editor = render(opened);
        assertEquals("renamed", views(editor, EditText.class).get(0).getText().toString());
        assertEquals(original, views(editor, EditText.class).get(1).getText().toString());
        assertEquals(20, action.load().scripts.size());
    }

    @Test
    public void addOpensAnUnlockedPageAndValidatesName() {
        render(page);
        screen.getPrimaryAction().getAction().run();
        View editor = render(opened);
        var fields = views(editor, EditText.class);
        assertNotNull(fields.get(1).getKeyListener());
        click(editor, "\uD83D\uDD13 Unlocked");
        assertTrue(fields.get(1).getKeyListener() == null);
        click(editor, "\uD83D\uDD12 Locked");
        screen.getPrimaryAction().getAction().run();
        assertNotNull(fields.get(0).getError());
        assertEquals(20, action.load().scripts.size());
        fields.get(0).setText("My script");
        fields.get(1).setText("function hello(){}");
        screen.getPrimaryAction().getAction().run();
        assertEquals("My script", action.load().scripts.get(20).name);
    }

    @Test
    @Config(qualifiers = "w375dp-h667dp-port-night-mdpi")
    public void narrowDarkPageWithLargeTextKeepsAllControlsReachable() {
        float oldScale = RuntimeEnvironment.getFontScale();
        try {
            RuntimeEnvironment.setFontScale(2f);
            checkLayout(375);
        } finally {
            RuntimeEnvironment.setFontScale(oldScale);
        }
    }

    @Test
    @Config(qualifiers = "w667dp-h375dp-land-notnight-mdpi")
    public void lightLandscapePagesUseOneScrollAreaAndAllowReducedMotion() throws Exception {
        var setScale = android.animation.ValueAnimator.class.getDeclaredMethod("setDurationScale", float.class);
        setScale.setAccessible(true);
        float oldScale = android.animation.ValueAnimator.getDurationScale();
        try {
            setScale.invoke(null, 0f);
            checkLayout(667);
        } finally {
            setScale.invoke(null, oldScale);
        }
    }

    private void checkLayout(int width) {
        View manager = render(page);
        assertTrue(page.keepPrimaryActionAboveKeyboard());
        measure(manager, width);
        assertEquals(20, views(manager, Switch.class).size());
        assertTrue(views(manager, android.widget.ScrollView.class).isEmpty());
        for (Switch toggle : views(manager, Switch.class)) {
            assertTrue(toggle.getWidth() >= 48);
            assertTrue(toggle.getHeight() >= 48);
        }
        for (ImageButton button : views(manager, ImageButton.class)) {
            if (button.getVisibility() != View.VISIBLE) continue;
            assertTrue(button.getWidth() >= 48);
            assertTrue(button.getHeight() >= 48);
            assertNotNull(button.getContentDescription());
        }
        action.open("id2");
        View editor = render(opened);
        assertTrue(opened.keepPrimaryActionAboveKeyboard());
        List<EditText> fields = views(editor, EditText.class);
        String longCode = "function helper(){return 42;}\n".repeat(36);
        fields.get(1).setText(longCode);
        measure(editor, width);
        assertTrue(views(editor, android.widget.ScrollView.class).isEmpty());
        assertEquals(longCode, fields.get(1).getText().toString());
        assertTrue(fields.get(1).getLineCount() >= 36);
        for (EditText field : fields) {
            assertTrue(field.getWidth() > 0 && field.getWidth() <= width);
        }
    }

    private void measure(View view, int width) {
        int available = width - 32;
        view.measure(View.MeasureSpec.makeMeasureSpec(available, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, available, view.getMeasuredHeight());
    }

    private static void click(View root, String label) {
        views(root, Button.class).stream().filter(button -> label.contentEquals(button.getText()))
                .findFirst().orElseThrow().performClick();
    }

    private static <T extends View> List<T> views(View root, Class<T> type) {
        List<T> matches = new ArrayList<>();
        collect(root, type, matches);
        return matches;
    }

    private static <T extends View> void collect(View root, Class<T> type, List<T> matches) {
        if (type.isInstance(root)) matches.add(type.cast(root));
        if (root instanceof ViewGroup children) {
            for (int i = 0; i < children.getChildCount(); i++) {
                collect(children.getChildAt(i), type, matches);
            }
        }
    }
}
