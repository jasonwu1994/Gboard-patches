package dev.jason.gboardpatches.extension.rambler;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

public final class GboardRamblerOfficialSelectionRuntimeTest {
    @After
    public void tearDown() {
        GboardRamblerOfficialSelectionRuntime.resetForTests();
    }

    @Test
    public void officialSelectorStateControlsAgenticCapabilityOutsideSettings() {
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(false);
        Assert.assertFalse(
                GboardRamblerOfficialSelectionRuntime.shouldEnableAgenticDictation());

        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        Assert.assertTrue(
                GboardRamblerOfficialSelectionRuntime.shouldEnableAgenticDictation());
    }

    @Test
    public void voiceSettingsScopeTemporarilyExposesBothOfficialChoices() {
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(false);
        GboardRamblerOfficialSelectionRuntime.enterVoiceSettingsScope();
        GboardRamblerOfficialSelectionRuntime.enterVoiceSettingsScope();

        Assert.assertTrue(
                GboardRamblerOfficialSelectionRuntime.shouldEnableAgenticDictation());
        GboardRamblerOfficialSelectionRuntime.exitVoiceSettingsScope();
        Assert.assertTrue(
                GboardRamblerOfficialSelectionRuntime.shouldEnableAgenticDictation());
        GboardRamblerOfficialSelectionRuntime.exitVoiceSettingsScope();
        Assert.assertFalse(
                GboardRamblerOfficialSelectionRuntime.shouldEnableAgenticDictation());
    }

    @Test
    public void defaultSelectionSuppressionWinsAndBalancedExitRestoresOfficialState() {
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        GboardRamblerOfficialSelectionRuntime.enterVoiceSettingsScope();
        GboardRamblerOfficialSelectionRuntime.enterDefaultSelectionSuppression();
        GboardRamblerOfficialSelectionRuntime.enterDefaultSelectionSuppression();

        Assert.assertFalse(
                GboardRamblerOfficialSelectionRuntime.shouldEnableAgenticDictation());
        GboardRamblerOfficialSelectionRuntime.exitDefaultSelectionSuppression();
        Assert.assertFalse(
                GboardRamblerOfficialSelectionRuntime.shouldEnableAgenticDictation());
        GboardRamblerOfficialSelectionRuntime.exitDefaultSelectionSuppression();
        Assert.assertTrue(
                GboardRamblerOfficialSelectionRuntime.shouldEnableAgenticDictation());

        GboardRamblerOfficialSelectionRuntime.exitVoiceSettingsScope();
        Assert.assertTrue(
                GboardRamblerOfficialSelectionRuntime.shouldEnableAgenticDictation());
    }

    @Test
    public void switchingAfterTheProcessLatchedRestartsGboardOnce() {
        java.util.concurrent.atomic.AtomicInteger restarts =
                new java.util.concurrent.atomic.AtomicInteger();
        GboardRamblerOfficialSelectionRuntime.restartAction = restarts::incrementAndGet;
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        Assert.assertTrue(GboardRamblerOfficialSelectionRuntime.isRamblerSelectedForProcess());

        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        Assert.assertEquals(0, restarts.get());
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(false);
        Assert.assertEquals(1, restarts.get());
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(false);
        Assert.assertEquals(1, restarts.get());
        // While the restart is pending the settings pages follow the latest selection.
        Assert.assertFalse(GboardRamblerOfficialSelectionRuntime.isRamblerSelectedForProcess());
    }

    @Test
    public void restartWaitsUntilEveryActivityStoppedForGood() {
        GboardRamblerOfficialSelectionRuntime.SettingsCloseTracker tracker =
                new GboardRamblerOfficialSelectionRuntime.SettingsCloseTracker();
        tracker.started(); // a second settings page opened over the voice page
        Assert.assertFalse(tracker.stopped(false));
        Assert.assertFalse(tracker.stopped(true)); // rotation, not leaving
        Assert.assertTrue(tracker.allStopped());
        tracker.started(); // recreated after rotation
        Assert.assertFalse(tracker.allStopped());
        Assert.assertTrue(tracker.stopped(false));
        Assert.assertTrue(tracker.allStopped());
    }

