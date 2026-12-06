package dev.jason.gboardpatches.extension.typinghistory;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;

/**
 * Reads ONLY the browser address bar, so the site name can be remembered.
 *
 * <p>Hard limits, by design:
 * <ul>
 *   <li>Only runs for known browser packages (see TypingHistoryBrowserResolver:
 *       40 packages — Chromium, Firefox, WebView-based and others).</li>
 *   <li>Only looks for an address-bar node, by view id first, then by a
 *       bounded breadth-first shell walk (max 80 shell nodes, max depth 12)
 *       that NEVER descends into page content — WebView, WebContents,
 *       compositor_view_holder / web_contents nodes are refused. It never
 *       reads page text, never reads password fields in the browser UI.</li>
 *   <li>The bar may live in a separate toolbar window, so every window
 *       belonging to the browser package is checked, not just the active
 *       root (FLAG_RETRIEVE_INTERACTIVE_WINDOWS).</li>
 *   <li>Throttled: at most one domain update per second.</li>
 *   <li>Only the HOST is kept (e.g. {@code facebook.com}) — never the full
 *       URL, never the query string. See
 *       {@link TypingHistoryBrowserResolver#normalizeHost}.</li>
 *   <li>Typing is not visiting: an unfocused bar, or a bar whose text has a
 *       path/breadcrumb, is the open page. A focused bare host is only
 *       accepted after it has sat unchanged for 300 ms (settle rule) — a
 *       suggestion the user never picked must not become a saved site.</li>
 *   <li>Private tabs are never saved: if the toolbar shell mentions
 *       incognito / private / secret, the reading is dropped (heuristic —
 *       browsers do not expose a private-mode flag to Accessibility, so
 *       this is best-effort; the IME side also never saves incognito text).</li>
 *   <li>Does nothing unless the user turned Website Tracking ON in settings
 *       AND enabled this service in Android Settings &gt; Accessibility.</li>
 * </ul>
 * The service must be declared in the manifest with the
 * {@code BIND_ACCESSIBILITY_SERVICE} permission and the config file
 * {@code res/xml/accessibility_service_config.xml} — see the manifest patch.
 */
public final class TypingHistoryAccessibilityService extends AccessibilityService {

    private static final long THROTTLE_MILLIS = 1000L;
    private static final long FOCUSED_COMMIT_MILLIS = 300L;
    private static final int MAX_SHELL_NODES = 80;
    private static final int MAX_WALK_DEPTH = 12;

    private long lastUpdateMillis;
    private String pendingHost;
    private long pendingHostSinceMillis;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;
        if (!TypingHistoryPreferences.isWebsiteTrackingEnabled(this)) return;
        String pkg = event.getPackageName().toString();
        if (!TypingHistoryBrowserResolver.isBrowserPackage(pkg)) return;

        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                && type != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
                && type != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return;

        long now = System.currentTimeMillis();
        if (now - lastUpdateMillis < THROTTLE_MILLIS) return;
        // A focused bare host that just appeared may be a keystroke or a
        // highlighted suggestion — give it 300 ms to settle, and re-check
        // on the next event instead of saving it immediately.
        if (pendingHost != null && now - pendingHostSinceMillis >= FOCUSED_COMMIT_MILLIS) {
            TypingHistoryBrowserResolver.getInstance().onDomainSeen(pendingHost);
            pendingHost = null;
            lastUpdateMillis = now;
            return;
        }
        if (pendingHost != null && now - pendingHostSinceMillis < FOCUSED_COMMIT_MILLIS) return;
        lastUpdateMillis = now;

