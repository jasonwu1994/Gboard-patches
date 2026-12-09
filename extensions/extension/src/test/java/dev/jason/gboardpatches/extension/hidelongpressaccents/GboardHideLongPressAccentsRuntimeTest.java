package dev.jason.gboardpatches.extension.hidelongpressaccents;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class GboardHideLongPressAccentsRuntimeTest {
    public enum FakeActionType {
        PRESS,
        LONG_PRESS,
        SLIDE_UP
    }

    public enum FakeIntention {
        DECODE,
        COMMIT
    }

    public static final class FakeKeyData {
        public final int code;
        public final FakeIntention intention;
        public final Object payload;
        public final int flags;

        public FakeKeyData(int code, FakeIntention intention, Object payload, int flags) {
            this.code = code;
            this.intention = intention;
            this.payload = payload;
            this.flags = flags;
        }
    }

    public static final class FakeImmutableList<T> extends ArrayList<T> {
        private FakeImmutableList(Collection<? extends T> items) {
            super(items);
        }

        public static <T> FakeImmutableList<T> copyOf(Collection<? extends T> items) {
            return new FakeImmutableList<>(items);
        }
    }

    public static final class FakeActionDef {
        public final FakeActionType type;
        public final FakeImmutableList<FakeKeyData> keyDatas;
        public final boolean a;
        public final boolean b;
        public final int c;
        public final boolean d;
        public final boolean e;
        public final boolean f;
        public final int g;
        public final int h;
        public final String i;
        public final FakeImmutableList<String> popupLabels;
        public final int[] popupIcons;
        public final boolean j;

        public FakeActionDef(
                FakeActionType type,
                FakeImmutableList<FakeKeyData> keyDatas,
                boolean a,
                boolean b,
                int c,
                boolean d,
                boolean e,
                boolean f,
                int g,
                int h,
                String i,
                FakeImmutableList<String> popupLabels,
                int[] popupIcons,
                boolean j) {
            this.type = type;
            this.keyDatas = keyDatas;
            this.a = a;
            this.b = b;
            this.c = c;
            this.d = d;
            this.e = e;
            this.f = f;
            this.g = g;
            this.h = h;
            this.i = i;
            this.popupLabels = popupLabels;
            this.popupIcons = popupIcons;
            this.j = j;
        }

        public FakeKeyData primaryKeyData() {
            return keyDatas.isEmpty() ? null : keyDatas.get(0);
        }
    }

    public enum FakeLayoutMode {
        DEFAULT
    }

    public enum FakeLabelMode {
        DEFAULT
    }

    /** 18.8.3 SoftKeyDef shape: twenty constructor values, no compose constant. */
    public static final class FakeSoftKeyDef {
        public final int id;
        public final int layoutId;
        public final FakeImmutableList<FakeActionDef> actions;
        public final FakeImmutableList<Object> labels;
        public final int[] labelIds;
        public final FakeImmutableList<Object> icons;
        public final int[] iconIds;
        public final String contentDescription;
        public final String subDescription;
        public final FakeLayoutMode layoutMode;
        public final FakeLabelMode labelMode;
        public final int int11;
        public final int int12;
        public final int int13;
        public final boolean bool14;
        public final boolean bool15;
        public final boolean bool16;
        public final float float17;
        public final int int18;
        public final int int19;

        public FakeSoftKeyDef(
                int id,
                int layoutId,
                FakeImmutableList<FakeActionDef> actions,
                FakeImmutableList<Object> labels,
                int[] labelIds,
                FakeImmutableList<Object> icons,
                int[] iconIds,
                String contentDescription,
                String subDescription,
                FakeLayoutMode layoutMode,
                FakeLabelMode labelMode,
                int int11,
                int int12,
                int int13,
                boolean bool14,
                boolean bool15,
                boolean bool16,
                float float17,
                int int18,
                int int19) {
            this.id = id;
            this.layoutId = layoutId;
            this.actions = actions;
            this.labels = labels;
            this.labelIds = labelIds;
            this.icons = icons;
            this.iconIds = iconIds;
            this.contentDescription = contentDescription;
            this.subDescription = subDescription;
            this.layoutMode = layoutMode;
            this.labelMode = labelMode;
            this.int11 = int11;
            this.int12 = int12;
            this.int13 = int13;
            this.bool14 = bool14;
            this.bool15 = bool15;
            this.bool16 = bool16;
            this.float17 = float17;
            this.int18 = int18;
            this.int19 = int19;
        }

        public FakeActionDef findAction(FakeActionType type) {
            for (FakeActionDef action : actions) {
                if (action.type == type) {
                    return action;
                }
            }
            return null;
        }
    }

    private View softKeyView;

    @Before
    public void setUp() {
        GboardHideLongPressAccentsRuntime.resetForTest();
        Context context = RuntimeEnvironment.getApplication();
        softKeyView = new View(context);
    }

    @After
    public void tearDown() {
        GboardHideLongPressAccentsRuntime.resetForTest();
    }

    @Test
    public void hidesAccentsWhilePreservingLongPressSymbolsAndDigits() {
        GboardHideLongPressAccentsRuntime.setEnabledOverrideForTest(Boolean.TRUE);
        FakeSoftKeyDef keyA = softKey("a",
                new String[] {"@", "\u00e0", "\u00e1", "\u00e2", "\u00e4", "\u00e6", "\u00e3"},
                new int[] {10, 0, 0, 0, 0, 0, 0});

        FakeSoftKeyDef patched = (FakeSoftKeyDef) GboardHideLongPressAccentsRuntime
                .maybePatchMetadata(softKeyView, keyA);

        Assert.assertNotSame(keyA, patched);
        Assert.assertNull(GboardHideLongPressAccentsRuntime.failure());
        FakeActionDef longPress = findAction(patched, FakeActionType.LONG_PRESS);
        Assert.assertNotNull(longPress);
        Assert.assertEquals(1, longPress.keyDatas.size());
        Assert.assertEquals("@", longPress.keyDatas.get(0).payload);
        Assert.assertEquals(List.of("@"), longPress.popupLabels);
        Assert.assertArrayEquals(new int[] {10}, longPress.popupIcons);
    }

    @Test
    public void removesLongPressActionWhenAllVariantsAreAccents() {
        GboardHideLongPressAccentsRuntime.setEnabledOverrideForTest(Boolean.TRUE);
        FakeSoftKeyDef keyE = softKey("e",
                new String[] {"\u00e8", "\u00e9", "\u00ea", "\u00eb"},
                new int[] {0, 0, 0, 0});

        FakeSoftKeyDef patched = (FakeSoftKeyDef) GboardHideLongPressAccentsRuntime
                .maybePatchMetadata(softKeyView, keyE);

        Assert.assertNotSame(keyE, patched);
        Assert.assertEquals(1, patched.actions.size());
        Assert.assertEquals(FakeActionType.PRESS, patched.actions.get(0).type);
        Assert.assertNull(findAction(patched, FakeActionType.LONG_PRESS));
    }

    @Test
    public void leavesNonLatinKeysAndDigitKeysUntouched() {
        GboardHideLongPressAccentsRuntime.setEnabledOverrideForTest(Boolean.TRUE);
        FakeSoftKeyDef zhuyin = softKey("\u3105", new String[] {"\u00e1", "1"}, new int[] {0, 0});
        FakeSoftKeyDef digit = softKey("1", new String[] {"\u00b9", "\u00bd"}, new int[] {0, 0});

        Assert.assertSame(zhuyin,
                GboardHideLongPressAccentsRuntime.maybePatchMetadata(softKeyView, zhuyin));
        Assert.assertSame(digit,
                GboardHideLongPressAccentsRuntime.maybePatchMetadata(softKeyView, digit));
    }

    @Test
    public void restoresOriginalMetadataWhenToggledOff() {
        GboardHideLongPressAccentsRuntime.setEnabledOverrideForTest(Boolean.TRUE);
        FakeSoftKeyDef keyC = softKey("c", new String[] {"'", "\u00e7", "\u0107"}, new int[] {0, 0, 0});

        FakeSoftKeyDef patched = (FakeSoftKeyDef) GboardHideLongPressAccentsRuntime
                .maybePatchMetadata(softKeyView, keyC);
        Assert.assertNotSame(keyC, patched);
        Assert.assertEquals(1, findAction(patched, FakeActionType.LONG_PRESS).keyDatas.size());

        GboardHideLongPressAccentsRuntime.setEnabledOverrideForTest(Boolean.FALSE);
        Object restored = GboardHideLongPressAccentsRuntime.maybePatchMetadata(softKeyView, patched);
        Assert.assertSame(keyC, restored);
    }

    @Test
    public void defaultsToDisabledInSharedPreferences() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = GboardPatchesSettings.preferences(context);
        prefs.edit().clear().commit();

        Assert.assertFalse(GboardHideLongPressAccentsSettings.enabled(prefs));
        Assert.assertFalse(GboardHideLongPressAccentsRuntime.isEnabled(context));
    }

    @Test
    public void keepsCustomAccentsInBothCasesAndInvalidatesCacheWhenListChanges() {
        GboardHideLongPressAccentsRuntime.setEnabledOverrideForTest(Boolean.TRUE);
        GboardHideLongPressAccentsRuntime.setKeptCharsOverrideForTest("àâæ");

        FakeSoftKeyDef lowerA = softKey("a",
                new String[] {"@", "à", "á", "â", "ã", "æ"},
                new int[] {10, 0, 0, 0, 0, 0});
        FakeSoftKeyDef upperA = softKey("A",
                new String[] {"À", "Á", "Â", "Æ"},
                new int[] {0, 0, 0, 0});

        FakeSoftKeyDef patchedLower = (FakeSoftKeyDef) GboardHideLongPressAccentsRuntime
                .maybePatchMetadata(softKeyView, lowerA);
        FakeActionDef lowerLp = findAction(patchedLower, FakeActionType.LONG_PRESS);
        Assert.assertNotNull(lowerLp);
        Assert.assertEquals(List.of("@", "à", "â", "æ"), lowerLp.popupLabels);

        FakeSoftKeyDef patchedUpper = (FakeSoftKeyDef) GboardHideLongPressAccentsRuntime
                .maybePatchMetadata(softKeyView, upperA);
        FakeActionDef upperLp = findAction(patchedUpper, FakeActionType.LONG_PRESS);
        Assert.assertNotNull(upperLp);
        Assert.assertEquals(List.of("À", "Â", "Æ"), upperLp.popupLabels);

        GboardHideLongPressAccentsRuntime.setKeptCharsOverrideForTest("á");
        FakeSoftKeyDef rePatched = (FakeSoftKeyDef) GboardHideLongPressAccentsRuntime
                .maybePatchMetadata(softKeyView, patchedLower);
        FakeActionDef rePatchedLp = findAction(rePatched, FakeActionType.LONG_PRESS);
        Assert.assertNotNull(rePatchedLp);
        Assert.assertEquals(List.of("@", "á"), rePatchedLp.popupLabels);
    }

    private static FakeSoftKeyDef softKey(String primary, String[] longPressItems, int[] icons) {
        FakeActionDef press = new FakeActionDef(
                FakeActionType.PRESS,
                FakeImmutableList.copyOf(Collections.singletonList(
                        new FakeKeyData(0, FakeIntention.DECODE, primary, 0))),
                false, false, 0, false, false, false, 0, 0, null,
                FakeImmutableList.copyOf(Collections.emptyList()),
                new int[0],
                false);
        List<FakeKeyData> lpKeys = new ArrayList<>();
        for (String item : longPressItems) {
            lpKeys.add(new FakeKeyData(0, FakeIntention.DECODE, item, 0));
        }
        FakeActionDef longPress = new FakeActionDef(
                FakeActionType.LONG_PRESS,
                FakeImmutableList.copyOf(lpKeys),
                true, false, 1, false, false, false, 0, 0, null,
                FakeImmutableList.copyOf(Arrays.asList(longPressItems)),
                icons,
                false);
        return new FakeSoftKeyDef(
                1,
                2,
                FakeImmutableList.copyOf(Arrays.asList(press, longPress)),
                FakeImmutableList.copyOf(Collections.emptyList()),
                new int[0],
                FakeImmutableList.copyOf(Collections.emptyList()),
                new int[0],
                primary,
                "",
                FakeLayoutMode.DEFAULT,
                FakeLabelMode.DEFAULT,
                0,
                0,
                0,
                false,
                true,
                false,
                1.0f,
                0,
                0);
    }

    private static FakeActionDef findAction(FakeSoftKeyDef key, FakeActionType type) {
        for (FakeActionDef action : key.actions) {
            if (action.type == type) {
                return action;
            }
        }
        return null;
    }
}
