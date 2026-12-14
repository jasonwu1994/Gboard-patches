package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;

import java.util.List;
import java.util.Locale;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

public final class GboardTopRowSwipeStrings {
    private static final int SCRIPT_PREVIEW_MAX_LENGTH = 80;

    final String headerBadge;
    final String entryTitle;
    final String entrySummary;
    final String headerSummary;
    final String errorTitle;
    final String errorSummary;
    final String sectionGeneral;
    final String sectionFloatingPanel;
    final String sectionBehavior;
    final String sectionLayouts;
    final String sectionJavaScript;
    final String sectionSlots;
    final String sectionTransfer;
    final String sectionAdvanced;
    final String sectionJavaScriptGuide;
    final String enabledTitle;
    final String enabledSummary;
    final String toolbarPanelTitle;
    final String toolbarPanelSummary;
    final String panelAutoCloseTitle;
    final String panelAutoCloseSummary;
    final String panelColumnsTitle;
    final String panelColumnsSummary;
    final String panelColumnsOptionFormat;
    final String panelColumnsCustom;
    final String panelColumnsCustomHint;
    final String panelColumnsCustomError;
    final String defaultGroupName;
    final String groupEmptyMessage;
    final String groupEmptyHint;
    final String manageActionsTitle;
    final String manageActionsSummaryFormat;
    final String actionsHeaderSummary;
    final String sectionManage;
    final String actionTopRowBadgeFormat;
    final String manageGroupsTitle;
    final String manageGroupsSummary;
    final String groupAddButton;
    final String groupRenameTitle;
    final String groupNameHint;
    final String groupDeleteButton;
    final String groupReorderButton;
    final String groupReorderMessage;
    final String addActionTitle;
    final String addActionSummary;
    final String reorderActionsTitle;
    final String reorderActionsSummary;
    final String reorderActionsMessage;
    final String editorGroupLabel;
    final String editorDeleteButton;
    final String javaScriptRuntimeStorageLimitLabel;
    final String javaScriptRuntimeStorageLimitHint;
    final String javaScriptStorageTitle;
    final String javaScriptStorageSummaryFormat;
    final String javaScriptStorageEmpty;
    final String javaScriptStorageClearAll;
    final String javaScriptStorageCleared;
    final String javaScriptStorageEditTitle;
    final String javaScriptStorageKeyLabel;
    final String javaScriptStorageValueLabel;
    final String javaScriptStorageDeleteEntry;
    final String javaScriptStorageKeyError;
    final String javaScriptStorageKeyExists;
    final String javaScriptStorageLimitError;
    final String swipeGestureTitle;
    final String swipeGestureSummary;
    final String zhuyinLayoutTitle;
    final String zhuyinLayoutSummary;
    final String englishQwertyLayoutTitle;
    final String englishQwertyLayoutSummary;
    final String globalJavaScriptTitle;
    final String globalJavaScriptSummary;
    final String globalJavaScriptEmptySummary;
    final String globalJavaScriptConfiguredSummary;
    final String globalJavaScriptHint;
    final String javaScriptRuntimeLimitsTitle;
    final String javaScriptRuntimeLimitsSummary;
    final String javaScriptRuntimeLimitsValueFormat;
    final String javaScriptRuntimeLimitsDialogTitle;
    final String javaScriptRuntimeResponseBodyLimitLabel;
    final String javaScriptRuntimeResponseBodyLimitHint;
    final String javaScriptRuntimeTimeoutMaxLabel;
    final String javaScriptRuntimeTimeoutMaxHint;
    final String javaScriptRuntimeMemoryLimitLabel;
    final String javaScriptRuntimeMemoryLimitHint;
    final String javaScriptRuntimeMaxStackLabel;
    final String javaScriptRuntimeMaxStackHint;
    final String javaScriptRuntimeDialogError;
    final String exportTitle;
    final String exportSummary;
    final String importTitle;
    final String importSummary;
    final String exportDoneMessage;
    final String importDoneMessage;
    final String importFailedTitle;
    final String importFailedSummary;
    final String importInvalidSummary;
    final String resetTitle;
    final String resetSummary;
    final String resetPickGroupTitle;
    final String resetConfirmTitleFormat;
    final String resetConfirmDefaultMessageFormat;
    final String resetConfirmCustomMessageFormat;
    final String resetDoneFormat;
    final String slotTitleFormat;
    final String slotSummaryPlainFormat;
    final String slotSummaryJavaScriptFormat;
    final String editorDisplayLabel;
    final String editorDisplayHint;
    final String editorCommitLabel;
    final String editorCommitHint;
    final String editorUseJavaScriptLabel;
    final String editorAutoUseAllInputLabel;
    final String editorAutoUseAllInputSummary;
    final String toolbarBadge;
    final String editorShowInToolbarLabel;
    final String editorShowInToolbarSummary;
    final String editorToolbarIconLabel;
    final String editorToolbarLabelLabel;
    final String editorToolbarLabelHint;
    final String editorScriptLabel;
    final String editorScriptHint;
    final String editorTimeoutLabel;
    final String editorTimeoutHint;
    final String editorTestInputHint;
    final String editorTestButton;
    final String editorTestRunning;
    final String editorDisplayBlankError;
    final String editorLockedState;
    final String editorUnlockedState;
    final String saveButton;
    final String cancelButton;
    final String closeButton;
    final String clearButton;
    final String resetButton;
    final String testResultTimedOut;
    final String testResultFailedFormat;
    final String testResultFailedGeneric;
    final String testResultOutputFormat;
    final String testResultFinishedNoOutput;
    final String javaScriptGuideExecutionTitle;
    final String javaScriptGuideExecutionSummary;
    final String javaScriptGuideExecutionDialogMessage;
    final String javaScriptGuideReturnTitle;
    final String javaScriptGuideReturnSummary;
    final String javaScriptGuideReturnDialogMessage;
    final String javaScriptGuideHttpTitle;
    final String javaScriptGuideHttpSummary;
    final String javaScriptGuideHttpDialogMessage;
    final String javaScriptGuideLimitsTitle;
    final String javaScriptGuideLimitsSummary;
    final String javaScriptGuideLimitsDialogMessage;
    final String javaScriptGuideExamplesTitle;
    final String javaScriptGuideExamplesSummary;
    final String javaScriptGuideDocsTitle;
    final String javaScriptGuideDocsSummary;
    final String javaScriptGuideExamplesDialogTitle;
    final String javaScriptGuideExamplesCopyButton;
    final String javaScriptGuideExamplesApplyButton;
    final String javaScriptGuideExamplesApplyDialogTitle;
    final String javaScriptGuideExamplesApplyConfirmTitle;
    final String javaScriptGuideExamplesApplyConfirmMessageFormat;
    final String javaScriptGuideExamplesAppliedFormat;
    final String javaScriptGuideExamplesExpandButton;
    final String javaScriptGuideExamplesCollapseButton;
    final String javaScriptGuideExamplesCopiedFormat;
    final String javaScriptGuideExamplesClipboardUnavailable;
    final String examplesSearchHint;
    final String examplesCountFormat;
    final String examplesNoMatches;
    final String examplesCatBasics;
    final String examplesCatHostApis;
    final String examplesCatNetwork;
    final String examplesCatUtils;
    final String hostApiDocsHeaderSummary;
    final String hostApiSearchHint;
    final String hostApiCountFormat;
    final String hostApiNoMatches;
    final String hostApiCopySnippet;
    final String hostApiCatAll;
    final String hostApiCatIo;
    final String hostApiCatHttp;
    final String hostApiCatClipboard;
    final String hostApiCatCursor;
    final String hostApiCatStorage;
    final String hostApiDescInput;
    final String hostApiNoteInput;
    final String hostApiDescCommitText;
    final String hostApiNoteCommitText;
    final String hostApiDescHttpGet;
    final String hostApiDescHttpPost;
    final String hostApiDescHttpRequest;
    final String hostApiNoteHttpCommon;
    final String hostApiNoteHttpRequest;
    final String hostApiDescGetClipboard;
    final String hostApiDescSetClipboard;
    final String hostApiNoteClipboard;
    final String hostApiDescTextBefore;
    final String hostApiDescTextAfter;
    final String hostApiDescDeleteBefore;
    final String hostApiDescDeleteAfter;
    final String hostApiNoteCursorRange;
    final String hostApiDescMoveCursor;
    final String hostApiNoteMoveCursor;
    final String hostApiDescStorageGet;
    final String hostApiDescStorageSet;
    final String hostApiDescStorageRemove;
    final String hostApiDescStorageClear;
    final String hostApiDescStorageKeys;
    final String hostApiDescStorageInfo;
    final String hostApiNoteStorage;
    final String hostApiDescShowToast;
    final String hostApiNoteShowToast;
    final String hostApiDescGetEditorInfo;
    final String hostApiNoteGetEditorInfo;
    final String hostApiDescPerformEditorAction;
    final String hostApiNotePerformEditorAction;
    final String hostApiDescOpenUrl;
    final String hostApiNoteOpenUrl;
    final String hostApiDescHttpFetch;
    final String hostApiNoteHttpFetch;
    final String hostApiDescGetAllText;
    final String hostApiDescReplaceAllText;
    final String hostApiNoteAllText;
    final String hostApiDescSelectAll;
    final String hostApiDescFormatDate;
    final String hostApiNoteFormatDate;
    final String hostApiDescBase64Encode;
    final String hostApiDescBase64Decode;
    final String hostApiNoteEncoding;
    final String hostApiDescSha256;
    final String hostApiDescMd5;
    final String hostApiNoteHash;
    final String hostApiDescUuid;
    final String javaScriptExampleHelloWorldTitle;
    final String javaScriptExampleHelloWorldSummary;
    final String javaScriptExampleReturnInputTitle;
    final String javaScriptExampleReturnInputSummary;
    final String javaScriptExampleIpTitle;
    final String javaScriptExampleIpSummary;
    final String javaScriptExampleOpenAiTitle;
    final String javaScriptExampleOpenAiSummary;
    final String javaScriptExampleTimestampTitle;
    final String javaScriptExampleTimestampSummary;
    final String javaScriptExampleUkTimeTitle;
    final String javaScriptExampleUkTimeSummary;
    final String javaScriptExampleUnitConvertTitle;
    final String javaScriptExampleUnitConvertSummary;
    final String javaScriptExampleCleanClipboardTitle;
    final String javaScriptExampleCleanClipboardSummary;
    final String javaScriptExampleCopyUpperTitle;
    final String javaScriptExampleCopyUpperSummary;
    final String javaScriptExampleSmartBracketsTitle;
    final String javaScriptExampleSmartBracketsSummary;
    final String javaScriptExampleTextExpanderTitle;
    final String javaScriptExampleTextExpanderSummary;
    final String javaScriptExampleCounterTitle;
    final String javaScriptExampleCounterSummary;
    final String javaScriptExampleScratchpadTitle;
    final String javaScriptExampleScratchpadSummary;
    final String javaScriptExampleWebhookPostTitle;
    final String javaScriptExampleWebhookPostSummary;

