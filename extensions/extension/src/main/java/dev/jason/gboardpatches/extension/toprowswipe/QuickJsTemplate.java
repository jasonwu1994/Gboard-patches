package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** One source for the library, linked reference pages, trials and editable action drafts. */
final class QuickJsTemplate {
    final int id;
    final int category;
    final String title;
    final String summary;
    final String code;
    final String sample;
    final boolean autoInput;
    final int timeoutMs;
    final List<String> apis;

    private QuickJsTemplate(Context context, int category, int titleId, int summaryId,
            String code, String sample, boolean autoInput, int timeoutMs, String methods) {
        this.id = titleId;
        this.category = category;
        title = GboardSettingsText.get(context, titleId);
        summary = GboardSettingsText.get(context, summaryId);
        this.code = code.strip();
        this.sample = sample;
        this.autoInput = autoInput;
        this.timeoutMs = timeoutMs;
        this.apis = methods.isEmpty() ? List.of() : List.of(methods.split(" "));
    }

    boolean network() { return apis.stream().anyMatch(name -> name.startsWith("http")); }
    boolean clipboard() { return apis.contains("getClipboard") || apis.contains("setClipboard"); }
    boolean storage() { return apis.contains("storage.set"); }

    boolean matches(String query) {
        return title.toLowerCase(Locale.ROOT).contains(query)
                || summary.toLowerCase(Locale.ROOT).contains(query)
                || code.toLowerCase(Locale.ROOT).contains(query)
                || apis.stream().anyMatch(api -> api.toLowerCase(Locale.ROOT).contains(query));
    }

