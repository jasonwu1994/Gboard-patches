package dev.jason.gboardpatches.extension.showallemoji;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** Card that counts the emoji the system font cannot draw and shows what they look like. */
public final class GboardMissingEmojiView {
    private static final String TAG = "GboardPatches";
    private static final int COLUMNS = 2;
    private static final int BATCH_SIZE = 40;
    private static final int IMAGE_THREADS = 4;

    private static final ExecutorService EXECUTOR =
            Executors.newFixedThreadPool(IMAGE_THREADS, task -> {
                Thread thread = new Thread(task, "missing-emoji");
                thread.setDaemon(true);
                return thread;
            });

    private final Context context;
    private final GboardInteractiveCardsUi.Palette palette;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final LinearLayout card;

    private GboardMissingEmojiView(Context context) {
        this.context = context;
        palette = GboardInteractiveCardsUi.Palette.from(context);
        card = GboardInteractiveCardsUi.buildCard(context, palette);
    }

    /** {@code catalog} runs on a background thread; null or empty means the lists are unreadable. */
    public static View create(Context context, Supplier<GboardBundledEmojiCatalog> catalog) {
        GboardMissingEmojiView view = new GboardMissingEmojiView(context);
        view.showMessage(R.string.gboard_patches_show_all_emoji_checking);
        view.inBackground(() -> {
            GboardBundledEmojiCatalog.Missing missing = null;
            try {
                GboardBundledEmojiCatalog loaded = catalog.get();
                missing = loaded == null || loaded.isEmpty() ? null : loaded.findMissing();
            } catch (Throwable unavailable) {
                // Reported below as an unreadable list.
            }
            GboardBundledEmojiCatalog.Missing result = missing;
            view.onMainThread(() -> view.show(result));
        });
        return view.card;
    }

    void show(GboardBundledEmojiCatalog.Missing missing) {
        if (missing == null) {
            showMessage(R.string.gboard_patches_show_all_emoji_unavailable);
            return;
        }
        if (missing.countWithVariants == 0) {
            showMessage(R.string.gboard_patches_show_all_emoji_none_missing);
            return;
        }
        card.removeAllViews();
        TextView count = new TextView(context);
        count.setText(GboardSettingsText.format(context,
                R.string.gboard_patches_show_all_emoji_missing_count,
                missing.emoji.size(), missing.checkedCount));
        count.setTextColor(palette.primaryText);
        count.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        card.addView(count);
        if (missing.countWithVariants > missing.emoji.size()) {
            card.addView(caption(GboardSettingsText.format(context,
                    R.string.gboard_patches_show_all_emoji_missing_variants,
                    missing.countWithVariants)));
        }
        if (missing.emoji.isEmpty()) {
            return;
        }
        card.addView(caption(GboardSettingsText.get(context,
                R.string.gboard_patches_show_all_emoji_neighbors)));
        LinearLayout grid = new LinearLayout(context);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams gridParams = fullWidth();
        gridParams.topMargin = dp(12);
        card.addView(grid, gridParams);
        addBatch(grid, missing, 0);
        card.addView(caption(GboardSettingsText.get(context,
                R.string.gboard_patches_show_all_emoji_image_source)));
    }

