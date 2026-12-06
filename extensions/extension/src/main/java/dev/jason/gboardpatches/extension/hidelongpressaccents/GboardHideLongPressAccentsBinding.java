package dev.jason.gboardpatches.extension.hidelongpressaccents;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Shape-based reflection adapter that filters accented Latin variants out of a soft key's
 * {@code LONG_PRESS} action without hardcoding any obfuscated class, field, or method name.
 *
 * <p>Every member is resolved structurally from {@code SoftKeyDef} and {@code ActionDef} and
 * verified with distinct probe instances. Any ambiguity or shape drift throws during resolution,
 * allowing the runtime to fail closed and leave stock keyboard behavior intact.
 */
public final class GboardHideLongPressAccentsBinding {
    private static final String ACTION_DEF_CLASS =
            "com.google.android.libraries.inputmethod.metadata.ActionDef";

    private static final int SOFT_KEY_PARAM_COUNT = 20;
    private static final int SOFT_KEY_ACTIONS_PARAM_INDEX = 2;
    private static final int[] SOFT_KEY_BOOLEAN_PARAM_INDICES = {14, 15, 16};

    private static final int ACTION_PARAM_COUNT = 14;
    private static final int ACTION_TYPE_PARAM_INDEX = 0;
    private static final int ACTION_KEY_DATAS_PARAM_INDEX = 1;
    private static final int ACTION_POPUP_LABELS_PARAM_INDEX = 11;
    private static final int ACTION_POPUP_ICONS_PARAM_INDEX = 12;
    private static final int[] ACTION_BOOLEAN_PARAM_INDICES = {2, 3, 5, 6, 7, 13};

    private final Class<?> softKeyDefClass;
    private final Class<?> actionDefClass;
    private final Constructor<?> softKeyConstructor;
    private final Field[] softKeyFields;
    private final Field softKeyActionDefsField;

    private final Constructor<?> actionConstructor;
    private final Field[] actionFields;
    private final Field actionTypeField;
    private final Field actionKeyDatasField;
    private final Field actionPopupLabelsField;
    private final Field actionPopupIconsField;

    private final Method immutableListCopyOf;
    private final Field entryPayloadField;
    private final Object pressActionType;
    private final Object longPressActionType;

    private GboardHideLongPressAccentsBinding(Class<?> softKeyDefClass)
            throws ReflectiveOperationException {
        this.softKeyDefClass = softKeyDefClass;
        this.softKeyConstructor = resolveSoftKeyConstructor(softKeyDefClass);
        Class<?>[] softKeyParamTypes = softKeyConstructor.getParameterTypes();
        Class<?> immutableListType = softKeyParamTypes[SOFT_KEY_ACTIONS_PARAM_INDEX];
        this.immutableListCopyOf = resolveImmutableListCopyOf(immutableListType);

        this.softKeyFields = resolveSoftKeyFields(
                softKeyDefClass, softKeyConstructor, softKeyParamTypes);
        this.softKeyActionDefsField = softKeyFields[SOFT_KEY_ACTIONS_PARAM_INDEX];

        this.actionDefClass = resolveActionDefClass(softKeyDefClass, immutableListType);
        this.actionConstructor = resolveActionConstructor(actionDefClass, immutableListType);
        Class<?> actionTypeClass = actionConstructor.getParameterTypes()[ACTION_TYPE_PARAM_INDEX];
        this.pressActionType = enumValue(actionTypeClass, "PRESS");
        this.longPressActionType = enumValue(actionTypeClass, "LONG_PRESS");

        this.actionFields = resolveActionFields(
                actionDefClass, actionConstructor, longPressActionType);
        this.actionTypeField = actionFields[ACTION_TYPE_PARAM_INDEX];
        this.actionKeyDatasField = actionFields[ACTION_KEY_DATAS_PARAM_INDEX];
        this.actionPopupLabelsField = actionFields[ACTION_POPUP_LABELS_PARAM_INDEX];
        this.actionPopupIconsField = actionFields[ACTION_POPUP_ICONS_PARAM_INDEX];

        Class<?> entryType = resolveEntryType(actionDefClass);
        this.entryPayloadField = uniqueInstanceField(
                entryType, "entry payload", field -> field.getType() == Object.class);
    }

    public static GboardHideLongPressAccentsBinding resolve(Class<?> softKeyDefClass)
            throws ReflectiveOperationException {
        return new GboardHideLongPressAccentsBinding(softKeyDefClass);
    }

    public Class<?> softKeyDefClass() {
        return softKeyDefClass;
    }

