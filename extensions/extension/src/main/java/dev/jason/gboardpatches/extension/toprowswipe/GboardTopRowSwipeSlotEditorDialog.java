package dev.jason.gboardpatches.extension.toprowswipe;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.KeyListener;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.toprowswipe.QuickJsScriptEvaluator;

public final class GboardTopRowSwipeSlotEditorDialog {
    interface SaveCallback {
        void onSave(GboardTopRowSwipeSettings.SlotText slot);
    }

    private GboardTopRowSwipeSlotEditorDialog() {
    }

    static void show(Activity activity, int slotIndex,
            GboardTopRowSwipeSettings.SlotText currentSlot,
            SaveCallback saveCallback) {
        show(activity, slotIndex, currentSlot, null, false, saveCallback, null);
    }

    static void show(Activity activity, int slotIndex,
            GboardTopRowSwipeSettings.SlotText currentSlot,
            List<GboardTopRowSwipeSettings.ActionGroup> groups,
            boolean isNewSlot,
            SaveCallback saveCallback,
            Runnable deleteCallback) {
        if (activity == null || activity.isFinishing() || currentSlot == null) {
            return;
        }

        GboardTopRowSwipeStrings strings = GboardTopRowSwipeStrings.from(activity);
        Controller controller = new Controller(activity, currentSlot, groups, strings);
        ScrollView scrollView = new ScrollView(activity);
        controller.attachScrollView(scrollView);
        scrollView.addView(controller.buildContentView(deleteCallback), new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        String title = isNewSlot ? strings.addActionTitle : strings.slotTitle(slotIndex);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(title)
                .setView(scrollView)
                .setPositiveButton(strings.saveButton, null)
                .setNegativeButton(strings.cancelButton, null);
        if (!isNewSlot) {
            builder.setNeutralButton(strings.resetButton, null);
        }
        AlertDialog dialog = builder.create();
        controller.attachDialog(dialog);
        dialog.setOnShowListener(GboardTopRowSwipeUiSafety.show("GboardTopRowSwipeSlotEditorDialog setOnShowListener", ignored -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
                dialog.getWindow().setSoftInputMode(
                        WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotEditorDialog setOnClickListener", view -> {
                        GboardTopRowSwipeSettings.SlotText edited = controller.editedSlot();
                        if (edited == null) {
                            return;
                        }
                        if (saveCallback != null) {
                            saveCallback.onSave(edited);
                        }
                        dialog.dismiss();
                    }));
            Button neutral = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (neutral != null) {
                neutral.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotEditorDialog setOnClickListener", view -> {
                    controller.resetToDefaultSlot(slotIndex);
                }));
            }
        }));
        dialog.show();
    }

    private static final class Controller {
        private final Activity activity;
        private final GboardTopRowSwipeSettings.SlotText currentSlot;
        private final List<GboardTopRowSwipeSettings.ActionGroup> groups;
        private final GboardTopRowSwipeStrings strings;
        private String selectedGroupId;
        private AlertDialog hostDialog;
        private boolean commitManuallyEdited;
        private boolean updatingCommitFromDisplay;

        private TextView groupSelectorLabelView;
        private EditText displayInput;
        private EditText commitInput;
        private CheckBox useJavaScriptInput;
        private CheckBox autoUseAllInputInput;
        private TextView autoUseAllInputSummary;
        private TextView commitLabel;
        private LinearLayout scriptHeaderRow;
        private TextView scriptLabel;
        private TextView scriptLockButton;
        private EditText scriptInput;
        private TextView timeoutLabel;
        private EditText timeoutInput;
        private EditText testInput;
        private TextView testButton;
        private TextView testResult;
        private ScrollView scrollView;
        private boolean scriptLocked = true;
        private KeyListener scriptEditableKeyListener;
        private int scriptEditableInputType;

        Controller(Activity activity, GboardTopRowSwipeSettings.SlotText currentSlot,
                List<GboardTopRowSwipeSettings.ActionGroup> groups,
                GboardTopRowSwipeStrings strings) {
            this.activity = activity;
            this.currentSlot = currentSlot;
            this.groups = groups;
            this.strings = strings;
            this.selectedGroupId = currentSlot != null && currentSlot.groupId != null
                    && !currentSlot.groupId.isEmpty()
                    ? currentSlot.groupId
                    : GboardTopRowSwipeSettings.DEFAULT_GROUP_ID;
            this.commitManuallyEdited =
                    !safeTrim(currentSlot.displayText).equals(safeTrim(currentSlot.commitText));
        }

        void attachDialog(AlertDialog dialog) {
            this.hostDialog = dialog;
        }

        void attachScrollView(ScrollView scrollView) {
            this.scrollView = scrollView;
        }

        LinearLayout buildContentView(Runnable deleteCallback) {
            LinearLayout container = new LinearLayout(activity);
            container.setOrientation(LinearLayout.VERTICAL);
            container.setPadding(dp(24), dp(8), dp(24), dp(24));

            if (groups != null && groups.size() > 1) {
                container.addView(buildLabel(strings.editorGroupLabel));
                LinearLayout groupCard = buildGroupSelectorCard();
                LinearLayout.LayoutParams groupParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                groupParams.topMargin = dp(6);
                container.addView(groupCard, groupParams);
                updateGroupButtonText();
            }

            displayInput = buildInput(strings.editorDisplayHint, currentSlot.displayText);
            commitInput = buildInput(strings.editorCommitHint, currentSlot.commitText);
            useJavaScriptInput = new CheckBox(activity);
            useJavaScriptInput.setText(strings.editorUseJavaScriptLabel);
            useJavaScriptInput.setChecked(currentSlot.isJavaScript);
            autoUseAllInputInput = new CheckBox(activity);
            autoUseAllInputInput.setText(strings.editorAutoUseAllInputLabel);
            autoUseAllInputInput.setChecked(
                    currentSlot.isJavaScript && currentSlot.autoUseAllInput);
            autoUseAllInputSummary = new TextView(activity);
            autoUseAllInputSummary.setText(strings.editorAutoUseAllInputSummary);
            autoUseAllInputSummary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            autoUseAllInputSummary.setTextColor(isNightMode() ? 0xFFAAB0BC : 0xFF5F6368);
            autoUseAllInputSummary.setPadding(dp(32), 0, dp(4), dp(4));
            scriptInput = buildScriptInput(currentSlot.scriptText);
            timeoutInput = buildTimeoutInput(Integer.toString(currentSlot.timeoutMs));
            testInput = buildInput(strings.editorTestInputHint, "");
            testButton = buildTonalActionPill(strings.editorTestButton, false);
            testButton.setFocusable(false);
            testButton.setFocusableInTouchMode(false);
            testResult = new TextView(activity);
            testResult.setTextIsSelectable(true);
            testResult.setLongClickable(true);
            configureTestInput();

            container.addView(buildLabel(strings.editorDisplayLabel));
            container.addView(displayInput, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            container.addView(useJavaScriptInput, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            container.addView(autoUseAllInputInput, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            container.addView(autoUseAllInputSummary, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            commitLabel = buildLabel(strings.editorCommitLabel);
            container.addView(commitLabel);
            container.addView(commitInput, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            scriptLabel = buildSectionHeaderLabel(strings.editorScriptLabel);
            scriptLockButton = buildEditorLockButton();
            scriptHeaderRow = buildScriptHeaderRow();
            container.addView(scriptHeaderRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            container.addView(scriptInput, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            timeoutLabel = buildLabel(strings.editorTimeoutLabel);
            container.addView(timeoutLabel);
            container.addView(timeoutInput, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            container.addView(testInput, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams testButtonParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            testButtonParams.topMargin = dp(8);
            container.addView(testButton, testButtonParams);
            LinearLayout.LayoutParams testResultParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            testResultParams.topMargin = dp(6);
            container.addView(testResult, testResultParams);
            if (deleteCallback != null) {
                LinearLayout deletePill = buildDeleteActionPill(strings.editorDeleteButton);
                LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                deleteParams.topMargin = dp(18);
                deletePill.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotEditorDialog setOnClickListener", view -> {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    deleteCallback.run();
                    if (hostDialog != null) {
                        hostDialog.dismiss();
                    }
                }));
                container.addView(deletePill, deleteParams);
            }

            displayInput.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence value, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence value, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable value) {
                    if (commitManuallyEdited || commitInput == null) {
                        return;
                    }
                    updatingCommitFromDisplay = true;
                    commitInput.setText(value != null ? value.toString() : "");
                    commitInput.setSelection(commitInput.getText().length());
                    updatingCommitFromDisplay = false;
                }
            });
            commitInput.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence value, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence value, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable value) {
                    if (!updatingCommitFromDisplay) {
                        commitManuallyEdited = commitManuallyEditedAfterUserEdit(value);
                    }
                }
            });
            useJavaScriptInput.setOnCheckedChangeListener(
                    (button, checked) -> updateModeVisibility());
            scriptLockButton.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotEditorDialog setOnClickListener", view -> {
                scriptLocked = !scriptLocked;
                applyScriptLockState();
            }));
            testButton.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotEditorDialog setOnClickListener", view -> {
                revealViewNearKeyboard(testResult);
                runJavaScriptTest();
            }));
            applyScriptLockState();
            updateModeVisibility();
            displayInput.requestFocus();
            displayInput.setSelection(displayInput.getText().length());
            return container;
        }

        GboardTopRowSwipeSettings.SlotText editedSlot() {
            String display = displayInput != null ? displayInput.getText().toString() : "";
            if (display.trim().isEmpty()) {
                if (displayInput != null) {
                    displayInput.setError(strings.editorDisplayBlankError);
                }
                return null;
            }
            String commit = commitInput != null ? commitInput.getText().toString() : "";
            String script = scriptInput != null ? scriptInput.getText().toString() : "";
            String timeout = timeoutInput != null ? timeoutInput.getText().toString() : "";
            boolean useJavaScript = useJavaScriptInput != null
                    && useJavaScriptInput.isChecked();
            boolean autoUseAllInput = useJavaScript
                    && autoUseAllInputInput != null
                    && autoUseAllInputInput.isChecked();
            GboardTopRowSwipeSettings.SlotText base = slotFromEditorFields(
                    currentSlot,
                    useJavaScript,
                    display,
                    commit,
                    script,
                    timeout,
                    commitManuallyEdited,
                    currentTimeoutMaxMs(),
                    autoUseAllInput);
            if (base == null) {
                return null;
            }
            return new GboardTopRowSwipeSettings.SlotText(
                    currentSlot != null ? currentSlot.id : "",
                    selectedGroupId,
                    base.displayText,
                    base.commitText,
                    base.isJavaScript,
                    base.scriptText,
                    base.timeoutMs,
                    base.autoUseAllInput);
        }

        private void updateGroupButtonText() {
            if (groupSelectorLabelView == null) {
                return;
            }
            groupSelectorLabelView.setText(strings.groupDisplayNameById(groups, selectedGroupId));
        }

        private LinearLayout buildGroupSelectorCard() {
            boolean night = isNightMode();
            int fillColor = night ? 0xFF2A2E34 : 0xFFE3E7EE;
            int strokeColor = night ? 0x29E2E2E6 : 0x1F44474E;
            int textColor = night ? 0xFFE2E2E6 : 0xFF191C20;
            int chevronColor = night ? 0xFFC4C6D0 : 0xFF44474E;
            int rippleColor = night ? 0x26A8C7FA : 0x170B57D0;

            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setMinimumHeight(dp(44));
            card.setPadding(dp(14), dp(10), dp(12), dp(10));
            card.setClickable(true);
            card.setFocusable(true);
            card.setBackground(buildRipplePill(fillColor, strokeColor, dp(1), dp(14), rippleColor));
            card.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotEditorDialog setOnClickListener", view -> {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                showGroupPickerDialog();
            }));

            groupSelectorLabelView = new TextView(activity);
            groupSelectorLabelView.setTextColor(textColor);
            groupSelectorLabelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            groupSelectorLabelView.setTypeface(
                    Typeface.create("sans-serif-medium", Typeface.NORMAL));
            groupSelectorLabelView.setSingleLine(true);
            groupSelectorLabelView.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(groupSelectorLabelView, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView caretView = new TextView(activity);
            caretView.setText("\u25BE");
            caretView.setTextColor(chevronColor);
            caretView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            LinearLayout.LayoutParams caretParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            caretParams.setMarginStart(dp(8));
            card.addView(caretView, caretParams);
            return card;
        }

        private TextView buildTonalActionPill(String text, boolean danger) {
            boolean night = isNightMode();
            int fillColor;
            int textColor;
            int rippleColor;
            if (danger) {
                fillColor = night ? 0xFF4C1F1D : 0xFFFFDAD6;
                textColor = night ? 0xFFFFDAD6 : 0xFF8C1D18;
                rippleColor = night ? 0x33F2B8B5 : 0x22B3261E;
            } else {
                fillColor = night ? 0xFF435174 : 0xFFD3E3FD;
                textColor = night ? 0xFFD6E2FF : 0xFF0842A0;
                rippleColor = night ? 0x33A8C7FA : 0x220B57D0;
            }
            TextView pill = new TextView(activity);
            pill.setText(text);
            pill.setGravity(Gravity.CENTER);
            pill.setTextColor(textColor);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            pill.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            pill.setMinimumHeight(dp(44));
            pill.setPadding(dp(20), dp(10), dp(20), dp(10));
            pill.setClickable(true);
            pill.setBackground(buildRipplePill(fillColor, Color.TRANSPARENT, 0, dp(999),
                    rippleColor));
            return pill;
        }

        private LinearLayout buildDeleteActionPill(String text) {
            boolean night = isNightMode();
            int fillColor = night ? 0xFF4C1F1D : 0xFFFFDAD6;
            int strokeColor = night ? 0x40F2B8B5 : 0x29B3261E;
            int textColor = night ? 0xFFFFDAD6 : 0xFF8C1D18;
            int rippleColor = night ? 0x33F2B8B5 : 0x22B3261E;

            LinearLayout pill = new LinearLayout(activity);
            pill.setOrientation(LinearLayout.HORIZONTAL);
            pill.setGravity(Gravity.CENTER);
            pill.setMinimumHeight(dp(44));
            pill.setPadding(dp(20), dp(10), dp(20), dp(10));
            pill.setClickable(true);
            pill.setFocusable(true);
            pill.setBackground(buildRipplePill(fillColor, strokeColor, dp(1), dp(999),
                    rippleColor));

            float density = activity.getResources().getDisplayMetrics().density;
            Drawable trashIcon = GboardPatchesIcons.create(
                    GboardPatchesIcons.DELETE, textColor, density);
            if (trashIcon != null) {
                ImageView iconView = new ImageView(activity);
                iconView.setImageDrawable(trashIcon);
                iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                        dp(18), dp(18));
                iconParams.setMarginEnd(dp(8));
                pill.addView(iconView, iconParams);
            }

            TextView label = new TextView(activity);
            label.setText(text);
            label.setTextColor(textColor);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            pill.addView(label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            return pill;
        }

        private Drawable buildRipplePill(int fillColor, int strokeColor, int strokeWidthPx,
                int radiusPx, int rippleColor) {
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(fillColor);
            shape.setCornerRadius(radiusPx);
            if (strokeWidthPx > 0 && strokeColor != Color.TRANSPARENT) {
                shape.setStroke(strokeWidthPx, strokeColor);
            }
            GradientDrawable mask = new GradientDrawable();
            mask.setColor(Color.WHITE);
            mask.setCornerRadius(radiusPx);
            return new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, mask);
        }

        private boolean isNightMode() {
            int nightModeFlags = activity.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK;
            return nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
        }

        private void showGroupPickerDialog() {
            if (groups == null || groups.isEmpty()) {
                return;
            }
            String[] labels = new String[groups.size()];
            int checkedIndex = 0;
            for (int index = 0; index < groups.size(); index++) {
                GboardTopRowSwipeSettings.ActionGroup group = groups.get(index);
                labels[index] = strings.groupDisplayName(group);
                if (group.id.equals(selectedGroupId)) {
                    checkedIndex = index;
                }
            }
            new AlertDialog.Builder(activity)
                    .setTitle(strings.editorGroupLabel)
                    .setSingleChoiceItems(labels, checkedIndex, (dlg, which) -> {
                        if (which >= 0 && which < groups.size()) {
                            selectedGroupId = groups.get(which).id;
                            updateGroupButtonText();
                        }
                        dlg.dismiss();
                    })
                    .setNegativeButton(strings.cancelButton, null)
                    .show();
        }

        void resetToDefaultSlot(int slotIndex) {
            applySlotDraft(GboardTopRowSwipeSettings.defaultSlot(slotIndex));
        }

        private void applySlotDraft(GboardTopRowSwipeSettings.SlotText slot) {
            GboardTopRowSwipeSettings.SlotText safeSlot = slot != null
                    ? slot
                    : new GboardTopRowSwipeSettings.SlotText("", "");
            String display = safeSlot.displayText != null ? safeSlot.displayText : "";
            String commit = safeSlot.commitText != null ? safeSlot.commitText : "";
            String script = safeSlot.scriptText != null ? safeSlot.scriptText : "";
            String timeout = Integer.toString(safeSlot.timeoutMs);

            updatingCommitFromDisplay = true;
            if (displayInput != null) {
                displayInput.setText(display);
                displayInput.setError(null);
                displayInput.setSelection(displayInput.getText().length());
            }
            if (commitInput != null) {
                commitInput.setText(commit);
                commitInput.setSelection(commitInput.getText().length());
            }
            updatingCommitFromDisplay = false;
            commitManuallyEdited = !safeTrim(display).equals(safeTrim(commit));

            if (useJavaScriptInput != null) {
                useJavaScriptInput.setChecked(safeSlot.isJavaScript);
            }
            if (autoUseAllInputInput != null) {
                autoUseAllInputInput.setChecked(
                        safeSlot.isJavaScript && safeSlot.autoUseAllInput);
            }
            if (scriptInput != null) {
                scriptInput.setText(script);
                scriptInput.setSelection(scriptInput.getText().length());
            }
            if (timeoutInput != null) {
                timeoutInput.setText(timeout);
                timeoutInput.setSelection(timeoutInput.getText().length());
            }
            if (testInput != null) {
                testInput.setText("");
            }
            if (testResult != null) {
                testResult.setText("");
            }

            scriptLocked = true;
            applyScriptLockState();
            updateModeVisibility();
        }

        private EditText buildInput(String hint, String value) {
            EditText input = new EditText(activity);
            input.setSingleLine(false);
            input.setMinLines(1);
            input.setMaxLines(3);
            input.setHint(hint);
            input.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            input.setText(value != null ? value : "");
            input.setSelectAllOnFocus(false);
            return input;
        }

        private EditText buildScriptInput(String value) {
            EditText input = buildInput(strings.editorScriptHint, value);
            input.setMinLines(4);
            input.setMaxLines(8);
            input.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            input.setTypeface(Typeface.SANS_SERIF);
            input.setHorizontallyScrolling(true);
            input.setHorizontalScrollBarEnabled(true);
            input.setVerticalScrollBarEnabled(true);
            input.setTextIsSelectable(true);
            scriptEditableKeyListener = input.getKeyListener();
            scriptEditableInputType = input.getInputType();
            input.setOnFocusChangeListener((view, hasFocus) -> {
                if (hasFocus && !scriptLocked) {
                    showSoftInputForEditor(input, false);
                }
            });
            input.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotEditorDialog setOnClickListener", view -> {
                if (!scriptLocked) {
                    showSoftInputForEditor(input, false);
                }
            }));
            return input;
        }

        private EditText buildTimeoutInput(String value) {
            EditText input = new EditText(activity);
            input.setSingleLine(true);
            input.setHint(strings.editorTimeoutHint);
            input.setInputType(InputType.TYPE_CLASS_NUMBER);
            input.setText(value != null ? value : "");
            input.setSelectAllOnFocus(false);
            return input;
        }

        private void configureTestInput() {
            if (testInput == null) {
                return;
            }
            testInput.setOnFocusChangeListener((view, hasFocus) -> {
                if (!hasFocus) {
                    return;
                }
                showSoftInputForEditor(testInput, false);
                revealViewNearKeyboard(testButton);
                revealViewNearKeyboard(testResult);
            });
            testInput.setOnClickListener(GboardTopRowSwipeUiSafety.click("GboardTopRowSwipeSlotEditorDialog setOnClickListener", view -> {
                showSoftInputForEditor(testInput, false);
                revealViewNearKeyboard(testButton);
                revealViewNearKeyboard(testResult);
            }));
        }

        private TextView buildLabel(String text) {
            TextView label = new TextView(activity);
            label.setText(text);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(12);
            label.setLayoutParams(params);
            return label;
        }

        private TextView buildSectionHeaderLabel(String text) {
            TextView label = new TextView(activity);
            label.setText(text);
            label.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            return label;
        }

        private TextView buildEditorLockButton() {
            TextView button = new TextView(activity);
            button.setTextSize(13f);
            button.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            button.setPadding(dp(12), dp(8), dp(12), dp(8));
            button.setClickable(true);
            button.setFocusable(false);
            button.setFocusableInTouchMode(false);
            return button;
        }

        private LinearLayout buildScriptHeaderRow() {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(12);
            row.setLayoutParams(params);
            row.addView(scriptLabel, new LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f));
            row.addView(scriptLockButton, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            return row;
        }

        private void updateModeVisibility() {
            boolean javaScript = useJavaScriptInput != null && useJavaScriptInput.isChecked();
            setVisible(commitLabel, !javaScript);
            setVisible(commitInput, !javaScript);
            setVisible(autoUseAllInputInput, javaScript);
            setVisible(autoUseAllInputSummary, javaScript);
            setVisible(scriptHeaderRow, javaScript);
            setVisible(scriptInput, javaScript);
            setVisible(timeoutLabel, javaScript);
            setVisible(timeoutInput, javaScript);
            setVisible(testInput, javaScript);
            setVisible(testButton, javaScript);
            setVisible(testResult, javaScript);
        }

        private void applyScriptLockState() {
            if (scriptInput == null || scriptLockButton == null) {
                return;
            }
            if (scriptLocked) {
                scriptInput.setKeyListener(null);
                scriptInput.setCursorVisible(false);
                scriptInput.setFocusable(true);
                scriptInput.setFocusableInTouchMode(true);
                scriptInput.setClickable(true);
                scriptInput.setLongClickable(true);
                scriptInput.setShowSoftInputOnFocus(false);
                hideSoftInputForEditor(scriptInput);
                scriptInput.clearFocus();
                scriptLockButton.setText("\uD83D\uDD12 " + strings.editorLockedState);
                return;
            }
            scriptInput.setKeyListener(scriptEditableKeyListener);
            scriptInput.setInputType(scriptEditableInputType);
            scriptInput.setCursorVisible(true);
            scriptInput.setFocusable(true);
            scriptInput.setFocusableInTouchMode(true);
            scriptInput.setClickable(true);
            scriptInput.setLongClickable(true);
            scriptInput.setShowSoftInputOnFocus(true);
            scriptLockButton.setText("\uD83D\uDD13 " + strings.editorUnlockedState);
            showSoftInputForEditor(scriptInput, true);
        }

        private void showSoftInputForEditor(EditText input, boolean moveCursorToEnd) {
            if (input == null) {
                return;
            }
            input.requestFocusFromTouch();
            input.requestFocus();
            input.post(() -> {
                input.requestFocusFromTouch();
                input.requestFocus();
                InputMethodManager inputMethodManager = (InputMethodManager)
                        activity.getSystemService(Activity.INPUT_METHOD_SERVICE);
                if (inputMethodManager != null) {
                    inputMethodManager.restartInput(input);
                    inputMethodManager.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
                }
                if (moveCursorToEnd && input.getText() != null) {
                    input.setSelection(input.getText().length());
                }
            });
        }

        private void hideSoftInputForEditor(EditText input) {
            if (input == null) {
                return;
            }
            InputMethodManager inputMethodManager = (InputMethodManager)
                    activity.getSystemService(Activity.INPUT_METHOD_SERVICE);
            if (inputMethodManager != null) {
                inputMethodManager.hideSoftInputFromWindow(input.getWindowToken(), 0);
            }
        }

        private void revealViewNearKeyboard(View view) {
            if (scrollView == null || view == null) {
                return;
            }
            scrollView.post(() -> {
                int targetScrollY = Math.max(0,
                        view.getBottom() + dp(24) - scrollView.getHeight());
                scrollView.smoothScrollTo(0, targetScrollY);
            });
        }

        private void runJavaScriptTest() {
            if (scriptInput == null || timeoutInput == null || testResult == null) {
                return;
            }
            String sampleText = testInput != null && testInput.getText() != null
                    ? testInput.getText().toString() : "";
            int selectionStart = testInput != null ? testInput.getSelectionStart() : 0;
            int selectionEnd = testInput != null ? testInput.getSelectionEnd() : 0;
            boolean autoUseAllInput = autoUseAllInputInput != null
                    && autoUseAllInputInput.isChecked();
            String input = testInputFromSelection(
                    sampleText, selectionStart, selectionEnd, autoUseAllInput);
            String script = scriptInput.getText() != null
                    ? scriptInput.getText().toString() : "";
            int timeoutMs = parseTimeout(timeoutInput.getText() != null
                    ? timeoutInput.getText().toString() : "",
                    currentTimeoutMaxMs());
            testButton.setEnabled(false);
            testResult.setText(strings.editorTestRunning);
            String globalJavaScript = GboardTopRowSwipeSettings.readGlobalJavaScript(activity);
            GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits =
                    GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(activity);
            Thread testThread = new Thread(
                    () -> runJavaScriptTestOnBackgroundThread(
                            script,
                            input,
                            timeoutMs,
                            globalJavaScript,
                            javaScriptRuntimeLimits,
                            sampleText,
                            selectionStart,
                            selectionEnd),
                    "gboard-patches-js-test");
            testThread.setDaemon(true);
            testThread.start();
        }

        private void runJavaScriptTestOnBackgroundThread(
                String script, String input, int timeoutMs, String globalJavaScript,
                GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits,
                String sampleText, int selectionStart, int selectionEnd) {
            String message;
            try {
                QuickJsScriptEvaluator.Result result =
                        QuickJsScriptEvaluator.evaluate(
                                script,
                                input,
                                timeoutMs,
                                globalJavaScript,
                                javaScriptRuntimeLimits,
                                activity,
                                sampleText,
                                selectionStart,
                                selectionEnd);
                message = strings.testResultMessage(
                        result.success,
                        result.timedOut,
                        result.shouldCommit,
                        result.committedText,
                        result.errorMessage);
            } catch (Throwable throwable) {
                message = strings.testResultMessage(false, false, false, null,
                        throwable.getMessage());
            }
            final String resultMessage = message;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing()) {
                    return;
                }
                if (testResult != null) {
                    testResult.setText(resultMessage);
                    revealViewNearKeyboard(testResult);
                }
                if (testButton != null) {
                    testButton.setEnabled(true);
                }
            });
        }

        private void setVisible(View view, boolean visible) {
            if (view != null) {
                view.setVisibility(visible ? View.VISIBLE : View.GONE);
            }
        }

        private int dp(int value) {
            return Math.round(value * activity.getResources().getDisplayMetrics().density);
        }

        private static String safeTrim(String value) {
            return value == null ? "" : value.trim();
        }

        private int currentTimeoutMaxMs() {
            return GboardTopRowSwipeSettings.readJavaScriptRuntimeLimits(activity).timeoutMaxMs;
        }
    }

    public static GboardTopRowSwipeSettings.SlotText slotFromEditorFields(
            GboardTopRowSwipeSettings.SlotText currentSlot,
            boolean useJavaScript,
            String display,
            String commit,
            String script,
            String timeout,
            boolean commitManuallyEdited) {
        return slotFromEditorFields(currentSlot, useJavaScript, display, commit, script,
                timeout, commitManuallyEdited,
                GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS);
    }

    public static GboardTopRowSwipeSettings.SlotText slotFromEditorFields(
            GboardTopRowSwipeSettings.SlotText currentSlot,
            boolean useJavaScript,
            String display,
            String commit,
            String script,
            String timeout,
            boolean commitManuallyEdited,
            int timeoutMaxMs) {
        return slotFromEditorFields(currentSlot, useJavaScript, display, commit, script,
                timeout, commitManuallyEdited, timeoutMaxMs, false);
    }

    public static GboardTopRowSwipeSettings.SlotText slotFromEditorFields(
            GboardTopRowSwipeSettings.SlotText currentSlot,
            boolean useJavaScript,
            String display,
            String commit,
            String script,
            String timeout,
            boolean commitManuallyEdited,
            int timeoutMaxMs,
            boolean autoUseAllInput) {
        if (!useJavaScript) {
            return GboardTopRowSwipeSettings.resolveEditedSlot(
                    currentSlot != null ? currentSlot.displayText : "",
                    currentSlot != null ? currentSlot.commitText : "",
                    display,
                    commit,
                    commitManuallyEdited);
        }

        String displayText = display != null ? display.trim() : "";
        String fallbackCommit = commit != null ? commit.trim() : "";
        if (fallbackCommit.isEmpty()) {
            fallbackCommit = displayText;
        }
        return new GboardTopRowSwipeSettings.SlotText(
                displayText,
                fallbackCommit,
                true,
                script != null ? script : "",
                parseTimeout(timeout, timeoutMaxMs),
                autoUseAllInput);
    }

    private static int parseTimeout(String timeout) {
        return parseTimeout(timeout, GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MAX_MS);
    }

    private static int parseTimeout(String timeout, int timeoutMaxMs) {
        int parsed;
        if (timeout == null) {
            parsed = GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS;
        } else {
            try {
                parsed = Integer.parseInt(timeout.trim());
            } catch (NumberFormatException exception) {
                parsed = GboardTopRowSwipeSettings.DEFAULT_TIMEOUT_MS;
            }
        }
        if (parsed < GboardTopRowSwipeSettings.MIN_TIMEOUT_MS) {
            return GboardTopRowSwipeSettings.MIN_TIMEOUT_MS;
        }
        if (parsed > timeoutMaxMs) {
            return timeoutMaxMs;
        }
        return parsed;
    }

    public static String testInputFromSelection(
            String value,
            int selectionStart,
            int selectionEnd) {
        return testInputFromSelection(value, selectionStart, selectionEnd, false);
    }

    public static String testInputFromSelection(
            String value,
            int selectionStart,
            int selectionEnd,
            boolean autoUseAllInput) {
        String text = value != null ? value : "";
        int start = Math.min(selectionStart, selectionEnd);
        int end = Math.max(selectionStart, selectionEnd);
        if (start < 0 || end > text.length() || start == end) {
            return autoUseAllInput ? text : "";
        }
        return text.substring(start, end);
    }

    public static String testResultMessage(
            boolean success,
            boolean timedOut,
            boolean shouldCommit,
            String committedText, String errorMessage) {
        return GboardTopRowSwipeStrings.from(null).testResultMessage(
                success,
                timedOut,
                shouldCommit,
                committedText,
                errorMessage);
    }

    public static boolean commitManuallyEditedAfterUserEdit(CharSequence value) {
        return value != null && !value.toString().trim().isEmpty();
    }
}