    static List<QuickJsTemplate> all(Context c) {
        List<QuickJsTemplate> items = new ArrayList<>();
        int text = R.string.gboard_patches_top_row_examples_cat_utils;
        int replies = R.string.gboard_js_replies;
        int editing = R.string.gboard_patches_top_row_host_api_cat_cursor;
        int network = R.string.gboard_patches_top_row_examples_cat_network;
        int tools = R.string.gboard_js_developer;
        int clipboard = R.string.gboard_patches_top_row_host_api_cat_clipboard;
        int storage = R.string.gboard_patches_top_row_host_api_cat_storage;
        int basics = R.string.gboard_patches_top_row_examples_cat_basics;

        items.add(new QuickJsTemplate(c, replies, R.string.gboard_js_tpl_reply, R.string.gboard_js_tpl_reply_note,
                """
                const tone = await requestChoice([
                  {label: @formal, value: "formal"},
                  {label: @casual, value: "casual"}
                ], {title: @title});
                if (tone === null) return null;
                const emoji = await requestChoice([
                  {label: "😊", value: " 😊"}, {label: "👍", value: " 👍"},
                  {label: "—", value: ""}
                ], {title: "Emoji"});
                if (emoji === null) return null;
                const replies = tone === "formal"
                  ? [@received, @later] : [@ok, @thanks];
                return showResultPicker(replies.map(text => text + emoji));
                """.replace("@title", js(c, R.string.gboard_js_tpl_reply))
                    .replace("@formal", js(c, R.string.gboard_js_formal))
                    .replace("@casual", js(c, R.string.gboard_js_casual))
                    .replace("@received", js(c, R.string.gboard_js_received))
                    .replace("@later", js(c, R.string.gboard_js_later))
                    .replace("@ok", js(c, R.string.gboard_js_ok))
                    .replace("@thanks", js(c, R.string.gboard_js_thanks)),
                "", false, 1500, "requestChoice showResultPicker"));
        items.add(new QuickJsTemplate(c, text, R.string.gboard_js_tpl_case, R.string.gboard_js_tpl_case_note,
                """
                if (!input) return showResult(@empty);
                const mode = await requestChoice([
                  {label: "ABC", value: "upper"},
                  {label: "abc", value: "lower"},
                  {label: "Abc Def", value: "title"}
                ], {title: @title});
                if (mode === null) return null;
                const result = mode === "upper" ? input.toUpperCase()
                  : mode === "lower" ? input.toLowerCase()
                  : input.toLowerCase().replace(/\\b[a-z]/g, c => c.toUpperCase());
                return previewChanges(input, result);
                """.replace("@title", js(c, R.string.gboard_js_tpl_case))
                    .replace("@empty", js(c, R.string.gboard_js_need_input)),
                "Hello QuickJS", true, 1500, "input requestChoice showResult previewChanges"));
        items.add(new QuickJsTemplate(c, text, R.string.gboard_js_tpl_stats, R.string.gboard_js_tpl_stats_note,
                """
                const info = getInputInfo();
                const chars = Array.from(input);
                return showResult({
                  title: @title,
                  text: [
                    @characters + "  " + chars.length,
                    @lines + "  " + (input ? input.split(/\\r\\n?|\\n/).length : 0),
                    "UTF-16  " + info.length,
                    "source  " + info.source
                  ].join("\\n")
                });
                """.replace("@title", js(c, R.string.gboard_js_tpl_stats))
                    .replace("@characters", js(c, R.string.gboard_js_characters))
                    .replace("@lines", js(c, R.string.gboard_js_lines)),
                "Hello QuickJS\n🌏", true, 1500, "input getInputInfo showResult"));
        items.add(new QuickJsTemplate(c, text, R.string.gboard_js_tpl_clean, R.string.gboard_js_tpl_clean_note,
                """
                const range = getSelection();
                if (!input) return showResult(@empty);
                const title = range && !range.collapsed ? @selection : @title;
                const cleaned = input.trim().replace(/[ \\t]+/g, " ");
                return previewChanges(input, cleaned, title);
                """.replace("@title", js(c, R.string.gboard_js_tpl_clean))
                    .replace("@selection", js(c, R.string.gboard_js_selection_only))
                    .replace("@empty", js(c, R.string.gboard_js_need_input)),
                "  Hello    QuickJS  ", true, 1500, "input getSelection showResult previewChanges"));
        items.add(new QuickJsTemplate(c, editing, R.string.gboard_js_tpl_link, R.string.gboard_js_tpl_link_note,
                """
                const selection = getSelection();
                const title = selection?.text || "Title";
                const url = "https://";
                const prefix = "[" + title + "](";
                const start = selection?.text ? prefix.length : 1;
                const end = start + (selection?.text ? url.length : title.length);
                if (!insertTextAndSelect(prefix + url + ")", start, end)) showToast(@failed);
                return null;
                """.replace("@failed", js(c, R.string.gboard_js_check_edit)),
                "QuickJS", false, 1500, "getSelection insertTextAndSelect showToast"));
        items.add(new QuickJsTemplate(c, editing, R.string.gboard_js_tpl_wrap, R.string.gboard_js_tpl_wrap_note,
                """
                const pair = await requestChoice(["()", "[]", "{}", "「」", "【】", "《》"], {title: @title});
                if (pair === null) return null;
                const text = pair[0] + input + pair[1];
                if (!insertTextAndSelect(text, 1, 1 + input.length)) showToast(@failed);
                return null;
                """.replace("@title", js(c, R.string.gboard_js_tpl_wrap))
                    .replace("@failed", js(c, R.string.gboard_js_check_edit)),
                "QuickJS", false, 1500, "input requestChoice insertTextAndSelect showToast"));
        items.add(new QuickJsTemplate(c, editing, R.string.gboard_js_tpl_safe, R.string.gboard_js_tpl_safe_note,
                """
                if (!input) return showResult(@empty);
                const ok = await requestConfirmation(@confirm);
                if (ok && !replaceInputIfUnchanged(input.trim().toUpperCase())) {
                  showToast(@failed);
                }
                return null;
                """.replace("@empty", js(c, R.string.gboard_js_need_input))
                    .replace("@confirm", js(c, R.string.gboard_js_confirm_upper))
                    .replace("@failed", js(c, R.string.gboard_js_changed)),
                "  hello  ", true, 1800,
                "input requestConfirmation replaceInputIfUnchanged showResult showToast"));
        items.add(new QuickJsTemplate(c, network, R.string.gboard_js_tpl_translate, R.string.gboard_js_tpl_translate_note,
                ai(c, true), "Hello!", true, 20000,
                "input getInputInfo requestChoice requestConfirmation httpFetch previewChanges showResult"));
        items.add(new QuickJsTemplate(c, replies, R.string.gboard_js_tpl_ai_reply, R.string.gboard_js_tpl_ai_reply_note,
                ai(c, false), "Can we meet tomorrow?", true, 20000,
                "input getInputInfo requestConfirmation httpFetch showResultPicker showResult"));
        items.add(new QuickJsTemplate(c, network, R.string.gboard_js_tpl_retry, R.string.gboard_js_tpl_retry_note,
                """
                const log = [];
                const urls = ["https://api.ipify.org/", "https://api64.ipify.org/"];
                for (const [i, url] of urls.entries()) {
                  const timeoutMs = Math.min(i ? 3500 : 350, getRemainingTimeMs() - 250);
                  if (timeoutMs < 1) break;
                  try {
                    const res = httpFetch({
                      url, params: {format: "json"}, timeoutMs,
                      connectTimeoutMs: 1200, readTimeoutMs: 1800,
                      responseBodyLimitBytes: 4096
                    });
                    log.push("#" + (i + 1) + "  HTTP " + res.status + " · " + res.durationMs + " ms");
                    if (!res.ok) {
                      if (res.retryAfterMs != null) {
                        log.push("Retry-After: " + Math.ceil(res.retryAfterMs / 1000) + " s");
                        break;
                      }
                      if ([502, 503, 504].includes(res.status)) continue;
                      break;
                    }
                    const ip = JSON.parse(res.body).ip;
                    if (!ip) throw Error("Missing IP");
                    log.push(ip);
                    break;
                  } catch (e) {
                    if (!["HTTP_TIMEOUT", "HTTP_DNS", "HTTP_CONNECT"].includes(e.code)) throw e;
                    log.push("#" + (i + 1) + "  " + e.code + " · " + e.durationMs + " ms");
                  }
                }
                return showResult({title: @title, text: log.join("\\n") || "Timeout"});
                """.replace("@title", js(c, R.string.gboard_js_tpl_retry)),
                "", false, 6000, "getRemainingTimeMs httpFetch showResult"));
        items.add(new QuickJsTemplate(c, tools, R.string.gboard_js_tpl_diagnose, R.string.gboard_js_tpl_diagnose_note,
                """
                const data = {runtime: getRuntimeInfo(), inputInfo: getInputInfo()};
                console.info(data.runtime.engineVersion);
                return showResult(JSON.stringify(data, null, 2));
                """, "QuickJS", true, 1500, "getRuntimeInfo getInputInfo console.info showResult"));
        items.add(new QuickJsTemplate(c, tools, R.string.gboard_js_tpl_profile, R.string.gboard_js_tpl_profile_note,
                """
                const before = getRemainingTimeMs();
                console.time("sum");
                let sum = 0;
                for (let i = 1; i <= 50000; i++) sum += i;
                console.timeEnd("sum");
                const elapsed = before - getRemainingTimeMs();
                console.log({sum, elapsed});
                if (elapsed > 100) console.warn("Slow run");
                if (sum !== 1250025000) console.error("Unexpected sum");
                return showResult("Σ  " + sum + "\\n" + elapsed + " ms");
                """, "", false, 2500,
                "getRemainingTimeMs console.time console.timeEnd console.log console.warn console.error showResult"));
        items.add(new QuickJsTemplate(c, basics,
                R.string.gboard_patches_top_row_js_example_hello_world_title,
                R.string.gboard_patches_top_row_js_example_hello_world_summary,
                exampleHelloWorld(), "", false, 1500, ""));
        items.add(new QuickJsTemplate(c, basics,
                R.string.gboard_patches_top_row_js_example_return_input_title,
                R.string.gboard_patches_top_row_js_example_return_input_summary,
                exampleReturnInput(), "Hello", true, 1500, "input"));
        items.add(new QuickJsTemplate(c, network,
                R.string.gboard_patches_top_row_js_example_ip_title,
                R.string.gboard_patches_top_row_js_example_ip_summary,
                exampleCurrentIp(), "", false, 7000, "httpGet"));
        items.add(new QuickJsTemplate(c, network,
                R.string.gboard_patches_top_row_js_example_openai_title,
                R.string.gboard_patches_top_row_js_example_openai_summary,
                exampleOpenAiResponses(c), "QuickJS", true, 20000, "input requestConfirmation httpRequest getInputInfo showResult"));
        items.add(new QuickJsTemplate(c, text,
                R.string.gboard_patches_top_row_js_example_timestamp_title,
                R.string.gboard_patches_top_row_js_example_timestamp_summary,
                exampleTimestamp(), "", false, 1500, ""));
        items.add(new QuickJsTemplate(c, network,
                R.string.gboard_patches_top_row_js_example_uk_time_title,
                R.string.gboard_patches_top_row_js_example_uk_time_summary,
                exampleUkTime(), "", false, 7000, "httpGet"));
        items.add(new QuickJsTemplate(c, text,
                R.string.gboard_patches_top_row_js_example_unit_convert_title,
                R.string.gboard_patches_top_row_js_example_unit_convert_summary,
                exampleUnitConversion(), "10lbs", true, 1500, "input"));
        items.add(new QuickJsTemplate(c, clipboard,
                R.string.gboard_patches_top_row_js_example_clean_clipboard_title,
                R.string.gboard_patches_top_row_js_example_clean_clipboard_summary,
                exampleCleanClipboard(), "", false, 1500, "getClipboard"));
        items.add(new QuickJsTemplate(c, clipboard,
                R.string.gboard_patches_top_row_js_example_copy_upper_title,
                R.string.gboard_patches_top_row_js_example_copy_upper_summary,
                exampleCopyUpper(), "hello", true, 1500, "input setClipboard"));
        items.add(new QuickJsTemplate(c, editing,
                R.string.gboard_patches_top_row_js_example_smart_brackets_title,
                R.string.gboard_patches_top_row_js_example_smart_brackets_summary,
                exampleSmartBrackets(), "", false, 1500, "input commitText moveCursor getSelection setSelection"));
        items.add(new QuickJsTemplate(c, editing,
                R.string.gboard_patches_top_row_js_example_text_expander_title,
                R.string.gboard_patches_top_row_js_example_text_expander_summary,
                exampleTextExpander(), "btw", false, 1500, "getTextBeforeCursor deleteBeforeCursor"));
        items.add(new QuickJsTemplate(c, storage,
                R.string.gboard_patches_top_row_js_example_counter_title,
                R.string.gboard_patches_top_row_js_example_counter_summary,
                exampleCounter(), "", false, 1500, "storage.get storage.set"));
        items.add(new QuickJsTemplate(c, storage,
                R.string.gboard_patches_top_row_js_example_scratchpad_title,
                R.string.gboard_patches_top_row_js_example_scratchpad_summary,
                exampleScratchpad(), "Note", true, 1500, "input storage.set storage.get"));
        items.add(new QuickJsTemplate(c, network,
                R.string.gboard_patches_top_row_js_example_webhook_post_title,
                R.string.gboard_patches_top_row_js_example_webhook_post_summary,
                exampleWebhookPost(c), "Ping", true, 8000, "input getClipboard httpPost requestConfirmation"));
        return List.copyOf(items);
    }