    /**
     * Returns a new {@code SoftKeyDef} with accented Latin variants removed from its
     * {@code LONG_PRESS} action, or the original {@code metadata} instance when nothing changes.
     */
    public Object filterAccents(Object metadata) throws ReflectiveOperationException {
        return filterAccents(metadata, Collections.emptySet());
    }

    /**
     * Returns a new {@code SoftKeyDef} with accented Latin variants not present in {@code keptKeys}
     * removed from its {@code LONG_PRESS} action, or the original {@code metadata} instance when
     * nothing changes.
     */
    public Object filterAccents(Object metadata, Set<String> keptKeys)
            throws ReflectiveOperationException {
        if (metadata == null || !softKeyDefClass.isInstance(metadata)) {
            return metadata;
        }
        Object rawActions = softKeyActionDefsField.get(metadata);
        if (!(rawActions instanceof List<?> actions) || actions.isEmpty()) {
            return metadata;
        }

        Object pressAction = null;
        Object longPressAction = null;
        int longPressIndex = -1;
        for (int index = 0; index < actions.size(); index++) {
            Object action = actions.get(index);
            if (action == null || !actionDefClass.isInstance(action)) {
                continue;
            }
            Object type = actionTypeField.get(action);
            if (type == pressActionType && pressAction == null) {
                pressAction = action;
            } else if (type == longPressActionType && longPressAction == null) {
                longPressAction = action;
                longPressIndex = index;
            }
        }
        if (pressAction == null || longPressAction == null || longPressIndex < 0) {
            return metadata;
        }

        Object pressPayload = extractFirstPayload(pressAction);
        if (!GboardHideLongPressAccentsPolicy.isLatinLetterKey(pressPayload)) {
            return metadata;
        }

        Object rawEntries = actionKeyDatasField.get(longPressAction);
        if (!(rawEntries instanceof List<?> entries) || entries.isEmpty()) {
            return metadata;
        }

        List<Integer> keptIndices = new ArrayList<>(entries.size());
        for (int index = 0; index < entries.size(); index++) {
            Object entry = entries.get(index);
            Object payload = entry == null ? null : entryPayloadField.get(entry);
            if (!GboardHideLongPressAccentsPolicy.shouldHideVariant(payload, keptKeys)) {
                keptIndices.add(index);
            }
        }
        if (keptIndices.size() == entries.size()) {
            return metadata;
        }

        List<Object> rebuiltActions = new ArrayList<>(actions.size());
        for (int index = 0; index < actions.size(); index++) {
            if (index != longPressIndex) {
                rebuiltActions.add(actions.get(index));
            } else if (!keptIndices.isEmpty()) {
                rebuiltActions.add(rebuildFilteredAction(longPressAction, entries, keptIndices));
            }
        }

        Object[] softKeyArgs = new Object[SOFT_KEY_PARAM_COUNT];
        for (int index = 0; index < SOFT_KEY_PARAM_COUNT; index++) {
            softKeyArgs[index] = index == SOFT_KEY_ACTIONS_PARAM_INDEX
                    ? toImmutableList(rebuiltActions)
                    : softKeyFields[index].get(metadata);
        }
        Object rebuilt = softKeyConstructor.newInstance(softKeyArgs);
        return softKeyDefClass.isInstance(rebuilt) ? rebuilt : metadata;
    }

    private Object extractFirstPayload(Object action) throws ReflectiveOperationException {
        Object rawEntries = actionKeyDatasField.get(action);
        if (!(rawEntries instanceof List<?> entries) || entries.isEmpty()) {
            return null;
        }
        Object firstEntry = entries.get(0);
        return firstEntry == null ? null : entryPayloadField.get(firstEntry);
    }

