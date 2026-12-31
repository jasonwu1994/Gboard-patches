package dev.jason.gboardpatches.extension.fixtures;

import android.content.Context;
import android.content.res.Resources;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/** A movable keyboard with a separate grip below its content. */
public final class FloatingKeyboardFixture extends FrameLayout {
    public final LinearLayout keys;
    public final View header;

    public FloatingKeyboardFixture(Context context) {
        super(context);
        setTag(".keyboard-base-area");
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column);
        Resources base = context.getResources();
        Resources names = new Resources(base.getAssets(), base.getDisplayMetrics(), base.getConfiguration()) {
            @Override public String getResourceEntryName(int id) {
                if (id == 1001) return "keyboard_holder";
                if (id == 1002) return "keyboard_header_view_holder";
                return super.getResourceEntryName(id);
            }
        };
        keys = new LinearLayout(context) {
            @Override public Resources getResources() { return names; }
        };
        keys.setId(1001);
        keys.setOrientation(LinearLayout.VERTICAL);
        column.addView(keys);
        header = new FrameLayout(context) {
            @Override public Resources getResources() { return names; }
        };
        header.setId(1002);
        keys.addView(header, -1, 44);
        keys.addView(new View(context), -1, 186);
        column.addView(new View(context), -1, 30);
    }

    public void place(FrameLayout host, int x, int y, int width, int height) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(width, height);
        params.leftMargin = x;
        params.topMargin = y;
        host.addView(this, params);
        measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        layout(x, y, x + width, y + height);
    }
}
