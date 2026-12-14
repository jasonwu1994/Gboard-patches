package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.util.DisplayMetrics;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;

/**
 * Language-independent toolbar icon renderer for pinned Snippets & Scripts actions.
 * Supports curated monochrome vector icons (universal across all languages) and an
 * auto-fitted rounded-square monochrome text badge with grapheme-safe multi-script
 * abbreviation (Latin, CJK, Hangul, Devanagari/Indic, Arabic, Cyrillic, Thai, etc.).
 *
 * <p>All Access Point icons are rendered as solid white alpha masks on a transparent
 * canvas so both Gboard's primary toolbar and the Second Toolbar apply theme tint cleanly.
 */
public final class GboardSnippetToolbarIcons {
    public static final String ACTION_TOKEN_PREFIX = "custom_action_";
    public static final String ICON_AUTO = "auto";
    public static final String ICON_TEXT = "text";
    public static final String ICON_SPARKLE = "sparkle";
    public static final String ICON_CHECK = "check";
    public static final String ICON_EDIT = "edit";
    public static final String ICON_TRANSLATE = "translate";
    public static final String ICON_EXPAND = "expand";
    public static final String ICON_COMPRESS = "compress";
    public static final String ICON_SMILE = "smile";
    public static final String ICON_BOLT = "bolt";
    public static final String ICON_CODE = "code";
    public static final String ICON_CHAT = "chat";
    public static final String ICON_CLIPBOARD = "clipboard";
    public static final String ICON_SEARCH = "search";
    public static final String ICON_STAR = "star";
    public static final String ICON_SEND = "send";
    public static final String ICON_TAG = "tag";

    public static final int MAX_CUSTOM_BADGE_GRAPHEMES = 32;
    public static final int MAX_BADGE_LINES = 4;
    private static final int MAX_RENDER_SIZE_PX = 512;
    private static final float ICON_SIZE_DP = 24f;
    private static final float VIEWPORT_24 = 24f;

    private static final Map<String, String> PRESET_PATHS;
    private static final Map<String, Path> PARSED_PRESET_PATHS = new ConcurrentHashMap<>();
    private static final List<String> PRESET_IDS;

