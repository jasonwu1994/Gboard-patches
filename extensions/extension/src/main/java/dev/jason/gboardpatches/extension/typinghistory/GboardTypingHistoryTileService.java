package dev.jason.gboardpatches.extension.typinghistory;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;
import android.widget.Toast;

/**
 * Quick Settings Tile for Typing History — follows
 * {@code dev.jason.gboardpatches.extension.webclipboard.WebClipboardTileService}.
 *
 * <p>Tap toggles the master switch (TypingHistoryPreferences). Turning it ON
 * when no PIN is set yet opens the PIN setup screen, so the tile can never
 * silently start saving without a PIN protecting the list. Turning it OFF
 * stops all saving immediately.
 *
 * <p>Personal use only, local only — the tile never sends anything anywhere.
 */
public final class GboardTypingHistoryTileService extends TileService {
    private static final String TAG = "GboardTypingHistory";
    private static final String TILE_LABEL = "Typing History";

    @Override
    public void onStartListening() {
        try {
            super.onStartListening();
            syncTileState();
        } catch (Throwable throwable) {
            Log.w(TAG, "Failed to start listening Typing History tile", throwable);
        }
    }

    @Override
    public void onTileAdded() {
        try {
            super.onTileAdded();
            syncTileState();
        } catch (Throwable throwable) {
            Log.w(TAG, "Failed to add Typing History tile", throwable);
        }
    }

    @Override
    public void onClick() {
        try {
            super.onClick();
            if (isLocked()) {
                unlockAndRun(this::toggleTile);
                return;
            }
            toggleTile();
        } catch (Throwable throwable) {
            Log.w(TAG, "Failed to handle Typing History tile click", throwable);
        }
    }

    private void toggleTile() {
        boolean enabled = !TypingHistoryPreferences.isMasterEnabled(this);
        TypingHistoryPreferences.setMasterEnabled(this, enabled);
        updateTile(enabled);
        if (enabled && !TypingHistoryPinManager.isPinSet(this)) {
            openHistoryActivity();
            Toast.makeText(this,
                    "PIN set koro — tarpor thekei lekha save hobe",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this,
                enabled ? "Typing History ON" : "Typing History OFF",
                Toast.LENGTH_SHORT).show();
    }

    private void openHistoryActivity() {
        Intent intent = new Intent(this, GboardTypingHistoryActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(
                    this, 0x5448, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        } else {
            startActivityAndCollapse(intent);
        }
    }

    private void syncTileState() {
        updateTile(TypingHistoryPreferences.isMasterEnabled(this));
    }

    private void updateTile(boolean enabled) {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        tile.setLabel(TILE_LABEL);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(enabled ? "ON — PIN diye lock" : "OFF");
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tile.setStateDescription(enabled
                    ? "Typing History on. Saved text is PIN-protected."
                    : "Typing History off. Nothing is being saved.");
        }
        tile.setState(enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }

    /** Component name, for Activity-side {@code TileService.requestAddTileService}. */
    static ComponentName componentName(android.content.Context context) {
        return new ComponentName(context, GboardTypingHistoryTileService.class);
    }
}