    private static String js(Context context, int id) {
        return "\"" + GboardTopRowSwipeStorage.escapeJson(GboardSettingsText.get(context, id)) + "\"";
    }

    private static String ai(Context c, boolean translation) {
        // A server can hold credentials. Leave the endpoint blank for the local trial.
        String setup = """
                // HTTPS backend accepting a Responses API request. Keep credentials on the server.
                const endpoint = "";
                if (!input.trim()) return showResult(@empty);
                """.replace("@empty", js(c, R.string.gboard_js_need_input));
        String prompt = translation ? """
                const lang = await requestChoice(["繁體中文", "English", "日本語", "한국어"], {title: @title});
                if (lang === null) return null;
                const instructions = "Translate to " + lang + ". Output only the translation.";
                const demo = {"繁體中文":"你好！", English:"Hello!", "日本語":"こんにちは！", "한국어":"안녕하세요!"}[lang];
                """.replace("@title", js(c, R.string.gboard_js_tpl_translate)) : """
                const instructions = "Suggest three short replies in the same language, one per line. No numbering.";
                const demo = "Yes, that works.\\nLet me check.\\nCan we reschedule?";
                """;
        String request = """
                let text;
                if (!endpoint) {
                  if (!getInputInfo().isTest) return showResult(@setup);
                  text = demo;
                } else {
                  if (!/^https:\\/\\/[^/@?#\\s]+(?:[/?#]|$)/.test(endpoint)) throw Error("HTTPS required");
                  if (!await requestConfirmation(@send + "\\n" + endpoint.split("/")[2])) return null;
                  const res = httpFetch({
                    method: "POST", url: endpoint, timeoutMs: 15000,
                    connectTimeoutMs: 3000,
                    json: {model: "gpt-5.5", instructions, input}
                  });
                  if (!res.ok && res.retryAfterMs != null) {
                    return showResult("HTTP " + res.status + " · Retry-After: "
                      + Math.ceil(res.retryAfterMs / 1000) + " s");
                  }
                  if (!res.ok) throw Error("HTTP " + res.status);
                  const json = JSON.parse(res.body);
                  text = json.output_text || (json.output || [])
                    .flatMap(item => item.content || [])
                    .filter(part => part.type === "output_text")
                    .map(part => part.text).join("\\n");
                  if (!text.trim()) throw Error("Empty response");
                }
                """.replace("@send", js(c, R.string.gboard_js_send))
                    .replace("@setup", js(c, R.string.gboard_js_setup));
        String result = translation
                ? "return previewChanges(input, text.trim(), endpoint ? lang : " + js(c, R.string.gboard_js_demo_title) + ");"
                : "const replies = text.split(/\\r?\\n/).map(s => s.trim()).filter(Boolean).slice(0, 3);\n"
                        + "return showResultPicker(replies, {title: endpoint ? " + js(c, R.string.gboard_js_tpl_ai_reply)
                        + " : " + js(c, R.string.gboard_js_demo_title) + "});";
        return setup + prompt + request + result;
    }

