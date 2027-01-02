package dev.jason.gboardpatches.extension.customsymbols;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.floatingpanel.GboardFloatingPanelHost;
import dev.jason.gboardpatches.extension.floatingpanel.GboardFloatingPanelHost.Palette;
import dev.jason.gboardpatches.extension.floatingpanel.GboardFloatingPanelHost.Session;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** The keyboard supplies only the active editor and input window. */
public final class GboardCustomSymbolsPanel {
    private static final String TAG = "custom-symbols-overlay";
    private static final String RECENT = "RECENTS";
    private static final String FAVORITE = "FAVORITES";
    private static final int[] LABELS = {
            R.string.gboard_patches_symbols_popular, R.string.gboard_patches_symbols_common,
            R.string.gboard_patches_symbols_typography, R.string.gboard_patches_symbols_people,
            R.string.gboard_patches_symbols_animals, R.string.gboard_patches_symbols_stars,
            R.string.gboard_patches_symbols_arrows, R.string.gboard_patches_symbols_shapes,
            R.string.gboard_patches_symbols_math, R.string.gboard_patches_symbols_language,
            R.string.gboard_patches_symbols_currency
    };
    private static final class Tab {
        final String key;
        final String title;
        final boolean reorderable;

        Tab(String key, String title, boolean reorderable) {
            this.key = key;
            this.title = title;
            this.reorderable = reorderable;
        }
    }

    public interface OrderWriter {
        void save(String key, List<String> items, int from, int to, Runnable rejected);
    }

    private final Session session;
    private final Context context;
    private final GboardCustomSymbolsConfig config;
    private final GboardCustomSymbolsStorage storage;
    private final Palette colors;
    private final List<Tab> categories = new ArrayList<>();
    private final LinearLayout root;
    private final HorizontalScrollView scroll;
    private final LinearLayout tabs;
    private final GridView grid;
    private final ImageButton pin;
    private final Cells cells = new Cells();
    private final OrderWriter writer;
    private final ImageButton star;
    private final TextView title;
    private int selected;
    private int pageRevision;

    public static Icon icon(Context context) {
        var metrics = context.getResources().getDisplayMetrics();
        int size = Math.max(1, Math.round(24 * metrics.density));
        Bitmap icon = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        icon.setDensity(metrics.densityDpi);
        Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        ink.setColor(0xFFFFFFFF);
        Canvas canvas = new Canvas(icon);
        canvas.scale(size / 24f, size / 24f);
        Path shapes = new Path();
        shapes.moveTo(6.2f, 1.4f);
        shapes.lineTo(11f, 10.4f);
        shapes.lineTo(1.4f, 10.4f);
        shapes.close();
        shapes.addRoundRect(2f, 13.3f, 10.4f, 21.7f, 1.6f, 1.6f, Path.Direction.CW);
        shapes.addCircle(17.55f, 17.55f, 4.5f, Path.Direction.CW);
        canvas.drawPath(shapes, ink);

        // Draw the four-point sparkle around its own center in the upper-right quadrant.
        canvas.translate(17.4f, 6.1f);
        canvas.scale(.58f, .58f);
        Path sparkle = new Path();
        sparkle.moveTo(0, -10);
        sparkle.quadTo(1.65f, -1.7f, 10, 0);
        sparkle.quadTo(1.65f, 1.7f, 0, 10);
        sparkle.quadTo(-1.65f, 1.7f, -10, 0);
        sparkle.quadTo(-1.65f, -1.7f, 0, -10);
        sparkle.close();
        canvas.drawPath(sparkle, ink);
        return Icon.createWithBitmap(icon);
    }

