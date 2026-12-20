package dev.jason.gboardpatches.extension.toolbardirection;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserManager;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class GboardToolbarDirectionRuntimeTest {
    private Context context;
    private SharedPreferences preferences;

    @Before public void prepare() {
        context = RuntimeEnvironment.getApplication();
        Shadows.shadowOf(context.getSystemService(UserManager.class)).setUserUnlocked(true);
        preferences = context.getSharedPreferences(GboardPatchesSettings.PREF_FILE, 0);
        preferences.edit().clear().commit();
    }

    @Test public void defaultsKeepTheToolbarLeftToRight() {
        GboardToolbarDirectionSettings.Snapshot snapshot =
                GboardToolbarDirectionSettings.readSnapshot(preferences);
        assertTrue(snapshot.enabled);
        assertEquals(View.LAYOUT_DIRECTION_LTR, snapshot.layoutDirection());
        assertFalse(GboardToolbarDirectionSettings.Snapshot.STOCK.enabled);
    }

    @Test public void settingsRoundTripAndRejectUnknownDirections() {
        assertTrue(GboardToolbarDirectionSettings.writeDirection(context, "rtl"));
        assertTrue(GboardToolbarDirectionSettings.writeEnabled(context, false));
        GboardToolbarDirectionSettings.Snapshot snapshot = GboardToolbarDirectionSettings.read(context);
        assertNotNull(snapshot);
        assertFalse(snapshot.enabled);
        assertEquals(View.LAYOUT_DIRECTION_RTL, snapshot.layoutDirection());
        preferences.edit().putString(GboardToolbarDirectionSettings.PREF_KEY_DIRECTION, "up").commit();
        assertEquals(GboardToolbarDirectionSettings.DIRECTION_LTR,
                GboardToolbarDirectionSettings.readDirection(preferences));
    }

    @Test public void enforceForcesOnlyViewsThatResolvedTheOtherWay() {
        LinearLayout header = new LinearLayout(context);
        FrameLayout toolbar = new FrameLayout(context);
        View button = new View(context);
        toolbar.addView(button);
        header.addView(toolbar);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        toolbar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        assertTrue(GboardToolbarDirectionRuntime.enforce(header, View.LAYOUT_DIRECTION_LTR));
        assertEquals(View.LAYOUT_DIRECTION_LTR, header.getLayoutDirection());
        assertEquals(View.LAYOUT_DIRECTION_LTR, toolbar.getLayoutDirection());
        assertFalse(GboardToolbarDirectionRuntime.enforce(header, View.LAYOUT_DIRECTION_LTR));
    }

    @Test public void startIgnoresNonServiceReceivers() {
        GboardToolbarDirectionRuntime.start(null);
        GboardToolbarDirectionRuntime.start(new Object());
    }

    @Test public void rowsAboveTheHeaderFollowButKeysBelowDoNot() {
        LinearLayout holder = new LinearLayout(context);
        holder.setOrientation(LinearLayout.VERTICAL);
        FrameLayout emojiRow = new FrameLayout(context);
        FrameLayout header = new FrameLayout(context);
        FrameLayout keys = new FrameLayout(context);
        holder.addView(emojiRow);
        holder.addView(header);
        holder.addView(keys);
        holder.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        emojiRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        keys.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        emojiRow.layout(0, 0, 100, 40);
        header.layout(0, 40, 100, 90);
        keys.layout(0, 90, 100, 300);

        assertTrue(GboardToolbarDirectionRuntime.enforceHeaderArea(header, View.LAYOUT_DIRECTION_LTR));
        assertEquals(View.LAYOUT_DIRECTION_LTR, emojiRow.getLayoutDirection());
        assertEquals(View.LAYOUT_DIRECTION_LTR, header.getLayoutDirection());
        assertEquals(View.LAYOUT_DIRECTION_RTL, keys.getLayoutDirection());
    }
}
