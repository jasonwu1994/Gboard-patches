import android.content.Context;
import android.view.inputmethod.EditorInfo;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

final class gzo {
    public final Context c;
    gzo(Context context) { c=context; }
    public wyx a(EditorInfo editorInfo, boolean incognito) { return new wyx(Collections.emptyList()); }
}
final class ojs {
    public final qge c;
    ojs(qge keyboardType) { c=keyboardType; }
}
final class qge {
    public final String m;
    qge(String name) { m=name; }
}
final class wyx extends AbstractList<Object> {
    static int copyCalls;
    private final List<Object> values;
    wyx(Collection<?> input) { values=Collections.unmodifiableList(new ArrayList<Object>(input)); }
    public Object get(int index) { return values.get(index); }
    public int size() { return values.size(); }
    public static wyx n(Collection<?> values) { copyCalls++; return new wyx(values); }
}