    private static String exampleHelloWorld() {
        return "return \"Hello World!\";";
    }

    private static String exampleReturnInput() {
        return "return input;";
    }

    private static String exampleCurrentIp() {
        return "const response = JSON.parse(httpGet(\"https://api.ipify.org?format=json\"));\n"
                + "return response.ip || \"\";";
    }

    private static String exampleOpenAiResponses(Context c) {
        return "const apiKey = \"REPLACE_WITH_OPENAI_API_KEY\";\n"
                + "if (apiKey === \"REPLACE_WITH_OPENAI_API_KEY\") {\n"
                + "  if (getInputInfo().isTest) return showResult(" + js(c, R.string.gboard_js_demo_title)
                + " + \"\\nHello from QuickJS!\");\n"
                + "  throw new Error(\"Set your OpenAI API key first.\");\n"
                + "}\n\n"
                + "const prompt = input && input.trim()\n"
                + "  ? \"Rewrite this more clearly:\\n\\n\" + input.trim()\n"
                + "  : \"Say hello from OpenAI.\";\n\n"
                + "if (!await requestConfirmation(" + js(c, R.string.gboard_js_send)
                + " + \"\\napi.openai.com\")) return null;\n"
                + "const response = JSON.parse(httpRequest({\n"
                + "  method: \"POST\",\n"
                + "  url: \"https://api.openai.com/v1/responses\",\n"
                + "  timeoutMs: 15000, connectTimeoutMs: 3000,\n"
                + "  headers: {\"Authorization\": \"Bearer \" + apiKey},\n"
                + "  json: {model: \"gpt-5.5\", input: prompt}\n"
                + "}));\n\n"
                + "const text = response.output_text || (response.output || [])\n"
                + "  .flatMap(item => item.content || [])\n"
                + "  .filter(part => part.type === \"output_text\")\n"
                + "  .map(part => part.text).join(\"\\n\");\n"
                + "if (!text.trim()) throw Error(\"Empty response\");\n"
                + "return text;";
    }

