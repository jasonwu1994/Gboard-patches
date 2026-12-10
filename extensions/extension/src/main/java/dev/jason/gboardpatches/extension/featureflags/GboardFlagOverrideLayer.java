package dev.jason.gboardpatches.extension.featureflags;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Reads the flag carrier that the flag getter returns from: its name, and whether its current value
 * was placed by the keyboard's own runtime override. The carrier keeps a snapshot of the winning
 * value layer; that override writes the {@code OVERRIDE} and {@code HERMETRIC_OVERRIDE} layers.
 *
 * <p>The field and class names match the flag getter shape that the patch verifies at build time.
 * A carrier of any other shape has no reader, so callers keep the stock value.
 */
final class GboardFlagOverrideLayer {
    static final String NAME_FIELD = "a";
    static final String SNAPSHOT_FIELD = "f";
    static final String SNAPSHOT_VALUE_FIELD = "a";
    static final String WINNING_LAYER_FIELD = "b";
    static final String VALUE_SOURCE_CLASS = "onp";
    static final String VALUE_SOURCE_INDEX_FIELD = "h";
    static final String OVERRIDE_LAYER = "OVERRIDE";
    static final String HERMETIC_OVERRIDE_LAYER = "HERMETRIC_OVERRIDE";

    private static volatile GboardFlagOverrideLayer cached;
    /** The last carrier class that could not be resolved, so it is not retried on every read. */
    private static volatile Class<?> unresolvedOwner;

    private final Class<?> owner;
    private final Field name;
    private final Field snapshot;
    private final Field snapshotValue;
    private final Field winningLayer;
    private final int[] overrideLayers;

    private GboardFlagOverrideLayer(Class<?> owner, Field name, Field snapshot,
            Field snapshotValue, Field winningLayer, int[] overrideLayers) {
        this.owner = owner;
        this.name = name;
        this.snapshot = snapshot;
        this.snapshotValue = snapshotValue;
        this.winningLayer = winningLayer;
        this.overrideLayers = overrideLayers;
    }

    /**
     * The reader for the receiver's carrier class, resolved once and reused; {@code null} when that
     * class does not have the verified shape.
     */
    static GboardFlagOverrideLayer forReceiver(Object receiver) {
        Class<?> owner = receiver.getClass();
        GboardFlagOverrideLayer current = cached;
        if (current != null && current.owner == owner) {
            return current;
        }
        if (owner == unresolvedOwner) {
            return null;
        }
        try {
            current = resolve(owner,
                    Class.forName(VALUE_SOURCE_CLASS, false, owner.getClassLoader()));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            unresolvedOwner = owner;
            return null;
        }
        cached = current;
        return current;
    }

    static GboardFlagOverrideLayer resolve(Class<?> owner, Class<?> valueSource)
            throws ReflectiveOperationException {
        if (!valueSource.isEnum()) {
            throw new NoSuchFieldException("flag value source is not an enum");
        }
        Field name = instanceField(owner, NAME_FIELD);
        if (name.getType() != String.class) {
            throw new NoSuchFieldException("flag name field mismatch");
        }
        Field snapshot = instanceField(owner, SNAPSHOT_FIELD);
        Field snapshotValue = instanceField(snapshot.getType(), SNAPSHOT_VALUE_FIELD);
        Field winningLayer = instanceField(snapshot.getType(), WINNING_LAYER_FIELD);
        Field index = instanceField(valueSource, VALUE_SOURCE_INDEX_FIELD);
        if (snapshotValue.getType() != Object.class || winningLayer.getType() != int.class
                || index.getType() != int.class
                || !Modifier.isFinal(snapshotValue.getModifiers())
                || !Modifier.isFinal(winningLayer.getModifiers())
                || !Modifier.isFinal(index.getModifiers())) {
            throw new NoSuchFieldException("flag snapshot layer mismatch");
        }
        name.setAccessible(true);
        snapshot.setAccessible(true);
        snapshotValue.setAccessible(true);
        winningLayer.setAccessible(true);
        index.setAccessible(true);

        Integer override = null;
        Integer hermetic = null;
        for (Object constant : valueSource.getEnumConstants()) {
            String layerName = ((Enum<?>) constant).name();
            if (OVERRIDE_LAYER.equals(layerName)) {
                override = index.getInt(constant);
            } else if (HERMETIC_OVERRIDE_LAYER.equals(layerName)) {
                hermetic = index.getInt(constant);
            }
        }
        if (override == null || hermetic == null) {
            throw new NoSuchFieldException("flag override layers missing");
        }
        return new GboardFlagOverrideLayer(owner, name, snapshot, snapshotValue, winningLayer,
                new int[] { override.intValue(), hermetic.intValue() });
    }

    String flagName(Object receiver) throws IllegalAccessException {
        return (String) name.get(receiver);
    }

    /**
     * Whether the keyboard's runtime override placed {@code value}, as the flag getter returned it.
     * The getter returns the snapshot's value, so the winning layer only describes this read while
     * that snapshot still holds it. A snapshot replaced or cleared after the read also answers
     * {@code true}, so that read keeps its stock value.
     */
    boolean isRuntimeOverride(Object receiver, Object value) throws IllegalAccessException {
        Object current = snapshot.get(receiver);
        if (current == null || snapshotValue.get(current) != value) {
            return true;
        }
        int winner = winningLayer.getInt(current);
        for (int overrideLayer : overrideLayers) {
            if (winner == overrideLayer) {
                return true;
            }
        }
        return false;
    }

    private static Field instanceField(Class<?> owner, String fieldName)
            throws NoSuchFieldException {
        Field field = owner.getDeclaredField(fieldName);
        if (Modifier.isStatic(field.getModifiers())) {
            throw new NoSuchFieldException(owner.getName() + "." + fieldName + " is static");
        }
        return field;
    }
}
