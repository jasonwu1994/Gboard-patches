import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class muy {
    public android.graphics.drawable.Icon c;
    public String d;
    public wze e;
    private String q;
    private int r;
    private final Map<String, wze.Action> testActions = new LinkedHashMap<>();

    public muy() {}
    public final void l(String token) { q = Objects.requireNonNull(token); }
    public final void i(int icon) { r = icon; }
    public final void q(Runnable callback) { testActions.put("PRESS", new wze.Action(callback)); }
    public final mvd a() {
        e = wze.testSnapshot(testActions);
        return new mvd(Objects.requireNonNull(q), r, d, e);
    }
}
