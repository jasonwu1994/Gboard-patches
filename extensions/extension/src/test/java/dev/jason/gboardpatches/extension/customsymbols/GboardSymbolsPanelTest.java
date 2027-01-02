package dev.jason.gboardpatches.extension.customsymbols;

import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowPanelRuntime;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowFloatingPanelRuntime;
import dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import dev.jason.gboardpatches.extension.floatingpanel.GboardFloatingPanelHost;
import android.app.Dialog;
import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;


@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class GboardSymbolsPanelTest {

    @Test
    @Config(sdk = 34, qualifiers = "en-mdpi")
    public void floatingSnippetsAndStandaloneSymbolsShareOnlyTheKeyboardTouchArea() {
        android.app.Activity activity = org.robolectric.Robolectric.buildActivity(
                android.app.Activity.class).setup().get();
        TestImeService service = new TestImeService(activity);
        service.dialog.show();
        try {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            // The movable window is a sibling of the hidden stock input view.
            FrameLayout host = service.dialog.findViewById(android.R.id.content);
            assertTrue(host.isAttachedToWindow());
            host.layout(0, 0, 400, 800);
            View hiddenInput = new FrameLayout(activity);
            hiddenInput.setVisibility(View.INVISIBLE);
            service.inputArea.addView(hiddenInput);
            List<String> committed = new ArrayList<>();
            service.connection = recordingConnection(committed);
            GboardTopRowFloatingPanelRuntime.onInputViewStarted(service);
            GboardTopRowFloatingPanelRuntime.setPanelHost(new GboardTopRowFloatingPanelRuntime.PanelHost() {
                @Override public GboardTopRowFloatingPanelRuntime.PanelState loadPanelState(Context context) {
                    return new GboardTopRowFloatingPanelRuntime.PanelState(true, false, 2,
                            List.of(new GboardTopRowFloatingPanelRuntime.GroupEntry("g1", "A")),
                            List.of(new GboardTopRowFloatingPanelRuntime.SlotEntry(
                                    0, "g1", "Insert", "Hello", false, "", 1000)), "Empty");
                }
                @Override public void executeJavaScriptSlot(InputMethodService ime, Context context,
                        int index, GboardTopRowFloatingPanelRuntime.SlotEntry slot) {}
            });
            FloatingKeyboardFixture keyboard = new FloatingKeyboardFixture(activity);
            keyboard.place(host, 75, 320, 225, 260);
            assertTrue(GboardTopRowFloatingPanelRuntime.toggle(
                    activity, "Snippets", "Close", "Pin", "Settings"));
            View snippets = host.findViewWithTag("gboard-custom-actions-panel");
            assertOverlayBounds(snippets, 75, 320, 225, 230);
            layoutFloatingHost(host);
            tapFromHost(host, findClickableTileByText(host, "Insert"));
            assertEquals(List.of("Hello"), committed);
            assertTrue(GboardTopRowFloatingPanelRuntime.isShowing());

            var prefs = activity.getSharedPreferences("floating-symbols", 0);
            var store = new GboardCustomSymbolsStorage(prefs, () -> {});
            assertTrue(GboardCustomSymbolsPanel.toggle(GboardCustomSymbolsConfig.read(prefs),
                    store, () -> {}, (key, items, from, to, rejected) -> {}));
            assertNull(snippets.getParent());
            View symbols = host.findViewWithTag("custom-symbols-overlay");
            assertOverlayBounds(symbols, 75, 320, 225, 230);
            android.widget.GridView grid = symbols.findViewWithTag("symbols-grid");
            String first = (String) grid.getItemAtPosition(0);
            layoutFloatingHost(host);
            assertEquals(8, grid.getNumColumns());
            tapFromHost(host, grid.getChildAt(0));
            assertEquals(List.of("Hello", first), committed);
            GboardTopRowFloatingPanelRuntime.onSessionEnded();
            assertNull(symbols.getParent());
        } finally {
            GboardTopRowFloatingPanelRuntime.setPanelHost(null);
            service.dialog.dismiss();
        }
    }

    @Test
    public void floatingOverlayTracksTranslatedKeyboardAndResizingWithoutCoveringTheGrip() {
        android.app.Activity activity = org.robolectric.Robolectric.buildActivity(
                android.app.Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        activity.setContentView(host);
        FloatingKeyboardFixture keyboard = new FloatingKeyboardFixture(activity);
        host.layout(0, 0, 400, 800);
        keyboard.place(host, 40, 100, 240, 260);
        View overlay = new View(activity);
        GboardFloatingPanelHost.mount(host, overlay);
        assertOverlayBounds(overlay, 40, 100, 240, 230);
        keyboard.setTranslationX(90);
        keyboard.setTranslationY(100);
        keyboard.keys.layout(0, 0, 215, 190);
        host.getViewTreeObserver().dispatchOnPreDraw();
        assertOverlayBounds(overlay, 130, 200, 215, 190);
        host.removeView(keyboard);
        host.getViewTreeObserver().dispatchOnPreDraw();
        assertNull(overlay.getParent());
    }

    private static void layoutFloatingHost(FrameLayout host) {
        host.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, 400, 800);
        host.getViewTreeObserver().dispatchOnPreDraw();
    }

    private static void tapFromHost(FrameLayout host, View target) {
        int[] origin = new int[2];
        int[] point = new int[2];
        host.getLocationInWindow(origin);
        target.getLocationInWindow(point);
        float x = point[0] - origin[0] + target.getWidth() / 2f;
        float y = point[1] - origin[1] + target.getHeight() / 2f;
        assertTrue(x >= 75 && x < 300 && y >= 320 && y < 550);
        long time = android.os.SystemClock.uptimeMillis();
        for (int action : new int[]{android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP}) {
            var event = android.view.MotionEvent.obtain(time, time + action * 50, action, x, y, 0);
            assertTrue(host.dispatchTouchEvent(event));
            event.recycle();
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(
                250, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    private static void assertOverlayBounds(View view, int x, int y, int width, int height) {
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) view.getLayoutParams();
        assertEquals(x, params.leftMargin + Math.round(view.getTranslationX()));
        assertEquals(y, params.topMargin + Math.round(view.getTranslationY()));
        assertEquals(width, params.width);
        assertEquals(height, params.height);
    }

    @Test
    public void switchingPanelAndEndingSessionDetachesPreviousContent() {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = new TestImeService(context);
        GboardTopRowPanelRuntime.start(service);
        View first = new View(context);
        View second = new View(context);
        GboardFloatingPanelHost.mount(service.inputArea, first);
        GboardFloatingPanelHost.mount(service.inputArea, second);
        assertNull(first.getParent());
        assertEquals(service.inputArea, second.getParent());
        GboardTopRowPanelRuntime.end();
        assertNull(second.getParent());
    }

    @Test
    public void firstReopenInSameSessionUsesLatestGroupsAndLabels() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = new TestImeService(context);
        List<String> committed = new ArrayList<>();
        service.connection = recordingConnection(committed);
        var prefs = context.getSharedPreferences("gboard_patches_settings", 0);
        var first = GboardCustomSymbolsConfig.defaults();
        first.add("Keys", "A B");
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY, first.json()).commit();
        GboardTopRowPanelRuntime.start(service);
        assertTrue(GboardSymbolsAccessPoint.toggle(context));
        android.widget.GridView grid = service.inputArea.findViewWithTag("symbols-grid");
        assertEquals("A", grid.getItemAtPosition(0));
        assertTrue(GboardSymbolsAccessPoint.toggle(context));
        assertNull(service.inputArea.findViewWithTag("symbols-grid"));

        var current = GboardCustomSymbolsConfig.read(prefs);
        var updated = current.copy();
        updated.edit(0, "Keys", List.of("\u200b", "B"));
        updated.setLabel("\u200b", "Break");
        assertTrue(current.save(prefs, updated, () -> true));
        assertTrue(GboardSymbolsAccessPoint.toggle(context));
        grid = service.inputArea.findViewWithTag("symbols-grid");
        View key = grid.getAdapter().getView(0, null, grid);
        assertEquals("Break", key.getContentDescription());
        grid.performItemClick(key, 0, 0);
        assertEquals(List.of("\u200b"), committed);

        assertTrue(GboardSymbolsAccessPoint.toggle(context));
        prefs.edit().putString(GboardCustomSymbolsConfig.KEY, "{").commit();
        assertFalse(GboardSymbolsAccessPoint.toggle(context));
        assertNull(service.inputArea.findViewWithTag("symbols-grid"));
    }

    @Test
    public void namedSymbolsUseReadableKeysButCommitAndRememberExactCharacters() {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = new TestImeService(context);
        List<String> committed = new ArrayList<>();
        service.connection = recordingConnection(committed);
        var prefs = context.getSharedPreferences("named-symbols", 0);
        prefs.edit().putString("pref_custom_symbols_layout", """
                {"version":2,"enabled":true,"columns":8,
                 "groups":[{"name":"Marks","items":["\\u00a0","\\u200b","\\u200e","\\u200f","👩‍💻"]}],
                 "labels":{"\\u00a0":"Glue","\\u200b":"Break"}}
                """).commit();
        var store = new GboardCustomSymbolsStorage(prefs, () -> {});
        GboardTopRowFloatingPanelRuntime.onInputViewStarted(service);
        assertTrue(GboardCustomSymbolsPanel.toggle(GboardCustomSymbolsConfig.read(prefs),
                store, () -> {}, (key, items, from, to, rejected) -> {}));
        android.widget.GridView grid = service.inputArea.findViewWithTag("symbols-grid");
        List<String> names = List.of("Glue", "Break", "LRM", "RLM", "👩‍💻");
        View cell = null;
        for (int i = 0; i < names.size(); i++) {
            cell = grid.getAdapter().getView(i, cell, grid);
            assertEquals(names.get(i), cell.getContentDescription());
            grid.performItemClick(cell, i, i);
        }
        assertEquals(List.of("\u00a0", "\u200b", "\u200e", "\u200f", "👩‍💻"), committed);
        java.util.Collections.reverse(committed);
        assertEquals(committed, store.recents());
        assertTrue(store.favorite("\u00a0"));
        GboardTopRowFloatingPanelRuntime.onSessionEnded();
        store.remember("FAVORITES");
        GboardTopRowFloatingPanelRuntime.onInputViewStarted(service);
        assertTrue(GboardCustomSymbolsPanel.toggle(GboardCustomSymbolsConfig.read(prefs),
                store, () -> {}, (key, items, from, to, rejected) -> {}));
        grid = service.inputArea.findViewWithTag("symbols-grid");
        assertEquals("Glue", grid.getAdapter().getView(0, null, grid).getContentDescription());
        assertEquals("\u00a0", grid.getItemAtPosition(0));
    }

    @Test
    public void symbolsCommitInCurrentEditorOnlyAndRememberSuccessfulTaps() {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = new TestImeService(context);
        List<String> committed = new ArrayList<>();
        service.connection = recordingConnection(committed);
        var prefs = context.getSharedPreferences("gboardpatches_gboard_symbol_recents", 0);
        prefs.edit().clear().putString("jasondev_symbol_last_category", "CURRENCY").commit();
        var store = new GboardCustomSymbolsStorage(prefs, () -> {});
        GboardTopRowPanelRuntime.start(service);
        assertTrue(GboardCustomSymbolsPanel.toggle(GboardCustomSymbolsConfig.read(prefs),
                store, () -> {}, (key, items, from, to, rejected) -> {}));
        android.widget.GridView grid = service.inputArea.findViewWithTag("symbols-grid");
        assertNotNull(grid);
        float density = context.getResources().getDisplayMetrics().density;
        int height = View.MeasureSpec.makeMeasureSpec((int) (density * 300), View.MeasureSpec.EXACTLY);
        grid.measure(View.MeasureSpec.makeMeasureSpec((int) (density * 400), View.MeasureSpec.EXACTLY), height);
        assertEquals(8, grid.getNumColumns());
        grid.measure(View.MeasureSpec.makeMeasureSpec((int) (density * 225), View.MeasureSpec.EXACTLY), height);
        assertEquals(8, grid.getNumColumns());
        String item = (String) grid.getItemAtPosition(0);
        grid.performItemClick(new View(context), 0, 0);
        assertEquals(List.of(item), committed);
        assertEquals(List.of(item), store.recents());
        service.editorInfo = new EditorInfo();
        grid.performItemClick(new View(context), 1, 1);
        assertEquals(List.of(item), committed);
        assertEquals(List.of(item), store.recents());
        assertNull(service.inputArea.findViewWithTag("symbols-grid"));
    }

    @Test
    public void pinnedRecentSymbolsUpdateAfterSuccessfulInput() {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = new TestImeService(context);
        service.connection = recordingConnection(new ArrayList<>());
        var prefs = context.getSharedPreferences("recent-symbol-order", 0);
        var store = new GboardCustomSymbolsStorage(prefs, () -> {});
        store.record("A");
        store.record("B");
        prefs.edit().putString("jasondev_symbol_last_category", "RECENTS").commit();
        GboardTopRowPanelRuntime.start(service);
        assertTrue(GboardCustomSymbolsPanel.toggle(GboardCustomSymbolsConfig.read(prefs),
                store, () -> {}, (key, items, from, to, rejected) -> {}));
        android.widget.GridView grid = service.inputArea.findViewWithTag("symbols-grid");
        grid.performItemClick(new View(context), 1, 1);
        assertEquals("A", grid.getItemAtPosition(0));
    }

    @Test
    public void swipingAnEmptyFavoritesPageShowsPopularSymbols() {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = dockedIme(context, 800);
        var prefs = context.getSharedPreferences("gboardpatches_gboard_symbol_recents", 0);
        prefs.edit().clear().putString("jasondev_symbol_last_category", "FAVORITES").commit();
        var store = new GboardCustomSymbolsStorage(prefs, () -> {});
        GboardTopRowPanelRuntime.start(service);
        assertTrue(GboardCustomSymbolsPanel.toggle(GboardCustomSymbolsConfig.read(prefs),
                store, () -> {}, (key, items, from, to, rejected) -> {}));
        View root = service.inputArea;
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 800);
        android.widget.GridView grid = root.findViewWithTag("symbols-grid");
        assertEquals(0, grid.getCount());
        int[] actions = {0, 2, 1};
        for (int i = 0; i < actions.length; i++) {
            var event = android.view.MotionEvent.obtain(0, i * 50L, actions[i],
                    880 - i * 320, 600, 0);
            root.dispatchTouchEvent(event);
            event.recycle();
        }
        assertTrue(grid.getCount() > 0);
        assertEquals("POPULAR", store.last());
    }

    @Test
    public void symbolTabsSlideOutAndReturnBeforeReachingTheTop() {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = dockedIme(context, 500);
        var prefs = context.getSharedPreferences("symbols-scroll", 0);
        prefs.edit().clear().putString("jasondev_symbol_last_category", "COMMON").commit();
        var store = new GboardCustomSymbolsStorage(prefs, () -> {});
        GboardTopRowPanelRuntime.start(service);
        assertTrue(GboardCustomSymbolsPanel.toggle(GboardCustomSymbolsConfig.read(prefs),
                store, () -> {}, (key, items, from, to, rejected) -> {}));
        View root = service.inputArea;
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 500);
        android.widget.GridView grid = root.findViewWithTag("symbols-grid");
        View tabs = root.findViewWithTag("symbols-tabs");
        assertNotNull(tabs);
        int height = tabs.getHeight();
        assertTrue(height > 0);
        assertEquals(height, grid.getChildAt(0).getTop());
        assertEquals(8, grid.getNumColumns());
        scrollGrid(grid, height * 3);
        assertEquals(-height, tabs.getTranslationY(), 0f);
        assertTrue(grid.getChildAt(0).getTop() <= 0);
        scrollGrid(grid, -height);
        assertTrue(grid.canScrollVertically(-1));
        assertEquals(0f, tabs.getTranslationY(), 0f);
        scrollGrid(grid, height);
        assertEquals(-height, tabs.getTranslationY(), 0f);
        View body = (View) grid.getParent();
        touch(body, 0, 150, 190);
        touch(body, 2, 470, 190);
        touch(body, 1, 790, 190);
        assertEquals("POPULAR", store.last());
        assertEquals(0f, tabs.getTranslationY(), 0f);
    }

    @Test
    public void tenColumnsStayTenWhenTheKeyboardIsNarrow() {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = new TestImeService(context);
        var prefs = context.getSharedPreferences("test-symbols", 0);
        prefs.edit().putString("pref_custom_symbols_layout",
                "{\"version\":1,\"columns\":10,\"size\":20,\"enabled\":true,\"groups\":[]}").commit();
        var store = new GboardCustomSymbolsStorage(prefs, () -> {});
        GboardTopRowPanelRuntime.start(service);
        assertTrue(GboardCustomSymbolsPanel.toggle(GboardCustomSymbolsConfig.read(prefs),
                store, () -> {}, (key, items, from, to, rejected) -> {}));
        android.widget.GridView grid = service.inputArea.findViewWithTag("symbols-grid");
        float density = context.getResources().getDisplayMetrics().density;
        grid.measure(View.MeasureSpec.makeMeasureSpec((int) (density * 395), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec((int) (density * 280), View.MeasureSpec.EXACTLY));
        assertEquals(10, grid.getNumColumns());
    }

    @Test
    public void changingGroupsDuringDragCannotReorderTheNewPage() {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = dockedIme(context, 800);
        var prefs = context.getSharedPreferences("drag-switch", 0);
        var config = GboardCustomSymbolsConfig.defaults();
        config.add("First", "A B C");
        config.add("Second", "D E F");
        var writes = new ArrayList<String>();
        GboardTopRowPanelRuntime.start(service);
        assertTrue(GboardCustomSymbolsPanel.toggle(config,
                new GboardCustomSymbolsStorage(prefs, () -> {}), () -> {},
                (key, items, from, to, rejected) -> writes.add(key)));
        View root = service.inputArea;
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 800);
        android.widget.GridView grid = root.findViewWithTag("symbols-grid");
        View source = grid.getChildAt(0);
        View target = grid.getChildAt(2);
        View body = (View) grid.getParent();
        touch(body, 0, source.getLeft() + 5, source.getTop() + 5);
        grid.getOnItemLongClickListener().onItemLongClick(grid, source, 0, 0);
        findClickableTileByText(root, "Second").performClick();
        assertEquals("D", grid.getItemAtPosition(0));
        touch(body, 1, target.getLeft() + 5, target.getTop() + 5);
        assertTrue(writes.toString(), writes.isEmpty());
        assertEquals(List.of("D", "E", "F"), config.symbols("user:Second"));
    }

    @Test
    public void dragReordersWithoutFavoritingAndStarModeNeverTypes() {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = dockedIme(context, 800);
        List<String> committed = new ArrayList<>();
        service.connection = recordingConnection(committed);
        var prefs = context.getSharedPreferences("drag-panel", 0);
        prefs.edit().putString("pref_custom_symbols_layout",
                "{\"version\":1,\"columns\":8,\"enabled\":true,\"groups\":["
                        + "{\"name\":\"Custom\",\"symbols\":\"A B C\"}]}").commit();
        var store = new GboardCustomSymbolsStorage(prefs, () -> {});
        GboardTopRowPanelRuntime.start(service);
        assertTrue(GboardCustomSymbolsPanel.toggle(GboardCustomSymbolsConfig.read(prefs),
                store, () -> {}, (key, items, from, to, rejected) -> {
                    assertTrue(GboardCustomSymbolsConfig.persistMove(prefs, key, items, from, to));
                }));
        View root = service.inputArea;
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 800);
        android.widget.GridView grid = root.findViewWithTag("symbols-grid");
        String first = (String) grid.getItemAtPosition(0);
        View source = grid.getChildAt(0);
        View target = grid.getChildAt(2);
        View body = (View) grid.getParent();
        touch(body, 0, source.getLeft() + 5, source.getTop() + 5);
        grid.getOnItemLongClickListener().onItemLongClick(grid, source, 0, 0);
        touch(body, 2, target.getLeft() + 5, target.getTop() + 5);
        ViewGroup area = (ViewGroup) body;
        View preview = area.getChildAt(area.getChildCount() - 1);
        assertTrue(preview.getY() >= root.findViewWithTag("symbols-tabs").getHeight());
        touch(body, 1, target.getLeft() + 5, target.getTop() + 5);
        assertEquals(first, grid.getItemAtPosition(2));
        touch(body, 0, target.getLeft() + 5, target.getTop() + 5);
        grid.getOnItemLongClickListener().onItemLongClick(grid, target, 2, 2);
        touch(body, 2, source.getLeft() + 5, 5);
        touch(body, 1, source.getLeft() + 5, 5);
        assertEquals(first, grid.getItemAtPosition(2));
        assertTrue(store.favorites().isEmpty());
        android.widget.ImageButton star = root.findViewWithTag("symbols-star");
        ViewGroup header = (ViewGroup) star.getParent();
        android.widget.ImageButton settings = (android.widget.ImageButton) header.getChildAt(2);
        android.widget.ImageButton pin = (android.widget.ImageButton) header.getChildAt(3);
        int size = settings.getDrawable().getIntrinsicWidth();
        assertEquals(size, pin.getDrawable().getIntrinsicWidth());
        assertEquals(size, star.getDrawable().getIntrinsicWidth());
        assertEquals(settings.getWidth(), star.getWidth());
        star.performClick();
        assertEquals(size, star.getDrawable().getIntrinsicWidth());
        grid.performItemClick(target, 2, 2);
        assertEquals(List.of(first), store.favorites());
        assertTrue(committed.isEmpty());
        View edited = grid.getAdapter().getView(2, null, grid);
        assertEquals(first + " ★", edited.getContentDescription());
        star.performClick();
        View normal = grid.getAdapter().getView(2, edited, grid);
        assertEquals(first, normal.getContentDescription());
        assertEquals(List.of(first), store.favorites());
        star.performClick();
        grid.performItemClick(target, 2, 2);
        assertTrue(store.favorites().isEmpty());
        star.performClick();
        grid.performItemClick(target, 2, 2);
        assertEquals(List.of(first), committed);
    }

    @Test
    public void tabsPutCustomGroupsBetweenRecentAndFavoritesAndOnlyTheseAndFavoritesCanDrag() {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = dockedIme(context, 800);
        var prefs = context.getSharedPreferences("tab-order", 0);
        prefs.edit().putString("pref_custom_symbols_layout",
                "{\"version\":1,\"columns\":8,\"enabled\":true,\"groups\":["
                        + "{\"name\":\"Math\",\"symbols\":\"× ÷\"},"
                        + "{\"name\":\"Pairs\",\"symbols\":\"() []\"}]}")
                .putString("jasondev_symbol_last_category", "user:Pairs").commit();
        var store = new GboardCustomSymbolsStorage(prefs, () -> {});
        store.favorite("€");
        store.favorite("±");
        GboardTopRowPanelRuntime.start(service);
        assertTrue(GboardCustomSymbolsPanel.toggle(GboardCustomSymbolsConfig.read(prefs),
                store, () -> {}, (key, items, from, to, rejected) -> {
                    throw new AssertionError("Unexpected custom group write");
                }));
        View root = service.inputArea;
        android.widget.GridView grid = root.findViewWithTag("symbols-grid");
        assertEquals("()", grid.getItemAtPosition(0));
        ViewGroup tabs = (ViewGroup) findClickableTileByText(root, "Math").getParent();
        String[] keys = {"RECENTS", "user:Math", "user:Pairs", "FAVORITES", "POPULAR"};
        for (int i = 0; i < keys.length; i++) {
            tabs.getChildAt(i).performClick();
            if (i == 0) assertEquals(0, grid.getCount());
            else assertEquals(keys[i], store.last());
            assertEquals(i >= 1 && i <= 3, grid.isLongClickable());
        }
        tabs.getChildAt(3).performClick();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 800);
        View source = grid.getChildAt(0);
        View target = grid.getChildAt(1);
        View body = (View) grid.getParent();
        touch(body, 0, source.getLeft() + 5, source.getTop() + 5);
        grid.getOnItemLongClickListener().onItemLongClick(grid, source, 0, 0);
        touch(body, 2, target.getLeft() + 5, target.getTop() + 5);
        touch(body, 1, target.getLeft() + 5, target.getTop() + 5);
        assertEquals(List.of("€", "±"), store.favorites());
    }

    private static void scrollGrid(android.widget.GridView grid, int pixels) {
        grid.scrollListBy(pixels);
        // This test platform stores the listener without dispatching scrollListBy events.
        org.robolectric.Shadows.shadowOf(grid).getOnScrollListener().onScroll(
                grid, grid.getFirstVisiblePosition(), grid.getChildCount(), grid.getCount());
    }

    private static void touch(View view, int action, float x, float y) {
        var event = android.view.MotionEvent.obtain(0, 50L, action, x, y, 0);
        view.dispatchTouchEvent(event);
        event.recycle();
    }

    @After public void endSession() { GboardTopRowPanelRuntime.end(); }

    @Test public void panelRunsWithOnlyTheSharedLifecycleAndNeverReusesAnEditor() {
        Context context = RuntimeEnvironment.getApplication();
        TestImeService service = new TestImeService(context);
        GboardTopRowPanelRuntime.start(service);
        assertTrue(GboardSymbolsAccessPoint.toggle(context));
        android.widget.GridView grid = service.inputArea.findViewWithTag("symbols-grid");
        assertNotNull(grid);
        service.connection = (InputConnection) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{InputConnection.class},
                (proxy, method, args) -> { throw new AssertionError("failed editor"); });
        grid.performItemClick(new View(context), 0, 0);
        assertNull(service.inputArea.findViewWithTag("symbols-grid"));
        GboardTopRowPanelRuntime.end();
        assertFalse(GboardSymbolsAccessPoint.toggle(context));
    }

    private static InputConnection recordingConnection(List<String> committed) {
        return (InputConnection) Proxy.newProxyInstance(
                GboardSymbolsPanelTest.class.getClassLoader(),
                new Class<?>[] {InputConnection.class},
                (proxy, method, args) -> {
                    if ("commitText".equals(method.getName()) && args != null && args.length >= 1) {
                        committed.add(String.valueOf(args[0]));
                        return true;
                    }
                    if (method.getReturnType() == boolean.class) {
                        return true;
                    }
                    if (method.getReturnType() == int.class) {
                        return 0;
                    }
                    return null;
                });
    }

    private static View findClickableTileByText(View root, String text) {
        if (root instanceof TextView tv && text.contentEquals(tv.getText())) {
            View current = tv;
            while (current != null && !current.isClickable()) {
                current = current.getParent() instanceof View parent ? parent : null;
            }
            return current;
        }
        if (root instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findClickableTileByText(group.getChildAt(i), text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private Dialog dockedWindow;

    private TestImeService dockedIme(Context context, int height) {
        TestImeService service = new TestImeService(context);
        View keyboard = new View(context);
        keyboard.setTag(".keyboard-base-area.keyboard-outline");
        service.inputArea.addView(keyboard);
        dockedWindow = service.dialog;
        dockedWindow.show();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        service.inputArea.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        service.inputArea.layout(0, 0, 1080, height);
        assertTrue(keyboard.isAttachedToWindow());
        assertEquals(height, keyboard.getHeight());
        return service;
    }

    @After public void closeDockedWindow() {
        if (dockedWindow != null) dockedWindow.dismiss();
    }

    private static final class TestImeService extends InputMethodService {
        final Dialog dialog;
        final FrameLayout inputArea;
        EditorInfo editorInfo = new EditorInfo();
        InputConnection connection;

        TestImeService(Context context) {
            attachBaseContext(context);
            dialog = new Dialog(context);
            inputArea = new FrameLayout(context);
            inputArea.setId(android.R.id.inputArea);
            dialog.setContentView(inputArea);
        }

        @Override
        public Dialog getWindow() {
            return dialog;
        }

        @Override
        public EditorInfo getCurrentInputEditorInfo() {
            return editorInfo;
        }

        @Override
        public InputConnection getCurrentInputConnection() {
            return connection;
        }
    }
}
