package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Icon;
import android.util.DisplayMetrics;

import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;

/**
 * Self-contained vector icon renderer for the custom actions toolbar Access Point.
 * Uses a bold solid lightning bolt on a 960x960 grid, rendered white on transparent so
 * Gboard's toolbar theme tint applies naturally without target drawable IDs.
 */
public final class GboardTopRowPanelIcon {
    private static final float ICON_SIZE_DP = 24f;
    private static final float VIEWPORT_960 = 960f;

    // Solid Material lightning bolt (220..740 x 80..880), bold and clean at 24dp.
    private static final String PATH_CUSTOM_ACTIONS =
            "M435,880H390L435,555H220L525,80H570L525,405H740Z";

    private GboardTopRowPanelIcon() {
    }

    public static Icon createIcon(Context context) {
        if (context == null) {
            return null;
        }
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int sizePx = Math.max(1, Math.round(ICON_SIZE_DP * metrics.density));
        Bitmap bitmap = renderBitmap(sizePx, metrics.density, metrics.densityDpi);
        return bitmap == null ? null : Icon.createWithBitmap(bitmap);
    }

    public static Bitmap renderBitmap(int sizePx, float density, int densityDpi) {
        if (sizePx <= 0) {
            return null;
        }
        try {
            Path source = GboardPatchesIcons.parsePathData(PATH_CUSTOM_ACTIONS);
            Path scaled = new Path();
            Matrix matrix = new Matrix();
            float scale = sizePx / VIEWPORT_960;
            matrix.setScale(scale, scale);
            source.transform(matrix, scaled);

            Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
            if (densityDpi > 0) {
                bitmap.setDensity(densityDpi);
            }
            Canvas canvas = new Canvas(bitmap);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            canvas.drawPath(scaled, paint);
            return bitmap;
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
