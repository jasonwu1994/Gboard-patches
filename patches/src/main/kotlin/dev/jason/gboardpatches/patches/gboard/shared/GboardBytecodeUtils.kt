package dev.jason.gboardpatches.patches.gboard.shared

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableField
import app.morphe.patcher.util.proxy.mutableTypes.MutableField.Companion.toMutable
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableField
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter

internal fun BytecodePatchContext.mutableClass(type: String) = mutableClassDefBy(type)

internal fun BytecodePatchContext.mutableClassOrNull(type: String): MutableClass? =
    runCatching { mutableClassDefByOrNull(type) }.getOrNull()

internal fun BytecodePatchContext.addFieldIfMissing(
    classType: String,
    fieldName: String,
    fieldType: String,
    accessFlags: Int
) {
    mutableClass(classType).addFieldIfMissing(
        fieldName = fieldName,
        fieldType = fieldType,
        accessFlags = accessFlags,
    )
}

internal fun MutableClass.addFieldIfMissing(
    fieldName: String,
    fieldType: String,
    accessFlags: Int,
) {
    if (fields.any { it.name == fieldName && it.type == fieldType }) return

    fields.add(
        ImmutableField(
            type,
            fieldName,
            fieldType,
            accessFlags,
            null,
            null,
            null
        ).toMutable()
    )
}

internal fun BytecodePatchContext.findMutableMethodOrThrow(
    classType: String,
    name: String,
    returnType: String,
    parameterTypes: List<String>
): MutableMethod {
    val mutableClass = mutableClass(classType)
    return mutableClass.methods.firstOrNull {
        it.name == name && it.returnType == returnType && it.parameterTypes == parameterTypes
    } ?: error("Could not find $classType->$name(${parameterTypes.joinToString("")})$returnType")
}

internal fun BytecodePatchContext.findMutableMethodOrNull(
    classType: String,
    name: String,
    returnType: String,
    parameterTypes: List<String>,
): MutableMethod? = runCatching {
    val mutableClass = mutableClassDefByOrNull(classType) ?: return null
    mutableClass.methods.firstOrNull {
        it.name == name && it.returnType == returnType && it.parameterTypes == parameterTypes
    }
}.getOrNull()

internal fun BytecodePatchContext.findMutableMethodOrThrow(
    binding: GboardMethodTarget,
): MutableMethod = binding.resolve(this)

internal fun BytecodePatchContext.findMutableMethodOrNull(
    binding: GboardMethodTarget,
): MutableMethod? = binding.resolveOrNull(this)

internal fun BytecodePatchContext.mutableFieldOrThrow(
    binding: GboardFieldTarget,
): MutableField = binding.resolve(this)

internal fun BytecodePatchContext.mutableFieldOrNull(
    binding: GboardFieldTarget,
): MutableField? = binding.resolveOrNull(this)

internal fun BytecodePatchContext.addHelperMethodIfMissing(
    classType: String,
    name: String,
    parameterTypes: List<String>,
    returnType: String,
    accessFlags: Int,
    registerCount: Int,
    body: String
) {
    mutableClass(classType).addHelperMethodIfMissing(
        name = name,
        parameterTypes = parameterTypes,
        returnType = returnType,
        accessFlags = accessFlags,
        registerCount = registerCount,
        body = body,
    )
}

internal fun MutableClass.addHelperMethodIfMissing(
    name: String,
    parameterTypes: List<String>,
    returnType: String,
    accessFlags: Int,
    registerCount: Int,
    body: String,
) {
    if (methods.any {
            it.name == name && it.returnType == returnType && it.parameterTypes == parameterTypes
        }) {
        return
    }

    methods.add(
        ImmutableMethod(
            type,
            name,
            parameterTypes.map { ImmutableMethodParameter(it, null, null) },
            returnType,
            accessFlags,
            null,
            null,
            MutableMethodImplementation(registerCount)
        ).toMutable().apply {
            addInstructions(0, body.trimIndent())
            retainHelperExceptionMetadata(body.trimIndent())
        }
    )
}

