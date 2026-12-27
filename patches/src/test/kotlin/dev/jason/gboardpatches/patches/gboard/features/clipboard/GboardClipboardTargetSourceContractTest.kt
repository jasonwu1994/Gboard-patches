package dev.jason.gboardpatches.patches.gboard.features.clipboard

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertThrows
import org.junit.Test

class GboardClipboardTargetSourceContractTest {
    @Test
    fun `production is target-only exact 1853 with pure runtime reads`() {
        validate(loadSources())
    }

    @Test
    fun `old token wrong member signature and missing target mutations fail`() {
        val stock = loadSources()
        listOf(
            stock.mutate("Lfrc;", "Leuk;"),
            stock.mutate("Lfsl;", "Levu;"),
            stock.mutate("Lfsc;", "Levn;"),
            stock.mutate("Lku;", "Lko;"),
            stock.mutate("installClipboardGridAdapter(this)", ""),
            stock.mutate("0x7f140914", "0x7f140944"),
            stock.mutate("\"fqz\"", "\"euk\""),
            stock.mutate("\"frb\"", "\"eum\""),
            stock.mutate("ABSTRACT_KEYBOARD_CONTEXT_FIELD = \"y\"", "ABSTRACT_KEYBOARD_CONTEXT_FIELD = \"z\""),
            stock.mutate("GboardClipboardCountPolicy.trimRecent(", "ignoreTrim("),
            stock.mutate("!check.isRecent(clip)", "false"),
            stock.mutate("items.indexOf(pinnedHeader) != recent + 1", "false"),
            stock.mutate("name = \"call\"", "name = \"run\""),
            stock.mutate("name = \"h\"", "name = \"call\""),
            stock.mutate("runCustomPrune(handles, receiver, context, settings);", "runCustomPrune(handles, null, context, settings);"),
            stock.mutate("CLIPBOARD_LOADER_CALLABLE_CLASS = \"Lfrc;\"", ""),
        ).forEachIndexed { index, mutation ->
            assertThrows("mutation $index", IllegalStateException::class.java) {
                validate(mutation)
            }
        }
    }

    private fun validate(sources: Sources) {
        requireAll(sources.patchOptions, "Lfrc;", "Lfsl;", "Lfsc;", "Lku;")
        requireAll(sources.loaderPatch,
            "CLIPBOARD_LOADER_CALLABLE_CLASS", "name = \"call\"", "emptyList()")
        requireAll(sources.prunePatch,
            "CLIPBOARD_PRUNE_CALLABLE_CLASS", "name = \"h\"", "returnType = \"V\"",
            "emptyList()")
        requireAll(sources.adapterPatch,
            "CLIPBOARD_ADAPTER_CLASS", "\"F\"", "\"p\"",
            "listOf(RECYCLER_VIEW_HOLDER_CLASS, \"I\")",
            "ITEM_BIND_ENTRY", "ITEM_BIND_BEFORE_METHOD_DESCRIPTOR",
            "ITEM_BIND_EXPANDED_REGISTER_COUNT",
            "expandClipboardItemBindRegisters()", "validateExpandedClipboardItemBind()")
        requireAll(sources.columnPatch, "installClipboardGridAdapter(this)")
        requireAll(sources.runtimeSupport,
            "CLIPBOARD_LOADER_CALLABLE_CLASS = \"frc\"",
            "CLIPBOARD_ADAPTER_CLASS = \"fsc\"",
            "CLIPBOARD_VIEW_HOLDER_CLASS = \"fsa\"",
            "LAST_VISIBLE_TIMESTAMP_PREF_RES_ID = 0x7f140914",
            "ABSTRACT_KEYBOARD_CONTEXT_FIELD = \"y\"",
            "resolveClass(classLoader, \"frd\")",
            "resolveClass(classLoader, \"fsl\")",
            "resolveClass(classLoader, \"fqz\")",
            "resolveClass(classLoader, \"frb\")",
            "resolveClass(classLoader, \"fsg\")",
            "resolveClass(classLoader, \"qzm\")",
            "resolveClass(classLoader, \"cgm\")",
            "declaredField(dataHandlerClass, \"e\")",
            "declaredField(dataHandlerClass, \"f\")",
            "declaredField(adapterClass, \"e\")",
            "declaredField(adapterClass, \"n\")",
            "declaredField(adapterClass, \"o\")",
            "clipModelTextField = declaredField(clipModelClass, \"a\")",
            "clipIsSensitiveMethod = declaredMethod(clipClass, \"m\")",
            "readClipboardShowSensitiveContent(preferences)",
            "declaredMethod(dataHandlerClass, \"B\"",
            "declaredMethod(preferencesClass, \"I\"",
            "declaredMethod(preferenceBaseClass, \"s\"",
            "timestampToEpochMillis(handles.clipTimestampField.get(clip))")
        requireAll(sources.pruneAdapter,
            "runCustomPrune(handles, receiver, context, settings);",
            "Context context = support.pruneContext(handles, receiver);")
        requireAll(sources.uiAdapter,
            "cardPreviewFeature.beforeItemBind(receiver, position)",
            "cardPreviewFeature.afterItemBind()",
            "sensitiveContentFeature.apply(",
            "GboardClipboardCountPolicy.trimRecent(",
            "handles.recentHeader, handles.pinnedHeader, handles.specialHeader",
            "clearCountdownBinding(textView, Long.valueOf(clipId))")
        requireAll(sources.countPolicy,
            "items.indexOf(pinnedHeader) != recent + 1",
            "!check.isRecent(clip)",
            "recentLimit(recent, maxCount)")

        val forbidden = listOf(
            "Leuk;", "Levu;", "Levn;", "Lko;", "0x7f140944",
            "\"eln\"", "\"emr\"", "\"emk\"", "\"elo\"", "\"emy\"",
            "\"elk\"", "\"elm\"", "\"emo\"", "\"oql\"", "\"bze\"",
            "name = \"k\"", "receiver.getClass(), \"y\"",
            "pruneCallableOwnerField",
            "expectedRecent > currentRecent", "expectedPinned > currentPinned",
            "expectedSize > currentSize",
        )
        val targetSources = listOf(sources.patchOptions, sources.loaderPatch,
            sources.prunePatch, sources.adapterPatch, sources.columnPatch,
            sources.runtimeSupport, sources.pruneAdapter, sources.uiAdapter, sources.countPolicy)
        forbidden.forEach { token -> check(targetSources.none { token in it }) { token } }

        listOf(
            "readClipboardTtlCustomMinutes",
            "readClipboardMaxCountCustomValue",
            "readClipboardContentMaxLinesCustomValue",
        ).forEach { methodName ->
            val body = methodBody(sources.settings, methodName)
            listOf("ensureDefaults", ".edit(", ".apply(", ".commit(").forEach { token ->
                check(token !in body) { "$methodName writes through $token" }
            }
        }
        check("GboardClipboardSettings.ensureDefaults" !in sources.runtimeSupport)
    }

