package dev.jason.gboardpatches.extension.clipboard;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.widget.TextView;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowContentResolver;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RunWith(RobolectricTestRunner.class)
public final class GboardClipboardRuntimeBehaviorTest {
    private Context context;
    private TargetClassLoader targetLoader;
    private ClipboardProvider provider;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences(GboardClipboardSettings.PREF_FILE, Context.MODE_PRIVATE)
                .edit().clear().commit();
        targetLoader = new TargetClassLoader(getClass().getClassLoader());
        clearTargetState();
        provider = new ClipboardProvider();
        provider.onCreate();
        ShadowContentResolver.registerProviderInternal("clipboard1803", provider);
    }

    @Test
    public void resolvesExact1853HandlesAndInstantTimestamp() throws Throwable {
        GboardClipboardRuntimeSupport support = new GboardClipboardRuntimeSupport();
        GboardClipboardRuntimeSupport.ReflectionHandles handles =
                support.reflectionHandles(targetLoader);

        Assert.assertEquals("frc", handles.loaderCallableOwnerField.getDeclaringClass().getName());
        Assert.assertEquals("frd", handles.loaderContextField.getDeclaringClass().getName());
        Assert.assertEquals("b", handles.loaderContextField.getName());
        Assert.assertEquals("fsl", handles.dataHandlerContextField.getDeclaringClass().getName());
        Assert.assertEquals("e", handles.dataHandlerDisabledField.getName());
        Assert.assertEquals("f", handles.dataHandlerCountField.getName());
        Assert.assertEquals("fsc", handles.adapterItemsField.getDeclaringClass().getName());
        Assert.assertEquals("n", handles.adapterItemsField.getName());
        Assert.assertEquals("o", handles.adapterRecentCountField.getName());
        Assert.assertEquals("e", handles.adapterContextField.getName());
        Assert.assertEquals("fsa", handles.clipItemViewHolderTextField.getDeclaringClass().getName());
        Assert.assertEquals("d", handles.clipIdField.getName());
        Assert.assertEquals("e", handles.clipTimestampField.getName());
        Assert.assertEquals("g", handles.clipModelField.getName());
        Assert.assertEquals("a", handles.clipModelTextField.getName());
        Assert.assertEquals("m", handles.clipIsSensitiveMethod.getName());
        Assert.assertEquals("n", handles.clipIsPinnedMethod.getName());
        Assert.assertEquals("o", handles.clipIsSpecialMethod.getName());
        Assert.assertEquals("j", handles.queryClipsMethod.getName());
        Assert.assertEquals("d", handles.createClipboardUriMethod.getName());
        Assert.assertEquals("h", handles.deleteClipsMethod.getName());
        Assert.assertEquals("a", handles.primaryTimestampReadMethod.getName());
        Assert.assertEquals("A", handles.dataHandlerQueryByItemTypeMethod.getName());
        Assert.assertEquals("B", handles.dataHandlerCleanupCursorMethod.getName());
        Assert.assertEquals("I", handles.preferencesAccessorMethod.getName());
        Assert.assertEquals("m", handles.preferenceReadLongMethod.getName());
        Assert.assertEquals("s", handles.preferenceWriteLongMethod.getName());
        Assert.assertEquals("n", handles.adapterNotifyItemRemovedMethod.getName());
        Assert.assertEquals("R", handles.adapterRefreshMethod.getName());

        Object clip = newClip(7L, 1234L, 0, false, false);
        Assert.assertEquals(1234L, support.clipTimestamp(handles, clip));
        Method converter = GboardClipboardRuntimeSupport.class.getDeclaredMethod(
                "timestampToEpochMillis", Object.class);
        converter.setAccessible(true);
        Assert.assertEquals(5678L,
                ((Long) converter.invoke(null, Long.valueOf(5678L))).longValue());
    }

    @Test
    public void defaultShowsAll107PinsAlongsideRecentClips() throws Throwable {
        long now = System.currentTimeMillis();
        List<Object> clips = new ArrayList<>();
        for (int i = 0; i < 110; i++) {
            boolean pinned = i >= 3;
            clips.add(newClip(i + 1L, now - i * 1000L, pinned ? 1 : 0, pinned, false));
        }
        setQueryItems(clips);
        List<?> result = (List<?>) GboardClipboardRuntime.maybeBuildLoaderResult(newLoaderReceiver());
        Assert.assertEquals(4, result.indexOf(header("b")));
        Assert.assertEquals(112, result.indexOf(header("c")));
        Assert.assertEquals(clips.subList(0, 3), result.subList(1, 4));
        Assert.assertEquals(clips.subList(3, 110), result.subList(5, 112));
    }

    @Test
    public void pruneKeeps100RecentClipsWith107PinsAndASpecialClip() throws Throwable {
        long now = System.currentTimeMillis();
        for (int i = 0; i < 210; i++) {
            provider.rows.add(new Row(i + 1L, now - 1000L * i, i < 102 ? 0 : i < 209 ? 1 : 2));
        }
        Object handler = construct("fsl", new Class<?>[] { Context.class, boolean.class, int.class },
                context, false, 210);
        Assert.assertTrue(GboardClipboardRuntime.handleCustomPrune(handler));
        Assert.assertEquals(208, provider.ids().size());
        Assert.assertEquals(Arrays.asList("cleanup:101", "cleanup:102", "delete:101", "delete:102"),
                targetEvents());
    }

    @Test
    public void loaderFallsBackButPruneFailureNeverRetriesDestructiveStockCleanup() throws Throwable {
        setQueryItems(Arrays.asList(new Object())); // The query cannot decode this row.
        Assert.assertNull(GboardClipboardRuntime.maybeBuildLoaderResult(newLoaderReceiver()));

        provider.rows.add(new Row(42L, System.currentTimeMillis(), 0));
        provider.failQuery = true;
        Object handler = construct("fsl", new Class<?>[] { Context.class, boolean.class, int.class },
                context, false, 1);
        Assert.assertTrue(GboardClipboardRuntime.handleCustomPrune(handler));
        context.getSharedPreferences(GboardClipboardSettings.PREF_FILE, Context.MODE_PRIVATE)
                .edit().putBoolean(GboardClipboardSettings.PREF_KEY_CLIPBOARD_ENABLED, false).commit();
        Assert.assertFalse(GboardClipboardRuntime.handleCustomPrune(handler));
        Assert.assertEquals(1, provider.rows.size());
        Assert.assertTrue(targetEvents().isEmpty());
    }

    @Test
    public void customAndInfiniteKeepRecentLimitsIndependentOfPinnedItems() throws Throwable {
        long now = System.currentTimeMillis();
        List<Object> clips = new ArrayList<>();
        for (int i = 0; i < 258; i++) {
            boolean pinned = i >= 151;
            clips.add(newClip(i + 1L, now - i * 1000L, pinned ? 1 : 0, pinned, false));
        }
        setQueryItems(clips);
        SharedPreferences preferences = context.getSharedPreferences(
                GboardClipboardSettings.PREF_FILE, Context.MODE_PRIVATE);
        preferences.edit()
                .putString(GboardClipboardSettings.PREF_KEY_CLIPBOARD_MAX_COUNT,
                        GboardClipboardSettings.PREF_VALUE_CUSTOM)
                .putInt(GboardClipboardSettings.PREF_KEY_CLIPBOARD_MAX_COUNT_CUSTOM, 150)
                .commit();
        List<?> capped = (List<?>) GboardClipboardRuntime.maybeBuildLoaderResult(newLoaderReceiver());
        Assert.assertEquals(151, capped.indexOf(header("b")));
        Assert.assertEquals(259, capped.indexOf(header("c")));
        setStaticLong("cgm", "lastVisibleTimestamp", 0L);
        preferences.edit().putString(GboardClipboardSettings.PREF_KEY_CLIPBOARD_MAX_COUNT, "-1")
                .commit();
        List<?> all = (List<?>) GboardClipboardRuntime.maybeBuildLoaderResult(newLoaderReceiver());
        Assert.assertEquals(152, all.indexOf(header("b")));
        Assert.assertEquals(260, all.indexOf(header("c")));
    }

    @Test
    public void adapterKeepsAPinnedClipThatIsNotStoredYet() throws Throwable {
        setRuntimePreferences(-1L, -1, 5, false, false, false, "newest_first", 2);
        long now = System.currentTimeMillis();
        Object clip = newClip(1L, now - 1_000L, 0, false, false);
        Object older = newClip(2L, now - 2_000L, 0, false, false);
        setQueryItems(Arrays.asList(clip, older));
        List<Object> items = new ArrayList<Object>(Arrays.asList(
                header("a"), older, header("b"), clip, header("c")));
        Object adapter = newAdapter(items, 1, 0);

        Assert.assertTrue(GboardClipboardRuntime.handleCustomTrim(adapter));

        Assert.assertEquals(Arrays.asList(header("a"), older, header("b"), clip, header("c")),
                getField(adapter, "n"));
        Assert.assertEquals(1, getInt(adapter, "o"));
    }

    @Test
    public void columnContextReadsAbstractKeyboardYPastAShadowingSubclassField() throws Throwable {
        Object receiver = construct("ClipboardKeyboard1803Stub",
                new Class<?>[] { Context.class, Object.class }, context, new Object());
        GboardClipboardRuntimeSupport support = new GboardClipboardRuntimeSupport();
        Assert.assertSame(context, support.runtimeContext(receiver));
    }

    @Test
    public void customSnapshotReadersNeverOpenAnEditor() {
        Map<String, Object> values = new HashMap<String, Object>();
        values.put(GboardClipboardSettings.PREF_KEY_CLIPBOARD_TTL_MS,
                GboardClipboardSettings.PREF_VALUE_CUSTOM);
        values.put(GboardClipboardSettings.PREF_KEY_CLIPBOARD_TTL_CUSTOM_MINUTES, 7);
        values.put(GboardClipboardSettings.PREF_KEY_CLIPBOARD_MAX_COUNT,
                GboardClipboardSettings.PREF_VALUE_CUSTOM);
        values.put(GboardClipboardSettings.PREF_KEY_CLIPBOARD_MAX_COUNT_CUSTOM, 13);
        values.put(GboardClipboardSettings.PREF_KEY_CLIPBOARD_CONTENT_MAX_LINES,
                GboardClipboardSettings.PREF_VALUE_CUSTOM);
        values.put(GboardClipboardSettings.PREF_KEY_CLIPBOARD_CONTENT_MAX_LINES_CUSTOM, 11);
        CountingPreferences snapshot = new CountingPreferences(values);

        Assert.assertEquals(7L * GboardClipboardSettings.MINUTE_MS,
                GboardClipboardSettings.readClipboardTtlMs(snapshot.preferences));
        Assert.assertEquals(13,
                GboardClipboardSettings.readClipboardMaxCount(snapshot.preferences));
        Assert.assertEquals(11,
                GboardClipboardSettings.readClipboardContentMaxLines(snapshot.preferences));
        Assert.assertEquals(0, snapshot.editCalls);
    }

    @Test
    public void cardPreviewTemporarilyLimitsBindTextAndRestoresFullModel() throws Throwable {
        setRuntimePreferences(-1L, 100, 5, false, false, false,
                "newest_first", 2);
        context.getSharedPreferences(GboardClipboardSettings.PREF_FILE, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(
                        GboardClipboardSettings.PREF_KEY_CLIPBOARD_CARD_PREVIEW_LIMIT_ENABLED,
                        true)
                .commit();

        String fullText = "PREFIX-" + "A".repeat(29_989) + "-END";
        Assert.assertEquals(30_000, fullText.length());
        Object clip = newClip(8L, System.currentTimeMillis(), 0, false, false);
        setClipText(clip, fullText);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(clip)), 1, 0);
        TextView textView = new TextView(context);
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);
        GboardClipboardUiHookAdapter ui = newUiAdapter();

        ui.beforeItemBind(adapter, holder, 1);
        String previewText = getClipText(clip);
        Assert.assertEquals(1_000, previewText.length());
        textView.setText(previewText);
        ui.afterItemBind(adapter, holder, 1);

        Assert.assertEquals(fullText, getClipText(clip));
        Assert.assertEquals(1_000, textView.getText().length());
    }

    @Test
    public void cardPreviewDisabledKeepsFullModelDuringBind() throws Throwable {
        setRuntimePreferences(-1L, 100, 5, false, false, false,
                "newest_first", 2);
        String fullText = "B".repeat(30_000);
        Object clip = newClip(9L, System.currentTimeMillis(), 0, false, false);
        setClipText(clip, fullText);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(clip)), 1, 0);
        TextView textView = new TextView(context);
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);
        GboardClipboardUiHookAdapter ui = newUiAdapter();

        ui.beforeItemBind(adapter, holder, 1);
        Assert.assertEquals(fullText, getClipText(clip));
        ui.afterItemBind(adapter, holder, 1);
        Assert.assertEquals(fullText, getClipText(clip));
    }

    @Test
    public void sensitiveClipboardContentFollowsSettingAndRestoresMask() throws Throwable {
        setRuntimePreferences(-1L, 100, 5, false, false, false,
                "newest_first", 2);
        SharedPreferences preferences = context.getSharedPreferences(
                GboardClipboardSettings.PREF_FILE,
                Context.MODE_PRIVATE);
        preferences.edit()
                .putBoolean(
                        GboardClipboardSettings.PREF_KEY_CLIPBOARD_SHOW_SENSITIVE_CONTENT,
                        true)
                .commit();

        String originalText = "Sensitive42";
        Object clip = newSensitiveClip(10L, System.currentTimeMillis(), originalText);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(clip)), 1, 0);
        TextView textView = new TextView(context);
        textView.setText("•".repeat(originalText.length()));
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);
        GboardClipboardUiHookAdapter ui = newUiAdapter();

        ui.afterItemBind(adapter, holder, 1);
        Assert.assertEquals(originalText, textView.getText().toString());

        preferences.edit()
                .putBoolean(
                        GboardClipboardSettings.PREF_KEY_CLIPBOARD_SHOW_SENSITIVE_CONTENT,
                        false)
                .commit();
        textView.setText(originalText);
        ui.afterItemBind(adapter, holder, 1);

        Assert.assertEquals("•".repeat(originalText.length()), textView.getText().toString());
        Assert.assertEquals(originalText, getClipText(clip));
    }

    @Test
    public void sensitiveRevealRespectsCardPreviewLimit() throws Throwable {
        setRuntimePreferences(-1L, 100, 5, false, false, false,
                "newest_first", 2);
        context.getSharedPreferences(GboardClipboardSettings.PREF_FILE, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(
                        GboardClipboardSettings.PREF_KEY_CLIPBOARD_SHOW_SENSITIVE_CONTENT,
                        true)
                .putBoolean(
                        GboardClipboardSettings.PREF_KEY_CLIPBOARD_CARD_PREVIEW_LIMIT_ENABLED,
                        true)
                .commit();

        String fullText = "S".repeat(30_000);
        Object clip = newSensitiveClip(11L, System.currentTimeMillis(), fullText);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(clip)), 1, 0);
        TextView textView = new TextView(context);
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);
        GboardClipboardUiHookAdapter ui = newUiAdapter();

        ui.beforeItemBind(adapter, holder, 1);
        textView.setText("•".repeat(1_000));
        ui.afterItemBind(adapter, holder, 1);

        Assert.assertEquals(fullText, getClipText(clip));
        Assert.assertEquals(fullText.substring(0, 1_000), textView.getText().toString());
    }

    @Test
    public void sensitiveRevealRequiresClipboardEnhancementsEnabled() throws Throwable {
        setRuntimePreferences(-1L, 100, 5, false, false, false,
                "newest_first", 2);
        context.getSharedPreferences(GboardClipboardSettings.PREF_FILE, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(GboardClipboardSettings.PREF_KEY_CLIPBOARD_ENABLED, false)
                .putBoolean(
                        GboardClipboardSettings.PREF_KEY_CLIPBOARD_SHOW_SENSITIVE_CONTENT,
                        true)
                .commit();

        String originalText = "SensitiveWhileDisabled";
        Object clip = newSensitiveClip(12L, System.currentTimeMillis(), originalText);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(clip)), 1, 0);
        TextView textView = new TextView(context);
        textView.setText(originalText);
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);

        newUiAdapter().afterItemBind(adapter, holder, 1);

        Assert.assertEquals("•".repeat(originalText.length()), textView.getText().toString());
        Assert.assertEquals(originalText, getClipText(clip));
    }

    @Test
    public void loaderPreservesSectionsSupportsTtlSmallerAndMoreThanFiveGroups()
            throws Throwable {
        setRuntimePreferences(-1L, -1, 5, true, false, false, "newest_first", 2);
        long now = System.currentTimeMillis();
        List<Object> sevenGroups = new ArrayList<Object>();
        for (int i = 0; i < 7; i++) {
            sevenGroups.add(newClip(100L + i, now - (i * 1000L), 0, false, false));
        }
        sevenGroups.add(newClip(200L, now - 200_000L, 1, true, false));
        sevenGroups.add(newClip(300L, now - 300_000L, 2, false, true));
        setQueryItems(sevenGroups);

        List<?> expanded = (List<?>) newLoaderAdapter().maybeBuildLoaderResult(newLoaderReceiver());
        Assert.assertEquals(12, expanded.size());
        assertHeaderCounts(expanded);

        setRuntimePreferences(60_000L, 100, 5, true, false, false,
                "newest_first", 2);
        Object recent = newClip(1L, now - 10_000L, 0, false, false);
        Object expired = newClip(2L, now - 120_000L, 0, false, false);
        Object pinned = newClip(3L, now - 180_000L, 1, true, false);
        Object special = newClip(4L, now - 240_000L, 2, false, true);
        setQueryItems(Arrays.asList(recent, expired, pinned, special));
        setStaticLong("cgm", "lastVisibleTimestamp", 0L);

        List<?> ttlResult = (List<?>) newLoaderAdapter().maybeBuildLoaderResult(newLoaderReceiver());
        Assert.assertEquals(6, ttlResult.size());
        Assert.assertTrue(ttlResult.contains(recent));
        Assert.assertFalse(ttlResult.contains(expired));
        Assert.assertTrue(ttlResult.contains(pinned));
        Assert.assertTrue(ttlResult.contains(special));
        assertHeaderCounts(ttlResult);
    }

    @Test
    public void loaderKeepsPinnedPrimaryClipOutOfRecent() throws Throwable {
        setRuntimePreferences(60_000L, 100, 5, true, false, false,
                "newest_first", 2);
        long now = System.currentTimeMillis();
        Object older = newClip(1L, now - 10_000L, 0, false, false);
        Object pinnedPrimary = newClip(2L, now - 5_000L, 1, true, false);
        setQueryItems(Arrays.asList(older, pinnedPrimary));
        setStaticLong("cgm", "lastVisibleTimestamp", 0L);
        setStaticLong("fsl", "primaryTimestamp", now - 5_000L);

        List<?> result = (List<?>) newLoaderAdapter().maybeBuildLoaderResult(newLoaderReceiver());

        Assert.assertEquals(5, result.size());
        Assert.assertEquals(1, occurrences(result, pinnedPrimary));
        Assert.assertTrue(result.indexOf(pinnedPrimary) > result.indexOf(older));
        assertHeaderCounts(result);
    }

    @Test
    public void loaderStillAddsExpiredUnpinnedPrimaryClipToRecent() throws Throwable {
        setRuntimePreferences(60_000L, 100, 5, true, false, false,
                "newest_first", 2);
        long now = System.currentTimeMillis();
        Object recent = newClip(1L, now - 10_000L, 0, false, false);
        Object expiredPrimary = newClip(2L, now - 120_000L, 0, false, false);
        setQueryItems(Arrays.asList(recent, expiredPrimary));
        setStaticLong("cgm", "lastVisibleTimestamp", 0L);
        setStaticLong("fsl", "primaryTimestamp", now - 120_000L);

        List<?> result = (List<?>) newLoaderAdapter().maybeBuildLoaderResult(newLoaderReceiver());

        Assert.assertEquals(Arrays.asList(recent, expiredPrimary), result.subList(1, 3));
        assertHeaderCounts(result);
    }

    @Test
    public void failedCursorCloseDoesNotRetryStockOrDeletePendingRows() throws Throwable {
        setRuntimePreferences(-1L, 1, 5, false, false, false, "newest_first", 2);
        provider.rows.add(new Row(1L, 200L, 0));
        provider.rows.add(new Row(2L, 100L, 0));
        provider.failClose = true;
        Object handler = construct("fsl", new Class<?>[] { Context.class, boolean.class, int.class },
                context, false, 2);
        Assert.assertTrue(GboardClipboardRuntime.handleCustomPrune(handler));
        Assert.assertEquals(2, provider.rows.size());
        Assert.assertEquals(Arrays.asList("cleanup:2"), targetEvents());
    }

    @Test
    public void unavailableRecountPreservesLastKnownTotal() throws Throwable {
        provider.rows.add(new Row(1L, System.currentTimeMillis(), 1));
        provider.missingCount = true;
        Object handler = construct("fsl", new Class<?>[] { Context.class, boolean.class, int.class },
                context, false, 1);
        Assert.assertTrue(GboardClipboardRuntime.handleCustomPrune(handler));
        Assert.assertEquals(1, ((java.util.concurrent.atomic.AtomicInteger) getField(handler, "f")).get());
    }

    @Test
    public void failedOverflowCleanupNeverRetriesStockOrDeletesTheFailedRow() throws Throwable {
        setRuntimePreferences(-1L, 1, 5, false, false, false, "newest_first", 2);
        setStaticLong("fsl", "cleanupFailureId", 2L);
        provider.rows.add(new Row(1L, 200L, 0));
        provider.rows.add(new Row(2L, 100L, 0));
        Object handler = construct("fsl", new Class<?>[] { Context.class, boolean.class, int.class },
                context, false, 2);
        Assert.assertTrue(GboardClipboardRuntime.handleCustomPrune(handler));
        Assert.assertEquals(Arrays.asList("cleanup-failed:2"), targetEvents());
        Assert.assertEquals(2, provider.rows.size());
    }

    @Test
    public void malformedRecentTailIsValidatedBeforeAnyRemoval() throws Throwable {
        setRuntimePreferences(-1L, 1, 5, false, false, false, "newest_first", 2);
        Object recent = newClip(1L, 200L, 0, false, false);
        Object oldest = newClip(2L, 100L, 0, false, false);
        for (Object invalid : new Object[] {header("a"), newClip(3L, 150L, 1, true, false),
                newClip(4L, 150L, 2, false, true), null}) {
            List<Object> items = assemblyWithRecent(Arrays.asList(recent, invalid, oldest));
            Object adapter = newAdapter(new ArrayList<>(items), 3, 0);
            Assert.assertTrue(GboardClipboardRuntime.handleCustomTrim(adapter));
            Assert.assertEquals(items, getField(adapter, "n"));
            Assert.assertEquals(0, getInt(adapter, "refreshCount"));
        }
    }

    @Test
    public void liveTrimSkipsStockWithMoreThan100PinsAndStaleStorage() throws Throwable {
        long now = System.currentTimeMillis();
        List<Object> recent = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            recent.add(newClip(10L + i, now - i * 1000L, 0, false, false));
        }
        setQueryItems(recent);
        List<Object> expected = assemblyWithRecent(recent.subList(1, 7));
        expected.add(expected.size() - 1, recent.get(0));
        for (int i = 0; i < 107; i++) {
            expected.add(expected.size() - 1, newClip(100L + i, now - i, 1, true, false));
        }
        for (int max : new int[] {100, 150, -1}) {
            setRuntimePreferences(-1L, max, 5, false, false, false, "newest_first", 2);
            Object adapter = newAdapter(new ArrayList<>(expected), 6, 0);
            Assert.assertTrue(GboardClipboardRuntime.handleCustomTrim(adapter));
            Assert.assertEquals(expected, getField(adapter, "n"));
            Assert.assertEquals(0, getInt(adapter, "refreshCount"));
        }
    }

    @Test
    public void trimNotifiesFromTailAndPreservesPinnedAndSpecialSections() throws Throwable {
        setRuntimePreferences(-1L, 2, 5, false, false, false, "newest_first", 2);
        List<Object> items = new ArrayList<>(Arrays.asList(header("a"), 1, 2,
                newClip(3L, 300L, 0, false, false), newClip(4L, 200L, 0, false, false),
                header("b"), 5, header("c"), 6));
        Object adapter = newAdapter(items, 4, 1);
        Assert.assertTrue(GboardClipboardRuntime.handleCustomTrim(adapter));
        Assert.assertEquals(Arrays.asList(header("a"), 1, 2, header("b"), 5, header("c"), 6), items);
        Assert.assertEquals(2, getInt(adapter, "o"));
        Assert.assertEquals(1, getInt(adapter, "p"));
        Assert.assertEquals(1, getInt(adapter, "z"));
        Assert.assertEquals(1, getInt(adapter, "refreshCount"));
        Field removed = adapter.getClass().getSuperclass().getDeclaredField("removed");
        removed.setAccessible(true);
        Assert.assertEquals(Arrays.asList(4, 3), removed.get(adapter));
    }

    @Test
    public void trimFailureBoundaryDoesNotRetryStockOnPartiallyChangedList() throws Throwable {
        setRuntimePreferences(-1L, 1, 5, false, false, false, "newest_first", 2);
        List<Object> items = new ArrayList<Object>() {
            @Override public Object remove(int index) {
                if (index == 2) throw new IllegalStateException("second removal failed");
                return super.remove(index);
            }
        };
        Object second = newClip(2L, 200L, 0, false, false);
        items.addAll(Arrays.asList(header("a"), 1, second, newClip(3L, 100L, 0, false, false),
                header("b"), 4, header("c")));
        Object adapter = newAdapter(items, 3, 0);
        Assert.assertTrue(GboardClipboardRuntime.handleCustomTrim(adapter));
        Assert.assertEquals(2, getInt(adapter, "o"));
        Assert.assertEquals(Arrays.asList(header("a"), 1, second, header("b"), 4, header("c")), items);
    }

    @Test
    public void disabledTrimLeavesHostInControlAndMalformedSectionsStayUntouched() throws Throwable {
        setRuntimePreferences(-1L, 1, 5, false, false, false, "newest_first", 2);
        List<Object> items = Arrays.asList(header("a"), 1, header("b"), 2, header("c"));
        Object adapter = newAdapter(new ArrayList<>(items), 3, 0);
        Assert.assertTrue(GboardClipboardRuntime.handleCustomTrim(adapter));
        Assert.assertEquals(items, getField(adapter, "n"));
        context.getSharedPreferences(GboardClipboardSettings.PREF_FILE, Context.MODE_PRIVATE)
                .edit().putBoolean(GboardClipboardSettings.PREF_KEY_CLIPBOARD_ENABLED, false).commit();
        Assert.assertFalse(GboardClipboardRuntime.handleCustomTrim(adapter));
        Assert.assertFalse(GboardClipboardRuntime.handleCustomTrim(null));
        Assert.assertFalse(GboardClipboardRuntime.handleCustomPrune(null));
        Assert.assertNull(GboardClipboardRuntime.maybeBuildLoaderResult(null));
    }

    @Test
    public void bindUsesTargetHolderInstantPreviewAndDoesNotDuplicateMetadata() throws Throwable {
        long timestamp = System.currentTimeMillis() - 5_000L;
        setRuntimePreferences(60_000L, 100, 10, true, true, true,
                "newest_first", 2);
        setStaticLong("fsl", "primaryTimestamp", timestamp);
        Object clip = newClip(41L, timestamp, 0, false, false);
        Object second = newClip(40L, timestamp - 1_000L, 0, false, false);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(clip, second)), 2, 0);
        TextView textView = new TextView(context);
        textView.setText("payload");
        textView.setMaxLines(5);
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);
        GboardClipboardUiHookAdapter ui = newUiAdapter();

        ui.afterItemBind(adapter, holder, 1);
        ui.afterItemBind(adapter, holder, 1);

        String rendered = textView.getText().toString();
        Assert.assertEquals(1, count(rendered, "payload"));
        Assert.assertEquals(1, count(rendered, "primary"));
        Assert.assertTrue(rendered.contains("[1]"));
        Assert.assertEquals(10, textView.getMaxLines());
    }

    @Test
    public void recycledHolderKeepsNewStockPayloadWhenBindingDifferentItem() throws Throwable {
        long now = System.currentTimeMillis();
        setRuntimePreferences(60_000L, 100, 5, false, false, true,
                "newest_first", 2);
        Object first = newClip(51L, now - 1_000L, 0, false, false);
        Object second = newClip(50L, now - 2_000L, 0, false, false);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(first, second)), 2, 0);
        TextView textView = new TextView(context);
        textView.setText("payload-A");
        textView.setMaxLines(5);
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);
        GboardClipboardUiHookAdapter ui = newUiAdapter();

        ui.afterItemBind(adapter, holder, 1);
        textView.setText("payload-B");
        ui.afterItemBind(adapter, holder, 2);

        String rendered = textView.getText().toString();
        Assert.assertEquals(1, count(rendered, "payload-B"));
        Assert.assertEquals(0, count(rendered, "payload-A"));
        Assert.assertTrue(rendered.contains("[2]"));
    }

    @Test
    public void recycledHolderKeepsEditedStockPayloadWhenClipIdUnchanged() throws Throwable {
        long now = System.currentTimeMillis();
        setRuntimePreferences(60_000L, 100, 5, false, false, true,
                "newest_first", 2);
        Object clip = newClip(61L, now - 1_000L, 0, false, false);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(clip)), 1, 0);
        TextView textView = new TextView(context);
        textView.setText("original-payload");
        textView.setMaxLines(5);
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);
        GboardClipboardUiHookAdapter ui = newUiAdapter();

        ui.afterItemBind(adapter, holder, 1);
        textView.setText("edited-payload");
        ui.afterItemBind(adapter, holder, 1);

        String rendered = textView.getText().toString();
        Assert.assertEquals(1, count(rendered, "edited-payload"));
        Assert.assertEquals(0, count(rendered, "original-payload"));
        Assert.assertEquals(1, count(rendered, "[1]"));
    }

    @Test
    public void recycledHolderKeepsDifferentClipPayloadEqualToPreviousRenderedText()
            throws Throwable {
        long now = System.currentTimeMillis();
        setRuntimePreferences(60_000L, 100, 5, false, false, true,
                "newest_first", 2);
        Object first = newClip(91L, now - 1_000L, 0, false, false);
        Object second = newClip(90L, now - 2_000L, 0, false, false);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(first, second)), 2, 0);
        TextView textView = new TextView(context);
        textView.setText("payload-A");
        textView.setMaxLines(5);
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);
        GboardClipboardUiHookAdapter ui = newUiAdapter();

        ui.afterItemBind(adapter, holder, 1);
        String secondStockPayload = textView.getText().toString();
        textView.setText(secondStockPayload);
        ui.afterItemBind(adapter, holder, 2);

        Assert.assertEquals("[2]\n" + secondStockPayload, textView.getText().toString());
    }

    @Test
    public void disabledBindPreservesMetadataLikeStockPayloadAfterRecycling() throws Throwable {
        long now = System.currentTimeMillis();
        setRuntimePreferences(60_000L, 100, 5, false, false, true,
                "newest_first", 2);
        Object first = newClip(101L, now - 1_000L, 0, false, false);
        Object second = newClip(100L, now - 2_000L, 0, false, false);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(first, second)), 2, 0);
        TextView textView = new TextView(context);
        textView.setText("payload-A");
        textView.setMaxLines(5);
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);
        GboardClipboardUiHookAdapter ui = newUiAdapter();
        ui.afterItemBind(adapter, holder, 1);

        context.getSharedPreferences(GboardClipboardSettings.PREF_FILE, Context.MODE_PRIVATE)
                .edit().putBoolean(GboardClipboardSettings.PREF_KEY_CLIPBOARD_ENABLED, false)
                .commit();
        textView.setText("[1]\nstock-payload-B");
        ui.afterItemBind(adapter, holder, 2);

        Assert.assertEquals("[1]\nstock-payload-B", textView.getText().toString());
    }

    @Test
    public void metadataFreeBindPreservesMetadataLikeStockPayloadAfterRecycling()
            throws Throwable {
        long now = System.currentTimeMillis();
        setRuntimePreferences(60_000L, 100, 5, false, false, true,
                "newest_first", 2);
        Object first = newClip(111L, now - 1_000L, 0, false, false);
        Object second = newClip(110L, now - 2_000L, 0, false, false);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(first, second)), 2, 0);
        TextView textView = new TextView(context);
        textView.setText("payload-A");
        textView.setMaxLines(5);
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);
        GboardClipboardUiHookAdapter ui = newUiAdapter();
        ui.afterItemBind(adapter, holder, 1);

        setRuntimePreferences(60_000L, 100, 5, false, false, false,
                "newest_first", 2);
        textView.setText("[1]\nstock-payload-B");
        ui.afterItemBind(adapter, holder, 2);

        Assert.assertEquals("[1]\nstock-payload-B", textView.getText().toString());
    }

    @Test
    public void bindStripsStaleMetadataWhenActiveBindingIsMissing() throws Throwable {
        long now = System.currentTimeMillis();
        setRuntimePreferences(60_000L, 100, 5, false, false, true,
                "newest_first", 2);
        Object clip = newClip(71L, now - 1_000L, 0, false, false);
        Object adapter = newAdapter(assemblyWithRecent(Arrays.asList(clip)), 1, 0);
        TextView textView = new TextView(context);
        textView.setText("[1]\npayload");
        textView.setMaxLines(5);
        Object holder = construct("fsa", new Class<?>[] { TextView.class }, textView);

        newUiAdapter().afterItemBind(adapter, holder, 1);

        String rendered = textView.getText().toString();
        Assert.assertEquals(1, count(rendered, "payload"));
        Assert.assertEquals(1, count(rendered, "[1]"));
    }

    @Test
    public void pruneAppliesTtlAndRetainMaxWithCleanupBeforeDeleteAndPreservation()
            throws Throwable {
        long now = System.currentTimeMillis();
        long primaryTimestamp = now - 400_000L;
        setRuntimePreferences(60_000L, 2, 5, false, false, false,
                "newest_first", 2);
        setStaticLong("fsl", "primaryTimestamp", primaryTimestamp);
        provider.rows.add(new Row(10L, now - 500_000L, 1));
        provider.rows.add(new Row(11L, now - 500_000L, 2));
        provider.rows.add(new Row(2L, primaryTimestamp, 0));
        provider.rows.add(new Row(3L, now - 300_000L, 0));
        provider.rows.add(new Row(4L, now - 1_000L, 0));
        provider.rows.add(new Row(5L, now - 2_000L, 0));
        provider.rows.add(new Row(6L, now - 3_000L, 0));
        Object dataHandler = construct("fsl",
                new Class<?>[] { Context.class, boolean.class, int.class },
                context, Boolean.FALSE, Integer.valueOf(provider.rows.size()));
        GboardClipboardRuntimeSupport support = new GboardClipboardRuntimeSupport();
        GboardClipboardPruneHookAdapter prune = new GboardClipboardPruneHookAdapter(
                support,
                new GboardClipboardRetentionFeature(support));

        Assert.assertTrue(prune.handleCustomPrune(dataHandler));

        Assert.assertEquals(new HashSet<Long>(Arrays.asList(2L, 4L, 5L, 10L, 11L)),
                provider.ids());
        Assert.assertEquals(Arrays.asList(
                "cleanup:3", "delete:3", "cleanup:6", "delete:6"), targetEvents());
        Object count = getField(dataHandler, "f");
        Assert.assertEquals(5, ((java.util.concurrent.atomic.AtomicInteger) count).get());
    }

    @Test
    public void pruneDoesNotDeleteExpiredItemWhenCleanupFails() throws Throwable {
        long now = System.currentTimeMillis();
        setRuntimePreferences(60_000L, 1, 5, false, false, false,
                "newest_first", 2);
        setStaticLong("fsl", "cleanupFailureId", 81L);
        provider.rows.add(new Row(81L, now - 120_000L, 0));
        provider.rows.add(new Row(82L, now - 1_000L, 0));
        Object dataHandler = construct("fsl",
                new Class<?>[] { Context.class, boolean.class, int.class },
                context, Boolean.FALSE, Integer.valueOf(provider.rows.size()));
        GboardClipboardRuntimeSupport support = new GboardClipboardRuntimeSupport();
        GboardClipboardPruneHookAdapter prune = new GboardClipboardPruneHookAdapter(
                support,
                new GboardClipboardRetentionFeature(support));

        Assert.assertTrue(prune.handleCustomPrune(dataHandler));

        Assert.assertEquals(new HashSet<Long>(Arrays.asList(81L, 82L)), provider.ids());
        Assert.assertEquals(Arrays.asList("cleanup-failed:81"), targetEvents());
        Object count = getField(dataHandler, "f");
        Assert.assertEquals(2, ((java.util.concurrent.atomic.AtomicInteger) count).get());
    }

    @Test
    public void columnOverrideSupportsOneTwoThreeStockAndDisabledPassThrough() throws Throwable {
        for (int columns : new int[] { 1, 2, 3, 4, 10 }) {
            setRuntimePreferences(60_000L, 100, 5, false, false, false,
                    "newest_first", columns);
            GboardClipboardRuntimeSupport support = new GboardClipboardRuntimeSupport();
            Object receiver = construct("ClipboardKeyboard1803Stub",
                    new Class<?>[] { Context.class, Object.class }, context, new Object());
            Assert.assertEquals(Integer.valueOf(columns),
                    new GboardClipboardColumnCountFeature(support).resolveOverride(receiver));
        }

        setRuntimePreferences(60_000L, 100, 5, false, false, false,
                "newest_first", 11);
        GboardClipboardRuntimeSupport invalidSupport = new GboardClipboardRuntimeSupport();
        Object receiver = construct("ClipboardKeyboard1803Stub",
                new Class<?>[] { Context.class, Object.class }, context, new Object());
        Assert.assertEquals(Integer.valueOf(2),
                new GboardClipboardColumnCountFeature(invalidSupport).resolveOverride(receiver));

        context.getSharedPreferences(GboardClipboardSettings.PREF_FILE, Context.MODE_PRIVATE)
                .edit().putBoolean(GboardClipboardSettings.PREF_KEY_CLIPBOARD_ENABLED, false)
                .commit();
        GboardClipboardRuntimeSupport disabledSupport = new GboardClipboardRuntimeSupport();
        Assert.assertNull(new GboardClipboardColumnCountFeature(disabledSupport)
                .resolveOverride(receiver));
        Assert.assertNull(new GboardClipboardColumnCountFeature(disabledSupport)
                .resolveOverride(null));
    }

    private GboardClipboardLoaderHookAdapter newLoaderAdapter() {
        GboardClipboardRuntimeSupport support = new GboardClipboardRuntimeSupport();
        return new GboardClipboardLoaderHookAdapter(support,
                new GboardClipboardRetentionFeature(support));
    }

    private GboardClipboardUiHookAdapter newUiAdapter() {
        GboardClipboardRuntimeSupport support = new GboardClipboardRuntimeSupport();
        GboardClipboardRetentionFeature retention = new GboardClipboardRetentionFeature(support);
        return new GboardClipboardUiHookAdapter(support,
                new GboardClipboardPreviewLinesFeature(support),
                new GboardClipboardCountdownFeature(support, retention),
                new GboardClipboardCreationTimeFeature(support),
                new GboardClipboardOrderIndexFeature(support),
                new GboardClipboardCardPreviewFeature(support),
                new GboardClipboardSensitiveContentFeature(support));
    }

    private Object newLoaderReceiver() throws Exception {
        Object owner = construct("frd", new Class<?>[] { Context.class }, context);
        return construct("frc", new Class<?>[] { targetClass("frd") }, owner);
    }

    private Object newAdapter(List<Object> items, int recent, int pinned) throws Exception {
        return construct("fsc", new Class<?>[] { Context.class, List.class, int.class, int.class },
                context, items, Integer.valueOf(recent), Integer.valueOf(pinned));
    }

    private Object newClip(long id, long timestamp, int itemType, boolean pinned,
            boolean special) throws Exception {
        Object instant = construct("j$.time.Instant", new Class<?>[] { long.class },
                Long.valueOf(timestamp));
        return construct("fqz", new Class<?>[] { long.class, targetClass("j$.time.Instant"),
                int.class, boolean.class, boolean.class }, Long.valueOf(id), instant,
                Integer.valueOf(itemType), Boolean.valueOf(pinned), Boolean.valueOf(special));
    }

    private Object newSensitiveClip(long id, long timestamp, String text) throws Exception {
        Object instant = construct("j$.time.Instant", new Class<?>[] { long.class },
                Long.valueOf(timestamp));
        Object clip = construct("fqz", new Class<?>[] { long.class,
                targetClass("j$.time.Instant"), int.class, boolean.class, boolean.class,
                boolean.class }, Long.valueOf(id), instant, Integer.valueOf(0), Boolean.FALSE,
                Boolean.FALSE, Boolean.TRUE);
        setClipText(clip, text);
        return clip;
    }

    private void setClipText(Object clip, String text) throws Exception {
        Object model = getField(clip, "g");
        Field field = model.getClass().getDeclaredField("a");
        field.setAccessible(true);
        field.set(model, text);
    }

    private String getClipText(Object clip) throws Exception {
        Object model = getField(clip, "g");
        Field field = model.getClass().getDeclaredField("a");
        field.setAccessible(true);
        return (String) field.get(model);
    }

    private List<Object> assemblyWithRecent(List<Object> recent) throws Exception {
        List<Object> result = new ArrayList<Object>();
        result.add(header("a"));
        result.addAll(recent);
        result.add(header("b"));
        result.add(header("c"));
        return result;
    }

    private void assertHeaderCounts(List<?> items) throws Exception {
        Assert.assertEquals(1, occurrences(items, header("a")));
        Assert.assertEquals(1, occurrences(items, header("b")));
        Assert.assertEquals(1, occurrences(items, header("c")));
    }

    private Object header(String name) throws Exception {
        Field field = targetClass("fqz").getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private int occurrences(List<?> values, Object target) {
        int count = 0;
        for (Object value : values) if (value == target) count++;
        return count;
    }

    private void setQueryItems(List<Object> values) throws Exception {
        Field field = targetClass("fsg").getDeclaredField("items");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<Object> items = (List<Object>) field.get(null);
        items.clear();
        items.addAll(values);
    }

    private void clearTargetState() throws Exception {
        setQueryItems(new ArrayList<Object>());
        setStaticLong("fsl", "primaryTimestamp", 0L);
        setStaticLong("fsl", "cleanupFailureId", Long.MIN_VALUE);
        setStaticLong("cgm", "lastVisibleTimestamp", 0L);
    }

    @SuppressWarnings("unchecked")
    private List<String> targetEvents() throws Exception {
        Field field = targetClass("fsl").getDeclaredField("events");
        field.setAccessible(true);
        return new ArrayList<String>((List<String>) field.get(null));
    }

    private void setStaticLong(String className, String fieldName, long value) throws Exception {
        Field field = targetClass(className).getDeclaredField(fieldName);
        field.setAccessible(true);
        field.setLong(null, value);
    }

    private void setRuntimePreferences(long ttlMs, int maxCount, int previewLines,
            boolean countdown, boolean creation, boolean order, String orderMode, int columns) {
        context.getSharedPreferences(GboardClipboardSettings.PREF_FILE, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(GboardClipboardSettings.PREF_KEY_CLIPBOARD_ENABLED, true)
                .putBoolean(GboardClipboardSettings.PREF_KEY_CLIPBOARD_SHOW_COUNTDOWN, countdown)
                .putBoolean(GboardClipboardSettings.PREF_KEY_CLIPBOARD_SHOW_CREATION_TIME, creation)
                .putBoolean(GboardClipboardSettings.PREF_KEY_CLIPBOARD_SHOW_ORDER_INDEX, order)
                .putString(GboardClipboardSettings.PREF_KEY_CLIPBOARD_ORDER_INDEX_MODE, orderMode)
                .putString(GboardClipboardSettings.PREF_KEY_CLIPBOARD_TTL_MS,
                        Long.toString(ttlMs))
                .putString(GboardClipboardSettings.PREF_KEY_CLIPBOARD_MAX_COUNT,
                        Integer.toString(maxCount))
                .putString(GboardClipboardSettings.PREF_KEY_CLIPBOARD_CONTENT_MAX_LINES,
                        Integer.toString(previewLines))
                .putString(GboardClipboardSettings.PREF_KEY_CLIPBOARD_COLUMN_COUNT,
                        Integer.toString(columns))
                .commit();
    }

    private Object construct(String className, Class<?>[] parameterTypes, Object... args)
            throws Exception {
        Constructor<?> constructor = targetClass(className).getDeclaredConstructor(parameterTypes);
        constructor.setAccessible(true);
        return constructor.newInstance(args);
    }

    private Class<?> targetClass(String name) throws Exception {
        return Class.forName(name, true, targetLoader);
    }

    private Object getField(Object owner, String name) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private int getInt(Object owner, String name) throws Exception {
        return ((Integer) getField(owner, name)).intValue();
    }

    private int count(String value, String token) {
        return value.split(java.util.regex.Pattern.quote(token), -1).length - 1;
    }

    private static final class TargetClassLoader extends ClassLoader {
        private static final Set<String> TARGETS = new HashSet<String>(Arrays.asList(
                "frc", "frd", "fsl", "jx", "fsc", "ku", "fsa", "frb", "fqz",
                "fsg", "cgm", "qzm", "AbstractKeyboard1803Stub",
                "ClipboardKeyboard1803Stub", "j$.time.Instant"));

        TargetClassLoader(ClassLoader parent) {
            super(parent);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (this) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded == null && TARGETS.contains(name)) {
                    loaded = defineTarget(name);
                }
                if (loaded == null) loaded = super.loadClass(name, false);
                if (resolve) resolveClass(loaded);
                return loaded;
            }
        }

        private Class<?> defineTarget(String name) throws ClassNotFoundException {
            String resource = name.replace('.', '/') + ".class";
            try (InputStream input = getParent().getResourceAsStream(resource)) {
                if (input == null) throw new ClassNotFoundException(name);
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) >= 0) output.write(buffer, 0, count);
                byte[] bytes = output.toByteArray();
                return defineClass(name, bytes, 0, bytes.length);
            } catch (ClassNotFoundException missing) {
                throw missing;
            } catch (Exception failure) {
                throw new ClassNotFoundException(name, failure);
            }
        }
    }

    private static final class CountingPreferences implements InvocationHandler {
        final Map<String, Object> values;
        final SharedPreferences preferences;
        int editCalls;

        CountingPreferences(Map<String, Object> values) {
            this.values = values;
            preferences = (SharedPreferences) Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[] { SharedPreferences.class }, this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            String name = method.getName();
            if ("getAll".equals(name)) return values;
            if ("contains".equals(name)) return values.containsKey(args[0]);
            if ("edit".equals(name)) {
                editCalls++;
                return Proxy.newProxyInstance(getClass().getClassLoader(),
                        new Class<?>[] { SharedPreferences.Editor.class },
                        (editor, editorMethod, editorArgs) -> {
                            Class<?> returnType = editorMethod.getReturnType();
                            if (returnType == SharedPreferences.Editor.class) return editor;
                            if (returnType == boolean.class) return Boolean.TRUE;
                            return null;
                        });
            }
            if ("registerOnSharedPreferenceChangeListener".equals(name)
                    || "unregisterOnSharedPreferenceChangeListener".equals(name)) return null;
            Object value = values.get(args[0]);
            if (value != null) return value;
            return args.length > 1 ? args[1] : null;
        }
    }

    private static final class Row {
        final long id;
        final long timestamp;
        final int itemType;

        Row(long id, long timestamp, int itemType) {
            this.id = id;
            this.timestamp = timestamp;
            this.itemType = itemType;
        }
    }

    private static final class ClipboardProvider extends ContentProvider {
        final List<Row> rows = new ArrayList<Row>();
        boolean failQuery;
        boolean failClose;
        boolean missingCount;

        @Override
        public boolean onCreate() {
            return true;
        }

        @Override
        public Cursor query(Uri uri, String[] projection, String selection,
                String[] selectionArgs, String sortOrder) {
            if (failQuery) throw new IllegalStateException("query unavailable");
            if (missingCount && selection == null) return null;
            MatrixCursor cursor = new MatrixCursor(
                    new String[] { "_id", "timestamp", "item_type", "uri" }) {
                @Override public void close() {
                    super.close();
                    if (failClose) throw new IllegalStateException("cursor close failed");
                }
            };
            List<Row> ordered = new ArrayList<Row>(rows);
            ordered.sort((left, right) -> Long.compare(right.timestamp, left.timestamp));
            for (Row row : ordered) {
                if ("item_type = ?".equals(selection)
                        && row.itemType != Integer.parseInt(selectionArgs[0])) {
                    continue;
                }
                cursor.addRow(new Object[] {
                        Long.valueOf(row.id), Long.valueOf(row.timestamp),
                        Integer.valueOf(row.itemType), null });
            }
            return cursor;
        }

        @Override
        public int delete(Uri uri, String selection, String[] selectionArgs) {
            long id = Long.parseLong(selectionArgs[0]);
            int before = rows.size();
            rows.removeIf(row -> row.id == id);
            return before - rows.size();
        }

        Set<Long> ids() {
            Set<Long> ids = new HashSet<Long>();
            for (Row row : rows) ids.add(Long.valueOf(row.id));
            return ids;
        }

        @Override public String getType(Uri uri) { return null; }
        @Override public Uri insert(Uri uri, ContentValues values) { return null; }
        @Override public int update(Uri uri, ContentValues values, String selection,
                String[] selectionArgs) { return 0; }
    }
}