    private Object rebuildFilteredAction(Object originalAction, List<?> originalEntries,
            List<Integer> keptIndices) throws ReflectiveOperationException {
        int keptCount = keptIndices.size();
        List<Object> keptEntries = new ArrayList<>(keptCount);
        for (int index : keptIndices) {
            keptEntries.add(originalEntries.get(index));
        }

        Object rawLabels = actionPopupLabelsField.get(originalAction);
        List<?> originalLabels = rawLabels instanceof List<?> list ? list : Collections.emptyList();
        Object rebuiltLabels;
        if (originalLabels.isEmpty()) {
            rebuiltLabels = rawLabels;
        } else {
            List<Object> keptLabels = new ArrayList<>(keptCount);
            boolean singleSharedLabel = originalLabels.size() == 1 && originalEntries.size() > 1;
            for (int index : keptIndices) {
                if (singleSharedLabel) {
                    keptLabels.add(originalLabels.get(0));
                } else if (index < originalLabels.size()) {
                    keptLabels.add(originalLabels.get(index));
                } else {
                    keptLabels.add("");
                }
            }
            rebuiltLabels = toImmutableList(keptLabels);
        }

        int[] originalIcons = (int[]) actionPopupIconsField.get(originalAction);
        int[] rebuiltIcons = new int[keptCount];
        if (originalIcons != null && originalIcons.length > 0) {
            boolean singleSharedIcon = originalIcons.length == 1 && originalEntries.size() > 1;
            for (int i = 0; i < keptCount; i++) {
                int sourceIndex = keptIndices.get(i);
                if (singleSharedIcon) {
                    rebuiltIcons[i] = originalIcons[0];
                } else if (sourceIndex < originalIcons.length) {
                    rebuiltIcons[i] = originalIcons[sourceIndex];
                }
            }
        }

        Object[] args = new Object[ACTION_PARAM_COUNT];
        for (int index = 0; index < ACTION_PARAM_COUNT; index++) {
            if (index == ACTION_KEY_DATAS_PARAM_INDEX) {
                args[index] = toImmutableList(keptEntries);
            } else if (index == ACTION_POPUP_LABELS_PARAM_INDEX) {
                args[index] = rebuiltLabels;
            } else if (index == ACTION_POPUP_ICONS_PARAM_INDEX) {
                args[index] = rebuiltIcons;
            } else {
                args[index] = actionFields[index].get(originalAction);
            }
        }
        return actionConstructor.newInstance(args);
    }

    private Object toImmutableList(Collection<?> items) throws ReflectiveOperationException {
        return immutableListCopyOf.invoke(null, items);
    }

    private static Constructor<?> resolveSoftKeyConstructor(Class<?> softKeyDefClass)
            throws ReflectiveOperationException {
        Constructor<?> found = null;
        for (Constructor<?> candidate : softKeyDefClass.getDeclaredConstructors()) {
            if (candidate.isSynthetic()) {
                continue;
            }
            Class<?>[] p = candidate.getParameterTypes();
            if (p.length == SOFT_KEY_PARAM_COUNT
                    && p[0] == int.class && p[1] == int.class
                    && List.class.isAssignableFrom(p[2])
                    && p[3] == p[2]
                    && p[4] == int[].class
                    && p[5] == p[2]
                    && p[6] == int[].class
                    && p[7] == String.class
                    && p[8] == String.class
                    && p[9].isEnum() && p[10].isEnum()
                    && p[11] == int.class && p[12] == int.class && p[13] == int.class
                    && p[14] == boolean.class && p[15] == boolean.class && p[16] == boolean.class
                    && p[17] == float.class
                    && p[18] == int.class && p[19] == int.class) {
                if (found != null) {
                    throw new NoSuchMethodException("Ambiguous SoftKeyDef primary constructor");
                }
                found = candidate;
            }
        }
        if (found == null) {
            throw new NoSuchMethodException("SoftKeyDef primary constructor missing");
        }
        found.setAccessible(true);
        return found;
    }

    private static Method resolveImmutableListCopyOf(Class<?> listClass)
            throws ReflectiveOperationException {
        Method found = null;
        for (Method method : listClass.getDeclaredMethods()) {
            if (!Modifier.isStatic(method.getModifiers())
                    || !Modifier.isPublic(method.getModifiers())
                    || method.getReturnType() != listClass) {
                continue;
            }
            Class<?>[] p = method.getParameterTypes();
            if (p.length == 1 && p[0] == Collection.class) {
                if (found != null) {
                    throw new NoSuchMethodException("Ambiguous ImmutableList copyOf(Collection)");
                }
                found = method;
            }
        }
        if (found == null) {
            throw new NoSuchMethodException("ImmutableList copyOf(Collection) missing in "
                    + listClass.getName());
        }
        found.setAccessible(true);
        return found;
    }