internal fun MutableMethod.retainHelperExceptionMetadata(body: String) {
    val lines = body.lineSequence().map { it.substringBefore('#').trim() }.toList()
    val catchLines = lines.filter { it.startsWith(".catch") }
    if (catchLines.isEmpty()) return
    val pattern = Regex(
        """^\.catch(?:(all)|\s+(L[^;]+;))\s+\{(:[^\s}]+)\s+\.\.\s+(:[^\s}]+)\}\s+(:[^\s]+)$""",
    )
    val catches = catchLines.map { line ->
        checkNotNull(pattern.matchEntire(line)) { "Unsupported helper catch directive: $line" }
    }
    val labels = mutableMapOf<String, Int>()
    var instructionCount = 0
    lines.forEach { line ->
        when {
            line.isEmpty() -> Unit
            line.startsWith(':') -> {
                check(labels.put(line, instructionCount) == null) { "Duplicate helper label: $line" }
            }
            line.startsWith('.') -> check(
                !line.startsWith(".packed-switch") && !line.startsWith(".sparse-switch") &&
                    !line.startsWith(".array-data"),
            ) { "Catch-bearing helper payloads require full-method assembly" }
            else -> instructionCount++
        }
    }
    val code = checkNotNull(implementation)
    check(instructionCount == code.instructions.size) {
        "Helper catch label/instruction layout drift: $definingClass->$name"
    }
    // Newer patchers retain catch directives in addInstructions. Older ones need all of them added here.
    val unmatchedBlocks = code.tryBlocks.takeIf { it.isNotEmpty() }?.toMutableList()
    check(unmatchedBlocks == null || unmatchedBlocks.size == catches.size) {
        "Helper catch count mismatch: $definingClass->$name"
    }
    catches.forEach { match ->
        fun index(group: Int): Int = checkNotNull(labels[match.groupValues[group]]) {
            "Undefined helper catch label: ${match.groupValues[group]}"
        }
        val start = index(3)
        val end = index(4)
        val handler = index(5)
        check(start < end && end <= instructionCount && handler < instructionCount) {
            "Invalid helper exception range: $definingClass->$name"
        }
        val exceptionType = match.groupValues[2].takeIf(String::isNotEmpty)
        if (unmatchedBlocks == null) {
            code.addCatch(exceptionType, code.newLabelForIndex(start), code.newLabelForIndex(end),
                code.newLabelForIndex(handler))
        } else {
            // The assembler may emit typed catches before disjoint catchalls. Only overlapping
            // ranges compete for the same instruction, so preserve their handler priority.
            val next = unmatchedBlocks.indexOfFirst {
                it.start.location.index < end && start < it.end.location.index
            }
            check(next >= 0) { "Missing helper catch: $definingClass->$name ${match.value}" }
            val block = unmatchedBlocks.removeAt(next)
            check(block.start.location.index == start && block.end.location.index == end &&
                block.exceptionHandler.exceptionType == exceptionType &&
                block.exceptionHandler.handler.location.index == handler) {
                "Helper catch mismatch: $definingClass->$name ${match.value}"
            }
        }
    }
}

internal fun MutableMethod.indexOfFirstMethodCall(
    definingClass: String,
    name: String,
    returnType: String? = null,
    parameterTypes: List<String>? = null
): Int {
    return methodCallIndices(definingClass, name, returnType, parameterTypes).firstOrNull() ?: -1
}

internal fun MutableMethod.methodCallIndices(
    definingClass: String,
    name: String,
    returnType: String? = null,
    parameterTypes: List<String>? = null
): List<Int> {
    val instructions = implementation?.instructions ?: return emptyList()
    return instructions.mapIndexedNotNull { index, instruction ->
        val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
            ?: return@mapIndexedNotNull null
        if (
            reference.definingClass == definingClass &&
            reference.name == name &&
            (returnType == null || reference.returnType == returnType) &&
            (parameterTypes == null || reference.parameterTypes.toList() == parameterTypes)
        ) {
            index
        } else {
            null
        }
    }
}