    private fun requireAll(source: String, vararg tokens: String) {
        tokens.forEach { token -> check(token in source) { "Missing $token" } }
    }

    private fun methodBody(source: String, methodName: String): String {
        val start = source.indexOf(" $methodName(")
        check(start >= 0) { methodName }
        val next = Regex("\\n    (?:public|private|protected) static ")
            .find(source, start + methodName.length)?.range?.first ?: -1
        return source.substring(start, if (next >= 0) next else source.length)
    }

    private fun loadSources(): Sources = Sources(
        read("patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/clipboard/GboardClipboardPatchOptions.kt"),
        read("patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/clipboard/GboardClipboardLoaderPatch.kt"),
        read("patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/clipboard/GboardClipboardPrunePatch.kt"),
        read("patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/clipboard/GboardClipboardAdapterPatch.kt"),
        read("patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/clipboard/GboardClipboardColumnCountPatch.kt"),
        read("extensions/extension/src/main/java/dev/jason/gboardpatches/extension/clipboard/runtime/GboardClipboardRuntimeSupport.java"),
        read("extensions/extension/src/main/java/dev/jason/gboardpatches/extension/clipboard/runtime/hooks/GboardClipboardPruneHookAdapter.java"),
        read("extensions/extension/src/main/java/dev/jason/gboardpatches/extension/clipboard/runtime/hooks/GboardClipboardUiHookAdapter.java"),
        read("extensions/extension/src/main/java/dev/jason/gboardpatches/extension/clipboard/settings/GboardClipboardSettings.java"),
        read("extensions/extension/src/main/java/dev/jason/gboardpatches/extension/clipboard/GboardClipboardCountPolicy.java"),
    )

    private fun read(relative: String): String = Files.readString(repoRoot().resolve(relative))

    private fun repoRoot(): Path = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
        .first { Files.exists(it.resolve("patches/src/main/kotlin")) }

    private data class Sources(
        val patchOptions: String,
        val loaderPatch: String,
        val prunePatch: String,
        val adapterPatch: String,
        val columnPatch: String,
        val runtimeSupport: String,
        val pruneAdapter: String,
        val uiAdapter: String,
        val settings: String,
        val countPolicy: String,
    ) {
        fun mutate(old: String, replacement: String): Sources {
            val values = listOf(patchOptions, loaderPatch, prunePatch, adapterPatch,
                columnPatch, runtimeSupport, pruneAdapter, uiAdapter, settings, countPolicy)
            val index = values.indexOfFirst { old in it }
            check(index >= 0) { old }
            val changed = values.toMutableList()
            changed[index] = changed[index].replaceFirst(old, replacement)
            return Sources(changed[0], changed[1], changed[2], changed[3], changed[4],
                changed[5], changed[6], changed[7], changed[8], changed[9])
        }
    }
}
