package dev.jason.gboardpatches.patches.gboard.features.featureflags

import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import dev.jason.gboardpatches.patches.gboard.shared.mutableClass

/**
 * The Inline Suggestions runtime reads the flag carrier by name to keep values placed by the
 * keyboard's own runtime override. Check that shape here so a drift fails the patch instead of
 * silently turning the feature off on the device.
 */
internal fun BytecodePatchContext.verifyInlineSuggestionsOverrideLayer() {
    val carrier = mutableClass(FLAG_CARRIER_TYPE)
    carrier.requireInstanceField(FLAG_NAME_FIELD, "Ljava/lang/String;", requireFinal = false)
    carrier.requireInstanceField(FLAG_SNAPSHOT_FIELD, FLAG_SNAPSHOT_TYPE, requireFinal = false)
    mutableClass(FLAG_SNAPSHOT_TYPE).apply {
        requireInstanceField(SNAPSHOT_VALUE_FIELD, "Ljava/lang/Object;", requireFinal = true)
        requireInstanceField(WINNING_LAYER_FIELD, "I", requireFinal = true)
    }

    val valueSource = mutableClass(VALUE_SOURCE_TYPE)
    check(AccessFlags.ENUM.isSet(valueSource.accessFlags)) {
        "$VALUE_SOURCE_TYPE is not the flag value source enum"
    }
    valueSource.requireInstanceField(VALUE_SOURCE_INDEX_FIELD, "I", requireFinal = true)
    val layerNames = valueSource.methods
        .filter { method -> method.name == "<clinit>" }
        .flatMap { method -> method.implementation?.instructions.orEmpty() }
        .mapNotNull { instruction ->
            ((instruction as? ReferenceInstruction)?.reference as? StringReference)?.string
        }
        .toSet()
    check(layerNames.containsAll(OVERRIDE_LAYER_NAMES)) {
        "$VALUE_SOURCE_TYPE does not declare the override layers $OVERRIDE_LAYER_NAMES"
    }
}

private fun MutableClass.requireInstanceField(name: String, type: String, requireFinal: Boolean) {
    val field = fields.singleOrNull { field -> field.name == name && field.type == type }
        ?: error("Missing $this->$name:$type")
    check(!AccessFlags.STATIC.isSet(field.accessFlags)) { "$this->$name is static" }
    check(!requireFinal || AccessFlags.FINAL.isSet(field.accessFlags)) {
        "$this->$name is not final"
    }
}

// Must match the names read by GboardFlagOverrideLayer in the extension.
private const val FLAG_CARRIER_TYPE = "Lomn;"
private const val FLAG_SNAPSHOT_TYPE = "Lomw;"
private const val VALUE_SOURCE_TYPE = "Lonp;"
private const val FLAG_NAME_FIELD = "a"
private const val FLAG_SNAPSHOT_FIELD = "f"
private const val SNAPSHOT_VALUE_FIELD = "a"
private const val WINNING_LAYER_FIELD = "b"
private const val VALUE_SOURCE_INDEX_FIELD = "h"
private val OVERRIDE_LAYER_NAMES = setOf("OVERRIDE", "HERMETRIC_OVERRIDE")
