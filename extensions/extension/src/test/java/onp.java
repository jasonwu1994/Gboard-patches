/** Flag value source layers, in the shape the flag carrier snapshot records. */
public enum onp {
    DEFAULT(0),
    PHENOTYPE(1),
    OVERRIDE(4),
    HERMETRIC_OVERRIDE(5);

    public final int h;

    onp(int h) {
        this.h = h;
    }
}