    private void addBatch(
            LinearLayout grid, GboardBundledEmojiCatalog.Missing missing, int start) {
        List<GboardBundledEmojiCatalog.Entry> emoji = missing.emoji;
        int end = Math.min(emoji.size(), start + BATCH_SIZE);
        for (int rowStart = start; rowStart < end; rowStart += COLUMNS) {
            LinearLayout row = new LinearLayout(context);
            for (int index = rowStart; index < rowStart + COLUMNS; index++) {
                View cell = index < end
                        ? buildCell(emoji.get(index), missing) : new View(context);
                row.addView(cell, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            grid.addView(row, fullWidth());
        }
        if (end < emoji.size()) {
            TextView[] more = new TextView[1];
            more[0] = GboardInteractiveCardsUi.buildShowMorePill(context,
                    GboardSettingsText.format(context,
                            R.string.gboard_patches_interactive_show_more, emoji.size() - end),
                    palette,
                    () -> safely(() -> {
                        grid.removeView(more[0]);
                        addBatch(grid, missing, end);
                    }));
            grid.addView(more[0], fullWidth());
        }
    }

    private View buildCell(GboardBundledEmojiCatalog.Entry entry,
            GboardBundledEmojiCatalog.Missing missing) {
        LinearLayout cell = new LinearLayout(context);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(2), dp(8), dp(2), dp(8));

        LinearLayout inPanelOrder = new LinearLayout(context);
        inPanelOrder.setGravity(Gravity.CENTER_VERTICAL);
        inPanelOrder.addView(buildNeighbor(entry.before, missing));
        ImageView image = buildPicture(entry.emoji);
        image.setBackground(GboardInteractiveCardsUi.roundedBox(
                palette.surfaceAlt, 0, 0, dp(12)));
        image.setPadding(dp(6), dp(6), dp(6), dp(6));
        inPanelOrder.addView(image, new LinearLayout.LayoutParams(dp(56), dp(56)));
        inPanelOrder.addView(buildNeighbor(entry.after, missing));
        cell.addView(inPanelOrder);

        String label = codePointLabel(entry.emoji);
        TextView code = caption(label);
        code.setGravity(Gravity.CENTER);
        code.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        cell.addView(code);
        cell.setContentDescription(label);
        return cell;
    }

    /** Drawn with the system font, as in the panel, unless the neighbor is missing as well. */
    private View buildNeighbor(String emoji, GboardBundledEmojiCatalog.Missing missing) {
        View neighbor;
        if (emoji != null && missing.contains(emoji)) {
            neighbor = buildPicture(emoji);
            neighbor.setPadding(dp(6), dp(6), dp(6), dp(6));
        } else {
            TextView text = new TextView(context);
            text.setText(emoji);
            text.setTextColor(palette.primaryText);
            text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 24f);
            text.setGravity(Gravity.CENTER);
            neighbor = text;
        }
        neighbor.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        return neighbor;
    }

    private ImageView buildPicture(String emoji) {
        ImageView image = new ImageView(context);
        inBackground(() -> {
            Bitmap bitmap = GboardEmojiImageLoader.load(context, emoji);
            if (bitmap != null) {
                onMainThread(() -> image.setImageBitmap(bitmap));
            }
        });
        return image;
    }

    private void inBackground(Runnable work) {
        safely(() -> EXECUTOR.execute(() -> safely(work)));
    }

    private void onMainThread(Runnable work) {
        mainHandler.post(() -> safely(work));
    }

    /** This card may share its process with the keyboard, so a failure only leaves it incomplete. */
    static void safely(Runnable work) {
        try {
            work.run();
        } catch (Throwable unavailable) {
            try {
                Log.w(TAG, "Missing emoji card is incomplete", unavailable);
            } catch (Throwable ignored) {
                // Logging must not fail either.
            }
        }
    }

    static String codePointLabel(String emoji) {
        StringBuilder label = new StringBuilder();
        emoji.codePoints().filter(codePoint -> codePoint != 0xFE0F).forEach(codePoint ->
                label.append(label.length() == 0 ? "U+" : " ")
                        .append(String.format(Locale.ROOT, "%04X", codePoint)));
        return label.toString();
    }

    private void showMessage(int textId) {
        card.removeAllViews();
        card.addView(caption(GboardSettingsText.get(context, textId)));
    }

    private TextView caption(String text) {
        TextView caption = new TextView(context);
        caption.setText(text);
        caption.setTextColor(palette.secondaryText);
        caption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        caption.setPadding(0, dp(4), 0, 0);
        return caption;
    }

    private static LinearLayout.LayoutParams fullWidth() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return GboardInteractiveCardsUi.dp(context, value);
    }
}