    public static boolean toggle(GboardCustomSymbolsConfig config,
            GboardCustomSymbolsStorage storage, Runnable openSettings, OrderWriter writer) {
        try {
            Session session = GboardFloatingPanelHost.current();
            if (Looper.myLooper() != Looper.getMainLooper() || !session.valid()) return false;
            FrameLayout host = GboardFloatingPanelHost.resolveInputAreaHost(session.service());
            if (host == null) return false;
            View existing = host.findViewWithTag(TAG);
            if (existing != null) {
                GboardFloatingPanelHost.detach(existing);
                return true;
            }
            if (!config.enabled) return false;
            var panel = new GboardCustomSymbolsPanel(host.getContext(), session, config,
                    storage, openSettings, writer);
            if (!session.valid()) return false;
            GboardFloatingPanelHost.mount(host, panel.root);
            return true;
        } catch (Throwable unavailable) {
            return false;
        }
    }

    private GboardCustomSymbolsPanel(Context context, Session session,
            GboardCustomSymbolsConfig config, GboardCustomSymbolsStorage storage,
            Runnable openSettings, OrderWriter writer) {
        this.writer = writer;
        this.context = context;
        this.session = session;
        this.config = config;
        this.storage = storage;
        this.colors = Palette.from(context);
        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setTag(TAG);
        root.setElevation(dp(18));
        root.setClickable(true);
        root.setBackgroundColor(colors.cardBackground);
        root.setPadding(dp(6), dp(2), dp(6), dp(4));

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        title = label(text(R.string.gboard_patches_symbol_tab_custom_symbols), 16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        title.setPadding(dp(10), 0, 0, 0);
        title.setEllipsize(TextUtils.TruncateAt.END);
        header.addView(title, new LinearLayout.LayoutParams(0, -1, 1));
        star = button(header, R.string.gboard_patches_symbols_edit_favorites,
                GboardPatchesIcons.STAR_OUTLINED, this::toggleFavoritesEditor);
        star.setTag("symbols-star");
        button(header, R.string.gboard_patches_top_row_panel_settings_cd,
                GboardPatchesIcons.SETTINGS, () -> {
                    close();
                    openSettings.run();
                });
        pin = button(header, R.string.gboard_patches_top_row_panel_pin_cd,
                GboardPatchesIcons.PIN_OUTLINED, () -> {
                    storage.pin(!storage.pinned());
                    updatePin();
                });
        updatePin();
        button(header, R.string.gboard_patches_dialog_close, GboardPatchesIcons.CLOSE, this::close);
        root.addView(header, -1, dp(44));

        scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        tabs = new LinearLayout(context);
        scroll.addView(tabs);
        scroll.setTag("symbols-tabs");
        scroll.setBackgroundColor(colors.cardBackground);
        categories.add(new Tab(RECENT, text(R.string.gboard_patches_symbols_recent), false));
        for (var group : config.groups) {
            categories.add(new Tab(group.key(), group.name(), true));
        }
        categories.add(new Tab(FAVORITE, text(R.string.gboard_patches_symbols_favorites), true));
        for (int i = 0; i < LABELS.length; i++) {
            String key = GboardCustomSymbolsDataset.CATEGORY_KEYS[i];
            categories.add(new Tab(key, text(LABELS[i]), false));
        }
        String last = storage.last();
        // Prefer the first custom group, or Popular when no custom groups exist.
        int initial = config.groups.isEmpty() ? categories.size() - LABELS.length : 1;
        for (int i = 0; i < categories.size(); i++) {
            int index = i;
            Tab tab = categories.get(i);
            if (last.equals(tab.key) && (index != 0 || !storage.recents().isEmpty())) initial = i;
            TextView chip = label(tab.title, 14);
            chip.setPadding(dp(14), 0, dp(14), 0);
            chip.setOnClickListener(v -> safely(() -> select(index, true)));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(36));
            params.setMarginEnd(dp(4));
            tabs.addView(chip, params);
        }

        SwipeArea body = new SwipeArea(context);
        TextView empty = label(text(R.string.gboard_patches_symbols_empty), 14);
        int tabHeight = dp(40);
        empty.setPadding(0, tabHeight, 0, 0);
        body.addView(empty, -1, -1);
        grid = new GridView(context);
        grid.setNumColumns(config.columns);
        grid.setTag("symbols-grid");
        grid.setPadding(0, tabHeight, 0, 0);
        grid.setClipToPadding(false);
        grid.setEmptyView(empty);
        grid.setAdapter(cells);
        grid.setHorizontalSpacing(dp(3));
        grid.setVerticalSpacing(dp(3));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setOnItemClickListener((parent, view, position, id) -> safely(() -> {
            String item = cells.getItem(position);
            if (!star.isSelected()) {
                commit(view, item);
            } else if (storage.favorite(item)) {
                cells.refresh();
            } else {
                Toast.makeText(context, text(R.string.gboard_patches_symbols_invalid),
                        Toast.LENGTH_SHORT).show();
            }
        }));
        grid.setOnItemLongClickListener((parent, view, position, id) -> {
            safely(() -> body.startDragAt(view, position));
            return true;
        });
        body.addView(grid, -1, -1);
        // Keep the grid stationary during a gesture. Its top padding scrolls away with the tabs.
        FrameLayout viewport = new FrameLayout(context);
        viewport.addView(body, -1, -1);
        viewport.addView(scroll, -1, tabHeight);
        root.addView(viewport, new LinearLayout.LayoutParams(-1, 0, 1));
        grid.setOnScrollListener(new TabScrollListener());
        select(initial, false);
    }