    static {
        Map<String, String> paths = new LinkedHashMap<>();
        paths.put(ICON_SPARKLE,
                "M19 9l1.25-2.75L23 5l-2.75-1.25L19 1l-1.25 2.75L15 5l2.75 1.25L19 9z"
                        + "m-7.5.5L9 4 6.5 9.5 1 12l5.5 2.5L9 20l2.5-5.5L17 12l-5.5-2.5z"
                        + "M19 15l-1.25 2.75L15 19l2.75 1.25L19 23l1.25-2.75L23 19l-2.75-1.25L19 15z");
        paths.put(ICON_CHECK,
                "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z");
        paths.put(ICON_EDIT,
                "M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25z"
                        + "M20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34"
                        + "c-.39-.39-1.02-.39-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z");
        paths.put(ICON_TRANSLATE,
                "M12.87 15.07l-2.54-2.51.03-.03A17.52 17.52 0 0 0 14.07 6H17V4h-7V2H8v2H1v2"
                        + "h11.17C11.5 7.92 10.44 9.75 9 11.35 8.07 10.32 7.3 9.19 6.69 8h-2"
                        + "c.73 1.63 1.73 3.17 2.98 4.56l-5.09 5.02L4 19l5-5 3.11 3.11.76-2.04z"
                        + "M18.5 10h-2L12 22h2l1.12-3h4.75L21 22h2l-4.5-12z"
                        + "m-2.62 7l1.62-4.33L19.12 17h-3.24z");
        paths.put(ICON_EXPAND,
                "M12 5.83L15.17 9l1.41-1.41L12 3 7.41 7.59 8.83 9 12 5.83z"
                        + "m0 12.34L8.83 15l-1.41 1.41L12 21l4.59-4.59L15.17 15 12 18.17z");
        paths.put(ICON_COMPRESS,
                "M7.41 18.59L8.83 20 12 16.83 15.17 20l1.41-1.41L12 14l-4.59 4.59z"
                        + "M16.59 5.41L15.17 4 12 7.17 8.83 4 7.41 5.41 12 10l4.59-4.59z");
        paths.put(ICON_SMILE,
                "M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2z"
                        + "M12 20c-4.42 0-8-3.58-8-8s3.58-8 8-8 8 3.58 8 8-3.58 8-8 8z"
                        + "m3.5-9c.83 0 1.5-.67 1.5-1.5S16.33 8 15.5 8 14 8.67 14 9.5s.67 1.5 1.5 1.5z"
                        + "m-7 0c.83 0 1.5-.67 1.5-1.5S9.33 8 8.5 8 7 8.67 7 9.5 7.67 11 8.5 11z"
                        + "m3.5 6.5c2.33 0 4.31-1.46 5.11-3.5H6.89c.8 2.04 2.78 3.5 5.11 3.5z");
        paths.put(ICON_BOLT,
                "M11 21h-1l1-7H7.5c-.88 0-.33-.75-.31-.78C8.48 10.94 10.42 7.54 13.01 3h1l-1 7"
                        + "h3.51c.4 0 .62.19.4.66C12.97 17.55 11 21 11 21z");
        paths.put(ICON_CODE,
                "M9.4 16.6L4.8 12l4.6-4.6L8 6l-6 6 6 6 1.4-1.4z"
                        + "m5.2 0l4.6-4.6-4.6-4.6L16 6l6 6-6 6-1.4-1.4z");
        paths.put(ICON_CHAT,
                "M20 2H4c-1.1 0-2 .9-2 2v18l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2z"
                        + "m0 14H6l-2 2V4h16v12z");
        paths.put(ICON_CLIPBOARD,
                "M19 2h-4.18C14.4.84 13.3 0 12 0S9.6.84 9.18 2H5c-1.1 0-2 .9-2 2v16c0 1.1.9 2"
                        + " 2 2h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-7 0c.55 0 1 .45 1 1s-.45 1-1 1"
                        + "-1-.45-1-1 .45-1 1-1zm7 18H5V4h2v3h10V4h2v16z");
        paths.put(ICON_SEARCH,
                "M9.5,3a6.5,6.5 0,1 0,4.03 11.6L19,20.07 20.07,19l-5.47,-5.47A6.5,6.5 0,0 0,9.5 3z"
                        + "M5,9.5a4.5,4.5 0,1 1,9 0,4.5 4.5,0 0,1 -9,0z");
        paths.put(ICON_STAR,
                "M12 17.27L18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24"
                        + "l5.46 4.73L5.82 21z");
        paths.put(ICON_SEND,
                "M2.01 21L23 12 2.01 3 2 10l15 2-15 2z");
        paths.put(ICON_TAG,
                "M21.41 11.58l-9-9C12.05 2.22 11.55 2 11 2H4c-1.1 0-2 .9-2 2v7c0 .55.22 1.05"
                        + ".59 1.42l9 9c.36.36.86.58 1.41.58s1.05-.22 1.41-.59l7-7c.37-.36.59-.86"
                        + ".59-1.41s-.23-1.06-.59-1.42zM5.5 7C4.67 7 4 6.33 4 5.5S4.67 4 5.5 4 7"
                        + " 4.67 7 5.5 6.33 7 5.5 7z");
        PRESET_PATHS = Collections.unmodifiableMap(paths);

        List<String> ids = new ArrayList<>(paths.size() + 2);
        ids.add(ICON_AUTO);
        ids.add(ICON_TEXT);
        ids.addAll(paths.keySet());
        PRESET_IDS = Collections.unmodifiableList(ids);
    }

    private GboardSnippetToolbarIcons() {
    }

