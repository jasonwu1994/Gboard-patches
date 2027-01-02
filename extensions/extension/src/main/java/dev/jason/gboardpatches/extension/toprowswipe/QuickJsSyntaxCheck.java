package dev.jason.gboardpatches.extension.toprowswipe;

import android.app.Activity;
import android.graphics.Rect;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Supplier;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardInteractiveCardsUi;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** Checks a snapshot of the draft independently of the test input and test output. */
final class QuickJsSyntaxCheck extends LinearLayout {
    interface Compiler {
        // Empty on success, otherwise a diagnostic mapped to the original source.
        String check(QuickJsGlobals.Script global, String action);
    }

    private int revision;

    QuickJsSyntaxCheck(Activity activity, EditText code, EditText name,
            Supplier<QuickJsGlobals.Script> globalDraft, Compiler compiler) {
        super(activity);
        setOrientation(VERTICAL);
        var colors = GboardInteractiveCardsUi.Palette.from(activity);
        Button button = new Button(activity, null, android.R.attr.borderlessButtonStyle);
        button.setText(GboardSettingsText.get(activity, R.string.gboard_snippets_validate));
        button.setAllCaps(false);
        button.setTextColor(colors.accent);
        button.setTextSize(14);
        button.setMinHeight(GboardInteractiveCardsUi.dp(activity, 48));
        addView(button, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        TextView status = new TextView(activity);
        status.setTextSize(14);
        status.setTextIsSelectable(true);
        status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setVisibility(GONE);
        addView(status);

        TextWatcher changed = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable edited) {
                revision++;
                GboardTopRowSwipeUiSafety.run("Clear syntax result", () -> status.setVisibility(GONE));
            }
        };
        code.addTextChangedListener(changed);
        if (name != null) name.addTextChangedListener(changed);
        button.setOnClickListener(GboardTopRowSwipeUiSafety.click("Check syntax", view -> {
            if (!button.isEnabled()) return;
            var draft = globalDraft == null ? null : globalDraft.get();
            if (globalDraft != null && draft == null) return;
            String body = draft == null ? code.getText().toString() : "";
            int snapshot = revision;
            status.setVisibility(GONE);
            QuickJsTestReport.runAttached(button, () -> compiler.check(draft, body), error -> {
                if (revision != snapshot || activity.isDestroyed() || activity.isFinishing()) return;
                boolean valid = error != null && error.isEmpty();
                status.setTextColor(valid ? colors.primaryText : colors.dangerText);
                if (error == null || valid) {
                    status.setText(GboardSettingsText.get(activity, valid
                            ? R.string.gboard_snippets_valid : R.string.gboard_snippets_unavailable));
                } else {
                    status.setText(error);
                }
                status.setVisibility(VISIBLE);
                status.post(GboardTopRowSwipeUiSafety.runnable("Reveal syntax result", () -> {
                    if (status.isAttachedToWindow() && revision == snapshot) {
                        status.requestRectangleOnScreen(new Rect(0, 0, status.getWidth(), status.getHeight()));
                    }
                }));
            }, "quickjs-check-syntax");
        }));
    }
}