    private final class TabScrollListener implements AbsListView.OnScrollListener {
        private int lastOffset;

        @Override public void onScroll(AbsListView view, int first, int visible, int count) {
            try {
                View cell = view.getChildAt(0);
                int height = grid.getPaddingTop();
                int offset = cell == null ? 0 : height - cell.getTop()
                        + first / grid.getNumColumns() * (cell.getHeight() + grid.getVerticalSpacing());
                if (offset == lastOffset) return;
                scroll.animate().cancel();
                float translation = scroll.getTranslationY() + lastOffset - offset;
                scroll.setTranslationY(offset <= 0 ? 0 : Math.max(-height, Math.min(0, translation)));
                lastOffset = offset;
            } catch (Throwable failure) {
                requestClose();
            }
        }

        @Override public void onScrollStateChanged(AbsListView view, int state) {
            try {
                if (state == SCROLL_STATE_IDLE) settleTabs();
            } catch (Throwable failure) {
                requestClose();
            }
        }
    }

    private void settleTabs() {
        float top = scroll.getTranslationY();
        if (top < 0 && top > -grid.getPaddingTop()) {
            scroll.animate().translationY(0).setDuration(120).start();
        }
    }

    private void select(int index, boolean remember) {
        scroll.animate().cancel();
        scroll.setTranslationY(0);
        selected = index;
        if (remember) storage.remember(categories.get(index).key);
        for (int i = 0; i < tabs.getChildCount(); i++) {
            TextView chip = (TextView) tabs.getChildAt(i);
            chip.setSelected(i == index);
            chip.setTextColor(i == index ? colors.cardBackground : colors.primaryText);
            style(chip, i == index ? colors.accent : colors.tileBackground, 18);
        }
        View active = tabs.getChildAt(index);
        scroll.post(() -> safely(() -> scroll.scrollTo(
                active.getLeft() - (scroll.getWidth() - active.getWidth()) / 2, 0)));
        cells.refresh();
        grid.setSelection(0);
    }