    public static String actionTokenForId(String actionId) {
        if (actionId == null) {
            return null;
        }
        String trimmed = actionId.trim();
        return trimmed.isEmpty() ? null : ACTION_TOKEN_PREFIX + trimmed;
    }

    public static boolean isActionToken(String token) {
        return actionIdFromToken(token) != null;
    }

    public static String actionIdFromToken(String token) {
        if (token == null
                || !token.startsWith(ACTION_TOKEN_PREFIX)
                || token.length() <= ACTION_TOKEN_PREFIX.length()) {
            return null;
        }
        String trimmed = token.substring(ACTION_TOKEN_PREFIX.length()).trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static List<String> allPresetIds() {
        return PRESET_IDS;
    }

    public static boolean isTextBadgePreset(String preset) {
        String normalized = sanitizeIconPreset(preset);
        return ICON_AUTO.equals(normalized) || ICON_TEXT.equals(normalized);
    }

    public static String sanitizeIconPreset(String preset) {
        if (preset == null) {
            return ICON_AUTO;
        }
        String normalized = preset.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || ICON_AUTO.equals(normalized)) {
            return ICON_AUTO;
        }
        if (ICON_TEXT.equals(normalized)) {
            return ICON_TEXT;
        }
        return PRESET_PATHS.containsKey(normalized) ? normalized : ICON_AUTO;
    }

