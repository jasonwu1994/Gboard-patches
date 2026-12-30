package dev.jason.gboardpatches.extension.keyboard;

import android.content.Context;

import java.util.Arrays;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.accessibilitylayout.GboardAccessibilityLayoutSettingsFeature;
import dev.jason.gboardpatches.extension.accesspointcount.GboardAccessPointCountSettingsFeature;
import dev.jason.gboardpatches.extension.closeproactivesuggestions.GboardCloseProactiveSuggestionsSettingsFeature;
import dev.jason.gboardpatches.extension.customsymbols.GboardCustomSymbolsSettingsFeature;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeReorderDialog;
import dev.jason.gboardpatches.extension.customtheme.GboardCustomThemeSettingsFeature;
import dev.jason.gboardpatches.extension.frostedglass.GboardFrostedGlassSettingsFeature;
import dev.jason.gboardpatches.extension.hidelongpressaccents.GboardHideLongPressAccentsSettingsFeature;
import dev.jason.gboardpatches.extension.roundedkeyboard.GboardRoundedKeyboardSettingsFeature;
import dev.jason.gboardpatches.extension.secondtoolbar.GboardSecondToolbarSettingsFeature;
import dev.jason.gboardpatches.extension.settings.GboardFeatureGroup;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;
import dev.jason.gboardpatches.extension.showallemoji.GboardShowAllEmojiSettingsFeature;
import dev.jason.gboardpatches.extension.spacebarlogo.GboardSpacebarLogoSettingsFeature;
import dev.jason.gboardpatches.extension.symbolfooter.GboardSymbolFooterOrderSettingsFeature;
import dev.jason.gboardpatches.extension.splitkeyboard.GboardSplitKeyboardSettingsFeature;
import dev.jason.gboardpatches.extension.zhuyinbottomrow.GboardZhuyinBottomRowWeightSettingsFeature;

public final class GboardKeyboardLayoutSettingsGroupFeature
        implements GboardPatchesSettingsContract.Feature {
    private final GboardFeatureGroup delegate;

    public GboardKeyboardLayoutSettingsGroupFeature(Context context) {
        delegate = new GboardFeatureGroup(
                GboardSettingsText.get(context,
                        R.string.gboard_patches_group_keyboard_layout_title),
                GboardSettingsText.get(context,
                        R.string.gboard_patches_group_keyboard_layout_summary),
                GboardSettingsText.get(context, R.string.gboard_patches_header_badge),
                GboardSettingsText.get(context,
                        R.string.gboard_patches_group_keyboard_header_summary),
                GboardSettingsText.get(context,
                        R.string.gboard_patches_group_keyboard_empty_title),
                GboardSettingsText.get(context,
                        R.string.gboard_patches_group_keyboard_empty_summary),
                Arrays.asList(
                        new GboardSpacebarLogoSettingsFeature(context),
                        new GboardCloseProactiveSuggestionsSettingsFeature(context),
                        new GboardLatinGlobeKeyIgnoreIntervalSettingsFeature(context),
                        new GboardEnglishUppercaseToggleSettingsFeature(context),
                        new GboardZhuyinBottomRowWeightSettingsFeature(context),
                        new GboardSymbolFooterOrderSettingsFeature(context),
                        new GboardSplitKeyboardSettingsFeature(context),
                        new GboardAccessibilityLayoutSettingsFeature(context),
                        new GboardRoundedKeyboardSettingsFeature(context),
                        new GboardAccessPointCountSettingsFeature(context),
                        new GboardCustomThemeSettingsFeature(context),
                        new GboardFrostedGlassSettingsFeature(context),
                        new GboardSecondToolbarSettingsFeature(context),
                        new GboardHideLongPressAccentsSettingsFeature(context),
                        new GboardShowAllEmojiSettingsFeature(context),
                        new GboardCustomSymbolsSettingsFeature(context,
                                owner -> GboardPatchesFeatureAvailability.hasFeature(owner,
                                        GboardPatchesFeatureAvailability.FEATURE_CUSTOM_SYMBOLS),
                                owner -> true, GboardTopRowSwipeReorderDialog::showNamedGroups)));
    }

    @Override
    public String getEntryTitle() {
        return delegate.getEntryTitle();
    }

    @Override
    public String getEntrySummary() {
        return delegate.getEntrySummary();
    }

    @Override
    public int getEntryIcon() {
        return GboardPatchesIcons.KEYBOARD_FILLED;
    }

    @Override
    public String getEntryTone() {
        return "green";
    }

    @Override
    public boolean isAvailable(Context context) {
        return delegate.isAvailable(context);
    }

    @Override
    public List<GboardPatchesSettingsContract.Feature> getNavigationChildren() {
        return delegate.getNavigationChildren();
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        return delegate.buildScreen(host);
    }
}