    static boolean sensitive(EditorInfo editor) {
        int type = editor.inputType & (InputType.TYPE_MASK_CLASS | InputType.TYPE_MASK_VARIATION);
        return (editor.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
                || type == (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD)
                || type == (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
                || type == (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                || type == (InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
    }

    private void commit(View view, String symbol) {
        InputConnection connection = session.service().getCurrentInputConnection();
        if (connection == null || !session.valid() || !connection.commitText(symbol, 1)) return;
        if (!session.valid()) {
            close();
            return;
        }
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (!sensitive(session.editor())) {
            storage.record(symbol);
            if (RECENT.equals(categories.get(selected).key)) cells.refresh();
        }
        if (!storage.pinned()) close();
    }

    private void safely(Runnable action) {
        try {
            if (root.getParent() != null && session.valid()) action.run();
            else close();
        } catch (Throwable error) {
            close();
        }
    }

    private void requestClose() {
        try { root.post(this::close); } catch (Throwable ignored) { close(); }
    }

    private void close() { GboardFloatingPanelHost.detach(root); }

    private void toggleFavoritesEditor() {
        boolean edit = !star.isSelected();
        star.setSelected(edit);
        int icon = GboardPatchesIcons.STAR_OUTLINED;
        if (edit) icon = GboardPatchesIcons.STAR_FILLED;
        star.setImageDrawable(GboardPatchesIcons.create(icon,
                edit ? colors.accent : colors.primaryText, density()));
        style(star, edit ? colors.jsTileBackground : 0, 20);
        title.setText(text(edit ? R.string.gboard_patches_symbols_edit_favorites
                : R.string.gboard_patches_symbol_tab_custom_symbols));
        cells.refresh();
    }

    private void updatePin() {
        boolean pinned = storage.pinned();
        pin.setSelected(pinned);
        int icon = GboardPatchesIcons.PIN_OUTLINED;
        if (pinned) icon = GboardPatchesIcons.PIN_FILLED;
        pin.setImageDrawable(GboardPatchesIcons.create(icon,
                pinned ? colors.accent : colors.secondaryText, density()));
    }

    private ImageButton button(LinearLayout row, int description, int icon, Runnable callback) {
        ImageButton result = new ImageButton(context);
        result.setContentDescription(text(description));
        result.setImageDrawable(GboardPatchesIcons.create(icon, colors.primaryText, density()));
        style(result, 0, 20);
        result.setOnClickListener(view -> safely(callback));
        row.addView(result, dp(44), dp(44));
        return result;
    }

    private TextView label(String value, int sp) {
        TextView label = new TextView(context);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine();
        label.setTextSize(sp);
        label.setTextColor(colors.primaryText);
        label.setText(value);
        return label;
    }

    private void style(View view, int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(radius));
        shape.setColor(color);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(colors.ripple), shape, null));
    }

    private float density() { return context.getResources().getDisplayMetrics().density; }
    private int dp(int n) { return Math.round(n * density()); }
    private String text(int id) { return GboardSettingsText.packagedOrDefault(context, id, "Custom Symbols"); }

    private final class Cells extends BaseAdapter {
        private List<String> items = List.of();
        private Set<String> stars = Set.of();

        void refresh() {
            pageRevision++;
            Tab tab = categories.get(selected);
            grid.setLongClickable(tab.reorderable && !star.isSelected());
            List<String> favorites = star.isSelected() || FAVORITE.equals(tab.key)
                    ? storage.favorites() : List.of();
            stars = star.isSelected() ? new HashSet<>(favorites) : Set.of();
            items = switch (tab.key) {
                case RECENT -> storage.recents();
                case FAVORITE -> favorites;
                default -> config.symbols(tab.key);
            };
            notifyDataSetChanged();
        }

        void move(int from, int to) {
            if (from == to || from < 0 || to < 0 || from >= items.size() || to >= items.size()) return;
            String key = categories.get(selected).key;
            if (!grid.isLongClickable()) return;
            if (FAVORITE.equals(key)) {
                if (!storage.moveFavorite(items, from, to)) {
                    refresh();
                    return;
                }
            } else {
                List<String> prior = items;
                config.reorder(key, from, to);
                writer.save(key, prior, from, to, () -> root.post(() -> safely(() -> {
                    Toast.makeText(context, text(R.string.gboard_patches_dialog_error_save_failed),
                            Toast.LENGTH_SHORT).show();
                    close();
                })));
            }
            refresh();
        }

        @Override public int getCount() { return items.size(); }
        @Override public String getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View reusable, ViewGroup parent) {
            try {
                return bindCell(position, reusable);
            } catch (Throwable failure) {
                requestClose();
                return new View(context);
            }
        }

        private View bindCell(int position, View reusable) {
            SymbolCell cell = reusable instanceof SymbolCell view ? view : new SymbolCell(context);
            if (reusable == null) {
                cell.setLayoutParams(new GridView.LayoutParams(-1, dp(45)));
            }
            String symbol = getItem(position);
            boolean favorite = stars.contains(symbol);
            cell.setAlpha(1f);
            cell.bind(symbol, favorite ? colors.accent : colors.primaryText);
            style(cell, favorite ? colors.jsTileBackground : colors.tileBackground, 9);
            return cell;
        }
    }

