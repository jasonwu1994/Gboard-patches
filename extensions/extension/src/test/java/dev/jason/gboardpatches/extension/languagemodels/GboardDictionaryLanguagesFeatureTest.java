package dev.jason.gboardpatches.extension.languagemodels;

import android.content.Context;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

import org.json.JSONArray;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class GboardDictionaryLanguagesFeatureTest {
    private Context context;
    private JSONArray entries;

    @Before public void prepare() throws Exception {
        entries = new JSONArray(new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Path.of("../../patches/src/main/resources/language-models/delight-versions.json")), java.nio.charset.StandardCharsets.UTF_8));
        ReflectionHelpers.setStaticField(GboardLanguageModelContentVersions.class, "dictionaries", entries);
        Context app = RuntimeEnvironment.getApplication();
        var real = app.getResources();
        var labels = new android.content.res.Resources(real.getAssets(), real.getDisplayMetrics(), real.getConfiguration()) {
            @Override public CharSequence getText(int id) { return "label " + id + " %1$d"; }
        };
        context = new android.content.ContextWrapper(app) {
            @Override public android.content.res.Resources getResources() { return labels; }
        };
    }

    @Test
    public void emptyQueryLoadsEveryLocaleAndPartitionsPixelNewerVsSame() throws Exception {
        List<GboardDictionaryLanguagesFeature.DictionaryEntry> all =
                GboardDictionaryLanguagesFeature.loadEntries(context);
        assertNotNull(all);
        assertEquals(890, all.size());
        String last = entries.getJSONObject(entries.length() - 1).getString("locale");
        assertTrue(all.stream().anyMatch(e -> e.localeTag.equals(last)));

        List<GboardDictionaryLanguagesFeature.DictionaryEntry> pixelNewer =
                GboardDictionaryLanguagesFeature.filterEntries(
                        all, GboardDictionaryLanguagesFeature.FILTER_PIXEL_NEWER, "");
        List<GboardDictionaryLanguagesFeature.DictionaryEntry> same =
                GboardDictionaryLanguagesFeature.filterEntries(
                        all, GboardDictionaryLanguagesFeature.FILTER_SAME, "");
        assertEquals(13, pixelNewer.size());
        assertEquals(877, same.size());
        assertEquals(all.size(), pixelNewer.size() + same.size());

        GboardPatchesSettingsContract.Screen screen =
                new GboardDictionaryLanguagesFeature(context, "").buildScreen(null);
        assertEquals(1, screen.getSections().size());
        assertTrue(screen.getSections().get(0).getItems().get(0)
                instanceof GboardPatchesSettingsContract.CustomViewRow);
    }

    @Test
    public void broadSearchDoesNotTruncateAtThirtyAndExactLocaleFilters() {
        List<GboardDictionaryLanguagesFeature.DictionaryEntry> all =
                GboardDictionaryLanguagesFeature.loadEntries(context);
        List<GboardDictionaryLanguagesFeature.DictionaryEntry> broad =
                GboardDictionaryLanguagesFeature.filterEntries(
                        all, GboardDictionaryLanguagesFeature.FILTER_ALL, "en");
        assertTrue(broad.size() > 30);

        List<GboardDictionaryLanguagesFeature.DictionaryEntry> exact =
                GboardDictionaryLanguagesFeature.filterEntries(
                        all, GboardDictionaryLanguagesFeature.FILTER_ALL, "de-DE");
        assertEquals(1, exact.size());
        assertEquals("de-DE", exact.get(0).localeTag);
        assertEquals(exact.get(0).apkVersion, exact.get(0).pixelVersion);

        List<GboardDictionaryLanguagesFeature.DictionaryEntry> routedEnglish =
                GboardDictionaryLanguagesFeature.filterEntries(
                        all, GboardDictionaryLanguagesFeature.FILTER_PIXEL_NEWER, "en-840");
        assertEquals(1, routedEnglish.size());
        assertEquals("2026092216", routedEnglish.get(0).apkVersion);
        assertEquals("2026102009", routedEnglish.get(0).pixelVersion);
    }

    @Test
    public void aboutLanguageModelsCatalogCoversNineFamiliesAndFiltersByGroupAndKeyword() {
        List<GboardLanguageModelAboutFeature.ModelAboutEntry> all =
                GboardLanguageModelAboutFeature.buildCatalog(context);
        assertEquals(9, all.size());
        assertEquals(4, GboardLanguageModelAboutFeature.filterCatalog(
                all, GboardLanguageModelAboutFeature.GROUP_SUGGESTIONS, "").size());
        assertEquals(3, GboardLanguageModelAboutFeature.filterCatalog(
                all, GboardLanguageModelAboutFeature.GROUP_CORRECTION, "").size());
        assertEquals(2, GboardLanguageModelAboutFeature.filterCatalog(
                all, GboardLanguageModelAboutFeature.GROUP_AUXILIARY, "").size());
        List<GboardLanguageModelAboutFeature.ModelAboutEntry> mozc =
                GboardLanguageModelAboutFeature.filterCatalog(
                        all, GboardLanguageModelAboutFeature.GROUP_ALL, "Mozc");
        assertEquals(2, mozc.size());
    }
}