    @Test
    public void noRestartBeforeTheProcessLatchedOrFromTheSettingsScope() {
        java.util.concurrent.atomic.AtomicInteger restarts =
                new java.util.concurrent.atomic.AtomicInteger();
        GboardRamblerOfficialSelectionRuntime.restartAction = restarts::incrementAndGet;
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(false);
        Assert.assertEquals(0, restarts.get());

        GboardRamblerOfficialSelectionRuntime.enterVoiceSettingsScope();
        Assert.assertFalse(GboardRamblerOfficialSelectionRuntime.isRamblerSelectedForProcess());
        GboardRamblerOfficialSelectionRuntime.exitVoiceSettingsScope();
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        Assert.assertEquals(0, restarts.get());
    }

    @Test
    public void failedRestartCanBeRetriedOnTheNextSwitch() {
        java.util.concurrent.atomic.AtomicInteger attempts =
                new java.util.concurrent.atomic.AtomicInteger();
        GboardRamblerOfficialSelectionRuntime.restartAction = () -> {
            if (attempts.incrementAndGet() == 1) {
                throw new IllegalStateException("no looper");
            }
        };
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(false);
        Assert.assertFalse(GboardRamblerOfficialSelectionRuntime.isRamblerSelectedForProcess());
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(false);
        GboardRamblerOfficialSelectionRuntime.updateOfficialSelection(true);
        Assert.assertEquals(2, attempts.get());
    }

    @Test
    public void voiceHeaderKeyIsReadFromTheEntryThatOpensTheVoiceFragment() throws Exception {
        String ns = "http://schemas.android.com/apk/res/android";
        String voice = "com.google.android.apps.inputmethod.latin.preference.VoiceSettingsFragment";
        String[][] tags = {
                {"PreferenceScreen", null, "0"},
                {"HeaderPreference", "com.example.OtherFragment", "11"},
                {"HeaderPreference", voice, "2132019833"},
                {"HeaderPreference", voice + "Other", "13"},
        };
        int[] index = {0};
        android.content.res.XmlResourceParser parser =
                (android.content.res.XmlResourceParser) java.lang.reflect.Proxy.newProxyInstance(
                        getClass().getClassLoader(),
                        new Class<?>[] {android.content.res.XmlResourceParser.class},
                        (proxy, method, args) -> {
                            switch (method.getName()) {
                                case "getEventType":
                                    return org.xmlpull.v1.XmlPullParser.START_DOCUMENT;
                                case "next":
                                    return index[0] < tags.length
                                            ? org.xmlpull.v1.XmlPullParser.START_TAG
                                            : org.xmlpull.v1.XmlPullParser.END_DOCUMENT;
                                case "getAttributeValue":
                                    Assert.assertEquals(ns, args[0]);
                                    Assert.assertEquals("fragment", args[1]);
                                    return tags[index[0]++][1];
                                case "getAttributeResourceValue":
                                    Assert.assertEquals("key", args[1]);
                                    return Integer.parseInt(tags[index[0] - 1][2]);
                                default:
                                    throw new UnsupportedOperationException(method.getName());
                            }
                        });

        Assert.assertEquals(2132019833,
                GboardRamblerOfficialSelectionRuntime.findHeaderKey(parser, voice));
    }

    @Test
    public void settingsCloseCallbacksNeverThrowOnNullDependencies() {
        GboardRamblerOfficialSelectionRuntime.SettingsCloseTracker tracker =
                new GboardRamblerOfficialSelectionRuntime.SettingsCloseTracker();
        android.app.Application.ActivityLifecycleCallbacks callbacks =
                GboardRamblerOfficialSelectionRuntime.createSettingsCloseCallbacks(tracker, null);
        callbacks.onActivityStarted(null);
        callbacks.onActivityStopped(null);
        callbacks.onActivityStopped(null);

        android.app.Application.ActivityLifecycleCallbacks brokenCallbacks =
                GboardRamblerOfficialSelectionRuntime.createSettingsCloseCallbacks(null, null);
        brokenCallbacks.onActivityStarted(null);
        brokenCallbacks.onActivityStopped(null);
    }
}
