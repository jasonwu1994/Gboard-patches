package dev.jason.gboardpatches.extension.secondtoolbar;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Icon;
import android.util.DisplayMetrics;

/**
 * Self-contained monochrome icon for the "Second Toolbar Row" toggle Access Point.
 * Draws two stacked toolbar rows (outlined primary row on top, solid second row on bottom)
 * in white on transparent so Gboard's toolbar theme tint applies naturally.
 */
public final class GboardSecondToolbarToggleIcon {
    private static final float ICON_SIZE_DP = 24f;
    private static final float VIEWPORT_24 = 24f;

    private GboardSecondToolbarToggleIcon() {
    }

    public static Icon createIcon(Context context) {
        if (context == null) {
            return null;
        }
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int sizePx = Math.max(1, Math.round(ICON_SIZE_DP * metrics.density));
        Bitmap bitmap = renderBitmap(sizePx, metrics.densityDpi);
        return bitmap == null ? null : Icon.createWithBitmap(bitmap);
    }

    public static Bitmap renderBitmap(int sizePx, int densityDpi) {
        if (sizePx <= 0) {
            return null;
        }
        try {
            Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
            if (densityDpi > 0) {
                bitmap.setDensity(densityDpi);
            }
            Canvas canvas = new Canvas(bitmap);
            float scale = sizePx / VIEWPORT_24;

            Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(1.9f * scale);
            strokePaint.setColor(Color.WHITE);

            Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(Color.WHITE);

            float radius = 2.2f * scale;
            // Top bar (outlined): original toolbar row.
            RectF topBar = new RectF(
                    3.4f * scale,
                    4.4f * scale,
                    20.6f * scale,
                    10.2f * scale);
            canvas.drawRoundRect(topBar, radius, radius, strokePaint);

            // Bottom bar (filled): persistent second toolbar row.
            RectF bottomBar = new RectF(
                    2.5f * scale,
                    13.2f * scale,
                    21.5f * scale,
                    19.8f * scale);
            canvas.drawRoundRect(bottomBar, radius, radius, fillPaint);

            return bitmap;
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
