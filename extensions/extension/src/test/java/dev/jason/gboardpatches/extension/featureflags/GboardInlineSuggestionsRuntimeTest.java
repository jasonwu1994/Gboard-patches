package dev.jason.gboardpatches.extension.featureflags;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import android.content.Context;
import android.os.Bundle;

import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;

import java.lang.reflect.Field;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public final class GboardInlineSuggestionsRuntimeTest {
    private static final int DEFAULT_LAYER = 0;
    private static final int PHENOTYPE_LAYER = 1;
    private static final int OVERRIDE_LAYER = 4;
    private static final int HERMETIC_OVERRIDE_LAYER = 5;

    private Context context;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        Bundle markers = new Bundle();
        markers.putBoolean(GboardPatchesFeatureAvailability.FEATURE_INLINE_SUGGESTIONS, true);
        context.getApplicationInfo().metaData = markers;
        resetRuntimeState(context);
    }

    @After
    public void tearDown() throws Exception {
        context.getApplicationInfo().metaData = new Bundle();
        resetRuntimeState(null);
    }

    @Test
    public void forcesEveryInlineFlagStillAtTheApkDefault() {
        String[] flags = {
                "enable_inline_suggestions_on_client_side",
                "enable_inline_suggestions_on_decoder_side",
                "enable_multiword_predictions_as_inline_from_crank_cifg",
                "enable_multiword_suggestions_as_inline_from_crank_cifg",
                "enable_inline_suggestions_with_ac_from_crank_cifg",
        };
        for (String flag : flags) {
            assertSame(flag, Boolean.TRUE, read(flag, Boolean.FALSE, DEFAULT_LAYER));
        }
    }

    @Test
    public void movesOnlyTheStockNextWordThresholdToTheRemoteValue() {
        assertEquals(Double.valueOf(-1.25d),
                read("nwp_local_one_step_threshold", Double.valueOf(-1.05d), DEFAULT_LAYER));

        Double remote = Double.valueOf(-1.3d);
        assertSame(remote, read("nwp_local_one_step_threshold", remote, PHENOTYPE_LAYER));
    }

    @Test
    public void keepsValuesPlacedByTheKeyboardRuntimeOverride() {
        assertSame(Boolean.FALSE,
                read("enable_inline_suggestions_on_decoder_side", Boolean.FALSE, OVERRIDE_LAYER));
        assertSame(Boolean.FALSE,
                read("enable_inline_suggestions_on_decoder_side", Boolean.FALSE,
                        HERMETIC_OVERRIDE_LAYER));

        Double stock = Double.valueOf(-1.05d);
        assertSame(stock, read("nwp_local_one_step_threshold", stock, OVERRIDE_LAYER));
    }

    @Test
    public void leavesRemoteTrueAndUnrelatedFlagsUntouched() {
        assertSame(Boolean.TRUE,
                read("enable_inline_suggestions_on_client_side", Boolean.TRUE, PHENOTYPE_LAYER));
        assertSame(Boolean.FALSE, read("enable_grammar_checker", Boolean.FALSE, DEFAULT_LAYER));
        assertSame(Boolean.FALSE, read(null, Boolean.FALSE, DEFAULT_LAYER));
        Double unrelated = Double.valueOf(-1.05d);
        assertSame(unrelated, read("nwp_cross_lingual_threshold", unrelated, DEFAULT_LAYER));
    }

    @Test
    public void missingFeatureMarkerKeepsTheStockValue() throws Exception {
        context.getApplicationInfo().metaData = new Bundle();
        resetRuntimeState(context);

        assertSame(Boolean.FALSE,
                read("enable_inline_suggestions_on_decoder_side", Boolean.FALSE, DEFAULT_LAYER));
        Double stock = Double.valueOf(-1.05d);
        assertSame(stock, read("nwp_local_one_step_threshold", stock, DEFAULT_LAYER));
    }

    @Test
    public void unreadableCarriersKeepTheStockValue() {
        assertSame(Boolean.FALSE, apply(null, Boolean.FALSE));
        assertSame(Boolean.FALSE, apply(new Object(), Boolean.FALSE));
        for (int attempt = 0; attempt < 3; attempt++) {
            assertSame(Boolean.FALSE, apply(new CarrierWithoutLayer(), Boolean.FALSE));
        }
        assertNull(read("enable_inline_suggestions_on_client_side", null, DEFAULT_LAYER));
        // A carrier of the verified shape still resolves after an unreadable one.
        assertSame(Boolean.TRUE,
                read("enable_inline_suggestions_on_client_side", Boolean.FALSE, DEFAULT_LAYER));
    }

    @Test
    public void snapshotChangedAfterTheReadKeepsTheStockValue() {
        Carrier cleared = new Carrier("enable_inline_suggestions_on_decoder_side", null);
        assertSame(Boolean.FALSE, apply(cleared, Boolean.FALSE));

        Double read = Double.valueOf(-1.05d);
        Carrier replaced = new Carrier("nwp_local_one_step_threshold",
                new Snapshot(Double.valueOf(-1.05d), DEFAULT_LAYER));
        assertSame(read, apply(replaced, read));
    }

    private static Object read(String name, Object value, int winningLayer) {
        return apply(new Carrier(name, new Snapshot(value, winningLayer)), value);
    }

    private static Object apply(Object receiver, Object original) {
        return GboardFeatureFlagsRuntime.applyInlineSuggestionsFlagValue(receiver, original);
    }

    @SuppressWarnings("unchecked")
    private static void resetRuntimeState(Context context) throws Exception {
        Field cache = GboardFeatureFlagsRuntime.class.getDeclaredField("FEATURE_ENABLED_CACHE");
        cache.setAccessible(true);
        ((Map<String, Boolean>) cache.get(null)).clear();

        Field applicationContext = GboardFeatureFlagsRuntime.class
                .getDeclaredField("APPLICATION_CONTEXT");
        applicationContext.setAccessible(true);
        applicationContext.set(null, context);
    }

    static final class Snapshot {
        final Object a;
        final int b;

        Snapshot(Object a, int b) {
            this.a = a;
            this.b = b;
        }
    }

    static final class Carrier {
        final String a;
        Snapshot f;

        Carrier(String a, Snapshot f) {
            this.a = a;
            this.f = f;
        }
    }

    static final class CarrierWithoutLayer {
        final String a = "enable_inline_suggestions_on_client_side";
        Object f = new Object();
    }
}