    /** Center the visible glyphs, without reserving a full font line or truncating pairs. */
    private final class SymbolCell extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Rect ink = new Rect();
        private String value;
        private boolean favorite;

        SymbolCell(Context context) {
            super(context);
            paint.setTextSize(128f);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        }

        void bind(String symbol, int color) {
            String key = categories.get(selected).key;
            boolean custom = key.startsWith(GboardCustomSymbolsConfig.GROUP_PREFIX)
                    || RECENT.equals(key) || FAVORITE.equals(key);
            value = custom ? config.display(symbol) : symbol;
            favorite = cells.stars.contains(symbol);
            setContentDescription(favorite ? value + " ★" : value);
            paint.setColor(color);
            paint.getTextBounds(value, 0, value.length(), ink);
            if (ink.isEmpty()) {
                ink.set(0, (int) paint.ascent(), (int) Math.ceil(paint.measureText(value)),
                        (int) paint.descent());
            }
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            try {
                super.onDraw(canvas);
                int padding = dp(4);
                float width = Math.max(1, getWidth() - padding * 2);
                float height = Math.max(1, getHeight() - padding * 2);
                // Very small marks such as a period should still look like punctuation.
                float scale = Math.min(height / paint.getTextSize(), Math.min(
                        width / Math.max(1, ink.width()), height / Math.max(1, ink.height())));
                canvas.save();
                canvas.translate(getWidth() * .5f, getHeight() * .5f);
                canvas.scale(scale, scale);
                canvas.drawText(value, -ink.exactCenterX(), -ink.exactCenterY(), paint);
                canvas.restore();
                if (favorite) {
                    float old = paint.getTextSize();
                    paint.setTextSize(dp(10));
                    canvas.drawText("★", getWidth() - dp(11), dp(10), paint);
                    paint.setTextSize(old);
                }
            } catch (Throwable failure) {
                requestClose();
            }
        }
    }

    /** Own the swipe even when the empty-state label replaces the grid. */
    private final class SwipeArea extends FrameLayout {
        private float x;
        private float y;
        private boolean swiping;
        private int dragRevision;
        private int from = -1;
        private int destination = -1;
        private float fingerX;
        private float fingerY;
        private SymbolCell preview;
        private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Runnable scrollStep = new Runnable() {
            @Override public void run() {
                safely(() -> {
                    if (preview == null || dragRevision != pageRevision || !isAttachedToWindow()) return;
                    int edge = dp(32);
                    int direction = fingerY < tabsBottom() + edge ? -1
                            : fingerY > getHeight() - edge ? 1 : 0;
                    if (direction != 0 && grid.canScrollVertically(direction)) {
                        grid.scrollListBy(dp(5) * direction);
                        updateDropTarget();
                        postOnAnimation(this);
                    }
                });
            }
        };

        SwipeArea(Context context) {
            super(context);
            setClickable(true);
        }

        void startDragAt(View view, int position) {
            if (swiping || !grid.isLongClickable()
                    || cells.getCount() < 2 || position < 0 || preview != null) return;
            dragRevision = pageRevision;
            from = destination = position;
            preview = new SymbolCell(context);
            preview.bind(cells.getItem(position), colors.cardBackground);
            style(preview, colors.accent, 9);
            preview.setElevation(dp(8));
            preview.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(preview, view.getWidth(), view.getHeight());
            preview.setX(view.getLeft());
            preview.setY(Math.max(tabsBottom(), view.getTop() - dp(10)));
            outline.setStyle(Paint.Style.STROKE);
            outline.setStrokeWidth(dp(2));
            outline.setColor(colors.accent);
            invalidate();
        }

        private int tabsBottom() {
            return Math.round(scroll.getY()) + scroll.getHeight();
        }

        private void updateDropTarget() {
            int top = tabsBottom();
            preview.setY(Math.max(top, fingerY - preview.getHeight() - dp(8)));
            float nearest = Float.MAX_VALUE;
            for (int i = 0; i < grid.getChildCount(); i++) {
                View cell = grid.getChildAt(i);
                if (cell.getBottom() <= top) continue;
                float dx = fingerX - cell.getLeft() - cell.getWidth() * .5f;
                float dy = fingerY - cell.getTop() - cell.getHeight() * .5f;
                float distance = dx * dx + dy * dy;
                if (distance < nearest) {
                    destination = grid.getFirstVisiblePosition() + i;
                    nearest = distance;
                }
            }
            invalidate();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            try {
                super.dispatchDraw(canvas);
                if (preview == null) return;
                View target = grid.getChildAt(destination - grid.getFirstVisiblePosition());
                if (target == null) return;
                int pad = dp(1);
                canvas.drawRoundRect(target.getLeft() + pad, target.getTop() + pad,
                        target.getRight() - pad, target.getBottom() - pad, dp(9), dp(9), outline);
            } catch (Throwable failure) {
                requestClose();
            }
        }

        private void finish(boolean drop) {
            removeCallbacks(scrollStep);
            if (preview == null) return;
            settleTabs();
            removeView(preview);
            preview = null;
            int start = from;
            int end = destination;
            from = destination = -1;
            invalidate();
            if (drop && dragRevision == pageRevision) safely(() -> cells.move(start, end));
        }

        @Override protected void onDetachedFromWindow() {
            try { removeCallbacks(scrollStep); } catch (Throwable ignored) { }
            try { super.onDetachedFromWindow(); } catch (Throwable ignored) { }
        }

        private void cancelChild(MotionEvent event) {
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            try {
                super.dispatchTouchEvent(cancel);
            } finally {
                cancel.recycle();
            }
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            try {
                int action = event.getActionMasked();
                if (preview != null) {
                    if (action == MotionEvent.ACTION_DOWN) {
                        finish(false);
                    } else {
                        if (!swiping) {
                            cancelChild(event);
                            swiping = true;
                        }
                        if (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
                            fingerX = event.getX();
                            fingerY = event.getY();
                            preview.setX(fingerX - preview.getWidth() * .5f);
                            updateDropTarget();
                            removeCallbacks(scrollStep);
                            if (action == MotionEvent.ACTION_MOVE) postOnAnimation(scrollStep);
                            else finish(fingerX >= 0 && fingerX < getWidth()
                                    && fingerY >= tabsBottom() && fingerY < getHeight());
                        } else {
                            finish(false);
                        }
                        return true;
                    }
                }
                float dx = event.getX() - x;
                float dy = event.getY() - y;
                if (action == MotionEvent.ACTION_DOWN) {
                    x = event.getX();
                    y = event.getY();
                    swiping = false;
                } else if (action == MotionEvent.ACTION_MOVE && !swiping
                        && Math.abs(dx) > dp(24) && Math.abs(dx) > Math.abs(dy) * 2) {
                    swiping = true;
                    cancelChild(event);
                } else if (action == MotionEvent.ACTION_UP && swiping && Math.abs(dx) > dp(44)) {
                    int direction = (dx < 0) != (getLayoutDirection() == LAYOUT_DIRECTION_RTL) ? 1 : -1;
                    int next = selected + direction;
                    if (next >= 0 && next < categories.size()) safely(() -> select(next, true));
                }
                return swiping || super.dispatchTouchEvent(event);
            } catch (Throwable failure) {
                requestClose(); return true;
            }
        }
    }
}