    public static String sanitizeCustomBadgeLabel(String rawLabel) {
        if (rawLabel == null) {
            return "";
        }
        String normalized = rawLabel.replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace("\\n", "\n");
        if (normalized.trim().isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        int totalGraphemes = 0;
        int lineCount = 0;
        int lineStart = 0;
        int length = normalized.length();
        while (lineStart <= length
                && lineCount < MAX_BADGE_LINES
                && totalGraphemes < MAX_CUSTOM_BADGE_GRAPHEMES) {
            int lineEnd = normalized.indexOf('\n', lineStart);
            if (lineEnd < 0) {
                lineEnd = length;
            }
            String trimmedLine = normalized.substring(lineStart, lineEnd).trim();
            lineStart = lineEnd + 1;
            if (trimmedLine.isEmpty()) {
                continue;
            }
            StringBuilder cleanLine = new StringBuilder();
            boolean pendingSpace = false;
            BreakIterator iterator = BreakIterator.getCharacterInstance(Locale.ROOT);
            iterator.setText(trimmedLine);
            int start = iterator.first();
            for (int end = iterator.next();
                    end != BreakIterator.DONE && totalGraphemes < MAX_CUSTOM_BADGE_GRAPHEMES;
                    start = end, end = iterator.next()) {
                String cluster = trimmedLine.substring(start, end);
                if ("\u200D".equals(cluster)) {
                    if (endsWithLetterOrMark(cleanLine)) {
                        cleanLine.append(cluster);
                    }
                    continue;
                }
                if (isEmojiOrPictographCluster(cluster)) {
                    continue;
                }
                if (isWhitespaceCluster(cluster)) {
                    if (cleanLine.length() > 0) {
                        pendingSpace = true;
                    }
                    continue;
                }
                if (pendingSpace) {
                    cleanLine.append(' ');
                    pendingSpace = false;
                }
                cleanLine.append(cluster);
                totalGraphemes++;
            }
            String lineText = cleanLine.toString().trim();
            if (!lineText.isEmpty()) {
                if (out.length() > 0) {
                    out.append('\n');
                }
                out.append(lineText);
                lineCount++;
            }
        }
        return out.toString();
    }

    /**
     * Derives a concise, script-aware monochrome text badge for any language.
     * Returns empty string when the label has no renderable letters/digits (for example,
     * an emoji-only name), signaling the renderer to fall back to a crisp vector icon
     * instead of turning a colored emoji into a monochrome silhouette blob.
     */
    public static String deriveBadgeText(String customLabel, String displayText) {
        String custom = sanitizeCustomBadgeLabel(customLabel);
        if (!custom.isEmpty()) {
            return custom;
        }
        if (displayText == null || displayText.trim().isEmpty()) {
            return "";
        }
        List<String> tokens = extractReadableTokens(displayText);
        if (tokens.isEmpty()) {
            return "";
        }
        String first = tokens.get(0);
        List<String> firstClusters = splitGraphemeClusters(first);
        if (firstClusters.isEmpty()) {
            return "";
        }

        // CJK (Han, Hiragana, Katakana, Hangul): 1-2 characters read cleanly in a 24dp badge.
        if (isCjkOrHangulCluster(firstClusters.get(0))) {
            return joinClusters(firstClusters, Math.min(2, firstClusters.size()));
        }

        // Complex scripts with combining marks (Devanagari/Indic, Arabic, Hebrew, Thai, etc.):
        // keep 1-2 intact grapheme clusters so combining vowels/marks are never split.
        if (isComplexNonLatinCluster(firstClusters.get(0))) {
            return joinClusters(firstClusters, Math.min(2, firstClusters.size()));
        }

        // Latin / Cyrillic / Greek / digits:
        // Multi-word names take the uppercase initials of the first two words (e.g. "Gen Z" -> "GZ").
        if (tokens.size() >= 2) {
            List<String> secondClusters = splitGraphemeClusters(tokens.get(1));
            if (!secondClusters.isEmpty()
                    && !isCjkOrHangulCluster(secondClusters.get(0))
                    && !isComplexNonLatinCluster(secondClusters.get(0))) {
                return (firstClusters.get(0) + secondClusters.get(0)).toUpperCase(Locale.ROOT);
            }
        }
        // Single short word (<= 3 grapheme clusters, e.g. "AI", "JS", "Fix", "EN"): keep intact.
        if (firstClusters.size() <= 3) {
            return first;
        }
        // Longer single word (e.g. "Proofread" -> "Pr", "Rewrite" -> "Re").
        String c0 = firstClusters.get(0).toUpperCase(Locale.ROOT);
        String c1 = firstClusters.get(1).toLowerCase(Locale.ROOT);
        return c0 + c1;
    }

    public static Icon createIcon(
            Context context,
            String iconPreset,
            String customLabel,
            String displayText,
            boolean isJavaScript) {
        if (context == null) {
            return null;
        }
        try {
            Resources resources = context.getResources();
            DisplayMetrics metrics = resources != null ? resources.getDisplayMetrics() : null;
            float density = safeDensity(metrics != null ? metrics.density : 1f);
            int densityDpi = metrics != null ? metrics.densityDpi : 0;
            int sizePx = clampSizePx(Math.round(ICON_SIZE_DP * density));
            Bitmap bitmap = renderBitmap(
                    iconPreset,
                    customLabel,
                    displayText,
                    isJavaScript,
                    sizePx,
                    density,
                    densityDpi,
                    Color.WHITE);
            return bitmap == null ? null : Icon.createWithBitmap(bitmap);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Drawable createPreviewDrawable(
            Context context,
            String iconPreset,
            String customLabel,
            String displayText,
            boolean isJavaScript,
            int tintColor) {
        if (context == null) {
            return null;
        }
        try {
            Resources resources = context.getResources();
            DisplayMetrics metrics = resources != null ? resources.getDisplayMetrics() : null;
            float density = safeDensity(metrics != null ? metrics.density : 1f);
            int densityDpi = metrics != null ? metrics.densityDpi : 0;
            int sizePx = clampSizePx(Math.round(ICON_SIZE_DP * density));
            Bitmap bitmap = renderBitmap(
                    iconPreset,
                    customLabel,
                    displayText,
                    isJavaScript,
                    sizePx,
                    density,
                    densityDpi,
                    tintColor);
            return bitmap == null ? null : new BitmapDrawable(resources, bitmap);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Bitmap renderBitmap(
            String iconPreset,
            String customLabel,
            String displayText,
            boolean isJavaScript,
            int sizePx,
            float density,
            int densityDpi,
            int color) {
        if (sizePx <= 0) {
            return null;
        }
        try {
            int clampedSizePx = clampSizePx(sizePx);
            float safeDensityValue = safeDensity(density);
            String preset = sanitizeIconPreset(iconPreset);
            if (!isTextBadgePreset(preset)) {
                Bitmap vector = renderVectorBitmap(
                        preset, PRESET_PATHS.get(preset), clampedSizePx, densityDpi, color);
                if (vector != null) {
                    return vector;
                }
            }
            String badge = deriveBadgeText(customLabel, displayText);
            if (!badge.isEmpty()) {
                boolean withBorder = ICON_AUTO.equals(preset);
                return renderTextBadgeBitmap(
                        badge, withBorder, clampedSizePx, safeDensityValue, densityDpi, color);
            }
            String fallbackPreset = isJavaScript ? ICON_SPARKLE : ICON_BOLT;
            return renderVectorBitmap(
                    fallbackPreset,
                    PRESET_PATHS.get(fallbackPreset),
                    clampedSizePx,
                    densityDpi,
                    color);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static float safeDensity(float density) {
        return Float.isFinite(density) && density > 0f ? Math.min(density, 16f) : 1f;
    }

    private static int clampSizePx(int sizePx) {
        return Math.max(1, Math.min(sizePx, MAX_RENDER_SIZE_PX));
    }

    private static Path resolveParsedPath(String presetKey, String pathData) {
        if (presetKey != null) {
            Path cached = PARSED_PRESET_PATHS.get(presetKey);
            if (cached != null) {
                return cached;
            }
        }
        Path parsed = GboardPatchesIcons.parsePathData(pathData);
        if (presetKey != null && parsed != null) {
            PARSED_PRESET_PATHS.putIfAbsent(presetKey, parsed);
        }
        return parsed;
    }

    private static Bitmap renderVectorBitmap(
            String presetKey, String pathData, int sizePx, int densityDpi, int color) {
        if (pathData == null || pathData.isEmpty()) {
            return null;
        }
        try {
            Path source = resolveParsedPath(presetKey, pathData);
            if (source == null) {
                return null;
            }
            Path scaled = new Path();
            Matrix matrix = new Matrix();
            float padding = sizePx * 0.08f;
            float drawSize = sizePx - (padding * 2f);
            float scale = drawSize / VIEWPORT_24;
            matrix.setScale(scale, scale);
            matrix.postTranslate(padding, padding);
            source.transform(matrix, scaled);

            Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
            if (densityDpi > 0) {
                bitmap.setDensity(densityDpi);
            }
            Canvas canvas = new Canvas(bitmap);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            canvas.drawPath(scaled, paint);
            return bitmap;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Bitmap renderTextBadgeBitmap(
            String badge, boolean withBorder, int sizePx, float density, int densityDpi,
            int color) {
        try {
            Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
            if (densityDpi > 0) {
                bitmap.setDensity(densityDpi);
            }
            Canvas canvas = new Canvas(bitmap);
            float safeDensityValue = safeDensity(density);
            float innerWidth;
            float innerHeight;
            if (withBorder) {
                float strokeWidth = Math.max(
                        1.25f, Math.min(sizePx * 0.085f, 1.6f * safeDensityValue));
                float inset = strokeWidth * 0.5f + Math.max(1f, sizePx * 0.06f);
                float cornerRadius = Math.max(2f, sizePx * 0.22f);

                RectF frame = new RectF(inset, inset, sizePx - inset, sizePx - inset);
                if (frame.left < frame.right && frame.top < frame.bottom) {
                    Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                    borderPaint.setStyle(Paint.Style.STROKE);
                    borderPaint.setStrokeWidth(strokeWidth);
                    borderPaint.setColor(color);
                    canvas.drawRoundRect(frame, cornerRadius, cornerRadius, borderPaint);
                    innerWidth = Math.max(
                            1f, frame.width() - (strokeWidth * 2.2f) - (sizePx * 0.08f));
                    innerHeight = Math.max(
                            1f, frame.height() - (strokeWidth * 2.0f) - (sizePx * 0.10f));
                } else {
                    innerWidth = Math.max(1f, sizePx * 0.8f);
                    innerHeight = Math.max(1f, sizePx * 0.8f);
                }
            } else {
                innerWidth = Math.max(1f, sizePx * 0.94f);
                innerHeight = Math.max(1f, sizePx * 0.92f);
            }

            List<String> lines = new ArrayList<>();
            for (String line : badge.split("\n", -1)) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty()) {
                    lines.add(trimmed);
                }
            }
            if (lines.isEmpty()) {
                return bitmap;
            }

            Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            textPaint.setColor(color);
            textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            textPaint.setTextAlign(Paint.Align.CENTER);

            int lineCount = lines.size();
            float minTextSize = Math.max(2f, sizePx * 0.09f);
            float textSize = Math.max(
                    minTextSize,
                    (innerHeight / lineCount) * (lineCount == 1 ? 0.86f : 0.90f));
            float step = Math.max(0.35f, sizePx * 0.02f);
            Rect[] lineBounds = new Rect[lineCount];
            for (int i = 0; i < lineCount; i++) {
                lineBounds[i] = new Rect();
            }

            while (textSize > minTextSize) {
                textPaint.setTextSize(textSize);
                float maxW = 0f;
                float totalH = 0f;
                float lineGap = lineCount > 1 ? Math.max(1f, textSize * 0.12f) : 0f;
                for (int i = 0; i < lineCount; i++) {
                    String line = lines.get(i);
                    float measured = textPaint.measureText(line);
                    textPaint.getTextBounds(line, 0, line.length(), lineBounds[i]);
                    maxW = Math.max(maxW, Math.max(measured, lineBounds[i].width()));
                    float h = lineBounds[i].height() > 0 ? lineBounds[i].height() : textSize;
                    totalH += h;
                    if (i > 0) {
                        totalH += lineGap;
                    }
                }
                if (maxW <= innerWidth && totalH <= innerHeight) {
                    break;
                }
                textSize = Math.max(minTextSize, textSize - step);
            }

            textPaint.setTextSize(textSize);
            float lineGap = lineCount > 1 ? Math.max(1f, textSize * 0.12f) : 0f;
            float[] heights = new float[lineCount];
            float totalH = 0f;
            for (int i = 0; i < lineCount; i++) {
                String line = lines.get(i);
                textPaint.getTextBounds(line, 0, line.length(), lineBounds[i]);
                heights[i] = lineBounds[i].height() > 0 ? lineBounds[i].height() : textSize;
                totalH += heights[i];
                if (i > 0) {
                    totalH += lineGap;
                }
            }

            float centerX = sizePx * 0.5f;
            float cursorY = (sizePx - totalH) * 0.5f;
            for (int i = 0; i < lineCount; i++) {
                String line = lines.get(i);
                float lineCenterY = cursorY + (heights[i] * 0.5f);
                float baselineY;
                if (lineBounds[i].height() > 0) {
                    baselineY = lineCenterY - lineBounds[i].exactCenterY();
                } else {
                    Paint.FontMetrics fm = textPaint.getFontMetrics();
                    baselineY = lineCenterY - ((fm.ascent + fm.descent) * 0.5f);
                }
                canvas.drawText(line, centerX, baselineY, textPaint);
                cursorY += heights[i] + lineGap;
            }
            return bitmap;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static List<String> extractReadableTokens(String text) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String cluster : splitGraphemeClusters(text)) {
            if ("\u200D".equals(cluster)) {
                if (endsWithLetterOrMark(current)) {
                    current.append(cluster);
                }
                continue;
            }
            if (isReadableTokenCluster(cluster)) {
                current.append(cluster);
            } else if (current.length() > 0) {
                tokens.add(current.toString());
                current.setLength(0);
            }
        }
        if (current.length() > 0) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    static List<String> splitGraphemeClusters(String text) {
        List<String> clusters = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return clusters;
        }
        BreakIterator iterator = BreakIterator.getCharacterInstance(Locale.ROOT);
        iterator.setText(text);
        int start = iterator.first();
        for (int end = iterator.next(); end != BreakIterator.DONE; start = end, end = iterator.next()) {
            clusters.add(text.substring(start, end));
        }
        return clusters;
    }

    private static String joinClusters(List<String> clusters, int count) {
        StringBuilder out = new StringBuilder();
        for (int index = 0; index < count && index < clusters.size(); index++) {
            out.append(clusters.get(index));
        }
        return out.toString();
    }

    private static boolean isWhitespaceCluster(String cluster) {
        if (cluster == null || cluster.isEmpty()) {
            return true;
        }
        for (int index = 0; index < cluster.length(); ) {
            int cp = cluster.codePointAt(index);
            if (!Character.isWhitespace(cp)) {
                return false;
            }
            index += Character.charCount(cp);
        }
        return true;
    }

    private static boolean isReadableTokenCluster(String cluster) {
        if (cluster == null || cluster.isEmpty() || isEmojiOrPictographCluster(cluster)) {
            return false;
        }
        for (int index = 0; index < cluster.length(); ) {
            int cp = cluster.codePointAt(index);
            if (Character.isLetterOrDigit(cp)) {
                return true;
            }
            index += Character.charCount(cp);
        }
        return false;
    }

    private static boolean endsWithLetterOrMark(CharSequence text) {
        if (text == null || text.length() == 0) {
            return false;
        }
        int cp = Character.codePointBefore(text, text.length());
        int type = Character.getType(cp);
        return Character.isLetter(cp)
                || type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK;
    }

    private static boolean isEmojiOrPictographCluster(String cluster) {
        if (cluster == null || cluster.isEmpty()) {
            return false;
        }
        for (int index = 0; index < cluster.length(); ) {
            int cp = cluster.codePointAt(index);
            if (cp == 0xFE0F
                    || cp == 0x20E3
                    || (cp >= 0x1F000 && cp <= 0x1FAFF)
                    || (cp >= 0x2600 && cp <= 0x27BF)) {
                return true;
            }
            int type = Character.getType(cp);
            if (type == Character.OTHER_SYMBOL && cp >= 0x2000) {
                return true;
            }
            index += Character.charCount(cp);
        }
        return false;
    }

    private static boolean isCjkOrHangulCluster(String cluster) {
        int cp = firstBaseCodePoint(cluster);
        if (cp < 0) {
            return false;
        }
        Character.UnicodeScript script = Character.UnicodeScript.of(cp);
        return script == Character.UnicodeScript.HAN
                || script == Character.UnicodeScript.HIRAGANA
                || script == Character.UnicodeScript.KATAKANA
                || script == Character.UnicodeScript.HANGUL
                || script == Character.UnicodeScript.BOPOMOFO;
    }

    private static boolean isComplexNonLatinCluster(String cluster) {
        int cp = firstBaseCodePoint(cluster);
        if (cp < 0) {
            return false;
        }
        Character.UnicodeScript script = Character.UnicodeScript.of(cp);
        return script != Character.UnicodeScript.LATIN
                && script != Character.UnicodeScript.CYRILLIC
                && script != Character.UnicodeScript.GREEK
                && script != Character.UnicodeScript.COMMON
                && !isCjkOrHangulCluster(cluster);
    }

    private static int firstBaseCodePoint(String cluster) {
        if (cluster == null || cluster.isEmpty()) {
            return -1;
        }
        for (int index = 0; index < cluster.length(); ) {
            int cp = cluster.codePointAt(index);
            if (Character.isLetterOrDigit(cp)) {
                return cp;
            }
            index += Character.charCount(cp);
        }
        return cluster.codePointAt(0);
    }
}
