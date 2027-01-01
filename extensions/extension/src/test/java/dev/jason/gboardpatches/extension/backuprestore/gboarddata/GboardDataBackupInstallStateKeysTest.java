package dev.jason.gboardpatches.extension.backuprestore.gboarddata;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class GboardDataBackupInstallStateKeysTest {
    private static final String CHIP_TIMESTAMP = "clipboard_last_clicked_chip_timestamp";

    @Test
    public void exportLeavesOutTheClipboardChipTimestamp() throws Exception {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("theme", "dark");
        values.put(CHIP_TIMESTAMP, 1797624543000L);
        Map<String, Map<String, ?>> stores = new LinkedHashMap<>();
        stores.put(GboardDataBackupArchive.Preferences.CREDENTIAL, values);

        byte[] json = GboardDataBackupArchive.Preferences.toJson(stores);

        assertEquals(1, GboardDataBackupArchive.Preferences.count(json));
        String text = new String(json, StandardCharsets.UTF_8);
        assertTrue(text.contains("\"theme\""));
        assertFalse(text.contains(CHIP_TIMESTAMP));
    }

    @Test
    public void restoreRemovesTheClipboardChipTimestampCarriedByAnOlderBackup()
            throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences preferences =
                context.getSharedPreferences("install_state_keys_test", Context.MODE_PRIVATE);
        preferences.edit().clear().putLong(CHIP_TIMESTAMP, 1797032724191L).commit();
        String json = "{\"stores\":[{\"storage\":\""
                + GboardDataBackupArchive.Preferences.CREDENTIAL + "\",\"entries\":["
                + "{\"key\":\"" + CHIP_TIMESTAMP + "\",\"type\":\"long\","
                + "\"value\":\"1797624543000\"},"
                + "{\"key\":\"theme\",\"type\":\"string\",\"value\":\"dark\"}]}]}";

        List<SharedPreferences.Editor> editors = GboardDataBackupArchive.Preferences.apply(
                json.getBytes(StandardCharsets.UTF_8), storage -> preferences.edit());
        for (SharedPreferences.Editor editor : editors) {
            assertTrue(editor.commit());
        }

        assertEquals("dark", preferences.getString("theme", null));
        assertFalse("the backup value must not come back", preferences.contains(CHIP_TIMESTAMP));
    }
}