    private static String exampleTimestamp() {
        return "return String(Date.now());";
    }

    private static String exampleUkTime() {
        return "const response = JSON.parse(\n"
                + "  httpGet(\"https://timeapi.io/api/Time/current/zone?timeZone=Europe/London\")\n"
                + ");\n"
                + "const date = response.date || \"\";\n"
                + "const time = response.time || \"\";\n"
                + "return date && time ? (date + \" \" + time) : \"\";";
    }

    private static String exampleUnitConversion() {
        return "function truncate(value, decimals) {\n"
                + "  const factor = Math.pow(10, decimals);\n"
                + "  return (value < 0 ? Math.ceil(value * factor) : Math.floor(value * factor)) / factor;\n"
                + "}\n\n"
                + "const text = input ? input.trim() : \"\";\n"
                + "let match = text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*(lbs?)$/i);\n"
                + "if (match) {\n"
                + "  const pounds = Number(match[1]);\n"
                + "  const kg = truncate(pounds * 0.45359237, 2);\n"
                + "  return kg.toFixed(2) + \"kg\";\n"
                + "}\n\n"
                + "match = text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*(kgs?)$/i);\n"
                + "if (match) {\n"
                + "  const kilograms = Number(match[1]);\n"
                + "  const lbs = truncate(kilograms / 0.45359237, 2);\n"
                + "  return lbs.toFixed(2) + \"lbs\";\n"
                + "}\n\n"
                + "match = text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*°?\\s*F$/i);\n"
                + "if (match) {\n"
                + "  const fahrenheit = Number(match[1]);\n"
                + "  const celsius = truncate(((fahrenheit - 32) * 5) / 9, 1);\n"
                + "  return celsius.toFixed(1) + \"C\";\n"
                + "}\n\n"
                + "match = text.match(/^(-?\\d+(?:\\.\\d+)?)\\s*°?\\s*C$/i);\n"
                + "if (match) {\n"
                + "  const celsius = Number(match[1]);\n"
                + "  const fahrenheit = truncate((celsius * 9) / 5 + 32, 1);\n"
                + "  return fahrenheit.toFixed(1) + \"F\";\n"
                + "}\n\n"
                + "return text;";
    }

