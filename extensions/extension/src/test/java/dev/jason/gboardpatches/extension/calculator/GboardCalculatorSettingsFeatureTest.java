package dev.jason.gboardpatches.extension.calculator;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.CustomViewRow;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Feature;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.FeatureHost;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.InfoRow;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.NavigationRow;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Row;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Screen;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.Section;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.SectionStyle;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract.ToggleRow;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "en")
public final class GboardCalculatorSettingsFeatureTest {
    private final Context context = RuntimeEnvironment.getApplication();
    private final GboardCalculatorSettingsFeature feature = new GboardCalculatorSettingsFeature(context);
    private final List<GboardPatchesSettingsContract.Intent> actions = new ArrayList<>();
    private final FeatureHost host = new FeatureHost() {
        @Override public Context getContext() { return context; }
        @Override public void submit(GboardPatchesSettingsContract.Intent action) { actions.add(action); }
    };

    @Test public void unavailableSettingsHostDoesNotBreakNavigation() {
        FeatureHost unavailable = new FeatureHost() {
            @Override public Context getContext() { throw new IllegalStateException(); }
            @Override public void submit(GboardPatchesSettingsContract.Intent action) {
                throw new IllegalStateException();
            }
        };
        Assert.assertTrue(feature.buildScreen(unavailable).getSections().isEmpty());
        Feature guide = feature.getNavigationChildren().get(0);
        Assert.assertTrue(guide.buildScreen(unavailable).getSections().isEmpty());
        CustomViewRow content = (CustomViewRow) guide.buildScreen(host).getSections()
                .get(0).getItems().get(0);
        View fallback = content.getViewFactory().create(unavailable);
        Assert.assertTrue(fallback instanceof TextView);
        Assert.assertTrue(((TextView) fallback).getText().toString().contains("Reopen"));
        FeatureHost detached = new FeatureHost() {
            @Override public Context getContext() { return context; }
            @Override public void submit(GboardPatchesSettingsContract.Intent action) {
                throw new IllegalStateException();
            }
        };
        Screen screen = feature.buildScreen(detached);
        ((NavigationRow) screen.getSections().get(1).getItems().get(1)).getAction().run();
        Assert.assertTrue(actions.isEmpty());
    }

    @Test public void usageEndsWithAShortNavigationRowAndKeepsOneToggle() {
        Screen screen = feature.buildScreen(host);
        Assert.assertEquals(2, screen.getSections().size());
        List<Row> options = screen.getSections().get(0).getItems();
        Assert.assertEquals(1, options.size());
        Assert.assertTrue(options.get(0) instanceof ToggleRow);
        List<Row> usage = screen.getSections().get(1).getItems();
        Assert.assertEquals(2, usage.size());
        Assert.assertTrue(usage.get(0) instanceof InfoRow);
        Assert.assertTrue(usage.get(0).getSummary().contains("×"));
        Assert.assertTrue(usage.get(1) instanceof NavigationRow);
        NavigationRow link = (NavigationRow) usage.get(1);
        Assert.assertTrue(link.shouldShowChevron());
        Assert.assertFalse(link.getSummary().contains("\n"));
        Assert.assertEquals(1, feature.getNavigationChildren().size());
        Assert.assertEquals(feature.getNavigationChildren().get(0).getEntryTitle(), link.getTitle());
        link.getAction().run();
        Assert.assertEquals(1, actions.size());
    }

