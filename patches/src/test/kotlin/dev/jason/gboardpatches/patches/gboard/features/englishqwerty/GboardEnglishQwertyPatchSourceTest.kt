package dev.jason.gboardpatches.patches.gboard.features.englishqwerty

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GboardEnglishQwertyPatchSourceTest {
    @Test
    fun softKeyPatchUses1853ActionModelAndOnlyTheTargetEnglishKeyIds() {
        val source = readSoftKeySource()

        assertTrue(source.contains("SoftKeyDef;->d:I"))
        assertTrue(source.contains("SoftKeyDef;->g:Lwyx;"))
        assertTrue(source.contains("SoftKeyDef;->a(Lqdz;)Lcom/google/android/libraries/inputmethod/metadata/ActionDef;"))
        assertTrue(source.contains("ActionDef;->d:Lwyx;"))
        assertTrue(source.contains("Lqey;->e:Ljava/lang/Object;"))
        assertTrue(source.contains("Lqea;->a:Lqdz;"))
        assertTrue(source.contains("Lqea;->v([Ljava/lang/String;)V"))
        assertTrue(source.contains("Lqea;->n(ILqex;Ljava/lang/Object;)V"))
        assertTrue(source.contains("Lqea;->b()Lcom/google/android/libraries/inputmethod/metadata/ActionDef;"))
        assertTrue(source.contains("Lqgs;->m(Lcom/google/android/libraries/inputmethod/metadata/SoftKeyDef;)V"))
        assertTrue(source.contains("Lqgs;->v(Lcom/google/android/libraries/inputmethod/metadata/ActionDef;)V"))
        assertTrue(source.contains("Lqgs;->b()Lcom/google/android/libraries/inputmethod/metadata/SoftKeyDef;"))

        val admittedIds = Regex("""(?m)^\s*(0x[0-9a-f]+) -> :sswitch_0$""")
            .findAll(source)
            .map { match -> match.groupValues[1] }
            .toSet()
        assertEquals(TARGET_ENGLISH_QWERTY_KEY_IDS, admittedIds)
        assertFalse(admittedIds.contains("0x7f0b19aa"))
        assertFalse(admittedIds.contains("0x7f0b1899"))

        listOf("Loby;", "Lobn;", "Lnyw;", "Lnyx;", "Lnyz;", "Lnzs;")
            .forEach { legacyDescriptor -> assertFalse(source.contains(legacyDescriptor)) }
        assertFalse(source.contains("0x7f0b0607"))
    }

    @Test
    fun softKeyPatchPreservesDisabledAndExistingNativeSlideUpMetadata() {
        val source = readSoftKeySource()

        assertTrue(source.contains("ENGLISH_UPPERCASE_TOGGLE_RUNTIME_IS_ENABLED"))
        assertTrue(source.contains("ENGLISH_UPPERCASE_TOGGLE_RUNTIME_IS_PATCHED_METADATA"))
        assertTrue(source.contains("ENGLISH_UPPERCASE_TOGGLE_RUNTIME_GET_CACHED_PATCHED_METADATA"))
        assertTrue(source.contains("ENGLISH_UPPERCASE_TOGGLE_RUNTIME_CACHE_PATCHED_METADATA"))
        assertFalse(source.contains("->markPatchedMetadata(Ljava/lang/Object;)V"))
        assertTrue(source.contains("sget-object v0, Lqdz;->c:Lqdz;"))
        assertTrue(source.contains(
            "invoke-virtual {p1, v0}, Lcom/google/android/libraries/inputmethod/metadata/" +
                "SoftKeyDef;->a(Lqdz;)Lcom/google/android/libraries/inputmethod/metadata/ActionDef;"
        ))
        assertFalse(source.contains("jasondevStripSlideUpAction"))
        assertFalse(source.contains("Ljava/util/EnumMap;->remove"))
    }

    @Test
    fun softKeyCacheRunsAfterEnabledAndNativeGuardsAndBeforeCloning() {
        val source = readSoftKeySource()
        val patchBody = tripleQuotedValue(source, "PATCH_INCOMING_METADATA_BODY")
        val enabledIndex = patchBody.indexOf("ENGLISH_UPPERCASE_TOGGLE_RUNTIME_IS_ENABLED")
        val nativeLookupIndex = patchBody.indexOf(
            "invoke-virtual {p1, v0}, Lcom/google/android/libraries/inputmethod/metadata/" +
                "SoftKeyDef;->a(Lqdz;)Lcom/google/android/libraries/inputmethod/metadata/ActionDef;"
        )
        val cacheGetIndex = patchBody.indexOf("ENGLISH_UPPERCASE_TOGGLE_RUNTIME_GET_CACHED_PATCHED_METADATA")
        val builderIndex = patchBody.indexOf("new-instance v4, Lqgs;")
        val cachePutIndex = patchBody.indexOf("ENGLISH_UPPERCASE_TOGGLE_RUNTIME_CACHE_PATCHED_METADATA")

        assertTrue(enabledIndex >= 0)
        assertTrue(enabledIndex < nativeLookupIndex)
        assertTrue(nativeLookupIndex < cacheGetIndex)
        assertTrue(cacheGetIndex < builderIndex)
        assertTrue(builderIndex < cachePutIndex)
        assertTrue(patchBody.contains(
            "check-cast v0, Lcom/google/android/libraries/inputmethod/metadata/SoftKeyDef;"
        ))
        assertTrue(patchBody.contains(":catch_0\n    return-object p1"))
    }

    @Test
    fun softKeyPatchOnlyBuildsAsciiCaseToggleWithoutEnglishHintOrSlideDown() {
        val source = readSoftKeySource()

        assertTrue(source.contains("jasondevToggleAsciiCase"))
        assertTrue(source.contains("sget-object v6, Lqdz;->c:Lqdz;"))
        assertFalse(source.contains("jasondevResolveEnglishSlideDown"))
        assertFalse(source.contains("jasondevSyncSyntheticEnglishHint"))
        assertFalse(source.contains("jasondevSyncEnglishHintView"))
        assertFalse(source.contains("Lqdz;->d:Lqdz;"))
        assertFalse(source.contains("slidedown_data"))
    }

    @Test
    fun softKeyPatchFailsClosedAndReturnsOriginalMetadataOnRuntimeError() {
        val source = readSoftKeySource()

        assertTrue(source.contains(".catch Ljava/lang/Throwable;"))
        assertTrue(source.contains(":catch_0"))
        assertTrue(source.contains(":cond_return_original"))
        assertTrue(source.contains("return-object p1"))
    }

    @Test
    fun softKeyContributionDelegatesOrderingToTheFamilyComposer() {
        val source = readSoftKeySource()

        assertTrue(source.contains("GboardSoftKeyFamilyFeature.ENGLISH_QWERTY"))
        assertTrue(source.contains("gboardSoftKeyFamilyFeaturePatch"))
        assertFalse(source.contains("topRowDelegateCallIndex"))
        assertFalse(source.contains("mutableMethod.addInstructions"))
    }

    private fun readSoftKeySource(): String =
        readSource(
            "src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/englishqwerty/" +
                "GboardEnglishQwertySoftKeyPatch.kt"
        )

    private fun readSource(relativePath: String): String =
        String(Files.readAllBytes(Path.of(relativePath)), StandardCharsets.UTF_8).replace("\r\n", "\n")

    private fun tripleQuotedValue(source: String, name: String): String =
        Regex(
            "(?:private|internal) val $name = " + "\"\"\"" + "(.*?)" + "\"\"\"",
            setOf(RegexOption.DOT_MATCHES_ALL)
        ).find(source)?.groupValues?.get(1) ?: error("$name body not found")

    private companion object {
        val TARGET_ENGLISH_QWERTY_KEY_IDS = setOf(
            "0x7f0b1976", "0x7f0b185f", "0x7f0b19e6", "0x7f0b188d",
            "0x7f0b18ed", "0x7f0b17fb", "0x7f0b197a", "0x7f0b1860",
            "0x7f0b19ad", "0x7f0b186e", "0x7f0b19ee", "0x7f0b1891",
            "0x7f0b19ce", "0x7f0b1878", "0x7f0b191c", "0x7f0b1820",
            "0x7f0b1959", "0x7f0b1848", "0x7f0b196f", "0x7f0b185d",
            "0x7f0b18bc", "0x7f0b17df", "0x7f0b1985", "0x7f0b1865",
            "0x7f0b18df", "0x7f0b17f7", "0x7f0b1903", "0x7f0b180e",
            "0x7f0b1907", "0x7f0b1810", "0x7f0b1916", "0x7f0b181b",
            "0x7f0b192d", "0x7f0b1831", "0x7f0b1931", "0x7f0b1833",
            "0x7f0b1939", "0x7f0b1837", "0x7f0b19f5", "0x7f0b1895",
            "0x7f0b19eb", "0x7f0b1890", "0x7f0b18d1", "0x7f0b17f0",
            "0x7f0b19e3", "0x7f0b188b", "0x7f0b18cc", "0x7f0b17ee",
            "0x7f0b194d", "0x7f0b183f", "0x7f0b1946", "0x7f0b183b"
        )
    }
}