    private static String exampleCleanClipboard() {
        return "const clip = getClipboard();\n"
                + "return clip ? clip.replace(/\\s+/g, \" \").trim() : \"\";";
    }

    private static String exampleCopyUpper() {
        return "const text = input ? input.trim() : \"\";\n"
                + "if (!text) {\n"
                + "  return null;\n"
                + "}\n"
                + "setClipboard(text.toUpperCase());\n"
                + "return null;";
    }

    private static String exampleSmartBrackets() {
        return "if (input) {\n"
                + "  return \"(\" + input + \")\";\n"
                + "}\n"
                + "if (!commitText(\"()\")) return null;\n"
                + "const current = getSelection();\n"
                + "if (!current || current.start < 1 || !setSelection(current.start - 1, current.start - 1)) moveCursor(-1);\n"
                + "return null;";
    }

    private static String exampleTextExpander() {
        return "const dict = {\n"
                + "  btw: \"by the way\",\n"
                + "  omw: \"on my way\",\n"
                + "  shrug: \"¯\\\\_(ツ)_/¯\"\n"
                + "};\n"
                + "const before = getTextBeforeCursor(16);\n"
                + "const match = before.match(/([a-zA-Z]+)$/);\n"
                + "if (!match) return null;\n"
                + "const key = match[1].toLowerCase();\n"
                + "if (!Object.hasOwn(dict, key)) return null;\n"
                + "const expanded = dict[key];\n"
                + "if (!deleteBeforeCursor(match[1].length)) return null;\n"
                + "return expanded;";
    }

    private static String exampleCounter() {
        return "const next = Number(storage.get(\"counter\") || \"0\") + 1;\n"
                + "storage.set(\"counter\", String(next));\n"
                + "return \"#\" + next;";
    }

    private static String exampleScratchpad() {
        return "const key = \"scratchpad\";\n"
                + "if (input && input.trim()) {\n"
                + "  storage.set(key, input.trim());\n"
                + "  return null;\n"
                + "}\n"
                + "return storage.get(key) || \"\";";
    }

    private static String exampleWebhookPost(Context c) {
        return "const text = (input && input.trim()) || getClipboard().trim();\n"
                + "if (!text) {\n"
                + "  throw new Error(\"No input or clipboard text.\");\n"
                + "}\n"
                + "if (!await requestConfirmation(" + js(c, R.string.gboard_js_send)
                + " + \"\\nhttpbin.org\")) return null;\n"
                + "httpPost(\n"
                + "  \"https://httpbin.org/post\",\n"
                + "  JSON.stringify({ text: text, sentAt: Date.now() })\n"
                + ");\n"
                + "return null;";
    }

}
