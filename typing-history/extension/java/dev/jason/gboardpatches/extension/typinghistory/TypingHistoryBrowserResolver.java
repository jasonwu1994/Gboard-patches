package dev.jason.gboardpatches.extension.typinghistory;

import android.content.Context;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Knows which package is a browser, and remembers the last domain the
 * AccessibilityService saw — for at most 5 minutes.
 *
 * <p>The IME itself can NEVER see a website URL (EditorInfo has no URL field).
 * The domain only arrives via TypingHistoryAccessibilityService, which reads
 * ONLY the browser's address bar. If that service is off / the browser is
 * unknown, the entry is saved as the browser app with source UNKNOWN — the
 * typed text is still saved, only the site name is missing.
 */
public final class TypingHistoryBrowserResolver {
    private static final long DOMAIN_TTL_MILLIS = 5 * 60 * 1000L;

    /** Browsers whose address-bar id is believed to be "<package>:id/url_bar". */
    private static final Set<String> CHROMIUM_BROWSERS = new HashSet<>(Arrays.asList(
            "com.android.chrome",
            "com.chrome.beta",
            "com.chrome.dev",
            "com.chrome.canary",
            "com.microsoft.emmx",          // Edge
            "com.brave.browser",           // Brave
            "com.opera.browser",           // Opera
            "com.vivaldi.browser",         // Vivaldi
            "com.sec.android.app.sbrowser" // Samsung Internet
    ));

    /** Browsers with a different address-bar id — see DESIGN.md section 9b. */
    private static final Set<String> OTHER_BROWSERS = new HashSet<>(Arrays.asList(
            "org.mozilla.firefox",
            "org.mozilla.focus",
            "com.duckduckgo.mobile.android"
    ));

    private static TypingHistoryBrowserResolver instance;

    public static synchronized TypingHistoryBrowserResolver getInstance() {
        if (instance == null) instance = new TypingHistoryBrowserResolver();
        return instance;
    }

    private String lastDomain;
    private long lastDomainAtMillis;

    private TypingHistoryBrowserResolver() {}

    /** Called ONLY by TypingHistoryAccessibilityService, with a host, never a full URL. */
    public synchronized void onDomainSeen(String host) {
        if (host == null || host.isEmpty()) return;
        // Strip any scheme / path / query if a browser ever hands us more than a host.
        String clean = host.trim().toLowerCase();
        int slash = clean.indexOf('/');
        if (slash >= 0) clean = clean.substring(0, slash);
        int q = clean.indexOf('?');
        if (q >= 0) clean = clean.substring(0, q);
        lastDomain = clean;
        lastDomainAtMillis = System.currentTimeMillis();
    }

    /** Host, or null if nothing was seen in the last 5 minutes. */
    public synchronized String currentDomain() {
        if (lastDomain == null) return null;
        if (System.currentTimeMillis() - lastDomainAtMillis > DOMAIN_TTL_MILLIS) return null;
        return lastDomain;
    }

    public static boolean isBrowserPackage(String packageName) {
        return packageName != null
                && (CHROMIUM_BROWSERS.contains(packageName)
                || OTHER_BROWSERS.contains(packageName));
    }

    /** Chromium-family id pattern — TO-VERIFY on device for every browser but Chrome. */
    public static String addressBarViewId(String packageName) {
        if (CHROMIUM_BROWSERS.contains(packageName)) return packageName + ":id/url_bar";
        return null; // Firefox / Focus / DuckDuckGo: different id, see DESIGN.md 9b.
    }

    public TypingHistoryEntry.SourceType resolveSourceType(Context context, String packageName) {
        if (packageName == null) return TypingHistoryEntry.SourceType.UNKNOWN;
        if (!isBrowserPackage(packageName)) {
            // Heuristic for in-app WebView: the host app is not a browser, but the
            // field type is a web variation. TODO: verify this signal on device.
            return TypingHistoryEntry.SourceType.APP;
        }
        if (!TypingHistoryPreferences.isWebsiteTrackingEnabled(context)) {
            return TypingHistoryEntry.SourceType.UNKNOWN;
        }
        return currentDomain() != null
                ? TypingHistoryEntry.SourceType.WEB
                : TypingHistoryEntry.SourceType.UNKNOWN;
    }
}