internal fun MutableMethod.indexOfFirstMoveResultAfter(instructionIndex: Int): Int {
    val instructions = implementation?.instructions ?: return -1
    for (index in (instructionIndex + 1) until instructions.size) {
        if (instructions[index].isOpcode("MOVE_RESULT") ||
            instructions[index].isOpcode("MOVE_RESULT_OBJECT") ||
            instructions[index].isOpcode("MOVE_RESULT_WIDE")) {
            return index
        }
    }
    return -1
}

internal fun MutableMethod.indexOfFirstConst4LiteralFollowedByIfEqz(literal: Int): Int {
    val instructions = implementation?.instructions ?: return -1
    for (index in 0 until instructions.lastIndex) {
        val instruction = instructions[index]
        if (instruction.isOpcode("CONST_4") &&
            instruction.isLiteralWrite(
                register = (instruction as? OneRegisterInstruction)?.registerA ?: continue,
                literal = literal.toLong(),
            ) &&
            instructions[index + 1].isOpcode("IF_EQZ")
        ) {
            return index
        }
    }
    return -1
}

internal fun MutableMethod.indexOfFirstInstructionWritingRegister(register: Int): Int {
    val instructions = implementation?.instructions ?: return -1
    return instructions.indexOfFirst { instruction ->
        (instruction as? OneRegisterInstruction)?.registerA == register
    }
}

internal fun MutableMethod.instructionIndices(opcodeName: String): List<Int> {
    val instructions = implementation?.instructions ?: return emptyList()
    return instructions.mapIndexedNotNull { index, instruction ->
        if (instruction.isOpcode(opcodeName)) {
            index
        } else {
            null
        }
    }
}

internal fun MutableMethod.returnInstructionIndices(): List<Int> {
    val instructions = implementation?.instructions ?: return emptyList()
    return instructions.indices.filter { index ->
        instructions[index].isOpcode("RETURN") ||
            instructions[index].isOpcode("RETURN_OBJECT") ||
            instructions[index].isOpcode("RETURN_VOID") ||
            instructions[index].isOpcode("RETURN_WIDE")
    }
}

internal fun MutableMethod.indexOfFirstFieldAccess(
    definingClass: String,
    name: String,
    type: String,
    opcodeName: String? = null
): Int {
    val instructions = implementation?.instructions ?: return -1
    return instructions.indexOfFirst { instruction ->
        val reference = (instruction as? ReferenceInstruction)?.reference as? FieldReference ?: return@indexOfFirst false
        reference.definingClass == definingClass &&
            reference.name == name &&
            reference.type == type &&
            (opcodeName == null || instruction.isOpcode(opcodeName))
    }
}

/**
 * Inserts [smali] so that it runs on every path that reaches the return at [returnIndex],
 * including branches that jump to it. The return's code location (and the branch labels bound
 * to it) is kept as a `nop`; the inserted code and an identical return follow it.
 */
internal fun MutableMethod.addInstructionsBeforeReturnOnAllPaths(returnIndex: Int, smali: String) {
    val instructions = implementation?.instructions ?: error("No instructions in $definingClass->$name")
    val returnInstruction = instructions[returnIndex]
    val returnSmali = when {
        returnInstruction.isOpcode("RETURN_VOID") -> "return-void"
        returnInstruction.isOpcode("RETURN") ->
            "return v${(returnInstruction as OneRegisterInstruction).registerA}"
        returnInstruction.isOpcode("RETURN_OBJECT") ->
            "return-object v${(returnInstruction as OneRegisterInstruction).registerA}"
        returnInstruction.isOpcode("RETURN_WIDE") ->
            "return-wide v${(returnInstruction as OneRegisterInstruction).registerA}"
        else -> error("Instruction $returnIndex in $definingClass->$name is not a return")
    }
    replaceInstruction(returnIndex, "nop")
    addInstructions(returnIndex + 1, smali + "\n" + returnSmali)
}
