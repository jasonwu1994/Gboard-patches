package dev.jason.gboardpatches.extension.frostedglass;

import static org.junit.Assert.*;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class GboardFrostedGlassKeyOpacityTest {
    @Test public void keyBackgroundsAndActionShapesFadeWithoutFadingLabelsOrIcons() throws Exception {
        try (Fixture f = new Fixture()) {
            GradientDrawable keyBg = new GradientDrawable();
            keyBg.setColor(Color.WHITE);
            keyBg.setCornerRadius(24);
            FrameLayout key = new FrameLayout(f.activity.get());
            key.setTag(".keytop.with-popup");
            key.setBackground(new InsetDrawable(keyBg, 3));
            TextView label = new TextView(f.activity.get());
            label.setText("Q");
            label.setTextColor(Color.BLACK);
            key.addView(label);
            f.root.addView(key);
            ImageView actionBackground = f.image(".background-icon.for-action-key.non-linear-scale", Color.GREEN);
            ImageView icon = f.image(".icon.for-action-key.non-linear-scale", Color.BLACK);
            f.keys(77);
            f.apply();
            assertEquals(77, keyBg.getAlpha());
            assertEquals(24f, keyBg.getCornerRadius(), 0f);
            assertEquals(77, actionBackground.getDrawable().getAlpha());
            assertEquals(255, icon.getDrawable().getAlpha());
            assertEquals(1f, label.getAlpha(), 0f);
            assertEquals(Color.BLACK, label.getCurrentTextColor());
            assertEquals(1f, key.getAlpha(), 0f);
            assertEquals(77, f.root.getBackground().getAlpha());
        }
    }

    @Test public void oneHandedSideButtonsFadeLikeKeys() throws Exception {
        try (Fixture f = new Fixture()) {
            ColorDrawable buttonBg = new ColorDrawable(0xff2b2c2f);
            View button = new View(f.activity.get());
            button.setTag(".icon.item-ripple.on-surface.side-frame-button");
            button.setBackground(buttonBg);
            f.root.addView(button);
            f.keys(128);
            f.apply();
            assertEquals(128, buttonBg.getAlpha());
            f.keys(-1);
            f.apply();
            assertEquals(255, buttonBg.getAlpha());
        }
    }

    @Test public void followingThemeAndCleanupRestoreTheOriginalKeyAlpha() throws Exception {
        try (Fixture f = new Fixture()) {
            ColorDrawable keyBg = new ColorDrawable(0x80123456);
            View key = new View(f.activity.get());
            key.setTag(".keytop.pill-shaped");
            key.setBackground(keyBg);
            f.root.addView(key);
            f.keys(-1);
            f.apply();
            assertEquals(128, keyBg.getAlpha());
            f.keys(51);
            f.apply();
            assertEquals(51, keyBg.getAlpha());
            f.keys(-1);
            f.apply();
            assertEquals(128, keyBg.getAlpha());
            f.keys(0);
            f.apply();
            assertEquals(0, keyBg.getAlpha());
            f.restore();
            assertEquals(128, keyBg.getAlpha());
            assertEquals(0x80123456, keyBg.getColor());
        }
    }

    @Test public void transparentShapesStayInvisibleAndStableDrawsDoNotRewriteAlpha() throws Exception {
        try (Fixture f = new Fixture()) {
            View empty = new View(f.activity.get());
            empty.setTag(".space_bar");
            empty.setBackgroundColor(Color.TRANSPARENT);
            f.root.addView(empty);
            CountingBackground background = new CountingBackground();
            background.setColor(Color.WHITE);
            View key = new View(f.activity.get());
            key.setTag(".keytop");
            key.setBackground(background);
            f.root.addView(key);
            f.keys(77);
            f.apply();
            int writes = background.writes;
            for (int i = 0; i < 20; i++) f.apply();
            assertEquals(writes, background.writes);
            assertEquals(0, empty.getBackground().getAlpha());
            f.keys(255);
            f.apply();
            assertEquals(255, background.getAlpha());
        }
    }

    static final class CountingBackground extends GradientDrawable {
        int writes;
        @Override public void setAlpha(int value) { writes++; super.setAlpha(value); }
    }

    @Test public void pressedStateKeepsItsOwnColorAndUsesTheSelectedAlpha() throws Exception {
        try (Fixture f = new Fixture()) {
            android.graphics.drawable.StateListDrawable background = new android.graphics.drawable.StateListDrawable();
            background.addState(new int[]{android.R.attr.state_pressed}, new ColorDrawable(Color.RED));
            background.addState(new int[]{}, new ColorDrawable(Color.BLUE));
            View key = new View(f.activity.get());
            key.setTag(".keytop");
            key.setBackground(new InsetDrawable(background, 4));
            f.root.addView(key);
            f.keys(77);
            f.apply();
            assertEquals(Color.BLUE & 0x00ffffff,
                    ((ColorDrawable) background.getCurrent()).getColor() & 0x00ffffff);
            background.setState(new int[]{android.R.attr.state_pressed});
            f.apply();
            assertEquals(Color.RED & 0x00ffffff,
                    ((ColorDrawable) background.getCurrent()).getColor() & 0x00ffffff);
            assertEquals(77, background.getCurrent().getAlpha(), 1);
            f.restore();
            assertEquals(255, background.getCurrent().getAlpha());
        }
    }

    @Test public void followingThemeRestoresEmbeddedPressedStateTransparency() throws Exception {
        try (Fixture f = new Fixture()) {
            android.graphics.drawable.StateListDrawable background = new android.graphics.drawable.StateListDrawable();
            background.addState(new int[]{android.R.attr.state_pressed}, new ColorDrawable(0x80ff0000));
            background.addState(new int[]{}, new ColorDrawable(Color.BLUE));
            View key = new View(f.activity.get());
            key.setTag(".keytop");
            key.setBackground(background);
            f.root.addView(key);
            f.keys(77);
            f.apply();
            background.setState(new int[]{android.R.attr.state_pressed});
            f.apply();
            f.keys(-1);
            f.apply();
            assertEquals(128, background.getCurrent().getAlpha());
            background.setState(new int[]{});
            assertEquals(255, background.getCurrent().getAlpha());
        }
    }

    @Test public void micHeaderBackgroundFadesWithoutTouchingIconOrProtectionLayer() throws Exception {
        try (Fixture f = new Fixture()) {
            GradientDrawable oval = new GradientDrawable();
            oval.setShape(GradientDrawable.OVAL);
            oval.setColor(Color.WHITE);
            android.graphics.drawable.DrawableWrapper tintedOval =
                    new android.graphics.drawable.DrawableWrapper(oval) {};
            FrameLayout micBackground = new FrameLayout(f.activity.get());
            micBackground.setTag(".background-icon.for-mic");
            micBackground.setBackground(tintedOval);
            f.root.addView(micBackground);

            ImageView micIcon = f.image(".icon.for-header-icon.for-mic.non-linear-scale", Color.BLACK);
            ImageView micProtection = f.image(".background-icon.for-mic-protection", Color.WHITE);

            f.keys(77);
            f.apply();
            assertEquals(77, oval.getAlpha());
            assertEquals(GradientDrawable.OVAL, oval.getShape());
            assertEquals(255, micIcon.getDrawable().getAlpha());
            assertEquals(255, micProtection.getDrawable().getAlpha());
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(".background-icon.for-mic-protection"));

            f.keys(-1);
            f.apply();
            assertEquals(255, oval.getAlpha());

            f.keys(51);
            f.apply();
            assertEquals(51, oval.getAlpha());
            f.restore();
            assertEquals(255, oval.getAlpha());
        }
    }

    @Test public void accessPointMenuIconBackgroundFadesInsideFocusRingRippleWithoutTouchingMaskOrIcon() throws Exception {
        try (Fixture f = new Fixture()) {
            GradientDrawable mask = new GradientDrawable();
            mask.setShape(GradientDrawable.OVAL);
            mask.setColor(Color.WHITE);
            GradientDrawable oval = new GradientDrawable();
            oval.setShape(GradientDrawable.OVAL);
            oval.setColor(Color.WHITE);
            android.graphics.drawable.DrawableWrapper tintedOval =
                    new android.graphics.drawable.DrawableWrapper(oval) {};
            android.graphics.drawable.RippleDrawable ripple =
                    new android.graphics.drawable.RippleDrawable(
                            android.content.res.ColorStateList.valueOf(Color.GRAY),
                            tintedOval,
                            mask);
            ripple.setId(0, android.R.id.background);
            android.graphics.drawable.DrawableWrapper focusRing =
                    new android.graphics.drawable.DrawableWrapper(ripple) {};

            FrameLayout slot = new FrameLayout(f.activity.get());
            slot.setTag(".access-point-menu-icon.background-icon.header-icon-item-ripple");
            slot.setBackground(focusRing);
            f.root.addView(slot);

            ImageView icon = f.image(".icon.for-access-point-icon.non-linear-scale", Color.BLACK);

            f.keys(77);
            f.apply();
            assertEquals(77, oval.getAlpha());
            assertEquals(255, mask.getAlpha());
            assertEquals(255, icon.getDrawable().getAlpha());

            f.keys(-1);
            f.apply();
            assertEquals(255, oval.getAlpha());

            f.keys(51);
            f.apply();
            assertEquals(51, oval.getAlpha());
            f.restore();
            assertEquals(255, oval.getAlpha());
        }
    }

    @Test public void expressionFooterSearchPillAndBackButtonFadeWithTheirLayers()
            throws Exception {
        try (Fixture f = new Fixture()) {
            ColorDrawable footerFill = new ColorDrawable(0xff1f1f1f);
            FrameLayout footer = new FrameLayout(f.activity.get());
            footer.setTag(".navbar.for-expression-footer");
            footer.setBackground(footerFill);
            f.root.addView(footer);

            GradientDrawable searchMask = new GradientDrawable();
            searchMask.setColor(Color.WHITE);
            GradientDrawable searchFill = new GradientDrawable();
            searchFill.setColor(Color.DKGRAY);
            android.graphics.drawable.RippleDrawable searchRipple =
                    new android.graphics.drawable.RippleDrawable(
                            android.content.res.ColorStateList.valueOf(Color.GRAY),
                            searchFill, searchMask);
            searchRipple.setId(0, android.R.id.background);
            FrameLayout search = new FrameLayout(f.activity.get());
            search.setTag(".expression-search-box");
            search.setBackground(searchRipple);
            TextView hint = new TextView(f.activity.get());
            hint.setTag(".expression-search-entry-hint");
            hint.setText("Search");
            hint.setTextColor(Color.WHITE);
            search.addView(hint);
            f.root.addView(search);

            GradientDrawable backMask = new GradientDrawable();
            backMask.setShape(GradientDrawable.OVAL);
            backMask.setColor(Color.WHITE);
            GradientDrawable backFill = new GradientDrawable();
            backFill.setShape(GradientDrawable.OVAL);
            backFill.setColor(Color.DKGRAY);
            android.graphics.drawable.RippleDrawable backRipple =
                    new android.graphics.drawable.RippleDrawable(
                            android.content.res.ColorStateList.valueOf(Color.GRAY),
                            backFill, backMask);
            backRipple.setId(0, android.R.id.background);
            FrameLayout back = new FrameLayout(f.activity.get());
            back.setTag(".nav_back_key.item-ripple.on-surface");
            back.setBackground(new android.graphics.drawable.DrawableWrapper(backRipple) {});
            ImageView backIcon = new ImageView(f.activity.get());
            backIcon.setImageDrawable(new ColorDrawable(Color.WHITE));
            back.addView(backIcon);
            f.root.addView(back);

            GradientDrawable tabSelected = new GradientDrawable();
            tabSelected.setColor(Color.BLUE);
            GradientDrawable tabIdle = new GradientDrawable();
            tabIdle.setColor(Color.DKGRAY);
            android.graphics.drawable.StateListDrawable tabStates =
                    new android.graphics.drawable.StateListDrawable();
            tabStates.addState(new int[] {android.R.attr.state_selected}, tabSelected);
            tabStates.addState(new int[0], tabIdle);
            GradientDrawable tabMask = new GradientDrawable();
            tabMask.setColor(Color.WHITE);
            android.graphics.drawable.RippleDrawable tabRipple =
                    new android.graphics.drawable.RippleDrawable(
                            android.content.res.ColorStateList.valueOf(Color.GRAY),
                            tabStates, tabMask);
            tabRipple.setId(0, android.R.id.background);
            ImageView tab = new ImageView(f.activity.get());
            tab.setTag(".scrollable-expression-tab.non-linear-scale");
            tab.setBackground(tabRipple);
            tab.setImageDrawable(new ColorDrawable(Color.WHITE));
            footer.addView(tab);

            f.keys(51);
            f.apply();
            // The footer follows the background opacity; tabs, pill and back button follow keys.
            // Only a tab's idle fill fades: the selected fill keeps the theme's accent color.
            assertEquals(51, tabIdle.getAlpha());
            assertEquals(255, tabSelected.getAlpha());
            assertEquals(255, tabMask.getAlpha());
            assertEquals(255, tab.getDrawable().getAlpha());
            assertEquals(77, Color.alpha(footerFill.getColor()));
            assertEquals(51, searchFill.getAlpha());
            assertEquals(255, searchMask.getAlpha());
            assertEquals(51, backFill.getAlpha());
            assertEquals(255, backMask.getAlpha());
            assertEquals(Color.WHITE, hint.getCurrentTextColor());
            assertEquals(255, backIcon.getDrawable().getAlpha());
            assertEquals(1f, footer.getAlpha(), 0f);

            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(".expression-search-box-ripple"));
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(".expression-search-entry-hint"));
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(".nav_back_key_extra"));
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(".navbar.for-expression-footer-extra"));
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(".divider.for-expression-navigation"));
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(".scrollable-expression-tab-extra"));
            assertNotEquals(0, GboardFrostedGlassRuntime.targetKinds(
                    ".scrollable-expression-tab.v2.non-linear-scale"));

            // Selecting the tab shows the untouched accent fill; the idle fill stays faded.
            tab.setSelected(true);
            f.apply();
            assertEquals(255, tabSelected.getAlpha());
            assertEquals(51, tabIdle.getAlpha());
            tab.setSelected(false);

            // A later discovery (new child) must keep the idle fill instead of pruning it.
            f.root.addView(new View(f.activity.get()));
            f.apply();
            assertEquals(51, tabIdle.getAlpha());
            assertEquals(255, tabSelected.getAlpha());

            f.keys(-1);
            f.apply();
            assertEquals(255, searchFill.getAlpha());
            assertEquals(255, backFill.getAlpha());
            assertEquals(255, tabIdle.getAlpha());
            assertEquals(255, tabStates.getAlpha());

            f.keys(51);
            f.apply();
            f.restore();
            assertEquals(255, searchFill.getAlpha());
            assertEquals(255, backFill.getAlpha());
            assertEquals(255, tabIdle.getAlpha());
            assertEquals(255, tabSelected.getAlpha());
            assertEquals(255, tabStates.getAlpha());
        }
    }

    @Test public void suggestionChipBackgroundsFadeInsideRippleAndFocusRingWithoutTouchingTextOrMask()
            throws Exception {
        try (Fixture f = new Fixture()) {
            GradientDrawable pillMask = new GradientDrawable();
            pillMask.setColor(Color.WHITE);
            GradientDrawable pillFill = new GradientDrawable();
            pillFill.setColor(Color.DKGRAY);
            android.graphics.drawable.RippleDrawable pillRipple =
                    new android.graphics.drawable.RippleDrawable(
                            android.content.res.ColorStateList.valueOf(Color.GRAY),
                            pillFill,
                            pillMask);
            pillRipple.setId(0, android.R.id.background);

            FrameLayout suggestionChip = new FrameLayout(f.activity.get());
            suggestionChip.setTag(".item-ripple.on-surface.bg-chip-item-suggestion");
            suggestionChip.setBackground(pillRipple);
            TextView label = new TextView(f.activity.get());
            label.setTag(".chip-item-suggestion-text");
            label.setText("Undo");
            label.setTextColor(Color.WHITE);
            suggestionChip.addView(label);
            f.root.addView(suggestionChip);

            GradientDrawable closeMask = new GradientDrawable();
            closeMask.setShape(GradientDrawable.OVAL);
            closeMask.setColor(Color.WHITE);
            GradientDrawable closeFill = new GradientDrawable();
            closeFill.setShape(GradientDrawable.OVAL);
            closeFill.setColor(Color.DKGRAY);
            android.graphics.drawable.RippleDrawable closeRipple =
                    new android.graphics.drawable.RippleDrawable(
                            android.content.res.ColorStateList.valueOf(Color.GRAY),
                            closeFill,
                            closeMask);
            closeRipple.setId(0, android.R.id.background);
            android.graphics.drawable.DrawableWrapper focusRing =
                    new android.graphics.drawable.DrawableWrapper(closeRipple) {};

            FrameLayout closeButton = new FrameLayout(f.activity.get());
            closeButton.setTag(".item-ripple.on-surface.bg-chip-item-suggestion.colored");
            closeButton.setBackground(focusRing);
            f.root.addView(closeButton);

            GradientDrawable widgetFill = new GradientDrawable();
            widgetFill.setColor(Color.DKGRAY);
            FrameLayout widgetChip = new FrameLayout(f.activity.get());
            widgetChip.setTag(".item-ripple.on-surface.bg-chip-item-suggestion-widget");
            widgetChip.setBackground(widgetFill);
            f.root.addView(widgetChip);

            ImageView chipIcon = f.image(".chip-item-suggestion-text", Color.WHITE);

            f.keys(77);
            f.apply();
            assertEquals(77, pillFill.getAlpha());
            assertEquals(255, pillMask.getAlpha());
            assertEquals(77, closeFill.getAlpha());
            assertEquals(255, closeMask.getAlpha());
            assertEquals(77, widgetFill.getAlpha());
            assertEquals(Color.WHITE, label.getCurrentTextColor());
            assertEquals(255, chipIcon.getDrawable().getAlpha());
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(null));
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(".chip-item-suggestion-text"));
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(
                    ".item-ripple.on-surface.bg-chip-item-suggestion-extra"));
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(
                    ".item-ripple.on-surface.bg-chip-item-suggestion.for-candidate-key"));

            f.keys(-1);
            f.apply();
            assertEquals(255, pillFill.getAlpha());
            assertEquals(255, closeFill.getAlpha());
            assertEquals(255, widgetFill.getAlpha());

            f.keys(51);
            f.apply();
            assertEquals(51, pillFill.getAlpha());
            assertEquals(51, closeFill.getAlpha());
            assertEquals(51, widgetFill.getAlpha());
            f.restore();
            assertEquals(255, pillFill.getAlpha());
            assertEquals(255, closeFill.getAlpha());
            assertEquals(255, widgetFill.getAlpha());
        }
    }

    @Test public void accessPointMenuItemsAndClipboardCardsFadeWithoutTouchingLabelsOrImages()
            throws Exception {
        try (Fixture f = new Fixture()) {
            GradientDrawable menuMask = new GradientDrawable();
            menuMask.setColor(Color.WHITE);
            GradientDrawable menuFill = new GradientDrawable();
            menuFill.setColor(Color.DKGRAY);
            android.graphics.drawable.RippleDrawable menuRipple =
                    new android.graphics.drawable.RippleDrawable(
                            android.content.res.ColorStateList.valueOf(Color.GRAY),
                            menuFill,
                            menuMask);
            menuRipple.setId(0, android.R.id.background);

            FrameLayout menuPill = new FrameLayout(f.activity.get());
            menuPill.setTag(".access-point-item-background.item-ripple.on-surface");
            menuPill.setBackground(menuRipple);
            TextView menuLabel = new TextView(f.activity.get());
            menuLabel.setTag(".label.access-point-item");
            menuLabel.setText("Translate");
            menuLabel.setTextColor(Color.WHITE);
            menuPill.addView(menuLabel);
            f.root.addView(menuPill);

            GradientDrawable clipboardFill = new GradientDrawable();
            clipboardFill.setColor(Color.DKGRAY);
            FrameLayout clipboardCard = new FrameLayout(f.activity.get());
            clipboardCard.setTag(".keyboard-clipboard-item.panel.v2");
            clipboardCard.setBackground(clipboardFill);
            TextView clipboardText = new TextView(f.activity.get());
            clipboardText.setTag(".label");
            clipboardText.setText("Pinned note");
            clipboardText.setTextColor(Color.WHITE);
            clipboardCard.addView(clipboardText);
            ImageView clipboardThumb = new ImageView(f.activity.get());
            clipboardThumb.setImageDrawable(new ColorDrawable(Color.BLUE));
            clipboardCard.addView(clipboardThumb);
            f.root.addView(clipboardCard);

            f.keys(77);
            f.apply();
            assertEquals(77, menuFill.getAlpha());
            assertEquals(255, menuMask.getAlpha());
            assertEquals(77, clipboardFill.getAlpha());
            assertEquals(Color.WHITE, menuLabel.getCurrentTextColor());
            assertEquals(Color.WHITE, clipboardText.getCurrentTextColor());
            assertEquals(255, clipboardThumb.getDrawable().getAlpha());
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(".label.access-point-item"));
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(
                    ".access-point-item-background-extra"));
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(
                    ".keyboard-clipboard-item-extra"));
            assertEquals(0, GboardFrostedGlassRuntime.targetKinds(".icon.clipboard-item-selector"));

            f.keys(-1);
            f.apply();
            assertEquals(255, menuFill.getAlpha());
            assertEquals(255, clipboardFill.getAlpha());

            f.keys(51);
            f.apply();
            assertEquals(51, menuFill.getAlpha());
            assertEquals(51, clipboardFill.getAlpha());
            f.restore();
            assertEquals(255, menuFill.getAlpha());
            assertEquals(255, clipboardFill.getAlpha());
        }
    }

    @Test public void throwingChipDrawableDuringRestoreDoesNotStrandSiblingTargets() throws Exception {
        try (Fixture f = new Fixture()) {
            final boolean[] failSetAlpha = {false};
            GradientDrawable badChipFill = new GradientDrawable() {
                @Override public void setAlpha(int alpha) {
                    if (failSetAlpha[0]) throw new IllegalStateException("Injected drawable restore failure");
                    super.setAlpha(alpha);
                }
            };
            badChipFill.setColor(Color.DKGRAY);
            FrameLayout badChip = new FrameLayout(f.activity.get());
            badChip.setTag(".item-ripple.on-surface.bg-chip-item-suggestion");
            badChip.setBackground(badChipFill);
            f.root.addView(badChip);

            GradientDrawable clipboardFill = new GradientDrawable();
            clipboardFill.setColor(Color.DKGRAY);
            FrameLayout clipboardCard = new FrameLayout(f.activity.get());
            clipboardCard.setTag(".keyboard-clipboard-item.panel.v2");
            clipboardCard.setBackground(clipboardFill);
            f.root.addView(clipboardCard);

            f.keys(77);
            f.apply();
            assertEquals(77, badChipFill.getAlpha());
            assertEquals(77, clipboardFill.getAlpha());

            failSetAlpha[0] = true;
            f.restore();
            assertEquals(255, clipboardFill.getAlpha());
        }
    }

    @Test public void scrollableContainerChildAddedWithoutDecorLayoutFadesBeforeNextDraw()
            throws Exception {
        try (Fixture f = new Fixture()) {
            FrameLayout recycler = new FrameLayout(f.activity.get()) {
                @Override public boolean canScrollVertically(int direction) {
                    return direction > 0;
                }
            };
            f.root.addView(recycler);

            GradientDrawable firstFill = new GradientDrawable();
            firstFill.setColor(Color.DKGRAY);
            FrameLayout firstCard = new FrameLayout(f.activity.get());
            firstCard.setTag(".keyboard-clipboard-item.panel.v2");
            firstCard.setBackground(firstFill);
            recycler.addView(firstCard);

            f.keys(77);
            f.apply();
            assertEquals(77, firstFill.getAlpha());

            // Simulate RecyclerView scroll adding a new item without setting structureDirty.
            GradientDrawable scrolledInFill = new GradientDrawable();
            scrolledInFill.setColor(Color.DKGRAY);
            FrameLayout scrolledInCard = new FrameLayout(f.activity.get());
            scrolledInCard.setTag(".keyboard-clipboard-item.panel.v2");
            scrolledInCard.setBackground(scrolledInFill);
            recycler.addView(scrolledInCard);

            f.apply();
            assertEquals(77, scrolledInFill.getAlpha());

            // Simulate replacing a child while keeping childCount unchanged.
            GradientDrawable replacementFill = new GradientDrawable();
            replacementFill.setColor(Color.DKGRAY);
            FrameLayout replacementCard = new FrameLayout(f.activity.get());
            replacementCard.setTag(".keyboard-clipboard-item.panel.v2");
            replacementCard.setBackground(replacementFill);
            recycler.removeViewAt(1);
            recycler.addView(replacementCard);

            f.apply();
            assertEquals(77, replacementFill.getAlpha());
            assertEquals(255, scrolledInFill.getAlpha());

            f.restore();
            assertEquals(255, firstFill.getAlpha());
            assertEquals(255, replacementFill.getAlpha());
        }
    }

    @Test public void throwingScrollableContainerQueryDoesNotBreakTargetDiscovery() throws Exception {
        try (Fixture f = new Fixture()) {
            FrameLayout brokenScrollable = new FrameLayout(f.activity.get()) {
                @Override public boolean canScrollVertically(int direction) {
                    throw new IllegalStateException("Injected scroll query failure");
                }
            };
            f.root.addView(brokenScrollable);

            GradientDrawable cardFill = new GradientDrawable();
            cardFill.setColor(Color.DKGRAY);
            FrameLayout card = new FrameLayout(f.activity.get());
            card.setTag(".keyboard-clipboard-item.panel.v2");
            card.setBackground(cardFill);
            brokenScrollable.addView(card);

            f.keys(77);
            f.apply();
            assertEquals(77, cardFill.getAlpha());
            f.restore();
            assertEquals(255, cardFill.getAlpha());
        }
    }

    @Test public void transparentIdleStateAfterActivationStaysTransparent() throws Exception {
        try (Fixture f = new Fixture()) {
            GradientDrawable oval = new GradientDrawable();
            oval.setShape(GradientDrawable.OVAL);
            oval.setColor(Color.WHITE);
            oval.setAlpha(0);
            android.graphics.drawable.DrawableWrapper tintedOval =
                    new android.graphics.drawable.DrawableWrapper(oval) {};
            FrameLayout micBackground = new FrameLayout(f.activity.get());
            micBackground.setTag(".background-icon.for-mic");
            micBackground.setBackground(tintedOval);
            f.root.addView(micBackground);

            f.keys(77);
            f.apply();
            assertEquals(0, oval.getAlpha());

            // Simulate theme :activated state switching to an opaque fill.
            oval.setAlpha(255);
            f.apply();
            assertEquals(77, oval.getAlpha());

            // Simulate returning to transparent idle state: must stay invisible.
            oval.setAlpha(0);
            f.apply();
            assertEquals(0, oval.getAlpha());

            // Returning to follow-theme must not restore 255 onto the transparent idle state.
            f.keys(-1);
            f.apply();
            assertEquals(0, oval.getAlpha());
        }
    }

    static final class Fixture implements AutoCloseable {
        final ActivityController<Activity> activity = Robolectric.buildActivity(Activity.class).setup();
        final Window window = activity.get().getWindow();
        final FrameLayout root = new FrameLayout(activity.get());
        final Class<?> type = Class.forName(GboardFrostedGlassRuntime.class.getName() + "$State");
        final Object state;
        Fixture() throws Exception {
            Method method = GboardFrostedGlassRuntime.class.getDeclaredMethod("stateFor", Window.class);
            method.setAccessible(true);
            state = method.invoke(null, window);
            root.setTag(".keyboard-body-area");
            root.setBackgroundColor(Color.WHITE);
        }
        void keys(int alpha) throws Exception {
            Field field = type.getDeclaredField("customKeyOpacity");
            field.setAccessible(true);
            field.setInt(state, alpha);
        }
        ImageView image(String tag, int color) {
            ImageView image = new ImageView(activity.get());
            image.setTag(tag);
            image.setImageDrawable(new ColorDrawable(color));
            root.addView(image);
            return image;
        }
        void apply() throws Exception {
            Method method = GboardFrostedGlassRuntime.class.getDeclaredMethod(
                    "applyThemeOpacity", View.class, int.class, type);
            method.setAccessible(true);
            method.invoke(null, root, 77, state);
        }
        void restore() throws Exception {
            Method method = GboardFrostedGlassRuntime.class.getDeclaredMethod("restoreLocalBackground", type);
            method.setAccessible(true);
            method.invoke(null, state);
        }
        @Override public void close() throws Exception {
            restore();
            activity.pause().stop().destroy();
        }
    }
}
