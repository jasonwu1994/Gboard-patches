import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

class frc {
    public final frd a;
    frc(frd owner) { a = owner; }
    public Object call() { return null; }
}

class frd {
    public final Context b;
    frd(Context context) { b = context; }
}

class fsl {
    static long primaryTimestamp;
    static long cleanupFailureId = Long.MIN_VALUE;
    static final List<String> events = new ArrayList<>();
    public final Context b;
    public final boolean e;
    public final AtomicInteger f;

    fsl(Context context, boolean disabled, int count) {
        b = context;
        e = disabled;
        f = new AtomicInteger(count);
    }

    public static long a(Context context) { return primaryTimestamp; }

    private Cursor A(Uri uri, int itemType) {
        return b.getContentResolver().query(uri, null, "item_type = ?",
                new String[] { Integer.toString(itemType) }, "timestamp DESC");
    }

    private void B(Cursor cursor) {
        long id = cursor.getLong(cursor.getColumnIndexOrThrow("_id"));
        if (id == cleanupFailureId) {
            events.add("cleanup-failed:" + id);
            throw new IllegalStateException("cleanup failed for " + id);
        }
        events.add("cleanup:" + id);
    }

    public void h() {}
}

class jx {
    public final List<Integer> removed = new ArrayList<>();
    public void n(int position) { removed.add(Integer.valueOf(position)); }
}

class fsc extends jx {
    public final Context e;
    public final List<Object> n;
    public int o;
    public int p;
    public int z;
    public int refreshCount;

    fsc(Context context, List<Object> items, int recentCount, int specialCount) {
        e = context;
        n = items;
        o = recentCount;
        z = specialCount;
    }

    public void F() {}
    public void p(ku holder, int position) {}
    // Like the target, the refresh recounts the recent, pinned and special sections.
    private void R() {
        refreshCount++;
        int recent = n.indexOf(fqz.a);
        int pinned = n.indexOf(fqz.b);
        int special = n.indexOf(fqz.c);
        if (recent < 0 || pinned < recent || special < pinned) return;
        o = pinned - recent - 1;
        p = special - pinned - 1;
        z = n.size() - special - 1;
    }
}

class ku {}

class fsa extends ku {
    public final TextView t;
    fsa(TextView textView) { t = textView; }
}

class frb {
    public String a;
    public final int c;
    public final boolean h;

    frb(int itemType) {
        this(itemType, false);
    }

    frb(int itemType, boolean sensitive) {
        a = "";
        c = itemType;
        h = sensitive;
    }
}

class fqz {
    public static final fqz a = new fqz(-1L, new j$.time.Instant(0L), 0, false, false);
    public static final fqz b = new fqz(-2L, new j$.time.Instant(0L), 0, false, false);
    public static final fqz c = new fqz(-3L, new j$.time.Instant(0L), 2, false, true);

    public final long d;
    public final j$.time.Instant e;
    public final frb g;
    private final boolean pinned;
    private final boolean special;

    fqz(long id, j$.time.Instant timestamp, int itemType, boolean isPinned,
            boolean isSpecial) {
        this(id, timestamp, itemType, isPinned, isSpecial, false);
    }

    fqz(long id, j$.time.Instant timestamp, int itemType, boolean isPinned,
            boolean isSpecial, boolean sensitive) {
        d = id;
        e = timestamp;
        g = new frb(itemType, sensitive);
        pinned = isPinned;
        special = isSpecial;
    }

    public boolean m() { return g.h; }
    public boolean n() { return pinned; }
    public boolean o() { return special; }
}

class fsg {
    static final List<Object> items = new ArrayList<>();
    static final List<String> events = fsl.events;
    static final Uri URI = Uri.parse("content://clipboard1803/items");

    public static Uri d(Context context, int type, long id) { return URI; }

    public static List<Object> j(Context context, String selection, String[] selectionArgs,
            String sortOrder) {
        long timestamp = selectionArgs == null || selectionArgs.length == 0
                ? Long.MIN_VALUE : Long.parseLong(selectionArgs[0]);
        List<Object> result = new ArrayList<>();
        for (Object item : items) {
            fqz clip = (fqz) item;
            long value = clip.e.toEpochMilli();
            if ("timestamp = ?".equals(selection)) {
                if (value == timestamp) result.add(item);
            } else if (clip.n() || clip.o() || value >= timestamp) {
                result.add(item);
            }
        }
        result.sort(Comparator.comparingLong((Object value) ->
                ((fqz) value).e.toEpochMilli()).reversed());
        return result;
    }

    public static void h(Context context, List<Long> ids) {
        for (Long id : ids) {
            events.add("delete:" + id);
            context.getContentResolver().delete(URI, "_id = ?",
                    new String[] { Long.toString(id.longValue()) });
        }
    }
}

class cgm {
    static long lastVisibleTimestamp;
    public long m(int key, long defaultValue) { return lastVisibleTimestamp; }
    public void s(int key, long value) { lastVisibleTimestamp = value; }
}

class qzm extends cgm {
    public static qzm I(Context context) { return new qzm(); }
}

class AbstractKeyboard1803Stub extends com.google.android.libraries.inputmethod.keyboard.impl.AbstractKeyboard {
    public final Object y;
    AbstractKeyboard1803Stub(Context context, Object shadow) {
        super(context);
        y = shadow;
    }
}

class ClipboardKeyboard1803Stub extends AbstractKeyboard1803Stub {
    ClipboardKeyboard1803Stub(Context context, Object shadow) {
        super(context, shadow);
    }
}