    private GboardTopRowSwipeStrings(Context context) {
        headerBadge = GboardSettingsText.get(context,
                R.string.gboard_patches_header_badge);
        entryTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_title);
        entrySummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_summary);
        headerSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_header_summary);
        errorTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_error_title);
        errorSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_error_summary);
        sectionGeneral = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_section_general);
        sectionFloatingPanel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_section_floating_panel);
        sectionBehavior = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_section_behavior);
        sectionLayouts = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_section_layouts);
        sectionJavaScript = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_section_javascript);
        sectionSlots = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_section_slots);
        sectionTransfer = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_section_transfer);
        sectionAdvanced = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_section_advanced);
        sectionJavaScriptGuide = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_section_javascript_guide);
        enabledTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_enabled_title);
        enabledSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_enabled_summary);
        toolbarPanelTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_toolbar_panel_title);
        toolbarPanelSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_toolbar_panel_summary);
        panelAutoCloseTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_panel_auto_close_title);
        panelAutoCloseSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_panel_auto_close_summary);
        panelColumnsTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_panel_columns_title);
        panelColumnsSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_panel_columns_summary);
        panelColumnsOptionFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_panel_columns_option);
        panelColumnsCustom = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_panel_columns_custom);
        panelColumnsCustomHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_panel_columns_custom_hint);
        panelColumnsCustomError = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_panel_columns_custom_error);
        defaultGroupName = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_default_group_name);
        groupEmptyMessage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_group_empty);
        groupEmptyHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_group_empty_hint);
        manageActionsTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_manage_actions_title);
        manageActionsSummaryFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_manage_actions_summary);
        actionsHeaderSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_actions_header_summary);
        sectionManage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_section_manage);
        actionTopRowBadgeFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_action_top_row_badge);
        manageGroupsTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_manage_groups_title);
        manageGroupsSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_manage_groups_summary);
        groupAddButton = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_group_add_button);
        groupRenameTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_group_rename_title);
        groupNameHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_group_name_hint);
        groupDeleteButton = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_group_delete_button);
        groupReorderButton = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_group_reorder_button);
        groupReorderMessage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_group_reorder_message);
        addActionTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_add_action_title);
        addActionSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_add_action_summary);
        reorderActionsTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_reorder_actions_title);
        reorderActionsSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_reorder_actions_summary);
        reorderActionsMessage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_reorder_actions_message);
        editorGroupLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_group_label);
        editorDeleteButton = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_delete_button);
        javaScriptRuntimeStorageLimitLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_runtime_storage_limit_label);
        javaScriptRuntimeStorageLimitHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_runtime_storage_limit_hint);
        javaScriptStorageTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_title);
        javaScriptStorageSummaryFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_summary_format);
        javaScriptStorageEmpty = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_empty);
        javaScriptStorageClearAll = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_clear_all);
        javaScriptStorageCleared = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_cleared);
        javaScriptStorageEditTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_edit_title);
        javaScriptStorageKeyLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_key_label);
        javaScriptStorageValueLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_value_label);
        javaScriptStorageDeleteEntry = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_delete_entry);
        javaScriptStorageKeyError = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_key_error);
        javaScriptStorageKeyExists = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_key_exists);
        javaScriptStorageLimitError = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_storage_limit_error);
        swipeGestureTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_swipe_gesture_title);
        swipeGestureSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_swipe_gesture_summary);
        zhuyinLayoutTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_layout_zhuyin_title);
        zhuyinLayoutSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_layout_zhuyin_summary);
        englishQwertyLayoutTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_layout_english_qwerty_title);
        englishQwertyLayoutSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_layout_english_qwerty_summary);
        globalJavaScriptTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_global_javascript_title);
        globalJavaScriptSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_global_javascript_summary);
        globalJavaScriptEmptySummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_global_javascript_empty_summary);
        globalJavaScriptConfiguredSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_global_javascript_configured_summary);
        globalJavaScriptHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_global_javascript_hint);
        javaScriptRuntimeLimitsTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_title);
        javaScriptRuntimeLimitsSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_summary);
        javaScriptRuntimeLimitsValueFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_value);
        javaScriptRuntimeLimitsDialogTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_dialog_title);
        javaScriptRuntimeResponseBodyLimitLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_response_body_label);
        javaScriptRuntimeResponseBodyLimitHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_response_body_hint);
        javaScriptRuntimeTimeoutMaxLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_timeout_max_label);
        javaScriptRuntimeTimeoutMaxHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_timeout_max_hint);
        javaScriptRuntimeMemoryLimitLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_memory_label);
        javaScriptRuntimeMemoryLimitHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_memory_hint);
        javaScriptRuntimeMaxStackLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_stack_label);
        javaScriptRuntimeMaxStackHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_stack_hint);
        javaScriptRuntimeDialogError = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_runtime_limits_dialog_error);
        exportTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_export_title);
        exportSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_export_summary);
        importTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_import_title);
        importSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_import_summary);
        exportDoneMessage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_export_done);
        importDoneMessage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_import_done);
        importFailedTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_import_failed_title);
        importFailedSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_import_failed_summary);
        importInvalidSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_import_invalid_summary);
        resetTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_reset_title);
        resetSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_reset_summary);
        resetPickGroupTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_reset_pick_group_title);
        resetConfirmTitleFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_reset_confirm_title);
        resetConfirmDefaultMessageFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_reset_confirm_message);
        resetConfirmCustomMessageFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_reset_confirm_custom_message);
        resetDoneFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_reset_done_format);
        slotTitleFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_slot_title);
        slotSummaryPlainFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_slot_summary_plain);
        slotSummaryJavaScriptFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_slot_summary_javascript);
        editorDisplayLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_display_label);
        editorDisplayHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_display_hint);
        editorCommitLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_commit_label);
        editorCommitHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_commit_hint);
        editorUseJavaScriptLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_use_javascript);
        editorAutoUseAllInputLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_auto_use_all_input);
        editorAutoUseAllInputSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_auto_use_all_input_summary);
        toolbarBadge = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_toolbar_badge);
        editorShowInToolbarLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_show_in_toolbar_label);
        editorShowInToolbarSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_show_in_toolbar_summary);
        editorToolbarIconLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_toolbar_icon_label);
        editorToolbarLabelLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_toolbar_label_label);
        editorToolbarLabelHint = GboardSettingsText.format(
                context,
                R.string.gboard_patches_top_row_editor_toolbar_label_hint,
                "\\n");
        editorScriptLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_script_label);
        editorScriptHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_script_hint);
        editorTimeoutLabel = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_timeout_label);
        editorTimeoutHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_timeout_hint);
        editorTestInputHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_test_input_hint);
        editorTestButton = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_test_button);
        editorTestRunning = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_test_running);
        editorDisplayBlankError = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_display_blank_error);
        editorLockedState = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_locked_state);
        editorUnlockedState = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_editor_unlocked_state);
        saveButton = GboardSettingsText.get(context,
                R.string.gboard_patches_dialog_save);
        cancelButton = GboardSettingsText.get(context,
                R.string.gboard_patches_dialog_cancel);
        closeButton = GboardSettingsText.get(context,
                R.string.gboard_patches_dialog_close);
        clearButton = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_clear_button);
        resetButton = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_reset_button);
        testResultTimedOut = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_test_result_timed_out);
        testResultFailedFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_test_result_failed);
        testResultFailedGeneric = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_test_result_failed_generic);
        testResultOutputFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_test_result_output);
        testResultFinishedNoOutput = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_test_result_finished_no_output);
        javaScriptGuideExecutionTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_execution_title);
        javaScriptGuideExecutionSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_execution_summary);
        javaScriptGuideExecutionDialogMessage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_execution_dialog_message);
        javaScriptGuideReturnTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_return_title);
        javaScriptGuideReturnSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_return_summary);
        javaScriptGuideReturnDialogMessage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_return_dialog_message);
        javaScriptGuideHttpTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_http_title);
        javaScriptGuideHttpSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_http_summary);
        javaScriptGuideHttpDialogMessage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_http_dialog_message);
        javaScriptGuideLimitsTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_limits_title);
        javaScriptGuideLimitsSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_limits_summary);
        javaScriptGuideLimitsDialogMessage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_limits_dialog_message);
        javaScriptGuideExamplesTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_title);
        javaScriptGuideExamplesSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_summary);
        javaScriptGuideDocsTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_docs_title);
        javaScriptGuideDocsSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_docs_summary);
        javaScriptGuideExamplesDialogTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_dialog_title);
        javaScriptGuideExamplesCopyButton = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_copy_button);
        javaScriptGuideExamplesApplyButton = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_apply_button);
        javaScriptGuideExamplesApplyDialogTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_apply_dialog_title);
        javaScriptGuideExamplesApplyConfirmTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_apply_confirm_title);
        javaScriptGuideExamplesApplyConfirmMessageFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_apply_confirm_message);
        javaScriptGuideExamplesAppliedFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_applied_format);
        javaScriptGuideExamplesExpandButton = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_expand_button);
        javaScriptGuideExamplesCollapseButton = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_collapse_button);
        javaScriptGuideExamplesCopiedFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_copied_format);
        javaScriptGuideExamplesClipboardUnavailable = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_examples_clipboard_unavailable);
        examplesSearchHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_examples_search_hint);
        examplesCountFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_examples_count);
        examplesNoMatches = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_examples_no_matches);
        examplesCatBasics = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_examples_cat_basics);
        examplesCatHostApis = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_guide_http_title);
        examplesCatNetwork = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_examples_cat_network);
        examplesCatUtils = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_examples_cat_utils);
        hostApiDocsHeaderSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_docs_header_summary);
        hostApiSearchHint = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_search_hint);
        hostApiCountFormat = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_count_format);
        hostApiNoMatches = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_no_matches);
        hostApiCopySnippet = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_copy_snippet);
        hostApiCatAll = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_cat_all);
        hostApiCatIo = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_cat_io);
        hostApiCatHttp = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_cat_http);
        hostApiCatClipboard = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_cat_clipboard);
        hostApiCatCursor = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_cat_cursor);
        hostApiCatStorage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_cat_storage);
        hostApiDescInput = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_input);
        hostApiNoteInput = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_input);
        hostApiDescCommitText = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_commit_text);
        hostApiNoteCommitText = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_commit_text);
        hostApiDescHttpGet = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_http_get);
        hostApiDescHttpPost = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_http_post);
        hostApiDescHttpRequest = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_http_request);
        hostApiNoteHttpCommon = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_http_common);
        hostApiNoteHttpRequest = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_http_request);
        hostApiDescGetClipboard = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_get_clipboard);
        hostApiDescSetClipboard = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_set_clipboard);
        hostApiNoteClipboard = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_clipboard);
        hostApiDescTextBefore = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_text_before);
        hostApiDescTextAfter = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_text_after);
        hostApiDescDeleteBefore = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_delete_before);
        hostApiDescDeleteAfter = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_delete_after);
        hostApiNoteCursorRange = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_cursor_range);
        hostApiDescMoveCursor = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_move_cursor);
        hostApiNoteMoveCursor = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_move_cursor);
        hostApiDescStorageGet = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_storage_get);
        hostApiDescStorageSet = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_storage_set);
        hostApiDescStorageRemove = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_storage_remove);
        hostApiDescStorageClear = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_storage_clear);
        hostApiDescStorageKeys = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_storage_keys);
        hostApiDescStorageInfo = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_storage_info);
        hostApiNoteStorage = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_storage);
        hostApiDescShowToast = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_show_toast);
        hostApiNoteShowToast = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_show_toast);
        hostApiDescGetEditorInfo = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_get_editor_info);
        hostApiNoteGetEditorInfo = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_get_editor_info);
        hostApiDescPerformEditorAction = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_perform_editor_action);
        hostApiNotePerformEditorAction = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_perform_editor_action);
        hostApiDescOpenUrl = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_open_url);
        hostApiNoteOpenUrl = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_open_url);
        hostApiDescHttpFetch = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_http_fetch);
        hostApiNoteHttpFetch = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_http_fetch);
        hostApiDescGetAllText = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_get_all_text);
        hostApiDescReplaceAllText = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_replace_all_text);
        hostApiNoteAllText = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_all_text);
        hostApiDescSelectAll = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_select_all);
        hostApiDescFormatDate = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_format_date);
        hostApiNoteFormatDate = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_format_date);
        hostApiDescBase64Encode = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_base64_encode);
        hostApiDescBase64Decode = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_base64_decode);
        hostApiNoteEncoding = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_encoding);
        hostApiDescSha256 = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_sha256);
        hostApiDescMd5 = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_md5);
        hostApiNoteHash = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_note_hash);
        hostApiDescUuid = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_host_api_desc_uuid);
        javaScriptExampleHelloWorldTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_hello_world_title);
        javaScriptExampleHelloWorldSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_hello_world_summary);
        javaScriptExampleReturnInputTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_return_input_title);
        javaScriptExampleReturnInputSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_return_input_summary);
        javaScriptExampleIpTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_ip_title);
        javaScriptExampleIpSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_ip_summary);
        javaScriptExampleOpenAiTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_openai_title);
        javaScriptExampleOpenAiSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_openai_summary);
        javaScriptExampleTimestampTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_timestamp_title);
        javaScriptExampleTimestampSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_timestamp_summary);
        javaScriptExampleUkTimeTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_uk_time_title);
        javaScriptExampleUkTimeSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_uk_time_summary);
        javaScriptExampleUnitConvertTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_unit_convert_title);
        javaScriptExampleUnitConvertSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_unit_convert_summary);
        javaScriptExampleCleanClipboardTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_clean_clipboard_title);
        javaScriptExampleCleanClipboardSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_clean_clipboard_summary);
        javaScriptExampleCopyUpperTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_copy_upper_title);
        javaScriptExampleCopyUpperSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_copy_upper_summary);
        javaScriptExampleSmartBracketsTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_smart_brackets_title);
        javaScriptExampleSmartBracketsSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_smart_brackets_summary);
        javaScriptExampleTextExpanderTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_text_expander_title);
        javaScriptExampleTextExpanderSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_text_expander_summary);
        javaScriptExampleCounterTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_counter_title);
        javaScriptExampleCounterSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_counter_summary);
        javaScriptExampleScratchpadTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_scratchpad_title);
        javaScriptExampleScratchpadSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_scratchpad_summary);
        javaScriptExampleWebhookPostTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_webhook_post_title);
        javaScriptExampleWebhookPostSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_top_row_js_example_webhook_post_summary);
    }

    public static GboardTopRowSwipeStrings from(Context context) {
        return new GboardTopRowSwipeStrings(context);
    }

    String slotTitle(int index) {
        return String.format(slotTitleFormat, index + 1);
    }

    String resetConfirmTitle(String groupName) {
        return String.format(resetConfirmTitleFormat, groupName);
    }

    String resetConfirmDefaultMessage(String groupName) {
        return String.format(resetConfirmDefaultMessageFormat, groupName);
    }

    String resetConfirmCustomMessage(String groupName) {
        return String.format(resetConfirmCustomMessageFormat, groupName);
    }

    String resetDoneMessage(String groupName) {
        return String.format(resetDoneFormat, groupName);
    }

    String manageActionsSummary(int actionCount, int groupCount) {
        return String.format(manageActionsSummaryFormat, actionCount, groupCount);
    }

    String actionRowTitle(int localIndex, String displayText, int globalIndex) {
        return "#" + (localIndex + 1);
    }

    String panelColumnsOption(int columns) {
        return String.format(panelColumnsOptionFormat, columns);
    }

    String hostApiCountLabel(int count) {
        return String.format(hostApiCountFormat, count);
    }

    String examplesCountLabel(int count) {
        return String.format(examplesCountFormat, count);
    }

    String groupDisplayName(GboardTopRowSwipeSettings.ActionGroup group) {
        if (group == null) {
            return defaultGroupName;
        }
        if (group.name != null && !group.name.trim().isEmpty()) {
            return group.name.trim();
        }
        if (GboardTopRowSwipeSettings.DEFAULT_GROUP_ID.equals(group.id)) {
            return defaultGroupName;
        }
        return group.id;
    }

    String groupDisplayNameById(List<GboardTopRowSwipeSettings.ActionGroup> groups, String groupId) {
        if (groups != null && groupId != null) {
            for (GboardTopRowSwipeSettings.ActionGroup group : groups) {
                if (group != null && groupId.equals(group.id)) {
                    return groupDisplayName(group);
                }
            }
        }
        return defaultGroupName;
    }

    String groupsOverviewSummary(List<GboardTopRowSwipeSettings.ActionGroup> groups) {
        if (groups == null || groups.isEmpty()) {
            return manageGroupsSummary;
        }
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < groups.size(); i++) {
            if (i > 0) {
                names.append(" · ");
            }
            names.append(groupDisplayName(groups.get(i)));
        }
        return manageGroupsSummary + "\n" + names;
    }

    String javaScriptStorageSummary(int keyCount, int usedBytes, int limitBytes) {
        return String.format(
                javaScriptStorageSummaryFormat,
                keyCount,
                formatStorageBytes(usedBytes),
                formatKiB(limitBytes));
    }

    String javaScriptRuntimeLimitsCurrentValue(
            GboardTopRowSwipeSettings.JavaScriptRuntimeLimits javaScriptRuntimeLimits) {
        GboardTopRowSwipeSettings.JavaScriptRuntimeLimits limits =
                javaScriptRuntimeLimits != null ? javaScriptRuntimeLimits
                        : GboardTopRowSwipeSettings.defaultJavaScriptRuntimeLimits();
        return String.format(javaScriptRuntimeLimitsValueFormat,
                formatKiB(limits.responseBodyLimitBytes),
                formatMs(limits.timeoutMaxMs),
                formatMiB(limits.memoryLimitBytes),
                formatKiB(limits.maxStackBytes))
                + " · " + formatKiB(limits.storageLimitBytes);
    }

    static String formatStorageBytes(int bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        return String.format(Locale.US, "%.1f KiB", bytes / 1024.0);
    }

    String slotSummary(GboardTopRowSwipeSettings.SlotText slot) {
        if (slot == null) {
            return "";
        }
        String base;
        if (slot.isJavaScript) {
            base = String.format(slotSummaryJavaScriptFormat,
                    slot.displayText,
                    slot.timeoutMs,
                    scriptPreview(slot.scriptText));
        } else {
            base = String.format(slotSummaryPlainFormat, slot.displayText, slot.commitText);
        }
        if (slot.showInToolbar && toolbarBadge != null && !toolbarBadge.isBlank()) {
            return base + " \u2022 " + toolbarBadge;
        }
        return base;
    }

    String globalJavaScriptSummary(String globalJavaScript) {
        String preview = scriptPreview(globalJavaScript);
        if (preview.isEmpty()) {
            return globalJavaScriptSummary + "\n" + globalJavaScriptEmptySummary;
        }
        return globalJavaScriptSummary + "\n"
                + String.format(globalJavaScriptConfiguredSummary, preview);
    }

    String testResultMessage(boolean success, boolean timedOut, boolean shouldCommit,
            String committedText, String errorMessage) {
        if (timedOut) {
            return testResultTimedOut;
        }
        if (!success || errorMessage != null) {
            String message = errorMessage != null && !errorMessage.isBlank()
                    ? errorMessage : testResultFailedGeneric;
            return String.format(testResultFailedFormat, message);
        }
        if (shouldCommit && committedText != null) {
            return String.format(testResultOutputFormat, committedText);
        }
        return testResultFinishedNoOutput;
    }

    private static String scriptPreview(String script) {
        String preview = script != null ? script.trim() : "";
        preview = preview.replace('\r', ' ').replace('\n', ' ');
        while (preview.contains("  ")) {
            preview = preview.replace("  ", " ");
        }
        if (preview.length() <= SCRIPT_PREVIEW_MAX_LENGTH) {
            return preview;
        }
        return preview.substring(0, SCRIPT_PREVIEW_MAX_LENGTH - 3) + "...";
    }

    private static String formatKiB(int bytes) {
        return (bytes / 1024) + " KiB";
    }

    private static String formatMiB(int bytes) {
        return (bytes / (1024 * 1024)) + " MiB";
    }

    private static String formatMs(int value) {
        return value + " ms";
    }
}