    private Field[] resolveSoftKeyFields(Class<?> softKeyDefClass,
            Constructor<?> constructor, Class<?>[] paramTypes)
            throws ReflectiveOperationException {
        Object[] enum9 = paramTypes[9].getEnumConstants();
        Object[] enum10 = paramTypes[10].getEnumConstants();
        if (enum9 == null || enum9.length == 0 || enum10 == null || enum10.length == 0) {
            throw new IllegalStateException("SoftKeyDef enum parameters are empty");
        }
        Object probeEnum9 = enum9[0];
        Object probeEnum10 = enum10[0];
        Object probeActions = toImmutableList(Collections.singletonList(new Object()));
        Object probeLabels = toImmutableList(Collections.singletonList(new Object()));
        int[] probeLabelLocs = new int[] {0x3311};
        Object probeIcons = toImmutableList(Collections.singletonList(new Object()));
        int[] probeIconLocs = new int[] {0x4422};
        String probeK = new String("probe_k");
        String probeL = new String("probe_l");
        int probeKeyId = 0x1101;
        int probeLayoutId = 0x2202;
        int probeInt11 = 0x5505;
        int probeInt12 = 0x6606;
        int probeInt13 = 0x7707;
        float probeFloat17 = 1.375f;
        int probeInt18 = 0x8808;
        int probeInt19 = 0x9909;

        Object probe = constructor.newInstance(
                probeKeyId, probeLayoutId,
                probeActions, probeLabels, probeLabelLocs,
                probeIcons, probeIconLocs, probeK, probeL,
                probeEnum9, probeEnum10,
                probeInt11, probeInt12, probeInt13,
                false, false, false,
                probeFloat17, probeInt18, probeInt19);

        Field[] mapped = new Field[SOFT_KEY_PARAM_COUNT];
        mapped[0] = uniqueInstanceField(softKeyDefClass, "keyId",
                f -> f.getType() == int.class && f.getInt(probe) == probeKeyId);
        mapped[1] = uniqueInstanceField(softKeyDefClass, "layoutId",
                f -> f.getType() == int.class && f.getInt(probe) == probeLayoutId);
        mapped[2] = uniqueInstanceField(softKeyDefClass, "actionDefs",
                f -> f.get(probe) == probeActions);
        mapped[3] = uniqueInstanceField(softKeyDefClass, "labels",
                f -> f.get(probe) == probeLabels);
        mapped[4] = uniqueInstanceField(softKeyDefClass, "labelLocations",
                f -> f.get(probe) == probeLabelLocs);
        mapped[5] = uniqueInstanceField(softKeyDefClass, "icons",
                f -> f.get(probe) == probeIcons);
        mapped[6] = uniqueInstanceField(softKeyDefClass, "iconLocations",
                f -> f.get(probe) == probeIconLocs);
        mapped[7] = uniqueInstanceField(softKeyDefClass, "contentDescription",
                f -> f.get(probe) == probeK);
        mapped[8] = uniqueInstanceField(softKeyDefClass, "additionalDescription",
                f -> f.get(probe) == probeL);
        mapped[9] = uniqueInstanceField(softKeyDefClass, "enumParam9",
                f -> f.getType() == paramTypes[9] && f.get(probe) == probeEnum9);
        mapped[10] = uniqueInstanceField(softKeyDefClass, "enumParam10",
                f -> f.getType() == paramTypes[10] && f.get(probe) == probeEnum10);
        mapped[11] = uniqueInstanceField(softKeyDefClass, "intParam11",
                f -> f.getType() == int.class && f.getInt(probe) == probeInt11);
        mapped[12] = uniqueInstanceField(softKeyDefClass, "intParam12",
                f -> f.getType() == int.class && f.getInt(probe) == probeInt12);
        mapped[13] = uniqueInstanceField(softKeyDefClass, "intParam13",
                f -> f.getType() == int.class && f.getInt(probe) == probeInt13);
        for (int boolIndex : SOFT_KEY_BOOLEAN_PARAM_INDICES) {
            Object boolProbe = constructor.newInstance(
                    probeKeyId, probeLayoutId,
                    probeActions, probeLabels, probeLabelLocs,
                    probeIcons, probeIconLocs, probeK, probeL,
                    probeEnum9, probeEnum10,
                    probeInt11, probeInt12, probeInt13,
                    boolIndex == 14, boolIndex == 15, boolIndex == 16,
                    probeFloat17, probeInt18, probeInt19);
            mapped[boolIndex] = uniqueInstanceField(softKeyDefClass, "boolParam" + boolIndex,
                    f -> f.getType() == boolean.class && f.getBoolean(boolProbe));
        }
        mapped[17] = uniqueInstanceField(softKeyDefClass, "floatParam17",
                f -> f.getType() == float.class
                        && Float.floatToIntBits(f.getFloat(probe))
                                == Float.floatToIntBits(probeFloat17));
        mapped[18] = uniqueInstanceField(softKeyDefClass, "intParam18",
                f -> f.getType() == int.class && f.getInt(probe) == probeInt18);
        mapped[19] = uniqueInstanceField(softKeyDefClass, "intParam19",
                f -> f.getType() == int.class && f.getInt(probe) == probeInt19);
        requireAllDistinct(mapped, "SoftKeyDef");
        return mapped;
    }

