package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;

import org.junit.Test;

import dev.jason.gboardpatches.extension.toprowswipe.GboardTopRowSwipeStorage.EditResult;

public final class GboardTopRowSwipeStorageEditTest {
    private static final int LIMIT = GboardTopRowSwipeStorage.DEFAULT_LIMIT_BYTES;

    @Test
    public void editsValueInPlace() {
        LinkedHashMap<String, String> entries = entries("a", "1", "b", "2", "c", "3");

        assertEquals(EditResult.SAVED,
                GboardTopRowSwipeStorage.editEntry(entries, "b", "b", "two", LIMIT));

        assertEquals(List.of("a", "b", "c"), List.copyOf(entries.keySet()));
        assertEquals("two", entries.get("b"));
    }

    @Test
    public void renameKeepsPosition() {
        LinkedHashMap<String, String> entries = entries("a", "1", "b", "2", "c", "3");

        assertEquals(EditResult.SAVED,
                GboardTopRowSwipeStorage.editEntry(entries, "b", "renamed", "2", LIMIT));

        assertEquals(List.of("a", "renamed", "c"), List.copyOf(entries.keySet()));
    }

    @Test
    public void rejectsRenameOntoAnotherKey() {
        LinkedHashMap<String, String> entries = entries("a", "1", "b", "2");

        assertEquals(EditResult.DUPLICATE_KEY,
                GboardTopRowSwipeStorage.editEntry(entries, "b", "a", "x", LIMIT));

        assertEquals(entries("a", "1", "b", "2"), entries);
    }

    @Test
    public void rejectsEmptyOrOversizedKey() {
        LinkedHashMap<String, String> entries = entries("a", "1");

        assertEquals(EditResult.INVALID_KEY,
                GboardTopRowSwipeStorage.editEntry(entries, "a", "", "1", LIMIT));
        assertEquals(EditResult.INVALID_KEY,
                GboardTopRowSwipeStorage.editEntry(entries, "a", "k".repeat(129), "1", LIMIT));
        assertEquals(entries("a", "1"), entries);
    }

    @Test
    public void rejectsValueOverStorageLimit() {
        LinkedHashMap<String, String> entries = entries("a", "1");
        String oversized = "x".repeat(GboardTopRowSwipeStorage.MIN_LIMIT_BYTES);

        assertEquals(EditResult.OVER_LIMIT, GboardTopRowSwipeStorage.editEntry(
                entries, "a", "a", oversized, GboardTopRowSwipeStorage.MIN_LIMIT_BYTES));

        assertEquals("1", entries.get("a"));
    }

    @Test
    public void appendsWhenOriginalKeyWasRemovedMeanwhile() {
        LinkedHashMap<String, String> entries = entries("a", "1");

        assertEquals(EditResult.SAVED,
                GboardTopRowSwipeStorage.editEntry(entries, "gone", "b", "2", LIMIT));

        assertEquals(entries("a", "1", "b", "2"), entries);
    }

    private static LinkedHashMap<String, String> entries(String... keyValues) {
        LinkedHashMap<String, String> map = new LinkedHashMap<>();
        for (int index = 0; index < keyValues.length; index += 2) {
            map.put(keyValues[index], keyValues[index + 1]);
        }
        return map;
    }
}
