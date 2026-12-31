package dev.jason.gboardpatches.extension.secondtoolbar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.inputmethodservice.InputMethodService;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarConfig.CatalogEntry;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarRuntime.ToolbarButton;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarRuntime.ToolbarHost;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarRuntime.ToolbarState;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class GboardSecondToolbarTest {
    private static final int FAKE_HEADER_ID = 0x7f0b05ea;

    @After
    public void tearDown() {
        GboardSecondToolbarRuntime.resetForTests();
    }

    @Test
    public void defaultsAndSettingsScreenMatchExpectedConfiguration() {
        assertFalse(GboardSecondToolbarConfig.DEFAULT_ENABLED);
        assertTrue(GboardSecondToolbarConfig.DEFAULT_TOOLBAR_TOGGLE_ENABLED);
        assertEquals(GboardSecondToolbarConfig.POSITION_ABOVE,
                GboardSecondToolbarConfig.DEFAULT_POSITION);
        assertEquals(7, GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT);

        GboardSecondToolbarSettings.Snapshot nullSnapshot = GboardSecondToolbarSettings.read(null);
        assertFalse(nullSnapshot.enabled);
        assertTrue(nullSnapshot.toolbarToggleEnabled);
        assertTrue(nullSnapshot.positionAbove);
        assertEquals(GboardSecondToolbarConfig.POSITION_ABOVE, nullSnapshot.position);
        assertEquals(GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT, nullSnapshot.visibleCount);

        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        GboardSecondToolbarSettingsFeature feature = new GboardSecondToolbarSettingsFeature(service);
        dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Screen screen =
                feature.buildScreen(new dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.FeatureHost() {
                    @Override
                    public Context getContext() {
                        return service;
                    }

                    @Override
                    public void submit(
                            dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Intent intent) {
                    }
                });
        List<dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Section> sections =
                screen.getSections();
        assertEquals(2, sections.size());
        List<dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Row> generalRows =
                sections.get(0).getItems();
        assertEquals(4, generalRows.size());
        assertEquals("", generalRows.get(0).getSummary());
        assertTrue(generalRows.get(2) instanceof dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.ToggleRow);
        assertFalse(generalRows.get(2).getSummary().isEmpty());
        assertEquals("", generalRows.get(3).getSummary());
        assertFalse(GboardSecondToolbarConfig.DEFAULT_AUTO_CLOSE_AFTER_TAP);
        assertFalse(nullSnapshot.autoCloseAfterTap);

        List<dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Row> layoutRows =
                sections.get(1).getItems();
        assertEquals(5, layoutRows.size());
        assertTrue(layoutRows.get(0) instanceof dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.SelectorRow);
        assertTrue(layoutRows.get(1) instanceof dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.SelectorRow);
        assertTrue(layoutRows.get(2) instanceof dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.SliderRow);
        assertTrue(layoutRows.get(3) instanceof dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.SliderRow);
        assertTrue(layoutRows.get(4) instanceof dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.SliderRow);

        dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.SliderRow visibleCountSlider =
                (dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.SliderRow) layoutRows.get(2);
        assertEquals(GboardSecondToolbarSettingsFeature.SLIDER_SYNC_PRIMARY_VALUE,
                visibleCountSlider.getMin());
        assertEquals(GboardSecondToolbarConfig.MAX_VISIBLE_COUNT, visibleCountSlider.getMax());
        assertEquals(1, visibleCountSlider.getStep());
        assertEquals(Integer.valueOf(GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT),
                visibleCountSlider.getDefaultValue());
        assertEquals("5", visibleCountSlider.formatValue(5));
        assertTrue(visibleCountSlider.formatValue(7).contains("7"));
        assertFalse(visibleCountSlider.formatValue(
                GboardSecondToolbarSettingsFeature.SLIDER_SYNC_PRIMARY_VALUE).isEmpty());
        assertEquals(GboardSecondToolbarSettingsFeature.SLIDER_SYNC_PRIMARY_VALUE,
                GboardSecondToolbarSettingsFeature.toVisibleCountSliderValue(
                        GboardSecondToolbarConfig.VISIBLE_COUNT_MATCH_PRIMARY));
        assertEquals(GboardSecondToolbarConfig.VISIBLE_COUNT_MATCH_PRIMARY,
                GboardSecondToolbarSettingsFeature.fromVisibleCountSliderValue(
                        GboardSecondToolbarSettingsFeature.SLIDER_SYNC_PRIMARY_VALUE));
        assertEquals(8, GboardSecondToolbarSettingsFeature.fromVisibleCountSliderValue(8));
    }

    @Test
    public void configCodecRoundTripsTokensAndCatalog() {
        assertTrue(GboardSecondToolbarConfig.defaultTokens().contains("textediting"));
        assertFalse(GboardSecondToolbarConfig.defaultTokens().contains("text_editing"));

        List<String> tokens = List.of(
                "clipboard", "translate", "text_editing", "clipboard", " ", "settings");
        String json = GboardSecondToolbarConfig.serializeTokensJson(tokens);
        assertEquals(List.of("clipboard", "translate", "textediting", "settings"),
                GboardSecondToolbarConfig.parseTokensJson(json));
        assertEquals(List.of("textediting"),
                GboardSecondToolbarConfig.parseTokensJson("[\"text_editing\",\"textediting\"]"));

        List<CatalogEntry> catalog = List.of(
                new CatalogEntry("clipboard", "Clipboard", 123, "ic_clip", 777),
                new CatalogEntry("translate", "Translate", 456, "ic_trans", 888),
                new CatalogEntry("clipboard", "Dup", 999, "ic_dup", 999));
        String catalogJson = GboardSecondToolbarConfig.serializeCatalogJson(catalog);
        List<CatalogEntry> decoded = GboardSecondToolbarConfig.parseCatalogJson(catalogJson);
        assertEquals(2, decoded.size());
        assertEquals("clipboard", decoded.get(0).token);
        assertEquals("Clipboard", decoded.get(0).label);
        assertEquals(123, decoded.get(0).iconResId);
        assertEquals("ic_clip", decoded.get(0).iconResName);
        assertEquals(777, decoded.get(0).labelResId);
        assertEquals("translate", decoded.get(1).token);
        assertEquals(888, decoded.get(1).labelResId);
    }

    @Test
    public void editorLocalizesBothPatchesSyntheticAndGboardOfficialLabels() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        Resources base = service.getResources();
        Resources fakeLocalizedGboardResources = new Resources(
                base.getAssets(), base.getDisplayMetrics(), base.getConfiguration()) {
            @Override
            public String getString(int id) throws NotFoundException {
                if (id == 0x7f140123) {
                    return "Translate (Localized)";
                }
                return super.getString(id);
            }
        };
        CatalogEntry officialWithZhFallback = new CatalogEntry(
                "translate", "翻譯", 0, "", 0x7f140123);
        assertEquals(
                "Translate (Localized)",
                GboardSecondToolbarEditorDialog.resolveLabel(
                        service, fakeLocalizedGboardResources, officialWithZhFallback, "translate"));

        CatalogEntry syntheticWithZhFallback = new CatalogEntry(
                "text_edit_paste_plain_text", "純文字貼上", 0, "", 0);
        String resolvedSynthetic = GboardSecondToolbarEditorDialog.resolveLabel(
                service, fakeLocalizedGboardResources, syntheticWithZhFallback,
                "text_edit_paste_plain_text");
        assertFalse("Synthetic label should follow Patches language, not stale zh-TW catalog text",
                "純文字貼上".equals(resolvedSynthetic));
    }

    @Test
    public void failedObserverRemovalStillDetachesToolbar() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();
        FrameLayout area = (FrameLayout) service.keyboardHolder.getParent();
        boolean[] broken = {false};
        FrameLayout content = new FrameLayout(service) {
            @Override public android.view.ViewTreeObserver getViewTreeObserver() {
                if (broken[0]) throw new LinkageError("window closed");
                return super.getViewTreeObserver();
            }
        };
        ViewGroup parent = (ViewGroup) area.getParent();
        parent.removeView(area);
        content.addView(area);
        parent.setId(View.NO_ID);
        content.setId(android.R.id.content);
        parent.addView(content);
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override public ToolbarState loadState(Context context) {
                return new ToolbarState(true, true, true, List.of(
                        new ToolbarButton("clipboard", "Clipboard", new ColorDrawable(Color.WHITE), false)));
            }
            @Override public boolean triggerButton(InputMethodService ime, String token) { return true; }
        });
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        assertTrue(GboardSecondToolbarRuntime.isAttached());
        broken[0] = true;
        GboardSecondToolbarRuntime.onSessionEnded();
        assertFalse(GboardSecondToolbarRuntime.isAttached());
        assertEquals(2, service.keyboardHolder.getChildCount());
    }

    @Test public void rejectedModeChangeDropsOldToolbar() throws Exception {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();
        FrameLayout area = service.dialog.findViewById(android.R.id.content);
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override public ToolbarState loadState(Context context) {
                return new ToolbarState(true, true, true, List.of(
                        new ToolbarButton("clipboard", "Clipboard", new ColorDrawable(Color.WHITE), false)));
            }
            @Override public boolean triggerButton(InputMethodService ime, String token) { return true; }
        });
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(3, service.keyboardHolder.getChildCount());
        var field = GboardSecondToolbarRuntime.class.getDeclaredField("mainHandler");
        field.setAccessible(true);
        Object original = field.get(null);
        try {
            field.set(null, new android.os.Handler(Looper.getMainLooper()) {
                @Override public boolean sendMessageAtTime(android.os.Message message, long time) {
                    throw new LinkageError("queue closed");
                }
            });
            var floating = new dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture(service);
            floating.place(area, 50, 60, 220, 260);
            area.getViewTreeObserver().dispatchOnGlobalLayout();
            assertEquals(2, service.keyboardHolder.getChildCount());
            assertEquals(2, floating.keys.getChildCount());
        } finally {
            field.set(null, original);
        }
    }

    @Test
    public void switchingKeyboardWithoutNewEditorMovesOneToolbarAndCleansUpOnEnd() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();
        FrameLayout area = service.dialog.findViewById(android.R.id.content);
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override public ToolbarState loadState(Context context) {
                return new ToolbarState(true, true, true, List.of(
                        new ToolbarButton("clipboard", "Clipboard", new ColorDrawable(Color.WHITE), false)));
            }
            @Override public boolean triggerButton(InputMethodService ime, String token) { return true; }
        });
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        assertEquals(3, service.keyboardHolder.getChildCount());
        var floating = new dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture(service);
        // The outgoing holder can stay visible for the entire transition.
        floating.place(area, 50, 60, 220, 260);
        area.getViewTreeObserver().dispatchOnGlobalLayout();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(2, service.keyboardHolder.getChildCount());
        assertEquals(3, floating.keys.getChildCount());
        assertEquals(GboardSecondToolbarRuntime.TOOLBAR_TAG, floating.keys.getChildAt(0).getTag());
        floating.setAlpha(0f);
        area.getViewTreeObserver().dispatchOnGlobalLayout();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(2, floating.keys.getChildCount());
        assertEquals(3, service.keyboardHolder.getChildCount());
        GboardSecondToolbarRuntime.onSessionEnded();
        area.getViewTreeObserver().dispatchOnGlobalLayout();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(2, service.keyboardHolder.getChildCount());
    }

    @Test
    public void mountsAboveAndBelowHeaderHolderAndTriggersAccessPoints() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();

        List<String> triggered = new ArrayList<>();
        boolean[] positionAbove = {true};
        int[] syncCalls = {0};

        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                return new ToolbarState(
                        true,
                        positionAbove[0],
                        true,
                        List.of(
                                new ToolbarButton(
                                        "clipboard", "Clipboard",
                                        new ColorDrawable(Color.WHITE), false),
                                new ToolbarButton(
                                        "translate", "Translate",
                                        new ColorDrawable(Color.WHITE), false)));
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                triggered.add(token);
                return true;
            }

            @Override
            public void maybeSyncCatalog(Context context) {
                syncCalls[0]++;
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        assertTrue(GboardSecondToolbarRuntime.isAttached());
        assertEquals(1, syncCalls[0]);
        assertEquals(3, service.keyboardHolder.getChildCount());
        View injectedAbove = service.keyboardHolder.getChildAt(0);
        assertEquals(GboardSecondToolbarRuntime.TOOLBAR_TAG, injectedAbove.getTag());
        assertEquals(service.headerHolder, service.keyboardHolder.getChildAt(1));

        LinearLayout buttons = injectedAbove.findViewWithTag(
                GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertNotNull(buttons);
        assertEquals(2, buttons.getChildCount());
        buttons.getChildAt(0).performClick();
        buttons.getChildAt(1).performClick();
        assertEquals(List.of("clipboard", "translate"), triggered);

        // Switch position to BELOW headerHolder.
        positionAbove[0] = false;
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        assertEquals(3, service.keyboardHolder.getChildCount());
        assertEquals(service.headerHolder, service.keyboardHolder.getChildAt(0));
        assertEquals(GboardSecondToolbarRuntime.TOOLBAR_TAG,
                service.keyboardHolder.getChildAt(1).getTag());

        GboardSecondToolbarRuntime.onSessionEnded();
        assertFalse(GboardSecondToolbarRuntime.isAttached());
        assertEquals(2, service.keyboardHolder.getChildCount());
    }

    @Test
    public void mirrorsOfficialHeaderHeightAndAccessPointIconSize() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        FrameLayout header = new FrameLayout(service);
        header.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 48));
        header.layout(0, 0, 400, 48);

        android.widget.ImageView officialIcon = new android.widget.ImageView(service);
        officialIcon.setTag(".icon.for-access-point-icon.non-linear-scale");
        officialIcon.setImageDrawable(new ColorDrawable(Color.WHITE));
        officialIcon.setLayoutParams(new FrameLayout.LayoutParams(22, 22));
        officialIcon.layout(0, 0, 22, 22);
        header.addView(officialIcon);

        GboardSecondToolbarRuntime.HeaderMetrics metrics =
                GboardSecondToolbarRuntime.measureHeaderMetrics(service, header);
        assertEquals(48, metrics.barHeightPx);
        assertEquals(22, metrics.iconSizePx);

        GboardSecondToolbarRuntime.HeaderMetrics flush =
                GboardSecondToolbarRuntime.measureHeaderMetrics(service, header, 100, 0);
        assertEquals(22, flush.iconSizePx);
        assertEquals(22, flush.barHeightPx);

        GboardSecondToolbarRuntime.HeaderMetrics ultraCompact =
                GboardSecondToolbarRuntime.measureHeaderMetrics(service, header, 50, 0);
        assertEquals(11, ultraCompact.iconSizePx);
        assertEquals(14, ultraCompact.barHeightPx);

        GboardSecondToolbarRuntime.HeaderMetrics compact =
                GboardSecondToolbarRuntime.measureHeaderMetrics(service, header, 80, 50);
        assertEquals(18, compact.iconSizePx);
        assertEquals(33, compact.barHeightPx);

        GboardSecondToolbarRuntime.HeaderMetrics enlarged =
                GboardSecondToolbarRuntime.measureHeaderMetrics(service, header, 150, 150);
        assertEquals(33, enlarged.iconSizePx);
        assertEquals(72, enlarged.barHeightPx);

        android.graphics.Bitmap smallBitmap =
                android.graphics.Bitmap.createBitmap(20, 20, android.graphics.Bitmap.Config.ARGB_8888);
        officialIcon.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        officialIcon.setImageDrawable(new BitmapDrawable(service.getResources(), smallBitmap));
        officialIcon.setLayoutParams(new FrameLayout.LayoutParams(28, 28));
        officialIcon.layout(0, 0, 28, 28);
        GboardSecondToolbarRuntime.HeaderMetrics centerInsideMetrics =
                GboardSecondToolbarRuntime.measureHeaderMetrics(service, header);
        assertEquals(20, centerInsideMetrics.iconSizePx);
    }

    @Test
    public void alignmentCenterAndEvenHandleFitAndOverflowCleanly() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();
        service.headerHolder.layout(0, 0, 400, 48);
        for (int index = 0; index < 7; index++) {
            android.widget.ImageView official = new android.widget.ImageView(service);
            official.setTag(".icon.for-access-point-icon.non-linear-scale");
            official.setImageDrawable(new ColorDrawable(Color.WHITE));
            int centerX = 28 + index * 56;
            official.layout(centerX - 11, 13, centerX + 11, 35);
            service.headerHolder.addView(official);
        }

        String[] alignmentMode = {GboardSecondToolbarConfig.ALIGNMENT_CENTER};
        int[] buttonCount = {3};
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                List<ToolbarButton> buttons = new ArrayList<>();
                for (int i = 0; i < buttonCount[0]; i++) {
                    buttons.add(new ToolbarButton(
                            "btn_" + i, "Btn " + i,
                            new ColorDrawable(Color.WHITE), false));
                }
                return new ToolbarState(
                        true,
                        true,
                        alignmentMode[0],
                        85,
                        80,
                        true,
                        buttons);
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                return true;
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        View injected = service.keyboardHolder.getChildAt(0);
        android.widget.HorizontalScrollView scroll =
                injected.findViewWithTag(GboardSecondToolbarRuntime.SURFACE_TAG);
        LinearLayout buttonsRow = injected.findViewWithTag(
                GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertTrue(scroll.isFillViewport());
        assertEquals(android.view.Gravity.CENTER, buttonsRow.getGravity());
        assertEquals(56, buttonsRow.getChildAt(0).getLayoutParams().width);
        assertEquals(42, injected.getLayoutParams().height);

        buttonCount[0] = 10;
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        injected = service.keyboardHolder.getChildAt(0);
        scroll = injected.findViewWithTag(GboardSecondToolbarRuntime.SURFACE_TAG);
        buttonsRow = injected.findViewWithTag(GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertFalse(scroll.isFillViewport());
        assertEquals(56, buttonsRow.getChildAt(0).getLayoutParams().width);

        alignmentMode[0] = GboardSecondToolbarConfig.ALIGNMENT_EVEN;
        buttonCount[0] = 3;
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        injected = service.keyboardHolder.getChildAt(0);
        scroll = injected.findViewWithTag(GboardSecondToolbarRuntime.SURFACE_TAG);
        buttonsRow = injected.findViewWithTag(GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertTrue(scroll.isFillViewport());
        LinearLayout.LayoutParams lp0 =
                (LinearLayout.LayoutParams) buttonsRow.getChildAt(0).getLayoutParams();
        assertEquals(0, lp0.width);
        assertEquals(1f, lp0.weight, 0.001f);
    }

    @Test
    public void syncsHeaderAreaBackgroundWithoutDivider() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();

        ColorDrawable holderBg = new ColorDrawable(0xFF1A1C1E);
        service.headerHolder.setBackground(holderBg);

        FrameLayout headerArea = new FrameLayout(service);
        headerArea.setTag(".keyboard-header-area");
        ColorDrawable headerAreaBg = new ColorDrawable(0xFF282B30);
        headerAreaBg.setAlpha(220);
        headerArea.setBackground(headerAreaBg);
        ((FrameLayout) service.headerHolder).addView(headerArea);

        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                return new ToolbarState(
                        true,
                        true,
                        true,
                        List.of(new ToolbarButton(
                                "clipboard", "Clipboard",
                                new ColorDrawable(Color.WHITE), false)));
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                return true;
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        View injected = service.keyboardHolder.getChildAt(0);
        assertEquals(GboardSecondToolbarRuntime.TOOLBAR_TAG, injected.getTag());
        assertEquals(1, ((ViewGroup) injected).getChildCount());
        assertTrue(injected.getBackground() instanceof ColorDrawable);
        assertEquals(0xFF1A1C1E, ((ColorDrawable) injected.getBackground()).getColor());
        assertFalse(injected.getBackground() == holderBg);

        View surface = injected.findViewWithTag(GboardSecondToolbarRuntime.SURFACE_TAG);
        assertNotNull(surface);
        assertTrue(surface.getBackground() instanceof ColorDrawable);
        assertEquals(headerAreaBg.getColor(), ((ColorDrawable) surface.getBackground()).getColor());
        assertEquals(220, surface.getBackground().getAlpha());
        assertFalse(surface.getBackground() == headerAreaBg);
    }

    @Test
    public void alignsColumnsAndSyncsThemedIconTintFromOfficialHeader() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();

        // Simulate 400px header with 8 official icons spaced 50px apart, first center at 22px
        // (startOffset = 22 - 25 = -3px, exercising the negative-offset exact-alignment branch).
        service.headerHolder.layout(0, 0, 400, 48);
        int customBlue = 0xFF2E86C1;
        for (int index = 0; index < 8; index++) {
            android.widget.ImageView official = new android.widget.ImageView(service);
            official.setTag(index == 0
                    ? ".icon.for-access-point-icon.entry.non-linear-scale"
                    : ".icon.for-access-point-icon.non-linear-scale");
            official.setImageDrawable(new ColorDrawable(Color.WHITE));
            // Entry icon is white/gray; regular toolbar icons are custom theme blue.
            official.setImageTintList(android.content.res.ColorStateList.valueOf(
                    index == 0 ? 0xFFE8EAED : customBlue));
            int centerX = 22 + index * 50;
            official.layout(centerX - 12, 12, centerX + 12, 36);
            service.headerHolder.addView(official);
        }

        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                List<ToolbarButton> buttons = new ArrayList<>();
                for (int i = 0; i < 10; i++) {
                    buttons.add(new ToolbarButton(
                            "btn_" + i, "Btn " + i,
                            new ColorDrawable(Color.WHITE), false));
                }
                return new ToolbarState(
                        true,
                        true,
                        GboardSecondToolbarConfig.ALIGNMENT_LEFT,
                        GboardSecondToolbarConfig.VISIBLE_COUNT_MATCH_PRIMARY,
                        GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                        GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                        true,
                        buttons.size(),
                        buttons);
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                return true;
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        View injected = service.keyboardHolder.getChildAt(0);
        LinearLayout buttonsRow = injected.findViewWithTag(
                GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertNotNull(buttonsRow);
        assertEquals(0, buttonsRow.getPaddingLeft());

        // Slot 0 width = 50 - 3 = 47 with right padding 3 -> content center = (47 - 3) / 2 = 22px!
        View slot0 = buttonsRow.getChildAt(0);
        View slot1 = buttonsRow.getChildAt(1);
        assertEquals(47, slot0.getLayoutParams().width);
        assertEquals(3, slot0.getPaddingRight());
        assertEquals(50, slot1.getLayoutParams().width);
        assertEquals(0, slot1.getPaddingRight());

        // Extracted official icon tint should pick the blue toolbar icon (skipping .entry icon).
        Integer extracted = GboardSecondToolbarRuntime.extractOfficialIconTint(service.headerHolder);
        assertNotNull(extracted);
        assertEquals(Integer.valueOf(customBlue), extracted);
    }

    @Test
    public void configSanitizesVisibleCountBounds() {
        assertEquals(0, GboardSecondToolbarConfig.sanitizeVisibleCount(-5));
        assertEquals(0, GboardSecondToolbarConfig.sanitizeVisibleCount(0));
        assertEquals(3, GboardSecondToolbarConfig.sanitizeVisibleCount(1));
        assertEquals(3, GboardSecondToolbarConfig.sanitizeVisibleCount(2));
        assertEquals(3, GboardSecondToolbarConfig.sanitizeVisibleCount(3));
        assertEquals(7, GboardSecondToolbarConfig.sanitizeVisibleCount(7));
        assertEquals(10, GboardSecondToolbarConfig.sanitizeVisibleCount(10));
        assertEquals(10, GboardSecondToolbarConfig.sanitizeVisibleCount(15));
    }

    @Test
    public void independentVisibleCountDecouplesSecondRowFromPrimaryToolbarCount() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();

        // Simulate 400px header with only 5 wide-spaced primary icons (pitch = 88px),
        // matching the 4-access-point + menu primary toolbar scenario.
        service.headerHolder.layout(0, 0, 400, 48);
        for (int index = 0; index < 5; index++) {
            android.widget.ImageView official = new android.widget.ImageView(service);
            official.setTag(".icon.for-access-point-icon.non-linear-scale");
            official.setImageDrawable(new ColorDrawable(Color.WHITE));
            int centerX = 24 + index * 88;
            official.layout(centerX - 11, 13, centerX + 11, 35);
            service.headerHolder.addView(official);
        }

        String[] alignmentMode = {GboardSecondToolbarConfig.ALIGNMENT_CENTER};
        int[] visibleCount = {GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT};
        int[] buttonCount = {7};
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                List<ToolbarButton> buttons = new ArrayList<>();
                for (int i = 0; i < buttonCount[0]; i++) {
                    buttons.add(new ToolbarButton(
                            "btn_" + i, "Btn " + i,
                            new ColorDrawable(Color.WHITE), false));
                }
                return new ToolbarState(
                        true,
                        true,
                        alignmentMode[0],
                        visibleCount[0],
                        GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                        GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                        true,
                        buttons.size(),
                        buttons);
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                return true;
            }
        });

        // Default visibleCount=7 in CENTER mode: all 7 buttons fit cleanly (56px each, 7*56=392 <= 400).
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        View injected = service.keyboardHolder.getChildAt(0);
        android.widget.HorizontalScrollView scroll =
                injected.findViewWithTag(GboardSecondToolbarRuntime.SURFACE_TAG);
        LinearLayout buttonsRow = injected.findViewWithTag(
                GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertTrue(scroll.isFillViewport());
        assertEquals(android.view.Gravity.CENTER, buttonsRow.getGravity());
        assertEquals(56, buttonsRow.getChildAt(0).getLayoutParams().width);

        // Default visibleCount=7 in LEFT mode: independent 56px width, all 7 fit without 88px cutoff.
        alignmentMode[0] = GboardSecondToolbarConfig.ALIGNMENT_LEFT;
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        injected = service.keyboardHolder.getChildAt(0);
        buttonsRow = injected.findViewWithTag(GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertEquals(4, buttonsRow.getPaddingStart());
        assertEquals(56, buttonsRow.getChildAt(0).getLayoutParams().width);
        assertEquals(0, buttonsRow.getChildAt(0).getPaddingEnd());

        // Custom visibleCount=5 with 7 buttons in EVEN mode: overflows into scroll with 78px slots (not 88px).
        alignmentMode[0] = GboardSecondToolbarConfig.ALIGNMENT_EVEN;
        visibleCount[0] = 5;
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        injected = service.keyboardHolder.getChildAt(0);
        scroll = injected.findViewWithTag(GboardSecondToolbarRuntime.SURFACE_TAG);
        buttonsRow = injected.findViewWithTag(GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertFalse(scroll.isFillViewport());
        assertEquals(78, buttonsRow.getChildAt(0).getLayoutParams().width);

        // Custom visibleCount=10 with 10 buttons in CENTER mode: all 10 fit centered at 39px each.
        alignmentMode[0] = GboardSecondToolbarConfig.ALIGNMENT_CENTER;
        visibleCount[0] = 10;
        buttonCount[0] = 10;
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        injected = service.keyboardHolder.getChildAt(0);
        scroll = injected.findViewWithTag(GboardSecondToolbarRuntime.SURFACE_TAG);
        buttonsRow = injected.findViewWithTag(GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertTrue(scroll.isFillViewport());
        assertEquals(39, buttonsRow.getChildAt(0).getLayoutParams().width);

        // Explicit Sync mode (0) with 7 buttons: follows primary toolbar's 88px pitch and scrolls.
        visibleCount[0] = GboardSecondToolbarConfig.VISIBLE_COUNT_MATCH_PRIMARY;
        buttonCount[0] = 7;
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        injected = service.keyboardHolder.getChildAt(0);
        scroll = injected.findViewWithTag(GboardSecondToolbarRuntime.SURFACE_TAG);
        buttonsRow = injected.findViewWithTag(GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertFalse(scroll.isFillViewport());
        assertEquals(88, buttonsRow.getChildAt(0).getLayoutParams().width);

        // Narrow keyboard enforces minimum slot width floor (32px) even when visibleCount=10.
        assertEquals(32, GboardSecondToolbarRuntime.resolveIndependentSlotWidthPx(
                service, 240, 22, 10));
        // Direct callers passing unsanitized visibleCount (1 -> 3) or negative iconSizePx stay safe.
        assertEquals(130, GboardSecondToolbarRuntime.resolveIndependentSlotWidthPx(
                service, 400, -10, 1));
        assertEquals(51, GboardSecondToolbarRuntime.resolveIndependentSlotWidthPx(
                service, 0, 22, 0));

        // Independent mode still lays out LEFT buttons cleanly even when header has no official icons.
        service.headerHolder.removeAllViews();
        alignmentMode[0] = GboardSecondToolbarConfig.ALIGNMENT_LEFT;
        visibleCount[0] = 7;
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        injected = service.keyboardHolder.getChildAt(0);
        buttonsRow = injected.findViewWithTag(GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertEquals(56, buttonsRow.getChildAt(0).getLayoutParams().width);

        // Degenerate zero/negative stepPx must not collapse button widths to 0.
        GboardSecondToolbarRuntime.applyHeaderAlignment(
                injected,
                new GboardSecondToolbarRuntime.HeaderAlignment(400, 0f, 0),
                22,
                GboardSecondToolbarConfig.ALIGNMENT_CENTER,
                7);
        assertEquals(56, buttonsRow.getChildAt(0).getLayoutParams().width);
    }

    @Test
    public void staleRetryDoesNotDetachNewerLiveSessionAndRespectsDisabledButton() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();

        List<String> triggered = new ArrayList<>();
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                return new ToolbarState(
                        true,
                        true,
                        true,
                        List.of(
                                new ToolbarButton(
                                        "undo", "Undo",
                                        new ColorDrawable(Color.WHITE), true),
                                new ToolbarButton(
                                        "clipboard", "Clipboard",
                                        new ColorDrawable(Color.WHITE), false)));
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                triggered.add(token);
                return true;
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        assertTrue(GboardSecondToolbarRuntime.isAttached());

        // Simulate a stale retry callback from an older generation arriving now.
        GboardSecondToolbarRuntime.attachIfReady(service, service.editorInfo, 0L, 1);
        assertTrue("Stale retry must not detach live toolbar",
                GboardSecondToolbarRuntime.isAttached());

        View injected = service.keyboardHolder.getChildAt(0);
        LinearLayout buttons = injected.findViewWithTag(
                GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertNotNull(buttons);
        assertFalse(buttons.getChildAt(0).isEnabled());
        assertTrue(buttons.getChildAt(1).isEnabled());
        buttons.getChildAt(0).performClick();
        buttons.getChildAt(1).performClick();
        assertEquals(List.of("clipboard"), triggered);
    }

    @Test
    public void toggleLiveShowsAndHidesInstantlyWithoutReopeningKeyboard() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();

        boolean[] enabled = {false};
        List<Boolean> persistedWrites = new ArrayList<>();
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                return new ToolbarState(
                        enabled[0],
                        true,
                        true,
                        List.of(new ToolbarButton(
                                "clipboard", "Clipboard",
                                new ColorDrawable(Color.WHITE), false)));
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                return true;
            }

            @Override
            public void setEnabled(Context context, boolean newEnabled) {
                enabled[0] = newEnabled;
                persistedWrites.add(newEnabled);
            }
        });

        // Keyboard opens while Second Toolbar is OFF -> stays hidden.
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        assertFalse(GboardSecondToolbarRuntime.isAttached());
        assertEquals(2, service.keyboardHolder.getChildCount());

        // Tap row-1 toggle button -> expands INSTANTLY without reopening keyboard.
        assertTrue(GboardSecondToolbarRuntime.toggleLive());
        assertTrue(GboardSecondToolbarRuntime.isAttached());
        assertEquals(3, service.keyboardHolder.getChildCount());
        assertEquals(List.of(Boolean.TRUE), persistedWrites);

        // Tap again -> collapses INSTANTLY.
        assertTrue(GboardSecondToolbarRuntime.toggleLive());
        assertFalse(GboardSecondToolbarRuntime.isAttached());
        assertEquals(2, service.keyboardHolder.getChildCount());
        assertEquals(List.of(Boolean.TRUE, Boolean.FALSE), persistedWrites);
    }

    @Test
    public void autoCloseCollapsesAfterTriggeredTapOnlyWhenToggleButtonCanReopen() {
        assertCollapseAfterTap(true, true, true, true);
        assertCollapseAfterTap(false, true, true, false);
        assertCollapseAfterTap(true, false, true, false);
        assertCollapseAfterTap(true, true, false, false);
    }

    private static void assertCollapseAfterTap(
            boolean autoClose, boolean toggleEnabled, boolean triggerResult, boolean expectCollapse) {
        GboardSecondToolbarRuntime.resetForTests();
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();
        boolean[] enabled = {true};
        List<String> triggered = new ArrayList<>();
        List<Boolean> enabledWrites = new ArrayList<>();
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                return new ToolbarState(
                        enabled[0], true, GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                        GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT, 100, 100, true, 1,
                        List.of(new ToolbarButton(
                                "clipboard", "Clipboard", new ColorDrawable(Color.WHITE), false)),
                        autoClose, toggleEnabled);
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                triggered.add(token);
                return triggerResult;
            }

            @Override
            public void setEnabled(Context context, boolean newEnabled) {
                enabled[0] = newEnabled;
                enabledWrites.add(newEnabled);
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        assertTrue(GboardSecondToolbarRuntime.isAttached());
        View clipboard = service.keyboardHolder.findViewWithTag("clipboard");
        assertNotNull(clipboard);
        clipboard.performClick();
        // The button's own action runs before the row is removed.
        assertEquals(List.of("clipboard"), triggered);
        assertTrue(GboardSecondToolbarRuntime.isAttached());
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertEquals(!expectCollapse, GboardSecondToolbarRuntime.isAttached());
        assertEquals(expectCollapse ? List.of(Boolean.FALSE) : List.of(), enabledWrites);
        if (expectCollapse) {
            assertEquals(2, service.keyboardHolder.getChildCount());
            // The toolbar toggle button brings the row back.
            assertTrue(GboardSecondToolbarRuntime.toggleLive());
            assertTrue(GboardSecondToolbarRuntime.isAttached());
        }
    }

    @Test
    public void pinButtonSwitchesAutoCloseFromTheRowAndIsNotTriggeredAsAccessPoint() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();
        boolean[] stored = {false};
        List<String> triggered = new ArrayList<>();
        List<Boolean> autoCloseWrites = new ArrayList<>();
        List<Boolean> enabledWrites = new ArrayList<>();
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                return new ToolbarState(
                        true, true, GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                        GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT, 100, 100, true, 2,
                        List.of(
                                GboardSecondToolbarRuntime.createPinButton(context),
                                new ToolbarButton(
                                        "clipboard", "Clipboard",
                                        new ColorDrawable(Color.WHITE), false)),
                        stored[0], true);
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                triggered.add(token);
                return true;
            }

            @Override
            public void setEnabled(Context context, boolean newEnabled) {
                enabledWrites.add(newEnabled);
            }

            @Override
            public void setAutoCloseAfterTap(Context context, boolean autoClose) {
                stored[0] = autoClose;
                autoCloseWrites.add(autoClose);
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        View pin = service.keyboardHolder.findViewWithTag(GboardSecondToolbarConfig.PIN_TOKEN);
        assertNotNull(pin);
        assertFalse(pin.getContentDescription().toString().isEmpty());
        View pinIcon = pin.findViewWithTag(GboardSecondToolbarRuntime.PIN_ICON_TAG);
        assertNotNull(pinIcon);
        Drawable pinnedIcon = ((android.widget.ImageView) pinIcon).getDrawable();
        assertNotNull(pinnedIcon);
        assertTrue(pinIcon.isActivated());

        // Unpin: the row now closes after a tap, the pin itself never closes it.
        pin.performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of(Boolean.TRUE), autoCloseWrites);
        assertTrue(triggered.isEmpty());
        assertTrue(GboardSecondToolbarRuntime.isAttached());
        assertFalse(pinnedIcon == ((android.widget.ImageView) pinIcon).getDrawable());
        assertFalse(pinIcon.isActivated());

        service.keyboardHolder.findViewWithTag("clipboard").performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(List.of("clipboard"), triggered);
        assertFalse(GboardSecondToolbarRuntime.isAttached());
        assertEquals(List.of(Boolean.FALSE), enabledWrites);
    }

    @Test
    public void pinIsInertAndShowsPinnedWhileToolbarToggleButtonIsOff() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();
        List<Boolean> autoCloseWrites = new ArrayList<>();
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                // Stored auto-close is on, but no toggle button exists to reopen the row.
                return new ToolbarState(
                        true, true, GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                        GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT, 100, 100, true, 1,
                        List.of(GboardSecondToolbarRuntime.createPinButton(context)),
                        true, false);
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                return true;
            }

            @Override
            public void setAutoCloseAfterTap(Context context, boolean autoClose) {
                autoCloseWrites.add(autoClose);
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        View pin = service.keyboardHolder.findViewWithTag(GboardSecondToolbarConfig.PIN_TOKEN);
        assertNotNull(pin);
        assertFalse(pin.isEnabled());
        assertEquals(0.38f, pin.getAlpha(), 0.001f);
        View pinIcon = pin.findViewWithTag(GboardSecondToolbarRuntime.PIN_ICON_TAG);
        assertNotNull(pinIcon);
        assertTrue(pinIcon.isActivated());

        pin.performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue(autoCloseWrites.isEmpty());
        assertTrue(GboardSecondToolbarRuntime.isAttached());
        assertTrue(pinIcon.isActivated());
    }

    @Test
    public void pinAndCollapseSurviveHostWriteFailures() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                return new ToolbarState(
                        true, true, GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                        GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT, 100, 100, true, 2,
                        List.of(
                                GboardSecondToolbarRuntime.createPinButton(context),
                                new ToolbarButton(
                                        "clipboard", "Clipboard",
                                        new ColorDrawable(Color.WHITE), false)),
                        false, true);
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                return true;
            }

            @Override
            public void setEnabled(Context context, boolean newEnabled) {
                throw new IllegalStateException("enabled write");
            }

            @Override
            public void setAutoCloseAfterTap(Context context, boolean autoClose) {
                throw new IllegalStateException("pin write");
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        View pin = service.keyboardHolder.findViewWithTag(GboardSecondToolbarConfig.PIN_TOKEN);
        View pinIcon = pin.findViewWithTag(GboardSecondToolbarRuntime.PIN_ICON_TAG);
        pin.performClick();
        // The row keeps working with the new choice even though it could not be stored.
        assertFalse(pinIcon.isActivated());
        assertTrue(GboardSecondToolbarRuntime.isAttached());

        service.keyboardHolder.findViewWithTag("clipboard").performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        // A failed write must not reach Gboard and leaves the row on screen.
        assertTrue(GboardSecondToolbarRuntime.isAttached());
    }

    @Test
    public void pinIconFollowsStoredAutoCloseOnFirstAttach() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                return new ToolbarState(
                        true, true, GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                        GboardSecondToolbarConfig.DEFAULT_VISIBLE_COUNT, 100, 100, true, 1,
                        List.of(GboardSecondToolbarRuntime.createPinButton(context)),
                        true, true);
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                return true;
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        View pinIcon = service.keyboardHolder.findViewWithTag(
                GboardSecondToolbarRuntime.PIN_ICON_TAG);
        assertNotNull(pinIcon);
        assertFalse("Stored auto-close shows the unpinned icon", pinIcon.isActivated());
    }

    @Test
    public void autoClosePreferenceRoundTripsAndPinTokenSurvivesTokenCodec() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        android.content.SharedPreferences preferences =
                service.getSharedPreferences("second_toolbar_auto_close_test", Context.MODE_PRIVATE);
        GboardSecondToolbarSettings.ensureDefaults(preferences);
        assertFalse(GboardSecondToolbarSettings.read(preferences).autoCloseAfterTap);

        preferences.edit()
                .putBoolean(GboardSecondToolbarConfig.PREF_KEY_ENABLED, true)
                .putBoolean(GboardSecondToolbarConfig.PREF_KEY_AUTO_CLOSE_AFTER_TAP, true)
                .commit();
        assertTrue(GboardSecondToolbarSettings.read(preferences).autoCloseAfterTap);
        assertTrue(GboardSecondToolbarSettings.readRuntime(preferences, null).autoCloseAfterTap);
        assertFalse(GboardSecondToolbarSettings.readRuntime(
                preferences, null, Boolean.FALSE).autoCloseAfterTap);

        String json = GboardSecondToolbarConfig.serializeTokensJson(
                List.of("clipboard", GboardSecondToolbarConfig.PIN_TOKEN));
        assertEquals(List.of("clipboard", GboardSecondToolbarConfig.PIN_TOKEN),
                GboardSecondToolbarConfig.parseTokensJson(json));
    }

    @Test
    public void editorOffersPinButtonWithLocalizedLabelAndPinIcon() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        CatalogEntry pinEntry = new CatalogEntry(GboardSecondToolbarConfig.PIN_TOKEN, "", 0, "");
        String label = GboardSecondToolbarEditorDialog.resolveLabel(
                service, null, pinEntry, GboardSecondToolbarConfig.PIN_TOKEN);
        assertFalse(label.isEmpty());
        assertFalse(GboardSecondToolbarConfig.PIN_TOKEN.equals(label));
        assertNotNull(GboardSecondToolbarEditorDialog.resolveIcon(
                service, null, pinEntry, GboardSecondToolbarConfig.PIN_TOKEN, Color.BLACK));
    }

    @Test
    public void refreshesDisabledAndMissingButtonsAfterColdStartAndStopsWhenReady() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();

        boolean[] ready = {false};
        int[] loadCalls = {0};
        int[] syncCalls = {0};
        List<String> triggered = new ArrayList<>();

        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                loadCalls[0]++;
                if (!ready[0]) {
                    return new ToolbarState(
                            true,
                            true,
                            GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                            GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                            GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                            true,
                            3,
                            List.of(
                                    new ToolbarButton(
                                            "clipboard", "Clipboard",
                                            new ColorDrawable(Color.WHITE), true),
                                    new ToolbarButton(
                                            "translate", "Translate",
                                            new ColorDrawable(Color.WHITE), false)));
                }
                return new ToolbarState(
                        true,
                        true,
                        GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                        GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                        GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                        true,
                        3,
                        List.of(
                                new ToolbarButton(
                                        "clipboard", "Clipboard",
                                        new ColorDrawable(Color.WHITE), false),
                                new ToolbarButton(
                                        "translate", "Translate",
                                        new ColorDrawable(Color.WHITE), false),
                                new ToolbarButton(
                                        "textediting", "Text editing",
                                        new ColorDrawable(Color.WHITE), false)));
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                triggered.add(token);
                return true;
            }

            @Override
            public void maybeSyncCatalog(Context context) {
                syncCalls[0]++;
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        assertTrue(GboardSecondToolbarRuntime.isAttached());
        View mountedBar = service.keyboardHolder.getChildAt(0);
        LinearLayout buttons = mountedBar.findViewWithTag(
                GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertEquals(2, buttons.getChildCount());
        assertFalse(buttons.getChildAt(0).isEnabled());
        assertEquals(1, syncCalls[0]);

        ready[0] = true;
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(200L, TimeUnit.MILLISECONDS);

        assertEquals(mountedBar, service.keyboardHolder.getChildAt(0));
        assertEquals(3, buttons.getChildCount());
        assertTrue(buttons.getChildAt(0).isEnabled());
        assertTrue(buttons.getChildAt(2).isEnabled());
        assertEquals(2, syncCalls[0]);

        buttons.getChildAt(0).performClick();
        buttons.getChildAt(2).performClick();
        assertEquals(List.of("clipboard", "textediting"), triggered);

        int callsOnceReady = loadCalls[0];
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(5000L, TimeUnit.MILLISECONDS);
        assertEquals(callsOnceReady, loadCalls[0]);
    }

    @Test
    public void refreshesOnHeaderLayoutChangeAndCancelsOnSessionEnd() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();

        boolean[] ready = {false};
        int[] loadCalls = {0};
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                loadCalls[0]++;
                if (!ready[0]) {
                    return new ToolbarState(
                            true,
                            true,
                            GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                            GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                            GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                            true,
                            2,
                            List.of(new ToolbarButton(
                                    "clipboard", "Clipboard",
                                    new ColorDrawable(Color.WHITE), true)));
                }
                return new ToolbarState(
                        true,
                        true,
                        GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                        GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                        GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                        true,
                        2,
                        List.of(
                                new ToolbarButton(
                                        "clipboard", "Clipboard",
                                        new ColorDrawable(Color.WHITE), false),
                                new ToolbarButton(
                                        "settings", "Settings",
                                        new ColorDrawable(Color.WHITE), false)));
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                return true;
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        View mountedBar = service.keyboardHolder.getChildAt(0);
        LinearLayout buttons = mountedBar.findViewWithTag(
                GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertEquals(1, buttons.getChildCount());
        assertFalse(buttons.getChildAt(0).isEnabled());

        ready[0] = true;
        service.headerHolder.layout(0, 0, 420, 48);
        assertEquals(2, buttons.getChildCount());
        assertTrue(buttons.getChildAt(0).isEnabled());
        assertTrue(buttons.getChildAt(1).isEnabled());

        ready[0] = false;
        GboardSecondToolbarRuntime.onInputViewStarted(service);
        GboardSecondToolbarRuntime.onSessionEnded();
        int callsAfterEnd = loadCalls[0];
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(5000L, TimeUnit.MILLISECONDS);
        assertEquals(callsAfterEnd, loadCalls[0]);
        assertFalse(GboardSecondToolbarRuntime.isAttached());
    }

    @Test
    public void refreshFailureBoundaryKeepsMountedToolbarIntact() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();

        boolean[] failLoad = {false};
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                if (failLoad[0]) {
                    throw new IllegalStateException("refresh failed");
                }
                return new ToolbarState(
                        true,
                        true,
                        GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                        GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                        GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                        true,
                        2,
                        List.of(new ToolbarButton(
                                "clipboard", "Clipboard",
                                new ColorDrawable(Color.WHITE), true)));
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                return true;
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        assertTrue(GboardSecondToolbarRuntime.isAttached());

        failLoad[0] = true;
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(5000L, TimeUnit.MILLISECONDS);
        assertTrue("Refresh failure must not crash or detach mounted toolbar",
                GboardSecondToolbarRuntime.isAttached());
    }

    @Test
    public void refreshUpdatesLocalizedButtonLabelAndAvoidsDuplicateTimersOnPositionFlip() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        service.installKeyboardHierarchy();

        int[] loadCalls = {0};
        GboardSecondToolbarRuntime.setToolbarHost(new ToolbarHost() {
            @Override
            public ToolbarState loadState(Context context) {
                int call = ++loadCalls[0];
                if (call == 1) {
                    return new ToolbarState(
                            true,
                            true,
                            GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                            GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                            GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                            true,
                            1,
                            List.of(new ToolbarButton(
                                    "clipboard", "clipboard",
                                    new ColorDrawable(Color.WHITE), true)));
                }
                if (call == 2 || call == 3) {
                    return new ToolbarState(
                            true,
                            false,
                            GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                            GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                            GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                            true,
                            1,
                            List.of(new ToolbarButton(
                                    "clipboard", "Clipboard",
                                    new ColorDrawable(Color.WHITE), true)));
                }
                return new ToolbarState(
                        true,
                        false,
                        GboardSecondToolbarConfig.DEFAULT_ALIGNMENT,
                        GboardSecondToolbarConfig.DEFAULT_ICON_SCALE_PERCENT,
                        GboardSecondToolbarConfig.DEFAULT_ROW_HEIGHT_PERCENT,
                        true,
                        1,
                        List.of(new ToolbarButton(
                                "clipboard", "Clipboard Ready",
                                new ColorDrawable(Color.WHITE), false)));
            }

            @Override
            public boolean triggerButton(InputMethodService s, String token) {
                return true;
            }
        });

        GboardSecondToolbarRuntime.onInputViewStarted(service);
        assertEquals(0, service.keyboardHolder.indexOfChild(
                service.keyboardHolder.findViewWithTag(GboardSecondToolbarRuntime.TOOLBAR_TAG)));

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(150L, TimeUnit.MILLISECONDS);
        assertEquals(1, service.keyboardHolder.indexOfChild(
                service.keyboardHolder.findViewWithTag(GboardSecondToolbarRuntime.TOOLBAR_TAG)));
        assertEquals(3, loadCalls[0]);

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(150L, TimeUnit.MILLISECONDS);
        View mountedBar = service.keyboardHolder.findViewWithTag(
                GboardSecondToolbarRuntime.TOOLBAR_TAG);
        LinearLayout buttons = mountedBar.findViewWithTag(
                GboardSecondToolbarRuntime.BUTTONS_CONTAINER_TAG);
        assertEquals("Clipboard Ready", buttons.getChildAt(0).getContentDescription());
        assertTrue(buttons.getChildAt(0).isEnabled());
        assertEquals(4, loadCalls[0]);

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(5000L, TimeUnit.MILLISECONDS);
        assertEquals(4, loadCalls[0]);

        ToolbarState beforeLabel = new ToolbarState(true, true, true, List.of(
                new ToolbarButton("clipboard", "clipboard", new ColorDrawable(Color.WHITE), false)));
        ToolbarState afterLabel = new ToolbarState(true, true, true, List.of(
                new ToolbarButton("clipboard", "Clipboard", new ColorDrawable(Color.WHITE), false)));
        assertFalse(GboardSecondToolbarRuntime.buttonStateSignature(beforeLabel)
                .equals(GboardSecondToolbarRuntime.buttonStateSignature(afterLabel)));
    }

    @Test
    public void editorResolvesCustomDrawnIconsForSyntheticAccessPoints() {
        TestImeService service = Robolectric.buildService(TestImeService.class).create().get();
        List<String> customTokens = List.of(
                "text_edit_copy",
                "text_edit_home",
                "text_edit_end",
                "text_edit_paste",
                "text_edit_paste_plain_text",
                "text_edit_select_all",
                "custom_top_row_panel",
                GboardSecondToolbarConfig.TOOLBAR_TOGGLE_TOKEN);
        for (String token : customTokens) {
            CatalogEntry entry = new CatalogEntry(token, token, 0, "");
            Drawable icon = GboardSecondToolbarEditorDialog.resolveIcon(
                    service, null, entry, token, Color.WHITE);
            assertNotNull("Expected custom icon for " + token, icon);
            assertTrue("Expected custom-rendered BitmapDrawable for " + token,
                    icon instanceof BitmapDrawable);
        }
    }

    public static final class TestImeService extends InputMethodService {
        final EditorInfo editorInfo = new EditorInfo();
        Dialog dialog;
        LinearLayout keyboardHolder;
        FrameLayout headerHolder;

        void installKeyboardHierarchy() {
            dialog = new Dialog(this);
            FrameLayout inputArea = new FrameLayout(this);
            inputArea.setId(android.R.id.inputArea);

            keyboardHolder = new LinearLayout(this);
            keyboardHolder.setOrientation(LinearLayout.VERTICAL);

            headerHolder = new NamedIdFrameLayout(this, FAKE_HEADER_ID, "keyboard_header_view_holder");
            View bodyHolder = new View(this);
            keyboardHolder.addView(headerHolder, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 120));
            keyboardHolder.addView(bodyHolder, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 600));
            inputArea.addView(keyboardHolder);

            Window window = dialog.getWindow();
            assertNotNull(window);
            window.setContentView(inputArea);
        }

        @Override
        public Dialog getWindow() {
            return dialog;
        }

        @Override
        public EditorInfo getCurrentInputEditorInfo() {
            return editorInfo;
        }
    }

    private static final class NamedIdFrameLayout extends FrameLayout {
        private final Resources fakeResources;

        NamedIdFrameLayout(Context context, int fixedId, String entryName) {
            super(context);
            setId(fixedId);
            Resources base = context.getResources();
            this.fakeResources = new Resources(
                    base.getAssets(), base.getDisplayMetrics(), base.getConfiguration()) {
                @Override
                public String getResourceEntryName(int resid) throws NotFoundException {
                    if (resid == fixedId) {
                        return entryName;
                    }
                    return super.getResourceEntryName(resid);
                }
            };
        }

        @Override
        public Resources getResources() {
            return fakeResources;
        }
    }
}