    private static Class<?> resolveActionDefClass(Class<?> softKeyDefClass,
            Class<?> immutableListType) throws ReflectiveOperationException {
        Class<?> discovered = null;
        for (Method method : softKeyDefClass.getDeclaredMethods()) {
            if (Modifier.isStatic(method.getModifiers())) {
                continue;
            }
            Class<?> returnType = method.getReturnType();
            if (returnType.isPrimitive() || returnType.isArray()
                    || returnType == Object.class || returnType == String.class) {
                continue;
            }
            if (findActionConstructorOrNull(returnType, immutableListType) != null) {
                if (discovered != null && discovered != returnType) {
                    throw new NoSuchMethodException("Ambiguous ActionDef type on "
                            + softKeyDefClass.getName());
                }
                discovered = returnType;
            }
        }
        if (discovered != null) {
            return discovered;
        }
        return Class.forName(ACTION_DEF_CLASS, false, softKeyDefClass.getClassLoader());
    }

    private static Constructor<?> resolveActionConstructor(Class<?> actionDefClass,
            Class<?> immutableListType) throws ReflectiveOperationException {
        Constructor<?> found = findActionConstructorOrNull(actionDefClass, immutableListType);
        if (found == null) {
            throw new NoSuchMethodException("ActionDef primary constructor missing in "
                    + actionDefClass.getName());
        }
        found.setAccessible(true);
        return found;
    }

    private static Constructor<?> findActionConstructorOrNull(Class<?> actionDefClass,
            Class<?> immutableListType) throws NoSuchMethodException {
        Constructor<?> found = null;
        for (Constructor<?> candidate : actionDefClass.getDeclaredConstructors()) {
            if (candidate.isSynthetic()) {
                continue;
            }
            Class<?>[] p = candidate.getParameterTypes();
            if (p.length == ACTION_PARAM_COUNT
                    && hasRequiredActionNames(p[0])
                    && p[1] == immutableListType
                    && p[2] == boolean.class && p[3] == boolean.class
                    && p[4] == int.class
                    && p[5] == boolean.class && p[6] == boolean.class && p[7] == boolean.class
                    && p[8] == int.class && p[9] == int.class
                    && p[10] == String.class
                    && p[11] == immutableListType
                    && p[12] == int[].class
                    && p[13] == boolean.class) {
                if (found != null) {
                    throw new NoSuchMethodException("Ambiguous ActionDef primary constructor");
                }
                found = candidate;
            }
        }
        return found;
    }

    private Field[] resolveActionFields(Class<?> actionDefClass,
            Constructor<?> constructor, Object actionTypeProbe)
            throws ReflectiveOperationException {
        Object probeKeyDatas = toImmutableList(Collections.singletonList(new Object()));
        Object probeLabels = toImmutableList(Collections.singletonList(new Object()));
        int[] probeIcons = new int[] {0x4404};
        String probeString = new String("probe_o");
        int probeI = 0x1101;
        int probeM = 0x2202;
        int probeN = 0x3303;

        Object baseProbe = constructor.newInstance(
                actionTypeProbe, probeKeyDatas,
                false, false, probeI, false, false, false,
                probeM, probeN, probeString, probeLabels, probeIcons, false);

        Field[] mapped = new Field[ACTION_PARAM_COUNT];
        mapped[0] = uniqueInstanceField(actionDefClass, "actionType",
                f -> f.get(baseProbe) == actionTypeProbe);
        mapped[1] = uniqueInstanceField(actionDefClass, "keyDatas",
                f -> f.get(baseProbe) == probeKeyDatas);
        mapped[4] = uniqueInstanceField(actionDefClass, "popupLayoutId",
                f -> f.getType() == int.class && f.getInt(baseProbe) == probeI);
        mapped[8] = uniqueInstanceField(actionDefClass, "intParam8",
                f -> f.getType() == int.class && f.getInt(baseProbe) == probeM);
        mapped[9] = uniqueInstanceField(actionDefClass, "intParam9",
                f -> f.getType() == int.class && f.getInt(baseProbe) == probeN);
        mapped[10] = uniqueInstanceField(actionDefClass, "stringParam10",
                f -> f.get(baseProbe) == probeString);
        mapped[11] = uniqueInstanceField(actionDefClass, "popupLabels",
                f -> f.get(baseProbe) == probeLabels);
        mapped[12] = uniqueInstanceField(actionDefClass, "popupIcons",
                f -> f.get(baseProbe) == probeIcons);

        for (int boolIndex : ACTION_BOOLEAN_PARAM_INDICES) {
            Object[] args = {
                    actionTypeProbe, probeKeyDatas,
                    boolIndex == 2, boolIndex == 3, probeI,
                    boolIndex == 5, boolIndex == 6, boolIndex == 7,
                    probeM, probeN, probeString, probeLabels, probeIcons, boolIndex == 13
            };
            Object boolProbe = constructor.newInstance(args);
            mapped[boolIndex] = uniqueInstanceField(actionDefClass, "boolParam" + boolIndex,
                    f -> f.getType() == boolean.class && f.getBoolean(boolProbe));
        }
        requireAllDistinct(mapped, "ActionDef");
        return mapped;
    }