    @Test public void guideCombinesCategoryWithLiveSearchAndClearsWithoutLeavingPage() {
        View guide = guide();
        EditText input = (EditText) labels(guide).stream().filter(EditText.class::isInstance)
                .findFirst().orElseThrow();
        Assert.assertTrue(has(guide, "100-10%-10% → 81"));
        Assert.assertTrue(has(guide, "2**10 → 1024"));
        label(guide, "Limits (2)").performClick();
        Assert.assertFalse(has(guide, "100-10%-10% → 81"));
        Assert.assertTrue(has(guide, "128"));
        Assert.assertTrue(has(guide, "2 of 11"));
        input.setText("half_even");
        Assert.assertTrue(has(guide, "1 of 11"));
        Assert.assertTrue(has(guide, "HALF_EVEN"));
        Assert.assertFalse(has(guide, "128"));
        input.setText("zz_no_match");
        Assert.assertTrue(has(guide, "No matching topics"));
        label(guide, "✕").performClick();
        Assert.assertTrue(has(guide, "128"));
        label(guide, "All (11)").performClick();
        input.setText("√");
        Assert.assertTrue(has(guide, "√16 → 4"));
        Assert.assertFalse(has(guide, "100-10%-10% → 81"));
    }

    @Test public void examplesMatchTheCalculatorAndIncludeInputAndPrecisionLimits() {
        View guide = guide();
        for (String token : new String[] {"128", "63", "16", "999", "HALF_EVEN", "HALF_UP",
                "10¹²", "1,000", "2x3=", "1e3", "π", "³", "⋅", "（）", "1,23+4"}) {
            Assert.assertTrue(token, has(guide, token));
        }
        int checked = 0;
        for (TextView label : labels(guide)) {
            for (String line : label.getText().toString().split("\n")) {
                String[] pair = line.split(" → ");
                if (pair.length != 2) continue;
                var candidate = GboardCalculatorSuggestion.fromTextBeforeCursor(pair[0]);
                Assert.assertNotNull(line, candidate);
                Assert.assertEquals(line, pair[1], candidate.getResult());
                checked++;
            }
        }
        Assert.assertEquals(28, checked);
    }

    private View guide() {
        Assert.assertEquals(1, feature.getNavigationChildren().size());
        Feature child = feature.getNavigationChildren().get(0);
        Screen screen = child.buildScreen(host);
        Assert.assertEquals(child.getEntryTitle(), screen.getToolbarTitle());
        Section section = screen.getSections().get(0);
        Assert.assertEquals(SectionStyle.FULL_BLEED, section.getStyle());
        return ((CustomViewRow) section.getItems().get(0)).getViewFactory().create(host);
    }

    private static List<TextView> labels(View root) {
        List<TextView> result = new ArrayList<>();
        if (root.getVisibility() != View.VISIBLE) return result;
        if (root instanceof TextView label) result.add(label);
        if (root instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) result.addAll(labels(group.getChildAt(i)));
        }
        return result;
    }

    private static TextView label(View root, String text) {
        return labels(root).stream().filter(v -> text.contentEquals(v.getText()))
                .findFirst().orElseThrow(() -> new AssertionError(text));
    }

    private static boolean has(View root, String value) {
        return labels(root).stream().anyMatch(v -> !(v instanceof EditText)
                && v.getText().toString().contains(value));
    }

    @Test public void allBuiltInLanguagesIncludeTheGuideAndItsLimits() throws Exception {
        for (String locale : new String[] {"values", "values-b+zh+Hans", "values-b+zh+Hant",
                "values-de", "values-es", "values-fr", "values-in", "values-ja", "values-ko",
                "values-pt-rBR", "values-ru", "values-tr", "values-vi"}) {
            String xml = new String(Files.readAllBytes(java.nio.file.Path.of(
                    "src/main/settings-text", locale, "gboard_settings_strings.xml")),
                    StandardCharsets.UTF_8);
            for (String key : new String[] {"daily", "math", "input", "limits", "search",
                    "empty", "count", "basic_body", "percent_body", "groups_body", "powers_body",
                    "implicit_body", "scientific_body", "equals_body", "product_body", "tail_body",
                    "size_body", "precision_body", "dismiss"}) {
                Assert.assertTrue(locale + " " + key,
                        xml.contains("name=\"gboard_patches_calculator_" + key + "\""));
            }
            Assert.assertTrue(locale, xml.contains("HALF_EVEN") && xml.contains("HALF_UP"));
        }
    }
}
