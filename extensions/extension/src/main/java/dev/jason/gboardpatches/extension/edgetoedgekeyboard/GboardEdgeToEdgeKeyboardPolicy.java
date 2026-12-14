package dev.jason.gboardpatches.extension.edgetoedgekeyboard;

/**
 * Restores the released edge-to-edge keyboard values on patched builds.
 *
 * <p>Patched builds do not receive remote Phenotype configuration, so
 * {@code auto_edge_to_edge_keyboard} keeps its disabled baked default. On Android 15 and later the
 * display cutout module then leaves the keyboard window outside the camera cutout in landscape,
 * which shows the app behind the keyboard in a strip beside the cutout. Released Gboard receives
 * {@code true} together with an app list that excludes Chrome; this policy restores both values.
 * Android 14 and earlier never read the flag, so the policy changes nothing there.
 */
public final class GboardEdgeToEdgeKeyboardPolicy {
    public static final String AUTO_EDGE_TO_EDGE_FLAG = "auto_edge_to_edge_keyboard";
    public static final String APP_LIST_FLAG = "edge_to_edge_app_list";

    /** The baked default: every app. */
    static final String BAKED_APP_LIST = "*";
    /** The released value: every app except Chrome. */
    public static final String RELEASED_APP_LIST = "-com.android.chrome";

    private GboardEdgeToEdgeKeyboardPolicy() {
    }

    public static boolean isTargetFlagName(String flagName) {
        return AUTO_EDGE_TO_EDGE_FLAG.equals(flagName) || APP_LIST_FLAG.equals(flagName);
    }

    /**
     * Turns the Boolean on, and replaces only the baked app list so a list that Gboard received
     * still wins. A value of another type is never touched.
     */
    public static Object apply(String flagName, Object originalResult) {
        if (AUTO_EDGE_TO_EDGE_FLAG.equals(flagName)) {
            return Boolean.FALSE.equals(originalResult) ? Boolean.TRUE : originalResult;
        }
        if (APP_LIST_FLAG.equals(flagName)) {
            return BAKED_APP_LIST.equals(originalResult) ? RELEASED_APP_LIST : originalResult;
        }
        return originalResult;
    }

    /** Flag getter entry: any failure keeps the stock value. */
    public static Object applyFlagValue(String flagName, Object currentResult) {
        try {
            return apply(flagName, currentResult);
        } catch (Throwable unavailable) {
            return currentResult;
        }
    }
}