    private static Class<?> resolveEntryType(Class<?> actionDefClass)
            throws ReflectiveOperationException {
        Class<?> found = null;
        for (Method method : actionDefClass.getDeclaredMethods()) {
            if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 0) {
                continue;
            }
            Class<?> candidate = method.getReturnType();
            if (candidate.isPrimitive() || candidate.isArray() || candidate == String.class
                    || !hasKeyDataConstructor(candidate)) {
                continue;
            }
            if (found != null && found != candidate) {
                throw new NoSuchMethodException("Ambiguous ActionDef KeyData accessor");
            }
            found = candidate;
        }
        if (found == null) {
            throw new NoSuchMethodException("ActionDef KeyData accessor missing");
        }
        return found;
    }

    private static boolean hasKeyDataConstructor(Class<?> type) {
        int matches = 0;
        for (Constructor<?> candidate : type.getDeclaredConstructors()) {
            Class<?>[] p = candidate.getParameterTypes();
            if (p.length == 4 && p[0] == int.class && p[1].isEnum()
                    && p[2] == Object.class && p[3] == int.class) {
                matches++;
            }
        }
        return matches == 1;
    }

    private static boolean hasRequiredActionNames(Class<?> type) {
        if (!type.isEnum()) {
            return false;
        }
        Set<String> names = new HashSet<>();
        for (Object constant : type.getEnumConstants()) {
            names.add(((Enum<?>) constant).name());
        }
        return names.contains("PRESS") && names.contains("LONG_PRESS");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Object enumValue(Class<?> enumClass, String name) {
        return Enum.valueOf((Class<? extends Enum>) enumClass.asSubclass(Enum.class), name);
    }

    private static void requireAllDistinct(Field[] fields, String owner)
            throws NoSuchFieldException {
        Set<Field> seen = new HashSet<>();
        for (Field field : fields) {
            if (field == null || !seen.add(field)) {
                throw new NoSuchFieldException("Duplicate or missing mapped field in " + owner);
            }
        }
    }

    private interface FieldPredicate {
        boolean matches(Field field) throws ReflectiveOperationException;
    }

    private static Field uniqueInstanceField(Class<?> owner, String role, FieldPredicate predicate)
            throws ReflectiveOperationException {
        Field found = null;
        for (Field field : owner.getDeclaredFields()) {
            int mods = field.getModifiers();
            if (Modifier.isStatic(mods) || Modifier.isTransient(mods)) {
                continue;
            }
            field.setAccessible(true);
            if (!predicate.matches(field)) {
                continue;
            }
            if (found != null) {
                throw new NoSuchFieldException("Hide accents " + role + " is ambiguous in "
                        + owner.getName() + ": " + found.getName() + ", " + field.getName());
            }
            found = field;
        }
        if (found == null) {
            throw new NoSuchFieldException("Hide accents " + role + " missing in "
                    + owner.getName());
        }
        return found;
    }

    private static Field uniqueStaticField(Class<?> owner, String role, FieldPredicate predicate)
            throws ReflectiveOperationException {
        Field found = null;
        for (Field field : owner.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            field.setAccessible(true);
            if (!predicate.matches(field)) {
                continue;
            }
            if (found != null) {
                throw new NoSuchFieldException("Hide accents " + role + " is ambiguous in "
                        + owner.getName());
            }
            found = field;
        }
        if (found == null) {
            throw new NoSuchFieldException("Hide accents " + role + " missing in "
                    + owner.getName());
        }
        return found;
    }
}
