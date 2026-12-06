package dev.jason.gboardpatches.extension.typinghistory;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

/**
 * Reads ONLY the browser address bar, so the site name can be remembered.
 *
 * <p>Hard limits, by design:
 * <ul>
 *   <li>Only runs for known browser packages (see TypingHistoryBrowserResolver).</li>
 *   <li>Only looks up the address-bar node by view id (e.g.
 *       {@code com.android.chrome:id/url_bar}). It never walks the page,
 *       never reads page text, never reads password fields in the browser UI.</li>
 *   <li>Throttled: at most one domain update per second.</li>
 *   <li>Only the HOST is kept (e.g. {@code facebook.com}) — never the full URL,
 *       never the query string. See {@link TypingHistoryBrowserResolver#onDomainSeen}.</li>
 *   <li>Does nothing unless the user turned Website Tracking ON in settings
 *       AND enabled this service in Android Settings &gt; Accessibility.</li>
 * </ul>
 * The service must be declared in the manifest with the
 * {@code BIND_ACCESSIBILITY_SERVICE} permission and the config file
 * {@code res/xml/accessibility_service_config.xml} — see the manifest patch.
 */
public final class TypingHistoryAccessibilityService extends AccessibilityService {

    private static final long THROTTLE_MILLIS = 1000L;
    private long lastUpdateMillis;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;
        if (!TypingHistoryPreferences.isWebsiteTrackingEnabled(this)) return;
        String pkg = event.getPackageName().toString();
        if (!TypingHistoryBrowserResolver.isBrowserPackage(pkg)) return;

        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                && type != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) return;

        long now = System.currentTimeMillis();
        if (now - lastUpdateMillis < THROTTLE_MILLIS) return;
        lastUpdateMillis = now;

        String viewId = TypingHistoryBrowserResolver.addressBarViewId(pkg);
        if (viewId == null) return; // Firefox etc.: id differs — TODO, see DESIGN.md 9b.
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        try {
            List<AccessibilityNodeInfo> nodes =
                    root.findAccessibilityNodeInfosByViewId(viewId);
            if (nodes == null || nodes.isEmpty()) return;
            AccessibilityNodeInfo bar = nodes.get(0);
            CharSequence text = bar.getText();
            if (text == null) return;
            // The bar can hold a search query or a page title, not a URL.
            // Only accept strings that look like a host; the resolver strips the rest.
            String host = extractHost(text.toString());
            if (host != null) TypingHistoryBrowserResolver.getInstance().onDomainSeen(host);
        } finally {
            root.recycle();
        }
    }

    /** Accepts "facebook.com", "https://facebook.com/login", rejects plain search text. */
    private static String extractHost(String barText) {
        if (barText == null) return null;
        String s = barText.trim();
        if (s.isEmpty() || s.contains(" ")) return null;
        if (s.startsWith("http://")) s = s.substring("http://".length());
        else if (s.startsWith("https://")) s = s.substring("https://".length());
        int slash = s.indexOf('/');
        if (slash >= 0) s = s.substring(0, slash);
        if (!s.contains(".")) return null;
        return s.toLowerCase();
    }

    @Override
    public void onInterrupt() {
        // Nothing to clean up.
    }
}