        String host = readAddressBarHost(pkg, event);
        if (host == null) return;
        // Focused bare host: hold it for the settle rule, do not save yet.
        if (isFocusedBareHost(event, host)) {
            pendingHost = host;
            pendingHostSinceMillis = now;
            return;
        }
        pendingHost = null;
        TypingHistoryBrowserResolver.getInstance().onDomainSeen(host);
    }

    /** True when the event's source node is the focused address bar and the text is a bare host. */
    private boolean isFocusedBareHost(AccessibilityEvent event, String host) {
        if (event.getEventType() != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) return false;
        AccessibilityNodeInfo source = event.getSource();
        if (source == null) return false;
        try {
            return source.isFocused()
                    && !TypingHistoryBrowserResolver.barShowsPage(source.getText() == null
                            ? null : source.getText().toString());
        } finally {
            source.recycle();
        }
    }

    /** Returns a host, or null. Never reads page content. */
    private String readAddressBarHost(String pkg, AccessibilityEvent event) {
        // 1) Direct lookup by the browser's known view ids, in every window
        //    of this browser package (the omnibox often lives in its own
        //    toolbar window, not the active window).
        for (AccessibilityNodeInfo root : browserWindows(pkg)) {
            if (root == null) continue;
            try {
                if (isPrivateShell(root)) return null;
                for (String viewId : TypingHistoryBrowserResolver.addressBarViewIds(pkg)) {
                    List<AccessibilityNodeInfo> nodes =
                            root.findAccessibilityNodeInfosByViewId(viewId);
                    if (nodes == null) continue;
                    for (AccessibilityNodeInfo bar : nodes) {
                        try {
                            String host = hostFromBar(bar);
                            if (host != null) return host;
                        } finally {
                            bar.recycle();
                        }
                    }
                }
            } finally {
                root.recycle();
            }
        }
        // 2) Bounded shell walk: match any known address-bar id suffix, never
        //    entering page content. Covers browsers whose exact id was not
        //    listed, and renames after a browser update.
        for (AccessibilityNodeInfo root : browserWindows(pkg)) {
            if (root == null) continue;
            try {
                String host = walkShellForAddressBar(root);
                if (host != null) return host;
            } finally {
                root.recycle();
            }
        }
        return null;
    }

    /** All window roots belonging to this browser package. Caller recycles each. */
    private List<AccessibilityNodeInfo> browserWindows(String pkg) {
        java.util.ArrayList<AccessibilityNodeInfo> roots = new java.util.ArrayList<>();
        AccessibilityNodeInfo active = getRootInActiveWindow();
        if (active != null) roots.add(active);
        List<AccessibilityNodeInfo> windows = getWindows();
        if (windows != null) {
            for (AccessibilityNodeInfo w : windows) {
                if (w == null) continue;
                AccessibilityNodeInfo root = w.getRoot();
                if (root != null && pkg.equals(
                        root.getPackageName() == null ? null : root.getPackageName().toString())) {
                    roots.add(root);
                }
                w.recycle();
            }
        }
        return roots;
    }

    /** Host from one address-bar node, or null if its text is not a host. */
    private static String hostFromBar(AccessibilityNodeInfo bar) {
        if (bar == null) return null;
        CharSequence text = bar.getText();
        if (text == null) return null;
        return TypingHistoryBrowserResolver.normalizeHost(text.toString());
    }

    /**
     * Breadth-first walk of the toolbar shell only. Refuses to enter page
     * content (WebView / WebContents / compositor nodes) and stops after
     * MAX_SHELL_NODES nodes / MAX_WALK_DEPTH depth.
     */
    private String walkShellForAddressBar(AccessibilityNodeInfo root) {
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        ArrayDeque<Integer> depths = new ArrayDeque<>();
        queue.add(root);
        depths.add(0);
        int visited = 0;
        while (!queue.isEmpty()) {
            AccessibilityNodeInfo node = queue.poll();
            Integer depth = depths.poll();
            if (node == null || depth == null) continue;
            visited++;
            if (visited > MAX_SHELL_NODES) {
                node.recycle();
                break;
            }
            try {
                if (isPageContent(node)) continue;
                String viewId = node.getViewIdResourceName();
                if (viewId != null) {
                    String suffix = viewId.substring(viewId.lastIndexOf('/') + 1);
                    if (TypingHistoryBrowserResolver.ADDRESS_BAR_ID_SUFFIXES.contains(suffix)) {
                        String host = hostFromBar(node);
                        if (host != null) return host;
                    }
                }
                if (depth >= MAX_WALK_DEPTH) continue;
                for (int i = 0; i < node.getChildCount(); i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) {
                        queue.add(child);
                        depths.add(depth + 1);
                    }
                }
            } finally {
                // The root passed in is recycled by the caller; children
                // taken from the queue are recycled here. Do not recycle the
                // root twice — it is the first element polled.
                if (node != root) node.recycle();
            }
        }
        return null;
    }

    private static boolean isPageContent(AccessibilityNodeInfo node) {
        String cls = node.getClassName() == null ? "" : node.getClassName().toString();
        if (cls.toLowerCase(Locale.ROOT).contains("webview")) return true;
        if (cls.toLowerCase(Locale.ROOT).contains("webcontents")) return true;
        String id = node.getViewIdResourceName() == null ? "" : node.getViewIdResourceName();
        return id.endsWith("/compositor_view_holder") || id.endsWith("/web_contents");
    }

    /**
     * Best-effort private-mode check on the toolbar shell only: if any shell
     * node mentions incognito / private / secret, drop the reading. This
     * never inspects page content, and it is a heuristic — browsers expose
     * no private-mode flag to Accessibility.
     */
    private boolean isPrivateShell(AccessibilityNodeInfo root) {
        // Seed the queue with the root's children (the root itself is
        // recycled by the caller, never here).
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        for (int i = 0; i < root.getChildCount(); i++) {
            AccessibilityNodeInfo child = root.getChild(i);
            if (child != null) queue.add(child);
        }
        int visited = 0;
        while (!queue.isEmpty() && visited < 40) {
            AccessibilityNodeInfo node = queue.poll();
            if (node == null) continue;
            visited++;
            try {
                if (isPageContent(node)) continue;
                CharSequence text = node.getText();
                CharSequence desc = node.getContentDescription();
                if (mentionsPrivate(text) || mentionsPrivate(desc)) return true;
                for (int i = 0; i < node.getChildCount(); i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) queue.add(child);
                }
            } finally {
                node.recycle();
            }
        }
        return false;
    }

    private static boolean mentionsPrivate(CharSequence s) {
        if (s == null) return false;
        String lower = s.toString().toLowerCase(Locale.ROOT);
        return lower.contains("incognito") || lower.contains("private")
                || lower.contains("secret mode") || lower.contains("secret tab");
    }

    @Override
    public void onInterrupt() {
        // Nothing to clean up.
    }
}
