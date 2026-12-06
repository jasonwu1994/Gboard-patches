package dev.jason.gboardpatches.extension.typinghistory;

import android.content.Context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Knows which package is a browser, and remembers the last domain the
 * AccessibilityService saw — for at most 5 minutes.
 *
 * <p>The IME itself can NEVER see a website URL (EditorInfo has no URL field).
 * The domain only arrives via TypingHistoryAccessibilityService, which reads
 * ONLY the browser's address bar. If that service is off / the browser is
 * unknown, the entry is saved as the browser app with source UNKNOWN — the
 * typed text is still saved, only the site name is missing.
 *
 * <p>Browser table — data-driven, one entry per package. View-id suffixes are
 * tried in order by the service. Status per browser is in DESIGN.md section
 * 9b: VERIFIED means a public source names that exact id for that browser
 * (Chromium {@code url_bar}, Firefox {@code mozac_browser_toolbar_url_view},
 * Opera {@code url_field}, Samsung {@code location_bar_edit_text},
 * DuckDuckGo {@code omnibarTextInput}, Brave {@code url_bar}); every other
 * id is TO-VERIFY on device — it is a Chromium-pattern / generic-set guess
 * that the service tries, never a claim that it was seen working. Package
 * names are from Mozilla's {@code Browsers.kt} KnownBrowser list and the
 * Play-store listings cited in DESIGN.md 9b, except where noted.
 *
 * <p>Generic fallback: any package whose address-bar id ends in one of
 * {@link #ADDRESS_BAR_ID_SUFFIXES} is accepted by the bounded shell walk in
 * the service, so a browser added later only needs a package entry here.
 */
public final class TypingHistoryBrowserResolver {
    private static final long DOMAIN_TTL_MILLIS = 5 * 60 * 1000L;

    /** View-id suffixes the service accepts as an address bar (ReClaim set). */
    public static final List<String> ADDRESS_BAR_ID_SUFFIXES = Collections.unmodifiableList(
            Arrays.asList("url_bar", "url_bar_title", "url_bar_edit_text",
                    "location_bar_edit_text", "mozac_browser_toolbar_url_view",
                    "omnibarTextInput", "url_field", "address_bar_edit_text",
                    "origin_bar"));

    public enum Family { CHROMIUM, FIREFOX, WEBVIEW, OTHER }

    public static final class BrowserConfig {
        public final String packageName;
        public final String displayName;
        public final Family family;
        /** View-id suffixes, in try order. Full id = package + ":id/" + suffix. */
        public final List<String> viewIdSuffixes;
        /** True only if a public source names this exact id for this browser. */
        public final boolean idVerified;

        BrowserConfig(String pkg, String name, Family family,
                boolean idVerified, String... suffixes) {
            this.packageName = pkg;
            this.displayName = name;
            this.family = family;
            this.idVerified = idVerified;
            this.viewIdSuffixes = Collections.unmodifiableList(Arrays.asList(suffixes));
        }
    }

    // Chromium family — url_bar is the Chromium omnibox id (Chromium source:
    // chrome/android/java/res/layout/url_bar.xml, android:id="@+id/url_bar").
    // Verified only for Chrome/Brave; the rest share the Chromium layout, so
    // the same suffix is tried but marked TO-VERIFY in DESIGN.md 9b.
    private static final List<BrowserConfig> CONFIGS = new ArrayList<>();
    static {
        add("com.android.chrome", "Chrome", Family.CHROMIUM, true, "url_bar");
        add("com.chrome.beta", "Chrome Beta", Family.CHROMIUM, false, "url_bar");
        add("com.chrome.dev", "Chrome Dev", Family.CHROMIUM, false, "url_bar");
        add("com.chrome.canary", "Chrome Canary", Family.CHROMIUM, false, "url_bar");
        add("com.google.android.apps.chrome", "Chrome (local build)",
                Family.CHROMIUM, false, "url_bar");
        add("org.chromium.chrome", "Chromium", Family.CHROMIUM, false, "url_bar");
        add("com.microsoft.emmx", "Edge", Family.CHROMIUM, false, "url_bar");
        add("com.microsoft.emmx.canary", "Edge Canary", Family.CHROMIUM, false, "url_bar");
        add("com.brave.browser", "Brave", Family.CHROMIUM, true, "url_bar");
        add("com.brave.browser_beta", "Brave Beta", Family.CHROMIUM, false, "url_bar");
        add("com.opera.browser", "Opera", Family.CHROMIUM, true, "url_field", "url_bar");
        add("com.opera.browser.beta", "Opera Beta", Family.CHROMIUM, false,
                "url_field", "url_bar");
        add("com.opera.mini.native", "Opera Mini", Family.CHROMIUM, false,
                "url_field", "url_bar", "address_bar_edit_text");
        add("com.opera.mini.native.beta", "Opera Mini Beta", Family.CHROMIUM, false,
                "url_field", "url_bar", "address_bar_edit_text");
        add("com.opera.gx", "Opera GX", Family.CHROMIUM, false, "url_field", "url_bar");
        add("com.vivaldi.browser", "Vivaldi", Family.CHROMIUM, false, "url_bar");
        // Samsung: location_bar_edit_text is the id named in public
        // Accessibility examples for com.sec.android.app.sbrowser; url_bar is
        // tried second in case a version renames it.
        add("com.sec.android.app.sbrowser", "Samsung Internet", Family.CHROMIUM, true,
                "location_bar_edit_text", "url_bar");
        add("com.sec.android.app.sbrowser.beta", "Samsung Internet Beta",
                Family.CHROMIUM, false, "location_bar_edit_text", "url_bar");
        add("com.kiwibrowser.browser", "Kiwi Browser", Family.CHROMIUM, false, "url_bar");
        add("com.yandex.browser", "Yandex Browser", Family.CHROMIUM, false, "url_bar");
        add("com.naver.whale", "Naver Whale", Family.CHROMIUM, false, "url_bar");
        add("com.ecosia.android", "Ecosia", Family.CHROMIUM, false, "url_bar");
        add("com.UCMobile.intl", "UC Browser", Family.CHROMIUM, false,
                "url_bar", "address_bar_edit_text");
        add("com.uc.browser.en", "UC Mini", Family.CHROMIUM, false,
                "url_bar", "address_bar_edit_text");
        // Firefox family — mozac_browser_toolbar_url_view is the Fenix
        // toolbar id (Bugzilla 1813450 / 1948000, MacroDroid examples).
        // Verified only for release Firefox; Beta/Nightly/Focus share the
        // same Mozilla-components toolbar, so the same suffix is tried.
        add("org.mozilla.firefox", "Firefox", Family.FIREFOX, true,
                "mozac_browser_toolbar_url_view", "mozac_browser_toolbar_edit_url_view");
        add("org.mozilla.firefox_beta", "Firefox Beta", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view", "mozac_browser_toolbar_edit_url_view");
        add("org.mozilla.fenix", "Firefox Nightly", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view", "mozac_browser_toolbar_edit_url_view");
        add("org.mozilla.fennec_fdroid", "Firefox (F-Droid)", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view");
        add("org.mozilla.fennec_aurora", "Firefox Aurora", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view");
        add("org.mozilla.fennec", "Firefox (Fennec)", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view");
        add("org.mozilla.rocket", "Firefox Lite", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view");
        add("org.mozilla.focus", "Firefox Focus", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view");
        add("org.mozilla.focus.beta", "Firefox Focus Beta", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view");
        add("org.mozilla.focus.nightly", "Firefox Focus Nightly", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view");
        add("org.mozilla.focus.debug", "Firefox Focus (debug)", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view");
        add("org.torproject.torbrowser_alpha", "Tor Browser", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view");
        add("io.github.forkmaintainers.iceraven", "Iceraven", Family.FIREFOX, false,
                "mozac_browser_toolbar_url_view");
        // WebView-based / other engines — no Chromium/Firefox toolbar id is
        // known; the generic bounded shell walk tries the ADDRESS_BAR set.
        add("com.duckduckgo.mobile.android", "DuckDuckGo", Family.WEBVIEW, true,
                "omnibarTextInput", "url_bar");
        add("mark.via.gp", "Via Browser", Family.WEBVIEW, false,
                "address_bar_edit_text", "url_field", "url_bar");
        add("com.mycompany.app.soulbrowser", "Soul Browser", Family.WEBVIEW, false,
                "address_bar_edit_text", "url_field", "url_bar");
        add("de.baumann.browser", "FOSS Browser", Family.WEBVIEW, false,
                "address_bar_edit_text", "url_field", "url_bar");
        add("com.android.browser", "Internet Browser", Family.WEBVIEW, false,
                "url_bar", "address_bar_edit_text");
        add("mobi.mgeek.TunnyBrowser", "Dolphin Browser", Family.OTHER, false,
                "url_bar", "address_bar_edit_text");
        add("org.adblockplus.browser", "Adblock Browser", Family.CHROMIUM, false, "url_bar");
    }

    private static void add(String pkg, String name, Family family,
            boolean idVerified, String... suffixes) {
        CONFIGS.add(new BrowserConfig(pkg, name, family, idVerified, suffixes));
    }

    private static final Map<String, BrowserConfig> BY_PACKAGE = new HashMap<>();
    static {
        for (BrowserConfig c : CONFIGS) BY_PACKAGE.put(c.packageName, c);
    }

    public static List<BrowserConfig> allConfigs() {
        return Collections.unmodifiableList(CONFIGS);
    }

    public static BrowserConfig configFor(String packageName) {
        return packageName == null ? null : BY_PACKAGE.get(packageName);
    }

    public static boolean isBrowserPackage(String packageName) {
        return configFor(packageName) != null;
    }

    /** Display name for the list card ("Chrome", "Firefox", …); null if unknown. */
    public static String displayNameForPackage(String packageName) {
        BrowserConfig c = configFor(packageName);
        return c == null ? null : c.displayName;
    }

    /** Full view ids to try, in order, for this package. Empty if unknown. */
    public static List<String> addressBarViewIds(String packageName) {
        BrowserConfig c = configFor(packageName);
        if (c == null) return Collections.emptyList();
        List<String> ids = new ArrayList<>();
        for (String suffix : c.viewIdSuffixes) ids.add(packageName + ":id/" + suffix);
        return ids;
    }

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
        lastDomain = normalizeHost(host);
        if (lastDomain == null) return;
        lastDomainAtMillis = System.currentTimeMillis();
    }

    /** Host, or null if nothing was seen in the last 5 minutes. */
    public synchronized String currentDomain() {
        if (lastDomain == null) return null;
        if (System.currentTimeMillis() - lastDomainAtMillis > DOMAIN_TTL_MILLIS) return null;
        return lastDomain;
    }

    /**
     * Normalises address-bar text to a host only — ReClaim-style: strip the
     * scheme, any {@code user@} prefix and a leading {@code www.}, then cut
     * at the first delimiter ({@code / \ ? # :} whitespace, breadcrumb
     * {@code › ‹ » « ❯ > <}, {@code | · • ／}). Returns null for anything that
     * is not a host (search query, page title, blank, no dot). Never returns
     * a path, query or fragment.
     */
    public static String normalizeHost(String barText) {
        if (barText == null) return null;
        String s = barText.trim().toLowerCase();
        if (s.isEmpty()) return null;
        if (s.startsWith("http://")) s = s.substring("http://".length());
        else if (s.startsWith("https://")) s = s.substring("https://".length());
        int at = s.lastIndexOf('@');
        if (at >= 0) s = s.substring(at + 1);
        if (s.startsWith("www.")) s = s.substring("www.".length());
        int end = s.length();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '/' || c == '\\' || c == '?' || c == '#' || c == ':'
                    || Character.isWhitespace(c) || c == '>' || c == '<'
                    || c == '›' || c == '‹' || c == '»' || c == '«' || c == '❯'
                    || c == '|' || c == '·' || c == '•' || c == '／') {
                end = i;
                break;
            }
        }
        s = s.substring(0, end);
        if (s.isEmpty() || !s.contains(".")) return null;
        if (s.startsWith(".") || s.endsWith(".")) return null;
        return s;
    }

    /**
     * True when the bar text already shows a visited page — it has a path,
     * query, fragment or breadcrumb delimiter. A focused bare host (just
     * typed, no delimiter) is NOT a visit yet; see the service's settle rule.
     */
    public static boolean barShowsPage(String barText) {
        if (barText == null) return false;
        String s = barText.trim();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '/' || c == '\\' || c == '?' || c == '#' || c == '／'
                    || c == '›' || c == '‹' || c == '»' || c == '«' || c == '❯'
                    || c == '>' || c == '<') return true;
        }
        return false;
    }

    public TypingHistoryEntry.SourceType resolveSourceType(Context context, String packageName) {
        if (packageName == null) return TypingHistoryEntry.SourceType.UNKNOWN;
        BrowserConfig config = configFor(packageName);
        if (config == null) {
            // Heuristic for in-app WebView: the host app is not a browser, but the
            // field type is a web variation. TODO: verify this signal on device.
            return TypingHistoryEntry.SourceType.APP;
        }
        if (!TypingHistoryPreferences.isWebsiteTrackingEnabled(context)) {
            return TypingHistoryEntry.SourceType.UNKNOWN;
        }
        // Chrome Custom Tabs run inside the host browser's package, so they
        // resolve as WEB here; the Capture side marks CUSTOM_TAB when the
        // field came from a Custom Tab activity (TODO: verify activity name).
        return currentDomain() != null
                ? TypingHistoryEntry.SourceType.WEB
                : TypingHistoryEntry.SourceType.UNKNOWN;
    }
}
