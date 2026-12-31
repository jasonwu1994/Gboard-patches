package dev.jason.gboardpatches.extension.toprowswipe;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Maps generated wrapper frames to the original action and individual global scripts. */
final class QuickJsErrorDetails {
    private static final Pattern LOCATION = Pattern.compile(
            "\\ntop-row-slot\\.js:(\\d{1,9})(:\\d{1,9})?(?=\\n|$)");
    private static final Pattern SECRETS = Pattern.compile(
            "(?i)\\b(authorization|bearer|api[_-]?key|access[_-]?token|password)\\b.*");
    private static final Pattern HTTP_BODY = Pattern.compile("(HTTP \\d{3}):.*");
    private static final int MAX_LENGTH = 512;

    final String message;
    final String globalId;

    private QuickJsErrorDetails(String message, String globalId) {
        this.message = message;
        this.globalId = globalId;
    }

    static QuickJsErrorDetails format(String error, QuickJsGlobals globals, String body, String input) {
        String global = globals.source;
        String globalId = "";
        Matcher frame = LOCATION.matcher(error);
        String location = "";
        StringBuilder callers = new StringBuilder();
        int globalLines = global == null || global.isBlank() ? 0 : lines(global);
        int actionLines = lines(body);
        while (frame.find() && callers.length() < 200) {
            int line = Integer.parseInt(frame.group(1));
            // The wrapper adds one opening line and one more between the sources.
            boolean inGlobal = globalLines > 0 && line <= globalLines + 2;
            int relative = line - (inGlobal || globalLines == 0 ? 1 : globalLines + 2);
            int last = inGlobal ? globalLines : actionLines;
            boolean wrapper = relative < 1 || relative > last;
            if (wrapper && !location.isEmpty()) {
                continue;
            }
            String column = !wrapper && frame.group(2) != null ? frame.group(2) : "";
            int localLine = Math.max(1, Math.min(last, relative));
            String file = "Action";
            if (inGlobal) {
                for (QuickJsGlobals.Script script : globals.scripts) {
                    if (!script.enabled || script.code.isBlank()) continue;
                    int count = lines(script.code);
                    if (localLine <= count + 1) {
                        file = redact(script.name, 80);
                        localLine = Math.min(count, localLine);
                        if (globalId.isEmpty()) globalId = script.id;
                        break;
                    }
                    localLine -= count + 1;
                }
            }
            String position = file + ".js:" + localLine + column;
            if (location.isEmpty()) {
                location = position + "\n";
            } else {
                callers.append('\n').append(position);
            }
        }
        // Retain a single message line. A script can put its input into a thrown value.
        int end = error.indexOf('\n');
        String message = end < 0 ? error : error.substring(0, end);
        if (input != null && !input.isEmpty()) {
            int newline = input.indexOf('\n');
            String first = newline < 0 ? input : input.substring(0, newline);
            if (message.equals(first)) {
                message = "…";
            } else if (!first.isEmpty() && first.length() < 4 && message.endsWith(": " + first)) {
                message = message.substring(0, message.length() - first.length()) + "…";
            } else if (first.length() >= 4) {
                message = message.replace(first, "…");
                // The native error buffer is bounded in UTF-8 bytes. Its final character
                // can be truncated, so the full input need not be present in the message.
                int endOfText = message.endsWith("\uFFFD") ? message.length() - 1 : message.length();
                for (int start = Math.max(0, endOfText - first.length()); start <= endOfText - 4; start++) {
                    if (message.regionMatches(start, first, 0, endOfText - start)) {
                        message = message.substring(0, start) + "…";
                        break;
                    }
                }
            }
        }
        message = redact(message, MAX_LENGTH - location.length() - callers.length());
        return new QuickJsErrorDetails(location + message + callers, globalId);
    }

    static String redact(String text, int limit) {
        String line = text.replace('\r', ' ').replace('\n', ' ')
                .replace('\u0085', ' ').replace('\u2028', ' ').replace('\u2029', ' ').trim();
        line = HTTP_BODY.matcher(line).replaceFirst("$1");
        line = SECRETS.matcher(line).replaceFirst("$1 …");
        if (line.length() <= limit) return line;
        int end = limit - 1;
        if (end > 0 && Character.isHighSurrogate(line.charAt(end - 1))) end--;
        return line.substring(0, end) + "…";
    }

    static String preview(String message) {
        int second = message.indexOf('\n', message.indexOf('\n') + 1);
        return second < 0 ? message : message.substring(0, second);
    }

    private static int lines(String text) {
        int count = 1;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r' || c == '\u2028' || c == '\u2029'
                    || (c == '\n' && (i == 0 || text.charAt(i - 1) != '\r'))) {
                count++;
            }
        }
        return count;
    }
}
