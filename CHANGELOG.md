## [5.5.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v5.4.0...v5.5.0-dev.1) (2027-01-01)

### ✨ New Features

* **Gboard:** enhance **Custom Symbols** with customizable key labels, Unicode code point input, and live key previews. ([#347](https://github.com/jasonwu1994/Gboard-patches/issues/347))
  * Assign a custom display name to any symbol while preserving its original input. For example, a key labeled `NBSP` can insert a non-breaking space (`U+00A0`).
  * Automatically display recognizable labels for common invisible characters, including `ZWSP`, `NBSP`, `ZWJ`, `ZWNJ`, `LRM`, and `RLM`.
  * Redesign the symbol group editor with two input methods: **Add in bulk** and **Add one symbol**.
  * **Add in bulk** supports space-separated symbols, automatically removes duplicates, and displays the number of new symbols to be added.
  * **Add one symbol** supports both **Direct input** and **Unicode code point** modes, such as `U+200B` or `200B`. Each mode preserves its own draft when switching between them.
  * Add a live **Key preview** showing the key's appearance, actual input, and corresponding Unicode code points before saving.
  * Tap an existing symbol to edit its input, change its display name, or remove it from the group.
  * Automatically share custom display names across all groups, favorites, and recently used symbols with the same input.
  * Support importing and exporting both v1 and v2 JSON presets. Plain symbol lists continue to use v1, while custom labels and symbols containing spaces automatically use v2.
  * Apply saved changes to symbol groups, display names, and column counts the next time the panel is opened, without restarting Gboard.
* **Gboard:** improve **Snippets & Scripts** with detailed import diagnostics, customizable resource limits, more efficient global script exports, and built-in JavaScript syntax checking. ([#326](https://github.com/jasonwu1994/Gboard-patches/issues/326))
  * Display detailed error messages when importing invalid JSON files, including the affected field, expected and actual data types, invalid values, duplicate IDs, and JSON syntax error locations. Copy error details directly for easier troubleshooting.
  * Remove fixed limits on the number of actions, groups, and global scripts. Import larger configurations without arbitrary count or file size restrictions, subject to available device resources.
  * Add **Import format & limits** to the settings page to explain the JSON structure, required fields, supported formats, and technical limitations.
  * Allow users to freely customize JavaScript execution timeouts, HTTP response sizes, memory limits, stack sizes, and persistent storage capacity. Values exceeding the defaults display a warning but can still be saved. Restore the default values at any time.
  * Remove fixed limits on the number and length of persistent storage keys. Storage usage is now governed by the configured storage capacity.
  * Simplify JSON exports by storing global scripts exclusively in `globalScripts`, eliminating duplicated code in `globalJavaScript` and reducing export file sizes. Older configurations using `globalJavaScript` remain supported.
  * Add **Check syntax** to both action and global JavaScript editors. Validate unsaved code together with enabled global scripts without executing it, making network requests, accessing the clipboard, or modifying persistent storage.
  * Display syntax errors with the affected script name, line number, and column number for easier debugging.

### ✨ 新功能

* **Gboard:** 強化**自訂符號**功能，新增自訂按鍵顯示名稱、Unicode 碼位輸入及即時按鍵預覽。([#347](https://github.com/jasonwu1994/Gboard-patches/issues/347))
  * 支援為任意符號設定自訂顯示名稱，並保留原始輸入內容。例如，將按鍵顯示名稱設為 `NBSP`，點擊時實際輸入不換行空格（`U+00A0`）。
  * 自動為常見的不可見字元顯示容易辨識的名稱，包含 `ZWSP`、`NBSP`、`ZWJ`、`ZWNJ`、`LRM` 及 `RLM`。
  * 重新設計符號群組編輯介面，提供**批次加入**及**新增單一符號**兩種新增方式。
  * **批次加入**支援以空格分隔多個符號，自動排除重複項目，並即時顯示實際可新增的符號數量。
  * **新增單一符號**支援**直接輸入**及 **Unicode 碼位**兩種模式，例如 `U+200B` 或 `200B`。切換模式時會分別保留各自的輸入草稿。
  * 新增即時**按鍵預覽**，儲存前即可查看按鍵外觀、實際輸入內容及對應的 Unicode 碼位。
  * 點擊已加入的符號即可修改輸入內容、變更顯示名稱或從群組中移除。
  * 相同輸入內容的符號會在所有自訂群組、收藏及最近使用紀錄中共用顯示名稱。
  * 支援匯入及匯出 v1 與 v2 兩種 JSON 格式。一般符號清單維持使用 v1，設定自訂顯示名稱或包含空白字元時會自動使用 v2。
  * 儲存符號群組、顯示名稱或欄數後，下次開啟自訂符號面板即可立即套用變更，無須重新啟動 Gboard。
* **Gboard:** 強化**常用片段與腳本**，新增詳細匯入錯誤診斷、自訂資源限制、最佳化全域腳本匯出，並加入內建 JavaScript 語法檢查功能。([#326](https://github.com/jasonwu1994/Gboard-patches/issues/326))
  * 匯入無效的 JSON 檔案時，顯示詳細錯誤原因，包含發生錯誤的欄位、預期與實際資料型別、無效數值、重複 ID，以及 JSON 語法錯誤的行列位置，並支援直接複製錯誤詳情，方便除錯。
  * 移除動作、群組及全域腳本的固定數量上限。可自由匯入更大型的設定檔，實際可用容量取決於裝置資源。
  * 設定頁新增**匯入格式與限制**，說明 JSON 結構、必要欄位、支援格式及技術限制。
  * 開放自由調整 JavaScript 執行逾時、HTTP 回應大小、記憶體限制、堆疊大小及持久化儲存容量。超過預設值時會顯示風險提醒，仍可直接儲存，並支援隨時重設為預設值。
  * 移除持久化儲存的鍵值數量及鍵名長度上限，改由使用者設定的儲存容量控制。
  * 最佳化 JSON 匯出格式，全域腳本僅儲存於 `globalScripts`，移除 `globalJavaScript` 中重複的程式碼，減少匯出檔案大小，同時保留舊版 `globalJavaScript` 設定檔的匯入相容性。
  * 動作及全域 JavaScript 編輯器新增**檢查語法**功能。可在儲存前，搭配已啟用的全域腳本檢查草稿語法，過程中不會執行程式碼、發送網路請求、存取剪貼簿或修改持久化儲存資料。
  * 語法錯誤時顯示對應的腳本名稱、行號及欄位位置，方便快速定位問題。

## [5.4.0](https://github.com/jasonwu1994/Gboard-patches/compare/v5.3.0...v5.4.0) (2026-12-31)

### ✨ New Features

* **Gboard:** completely redesign **Custom Symbols** with a dedicated toolbar panel, customizable symbol groups, favorites, and drag-and-drop sorting. ([#323](https://github.com/jasonwu1994/Gboard-patches/issues/323))
  * Access **Custom Symbols** directly from the Gboard toolbar across all keyboard languages. The previous long-press comma shortcut (`♥`) and emoji keyboard tab have been removed.
  * Support both the primary toolbar and **Second Toolbar Row**.
  * Preserve all 11 built-in symbol categories and existing recently used symbols when upgrading.
  * Create, edit, delete, and reorder up to 32 custom groups, with up to 256 entries per group. Each entry supports multiple characters, such as `()`, `[]`, `「」`, and `≧`.
  * Add a **Favorites** category supporting up to 512 symbols. Tap **☆** to enter editing mode, then tap symbols to add or remove them from favorites.
  * Long-press and drag symbols directly within custom groups and favorites to rearrange them. Built-in categories retain their original order.
  * Swipe left or right to switch categories. The category bar automatically hides when scrolling down and reappears when scrolling up, providing more space for symbols.
  * Customize the number of symbols per row from 4 to 10 (default: 8). Symbol sizes automatically adjust to fit the available space.
  * Pin the panel to continuously insert symbols, or unpin it to automatically close after inserting a symbol.
  * Remember the last selected category and up to 48 recently used symbols.
  * Support importing and exporting custom groups and layout settings as JSON files.
  * Integrate custom groups, favorites, recent history, and pin preferences with **Export/Import Patches settings**.
  * Add a dedicated settings page under **Patches → Keys, Layout & Symbols → Custom Symbols**, accessible directly from the panel.
* **Gboard:** expand **Snippets & Scripts** with per-group layouts, multiple global scripts, interactive JavaScript actions, and improved debugging. ([#326](https://github.com/jasonwu1994/Gboard-patches/issues/326))
  * Set each group to display 1 to 10 items per row or keep the global setting.
  * Manage multiple scripts on the new **Global JavaScript** page. Search, filter, duplicate, reorder, and enable or disable scripts individually. Enabled scripts load in order, and changes take effect on the next run without restarting Gboard.
  * Lock or unlock code in the global script editor just like in the action editor. Test a draft with other enabled scripts before saving it.
  * Automatically migrate existing global code to an enabled **Default** script. Both Snippets & Scripts and Patches backups preserve script names, code, order, and enabled states.
  * Enable **Show JavaScript errors** to display errors on the keyboard for up to 6 seconds. **JavaScript error history** keeps up to 100 errors from keyboard actions and editor tests over the last 24 hours. View source locations, jump to the affected global script, or copy one or all entries.
  * Upgrade **QuickJS-NG** from v0.18.0 to v0.19.0 and introduce **Host API v2** with 18 new methods.
  * Use `await requestChoice(items)` and `await requestConfirmation(message)` to ask for a choice or confirmation while a script is running. Each prompt can wait up to 60 seconds without using the script’s execution time.
  * Display results directly on the keyboard for copying or insertion with `showResult()`, compare edits before applying them with `previewChanges()`, or let users pick a final result with `showResultPicker()`.
  * Read and adjust the selection with `getSelection()` and `setSelection()`, highlight a placeholder with `insertTextAndSelect()`, and use `replaceInputIfUnchanged()` to avoid overwriting text edited while waiting for a response.
  * Inspect the input source, runtime capabilities, and remaining execution time with `getInputInfo()`, `getRuntimeInfo()`, and `getRemainingTimeMs()`.
  * Add `console.log()`, `console.info()`, `console.warn()`, `console.error()`, `console.time()`, and `console.timeEnd()`. Test reports now show output, simulated edits, elapsed time, and separately copyable Console logs and HTTP request details.
  * Set per-request limits in `httpFetch()` and `httpRequest()` with `timeoutMs`, `connectTimeoutMs`, `readTimeoutMs`, and `responseBodyLimitBytes`. Scripts can catch a request timeout and try a fallback service within the remaining execution time.
  * Pass query parameters and JSON payloads with `params` and `json`. Use structured HTTP error codes, `durationMs`, and `retryAfterMs` to handle failures and rate limits.
  * Expand **Script templates** from 14 to 26, including smart replies, text formatting, and HTTP fallback requests. Try a template with sample input or add it as a new action in a group of your choice.
  * Organize the 50 entries in the **Host API reference** into 10 categories. Both pages support search, show category counts, and link each API to related templates and back.

### 🐛 Bug Fixes

* **Gboard:** fix a gap below **Custom Symbols**, **Snippets & Scripts**, and JavaScript panels that could expose the bottom row of keys on devices such as the Galaxy S25 Ultra.
  * Docked panels now follow the visible keyboard bounds as the keyboard or navigation bar changes size. System navigation controls remain accessible.
  * Prevent hidden or detached keyboards from causing panels to cover the entire input area or intercept taps.
* **Gboard:** prevent delayed script results from replacing newer panels or overwriting newer changes to script storage after a choice or confirmation.
* **Gboard:** fix incorrectly appended query parameters when a URL ends in a literal `?`. `PATCH` requests now read the final response even if the server sends an interim response first.
* **Gboard:** fix compatibility issues with Gboard's **Floating Keyboard** mode. ([#327](https://github.com/jasonwu1994/Gboard-patches/issues/327))
  * **Snippets & Scripts** and **Custom Symbols** panels now open directly within the floating keyboard instead of appearing at the top of the screen.
  * Both panels automatically follow the keyboard when moved or resized, while keeping the bottom drag handle accessible.
  * Fix an issue where tapping panel items could fail to insert text, trigger the underlying application, or unexpectedly close a pinned panel.
  * **Simple Calculator** suggestions now follow the floating keyboard's suggestion bar and automatically adjust to the available width. Suggestions temporarily hide when there is insufficient space to display the complete result.
  * Prevent underlying toolbar icons from showing through the calculator suggestion bar or receiving unintended taps.
  * **Second Toolbar Row** now automatically repositions itself when switching between floating and docked keyboard modes, preserving the configured toolbar position.
  * Improve panel cleanup and prevent outdated overlays from remaining visible or intercepting touches when switching keyboard modes.
* **Gboard:** fix an issue where **AI Writing Tools** would immediately display "Can't use this tool right now. Try again later." when using the Gboard server backend. ([#336](https://github.com/jasonwu1994/Gboard-patches/issues/336))

### ✨ 新功能

* **Gboard:** 全面重構**自訂符號**，新增獨立的工具列面板、自訂符號群組、收藏及拖曳排序功能。([#323](https://github.com/jasonwu1994/Gboard-patches/issues/323))
  * 現在可直接從 Gboard 工具列開啟**自訂符號**，適用於所有語言鍵盤。移除原本長按逗號的愛心（`♥`）快捷入口及表情符號鍵盤底部分頁。
  * 支援將自訂符號加入第一排工具列及**第二排工具列**。
  * 升級時保留原有的 11 種內建符號分類及最近使用紀錄。
  * 支援新增、編輯、刪除及拖曳排序自訂群組，最多可建立 32 個群組，每組最多 256 個項目。每個項目皆支援多字元組合，例如 `()`、`[]`、`「」`、`≧`。
  * 新增**收藏**分類，最多可收藏 512 個符號。點擊 **☆** 進入編輯模式後，即可點選符號加入或移除收藏。
  * 可直接在自訂群組及收藏面板中長按並拖曳符號調整順序，內建分類維持原始排序。
  * 支援左右滑動切換分類。向下捲動時自動隱藏分類列，向上捲動時重新顯示，提供更多符號顯示空間。
  * 支援自訂每列顯示 4 至 10 個符號（預設 8 個），符號大小會依照可用空間自動調整。
  * 支援釘選面板以連續輸入符號，取消釘選後則會在輸入符號後自動關閉面板。
  * 自動記住上次選擇的分類及最多 48 筆最近使用的符號。
  * 支援透過 JSON 檔案匯出及匯入自訂群組與版面設定。
  * 自訂群組、收藏、最近使用紀錄及釘選狀態皆整合至**匯出／匯入 Patches 設定**功能。
  * 在 **Patches → 按鍵、版面與符號 → 自訂符號** 新增獨立設定頁面，也可直接從面板開啟設定。
* **Gboard:** 擴充**常用片段與腳本**，支援各群組獨立欄數、多個全域腳本、互動式 JavaScript 動作，並強化除錯功能。([#326](https://github.com/jasonwu1994/Gboard-patches/issues/326))
  * 各群組可獨立設定每列顯示 1 至 10 個項目，或沿用全域欄數。
  * 新增獨立的**全域 JavaScript** 管理頁面，支援搜尋、篩選、建立副本、拖曳排序，以及個別啟用或停用腳本。已啟用的腳本會依序載入，變更於下次執行時生效，無須重新啟動 Gboard。
  * 全域腳本編輯器沿用一般動作編輯器的「🔒 已鎖定」與「🔓 已解鎖」切換功能。儲存前可將草稿與其他已啟用的腳本一起測試。
  * 升級時，原有的全域程式碼會自動轉為已啟用的「預設」腳本。透過「常用片段與腳本」或 Patches 匯出／匯入設定時，皆會保留腳本名稱、程式碼、順序及啟用狀態。
  * 開啟**顯示 JavaScript 錯誤詳情**後，鍵盤會顯示錯誤訊息最多 6 秒。**JavaScript 錯誤紀錄**會保留最近 24 小時內的鍵盤動作及編輯器測試錯誤，最多 100 筆。可查看錯誤位置、跳轉至相關全域腳本，或複製單筆及全部紀錄。
  * 將 **QuickJS-NG** 從 v0.18.0 升級至 v0.19.0，推出 **Host API v2**，新增 18 個方法。
  * 支援透過 `await requestChoice(items)` 和 `await requestConfirmation(message)` 在腳本執行途中讓使用者選擇或確認，再依回答繼續執行。每次互動最多可等待 60 秒，等待時間不計入腳本執行時限。
  * 支援透過 `showResult()` 在鍵盤上顯示可複製或插入的結果、使用 `previewChanges()` 比較修改前後的文字，或透過 `showResultPicker()` 從多個候選結果中選擇要套用的內容。
  * 可透過 `getSelection()` 和 `setSelection()` 讀取及調整選取範圍、使用 `insertTextAndSelect()` 插入範本並反白待填文字，以及透過 `replaceInputIfUnchanged()` 避免覆蓋等待回應期間修改的文字。
  * 新增 `getInputInfo()`、`getRuntimeInfo()` 和 `getRemainingTimeMs()`，可查詢輸入來源、執行環境支援的功能及剩餘執行時間。
  * 新增 `console.log()`、`console.info()`、`console.warn()`、`console.error()`、`console.time()` 和 `console.timeEnd()`。測試報告會顯示輸出結果、模擬輸入框的變化及執行耗時，並可分別複製 Console 紀錄與 HTTP 請求明細。
  * `httpFetch()` 和 `httpRequest()` 支援透過 `timeoutMs`、`connectTimeoutMs`、`readTimeoutMs` 和 `responseBodyLimitBytes` 個別設定請求總逾時、連線逾時、讀取逾時及回應大小上限。腳本可捕捉單次請求逾時，在剩餘執行時間內改用備援服務。
  * 支援透過 `params` 和 `json` 傳送查詢參數與 JSON 內容。腳本可根據 HTTP 錯誤代碼、請求耗時 `durationMs` 及建議重試等待時間 `retryAfterMs` 處理請求失敗與流量限制。
  * **腳本範本**從 14 個增加至 26 個，包含「智慧回覆」、「文字格式轉換」及「HTTP 逾時與備援請求」。可直接使用範例輸入試跑，或選擇群組後新增為獨立動作。
  * **Host API 參考**將 50 個項目整理為 10 大分類。兩個頁面皆支援搜尋、顯示各分類的項目數量，並可在 API 用法與相關範本之間雙向跳轉。

### 🐛 修復

* **Gboard:** 修復在 Galaxy S25 Ultra 等裝置上開啟**自訂符號**、**常用片段與腳本**或 JavaScript 面板時，底部可能露出原生鍵盤最後一排按鍵的問題。
  * 停靠面板會隨鍵盤及導覽列的高度變化調整上下緣，完整覆蓋鍵盤本體，並保留系統導覽按鈕的操作空間。
  * 修復鍵盤隱藏或移除時，面板可能擴張至整個輸入區或攔截觸控的問題。
* **Gboard:** 修復腳本等待使用者選擇或確認後，延遲回傳的結果可能取代新面板，或覆蓋較新的腳本儲存資料的問題。
* **Gboard:** 修復查詢參數值以 `?` 結尾時，新增參數可能與原值連在一起的問題。`PATCH` 請求在伺服器先送出暫時回應時，也能正確讀取最終回應。
* **Gboard:** 修復 Gboard **懸浮鍵盤**模式下的相容性問題。([#327](https://github.com/jasonwu1994/Gboard-patches/issues/327))
  * **常用片段與腳本**及**自訂符號**面板現在會直接顯示在懸浮鍵盤內，修復面板出現在螢幕頂端的問題。
  * 兩個面板皆會隨著懸浮鍵盤移動及調整大小，並保留下方拖曳握把的操作空間。
  * 修復點擊面板項目時可能無法輸入文字、觸控穿透至下方應用程式，或已釘選的面板意外關閉的問題。
  * **簡易計算機**現在會跟隨懸浮鍵盤的推薦列，並依照可用寬度自動調整版面。當空間不足以完整顯示計算結果時，會暫時隱藏推薦列。
  * 修復計算機推薦列的按鈕間隙透出下方工具列圖示，以及誤觸下方按鈕的問題。
  * **第二排工具列**現在會在懸浮與停靠鍵盤模式之間切換時自動重新定位，並保留原先設定的工具列位置。
  * 改善面板清理機制，避免切換鍵盤模式時殘留舊面板或攔截觸控操作。
* **Gboard:** 修復使用 Gboard 伺服器後端時，開啟 **AI 撰寫工具**便立即顯示「目前無法使用這個工具，請稍後再試」的問題。([#336](https://github.com/jasonwu1994/Gboard-patches/issues/336))

## [5.4.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v5.4.0-dev.2...v5.4.0-dev.3) (2026-12-30)

### 🐛 Bug Fixes

* **Gboard:** fix an issue where **AI Writing Tools** would immediately display "Can't use this tool right now. Try again later." when using the Gboard server backend. ([#336](https://github.com/jasonwu1994/Gboard-patches/issues/336))

### 🐛 修復

* **Gboard:** 修復使用 Gboard 伺服器後端時，開啟 **AI 撰寫工具**便立即顯示「目前無法使用這個工具，請稍後再試」的問題。([#336](https://github.com/jasonwu1994/Gboard-patches/issues/336))

## [5.4.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v5.4.0-dev.1...v5.4.0-dev.2) (2026-12-30)

### ✨ New Features

* **Gboard:** expand **Snippets & Scripts** with per-group layouts, multiple global scripts, interactive JavaScript actions, and improved debugging. ([#326](https://github.com/jasonwu1994/Gboard-patches/issues/326))
  * Set each group to display 1 to 10 items per row or keep the global setting.
  * Manage multiple scripts on the new **Global JavaScript** page. Search, filter, duplicate, reorder, and enable or disable scripts individually. Enabled scripts load in order, and changes take effect on the next run without restarting Gboard.
  * Lock or unlock code in the global script editor just like in the action editor. Test a draft with other enabled scripts before saving it.
  * Automatically migrate existing global code to an enabled **Default** script. Both Snippets & Scripts and Patches backups preserve script names, code, order, and enabled states.
  * Enable **Show JavaScript errors** to display errors on the keyboard for up to 6 seconds. **JavaScript error history** keeps up to 100 errors from keyboard actions and editor tests over the last 24 hours. View source locations, jump to the affected global script, or copy one or all entries.
  * Upgrade **QuickJS-NG** from v0.18.0 to v0.19.0 and introduce **Host API v2** with 18 new methods.
  * Use `await requestChoice(items)` and `await requestConfirmation(message)` to ask for a choice or confirmation while a script is running. Each prompt can wait up to 60 seconds without using the script’s execution time.
  * Display results directly on the keyboard for copying or insertion with `showResult()`, compare edits before applying them with `previewChanges()`, or let users pick a final result with `showResultPicker()`.
  * Read and adjust the selection with `getSelection()` and `setSelection()`, highlight a placeholder with `insertTextAndSelect()`, and use `replaceInputIfUnchanged()` to avoid overwriting text edited while waiting for a response.
  * Inspect the input source, runtime capabilities, and remaining execution time with `getInputInfo()`, `getRuntimeInfo()`, and `getRemainingTimeMs()`.
  * Add `console.log()`, `console.info()`, `console.warn()`, `console.error()`, `console.time()`, and `console.timeEnd()`. Test reports now show output, simulated edits, elapsed time, and separately copyable Console logs and HTTP request details.
  * Set per-request limits in `httpFetch()` and `httpRequest()` with `timeoutMs`, `connectTimeoutMs`, `readTimeoutMs`, and `responseBodyLimitBytes`. Scripts can catch a request timeout and try a fallback service within the remaining execution time.
  * Pass query parameters and JSON payloads with `params` and `json`. Use structured HTTP error codes, `durationMs`, and `retryAfterMs` to handle failures and rate limits.
  * Expand **Script templates** from 14 to 26, including smart replies, text formatting, and HTTP fallback requests. Try a template with sample input or add it as a new action in a group of your choice.
  * Organize the 50 entries in the **Host API reference** into 10 categories. Both pages support search, show category counts, and link each API to related templates and back.

### 🐛 Bug Fixes

* **Gboard:** fix a gap below **Custom Symbols**, **Snippets & Scripts**, and JavaScript panels that could expose the bottom row of keys on devices such as the Galaxy S25 Ultra.
  * Docked panels now follow the visible keyboard bounds as the keyboard or navigation bar changes size. System navigation controls remain accessible.
  * Prevent hidden or detached keyboards from causing panels to cover the entire input area or intercept taps.
* **Gboard:** prevent delayed script results from replacing newer panels or overwriting newer changes to script storage after a choice or confirmation.
* **Gboard:** fix incorrectly appended query parameters when a URL ends in a literal `?`. `PATCH` requests now read the final response even if the server sends an interim response first.
* **Gboard:** fix compatibility issues with Gboard's **Floating Keyboard** mode. ([#327](https://github.com/jasonwu1994/Gboard-patches/issues/327))
  * **Snippets & Scripts** and **Custom Symbols** panels now open directly within the floating keyboard instead of appearing at the top of the screen.
  * Both panels automatically follow the keyboard when moved or resized, while keeping the bottom drag handle accessible.
  * Fix an issue where tapping panel items could fail to insert text, trigger the underlying application, or unexpectedly close a pinned panel.
  * **Simple Calculator** suggestions now follow the floating keyboard's suggestion bar and automatically adjust to the available width. Suggestions temporarily hide when there is insufficient space to display the complete result.
  * Prevent underlying toolbar icons from showing through the calculator suggestion bar or receiving unintended taps.
  * **Second Toolbar Row** now automatically repositions itself when switching between floating and docked keyboard modes, preserving the configured toolbar position.
  * Improve panel cleanup and prevent outdated overlays from remaining visible or intercepting touches when switching keyboard modes.

### ✨ 新功能

* **Gboard:** 擴充**常用片段與腳本**，支援各群組獨立欄數、多個全域腳本、互動式 JavaScript 動作，並強化除錯功能。([#326](https://github.com/jasonwu1994/Gboard-patches/issues/326))
  * 各群組可獨立設定每列顯示 1 至 10 個項目，或沿用全域欄數。
  * 新增獨立的**全域 JavaScript** 管理頁面，支援搜尋、篩選、建立副本、拖曳排序，以及個別啟用或停用腳本。已啟用的腳本會依序載入，變更於下次執行時生效，無須重新啟動 Gboard。
  * 全域腳本編輯器沿用一般動作編輯器的「🔒 已鎖定」與「🔓 已解鎖」切換功能。儲存前可將草稿與其他已啟用的腳本一起測試。
  * 升級時，原有的全域程式碼會自動轉為已啟用的「預設」腳本。透過「常用片段與腳本」或 Patches 匯出／匯入設定時，皆會保留腳本名稱、程式碼、順序及啟用狀態。
  * 開啟**顯示 JavaScript 錯誤詳情**後，鍵盤會顯示錯誤訊息最多 6 秒。**JavaScript 錯誤紀錄**會保留最近 24 小時內的鍵盤動作及編輯器測試錯誤，最多 100 筆。可查看錯誤位置、跳轉至相關全域腳本，或複製單筆及全部紀錄。
  * 將 **QuickJS-NG** 從 v0.18.0 升級至 v0.19.0，推出 **Host API v2**，新增 18 個方法。
  * 支援透過 `await requestChoice(items)` 和 `await requestConfirmation(message)` 在腳本執行途中讓使用者選擇或確認，再依回答繼續執行。每次互動最多可等待 60 秒，等待時間不計入腳本執行時限。
  * 支援透過 `showResult()` 在鍵盤上顯示可複製或插入的結果、使用 `previewChanges()` 比較修改前後的文字，或透過 `showResultPicker()` 從多個候選結果中選擇要套用的內容。
  * 可透過 `getSelection()` 和 `setSelection()` 讀取及調整選取範圍、使用 `insertTextAndSelect()` 插入範本並反白待填文字，以及透過 `replaceInputIfUnchanged()` 避免覆蓋等待回應期間修改的文字。
  * 新增 `getInputInfo()`、`getRuntimeInfo()` 和 `getRemainingTimeMs()`，可查詢輸入來源、執行環境支援的功能及剩餘執行時間。
  * 新增 `console.log()`、`console.info()`、`console.warn()`、`console.error()`、`console.time()` 和 `console.timeEnd()`。測試報告會顯示輸出結果、模擬輸入框的變化及執行耗時，並可分別複製 Console 紀錄與 HTTP 請求明細。
  * `httpFetch()` 和 `httpRequest()` 支援透過 `timeoutMs`、`connectTimeoutMs`、`readTimeoutMs` 和 `responseBodyLimitBytes` 個別設定請求總逾時、連線逾時、讀取逾時及回應大小上限。腳本可捕捉單次請求逾時，在剩餘執行時間內改用備援服務。
  * 支援透過 `params` 和 `json` 傳送查詢參數與 JSON 內容。腳本可根據 HTTP 錯誤代碼、請求耗時 `durationMs` 及建議重試等待時間 `retryAfterMs` 處理請求失敗與流量限制。
  * **腳本範本**從 14 個增加至 26 個，包含「智慧回覆」、「文字格式轉換」及「HTTP 逾時與備援請求」。可直接使用範例輸入試跑，或選擇群組後新增為獨立動作。
  * **Host API 參考**將 50 個項目整理為 10 大分類。兩個頁面皆支援搜尋、顯示各分類的項目數量，並可在 API 用法與相關範本之間雙向跳轉。

### 🐛 修復

* **Gboard:** 修復在 Galaxy S25 Ultra 等裝置上開啟**自訂符號**、**常用片段與腳本**或 JavaScript 面板時，底部可能露出原生鍵盤最後一排按鍵的問題。
  * 停靠面板會隨鍵盤及導覽列的高度變化調整上下緣，完整覆蓋鍵盤本體，並保留系統導覽按鈕的操作空間。
  * 修復鍵盤隱藏或移除時，面板可能擴張至整個輸入區或攔截觸控的問題。
* **Gboard:** 修復腳本等待使用者選擇或確認後，延遲回傳的結果可能取代新面板，或覆蓋較新的腳本儲存資料的問題。
* **Gboard:** 修復查詢參數值以 `?` 結尾時，新增參數可能與原值連在一起的問題。`PATCH` 請求在伺服器先送出暫時回應時，也能正確讀取最終回應。
* **Gboard:** 修復 Gboard **懸浮鍵盤**模式下的相容性問題。([#327](https://github.com/jasonwu1994/Gboard-patches/issues/327))
  * **常用片段與腳本**及**自訂符號**面板現在會直接顯示在懸浮鍵盤內，修復面板出現在螢幕頂端的問題。
  * 兩個面板皆會隨著懸浮鍵盤移動及調整大小，並保留下方拖曳握把的操作空間。
  * 修復點擊面板項目時可能無法輸入文字、觸控穿透至下方應用程式，或已釘選的面板意外關閉的問題。
  * **簡易計算機**現在會跟隨懸浮鍵盤的推薦列，並依照可用寬度自動調整版面。當空間不足以完整顯示計算結果時，會暫時隱藏推薦列。
  * 修復計算機推薦列的按鈕間隙透出下方工具列圖示，以及誤觸下方按鈕的問題。
  * **第二排工具列**現在會在懸浮與停靠鍵盤模式之間切換時自動重新定位，並保留原先設定的工具列位置。
  * 改善面板清理機制，避免切換鍵盤模式時殘留舊面板或攔截觸控操作。

## [5.4.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v5.3.0...v5.4.0-dev.1) (2026-12-29)

### ✨ New Features

* **Gboard:** completely redesign **Custom Symbols** with a dedicated toolbar panel, customizable symbol groups, favorites, and drag-and-drop sorting. ([#323](https://github.com/jasonwu1994/Gboard-patches/issues/323))
  * Access **Custom Symbols** directly from the Gboard toolbar across all keyboard languages. The previous long-press comma shortcut (`♥`) and emoji keyboard tab have been removed.
  * Support both the primary toolbar and **Second Toolbar Row**.
  * Preserve all 11 built-in symbol categories and existing recently used symbols when upgrading.
  * Create, edit, delete, and reorder up to 32 custom groups, with up to 256 entries per group. Each entry supports multiple characters, such as `()`, `[]`, `「」`, and `≧`.
  * Add a **Favorites** category supporting up to 512 symbols. Tap **☆** to enter editing mode, then tap symbols to add or remove them from favorites.
  * Long-press and drag symbols directly within custom groups and favorites to rearrange them. Built-in categories retain their original order.
  * Swipe left or right to switch categories. The category bar automatically hides when scrolling down and reappears when scrolling up, providing more space for symbols.
  * Customize the number of symbols per row from 4 to 10 (default: 8). Symbol sizes automatically adjust to fit the available space.
  * Pin the panel to continuously insert symbols, or unpin it to automatically close after inserting a symbol.
  * Remember the last selected category and up to 48 recently used symbols.
  * Support importing and exporting custom groups and layout settings as JSON files.
  * Integrate custom groups, favorites, recent history, and pin preferences with **Export/Import Patches settings**.
  * Add a dedicated settings page under **Patches → Keys, Layout & Symbols → Custom Symbols**, accessible directly from the panel.

### ✨ 新功能

* **Gboard:** 全面重構**自訂符號**，新增獨立的工具列面板、自訂符號群組、收藏及拖曳排序功能。([#323](https://github.com/jasonwu1994/Gboard-patches/issues/323))
  * 現在可直接從 Gboard 工具列開啟**自訂符號**，適用於所有語言鍵盤。移除原本長按逗號的愛心（`♥`）快捷入口及表情符號鍵盤底部分頁。
  * 支援將自訂符號加入第一排工具列及**第二排工具列**。
  * 升級時保留原有的 11 種內建符號分類及最近使用紀錄。
  * 支援新增、編輯、刪除及拖曳排序自訂群組，最多可建立 32 個群組，每組最多 256 個項目。每個項目皆支援多字元組合，例如 `()`、`[]`、`「」`、`≧`。
  * 新增**收藏**分類，最多可收藏 512 個符號。點擊 **☆** 進入編輯模式後，即可點選符號加入或移除收藏。
  * 可直接在自訂群組及收藏面板中長按並拖曳符號調整順序，內建分類維持原始排序。
  * 支援左右滑動切換分類。向下捲動時自動隱藏分類列，向上捲動時重新顯示，提供更多符號顯示空間。
  * 支援自訂每列顯示 4 至 10 個符號（預設 8 個），符號大小會依照可用空間自動調整。
  * 支援釘選面板以連續輸入符號，取消釘選後則會在輸入符號後自動關閉面板。
  * 自動記住上次選擇的分類及最多 48 筆最近使用的符號。
  * 支援透過 JSON 檔案匯出及匯入自訂群組與版面設定。
  * 自訂群組、收藏、最近使用紀錄及釘選狀態皆整合至**匯出／匯入 Patches 設定**功能。
  * 在 **Patches → 按鍵、版面與符號 → 自訂符號** 新增獨立設定頁面，也可直接從面板開啟設定。

## [5.3.0](https://github.com/jasonwu1994/Gboard-patches/compare/v5.2.0...v5.3.0) (2026-12-28)

### ✨ New Features

* **Gboard:** expand **Simple Calculator** with more supported expressions, higher precision, and improved suggestions. ([#313](https://github.com/jasonwu1994/Gboard-patches/issues/313))
  * Support percentages and consecutive discounts, such as `350×15%` and `100-10%-10%`.
  * Support powers (`^`, `**`), squares (`²`), cubes (`³`), square roots (`√`), pi (`π`), and implicit multiplication such as `2π` and `3(2+5)`.
  * Support full-width numbers and operators, thousands separators, scientific notation, and additional multiplication symbols (`⋅`, `x`, `X`).
  * Increase result precision from 3 to 6 decimal places for displayed, copied, and inserted answers. Very small nonzero results now use scientific notation instead of rounding to zero.
  * Improve expression recognition after regular text and punctuation. Complete dates are ignored unless followed by `=` or `＝`.
  * Add a **×** button to dismiss the current calculator suggestion without changing the input or disabling the calculator.
  * Refine the suggestion layout with smaller rounded corners, balanced vertical spacing, and more room for long answers.
  * Add a searchable **Supported range and limits** page with 11 topics and 28 examples, available in all 13 built-in languages.
  * Reduce unnecessary calculations, editor reads, and suggestion redraws during typing.

### 🐛 Bug Fixes

* **Gboard:** **Select all when nothing is selected**: fix an issue where copying or cutting in some apps would only select all text on the first attempt, requiring a second attempt to actually copy or cut. ([#312](https://github.com/jasonwu1994/Gboard-patches/issues/312))
  * Applies to toolbar buttons, long-press shortcuts, and globe-key drag gestures.
  * Pending copy or cut actions are now canceled if you switch input fields, change the selection, or perform another editing action, preventing unintended changes.
* **Gboard:** **Simple Calculator**: fix an issue where quickly tapping a long expression could fail to insert the result.
* **Gboard:** prevent calculator results from being appended when an app rejects text deletion or the input field changes.
* **Gboard:** prevent calculator suggestions from reading password fields or using incomplete text returned by some apps.
* **Gboard:** fix patching failures (`Helper assembler already supplied exception metadata`) affecting **Advanced Voice Typing** and other patches on **Morphe Manager 2.14.0-dev.1** (which bundles **Morphe Patcher 2.10.0-dev.1**). ([#320](https://github.com/jasonwu1994/Gboard-patches/issues/320))
  * Automatically handle exception metadata provided by newer versions of Morphe Patcher while maintaining backward compatibility with earlier versions.
* **Gboard:** **Clipboard Enhancements**: fix an issue where newly copied items would no longer appear in the **Recent** section and Gboard could crash when pinning additional items after exceeding 100 pinned items. ([#317](https://github.com/jasonwu1994/Gboard-patches/issues/317))
  * **Max count** now applies exclusively to unpinned items. Pinned items no longer count toward this limit.
  * Fix an issue where automatic clipboard cleanup could unexpectedly delete pinned items.
  * Applies to all **Max count** options, including **100 (Default)**, **Custom**, and **Infinite**.

### ✨ 新功能

* **Gboard:** 擴充**簡易計算機**，支援更多算式、提高計算結果精度，並改善推薦列的操作體驗。([#313](https://github.com/jasonwu1994/Gboard-patches/issues/313))
  * 支援百分比與連續折扣，例如 `350×15%`、`100-10%-10%`。
  * 支援次方（`^`、`**`）、平方（`²`）、立方（`³`）、平方根（`√`）、圓周率（`π`）及隱式乘法，例如 `2π`、`3(2+5)`。
  * 支援全形數字與運算符號、千分位、科學記號及更多乘法符號（`⋅`、`x`、`X`）。
  * 顯示、複製及輸入的計算結果從最多 3 位小數提高至 6 位。極小的非零結果會以科學記號顯示，避免四捨五入後變成零。
  * 改善一般文字及標點符號後的算式辨識。完整日期不會自動觸發計算，除非在末尾加上 `=` 或 `＝`。
  * 新增 **×** 關閉按鈕，可暫時移除目前的計算機推薦列，不影響輸入內容，也不會停用計算機。
  * 調整推薦列的圓角與上下留白，並為較長的計算結果保留更多顯示空間。
  * 新增可搜尋的**支援範圍與限制**說明頁，提供 11 個主題及 28 組算式範例，支援全部 13 種內建語言。
  * 最佳化輸入時的效能，減少不必要的計算、輸入框文字讀取及推薦列重繪。

### 🐛 修復

* **Gboard:** **未選取時自動全選**：修復在部分應用程式中，首次執行複製或剪下時只會全選文字，需要再次操作才能完成複製或剪下的問題。([#312](https://github.com/jasonwu1994/Gboard-patches/issues/312))
  * 適用於工具列按鈕、長按快捷鍵及地球鍵拖曳操作。
  * 切換輸入框、變更選取內容或執行其他編輯操作時，會自動取消尚未執行的複製或剪下操作，避免誤操作。
* **Gboard:** **簡易計算機**：修復快速點擊較長的算式時，可能無法輸入計算結果的問題。
* **Gboard:** 修復部分應用程式拒絕刪除文字或切換輸入框時，可能將計算結果直接附加至原文的問題。
* **Gboard:** 避免簡易計算機讀取密碼欄位，或使用部分應用程式回傳的不完整文字進行計算。
* **Gboard:** 修復在 **Morphe Manager 2.14.0-dev.1**（內建 **Morphe Patcher 2.10.0-dev.1**）上套用**進階語音輸入**及其他補丁時，可能發生修補失敗（`Helper assembler already supplied exception metadata`）的問題。([#320](https://github.com/jasonwu1994/Gboard-patches/issues/320))
  * 自動處理新版 Morphe Patcher 提供的例外處理資訊，同時維持與舊版的相容性。
* **Gboard:** **剪貼簿增強**：修復釘選項目超過 100 筆後，新複製的內容無法顯示於**最近使用**區域，且繼續釘選項目時可能導致 Gboard 閃退的問題。([#317](https://github.com/jasonwu1994/Gboard-patches/issues/317))
  * **最大數量**現在僅限制未釘選項目，釘選項目不再占用此額度。
  * 修復剪貼簿自動清理時可能意外刪除釘選項目的問題。
  * 適用於所有**最大數量**選項，包含 **100（預設）**、**自訂**及**無上限**。

## [5.3.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v5.2.0...v5.3.0-dev.2) (2026-12-27)

### ✨ New Features

* **Gboard:** expand **Simple Calculator** with more supported expressions, higher precision, and improved suggestions. ([#313](https://github.com/jasonwu1994/Gboard-patches/issues/313))
  * Support percentages and consecutive discounts, such as `350×15%` and `100-10%-10%`.
  * Support powers (`^`, `**`), squares (`²`), cubes (`³`), square roots (`√`), pi (`π`), and implicit multiplication such as `2π` and `3(2+5)`.
  * Support full-width numbers and operators, thousands separators, scientific notation, and additional multiplication symbols (`⋅`, `x`, `X`).
  * Increase result precision from 3 to 6 decimal places for displayed, copied, and inserted answers. Very small nonzero results now use scientific notation instead of rounding to zero.
  * Improve expression recognition after regular text and punctuation. Complete dates are ignored unless followed by `=` or `＝`.
  * Add a **×** button to dismiss the current calculator suggestion without changing the input or disabling the calculator.
  * Refine the suggestion layout with smaller rounded corners, balanced vertical spacing, and more room for long answers.
  * Add a searchable **Supported range and limits** page with 11 topics and 28 examples, available in all 13 built-in languages.
  * Reduce unnecessary calculations, editor reads, and suggestion redraws during typing.

### 🐛 Bug Fixes

* **Gboard:** **Simple Calculator**: fix an issue where quickly tapping a long expression could fail to insert the result.
* **Gboard:** prevent calculator results from being appended when an app rejects text deletion or the input field changes.
* **Gboard:** prevent calculator suggestions from reading password fields or using incomplete text returned by some apps.
* **Gboard:** fix patching failures (`Helper assembler already supplied exception metadata`) affecting **Advanced Voice Typing** and other patches on **Morphe Manager 2.14.0-dev.1** (which bundles **Morphe Patcher 2.10.0-dev.1**). ([#320](https://github.com/jasonwu1994/Gboard-patches/issues/320))
  * Automatically handle exception metadata provided by newer versions of Morphe Patcher while maintaining backward compatibility with earlier versions.
* **Gboard:** **Clipboard Enhancements**: fix an issue where newly copied items would no longer appear in the **Recent** section and Gboard could crash when pinning additional items after exceeding 100 pinned items. ([#317](https://github.com/jasonwu1994/Gboard-patches/issues/317))
  * **Max count** now applies exclusively to unpinned items. Pinned items no longer count toward this limit.
  * Fix an issue where automatic clipboard cleanup could unexpectedly delete pinned items.
  * Applies to all **Max count** options, including **100 (Default)**, **Custom**, and **Infinite**.

### ✨ 新功能

* **Gboard:** 擴充**簡易計算機**，支援更多算式、提高計算結果精度，並改善推薦列的操作體驗。([#313](https://github.com/jasonwu1994/Gboard-patches/issues/313))
  * 支援百分比與連續折扣，例如 `350×15%`、`100-10%-10%`。
  * 支援次方（`^`、`**`）、平方（`²`）、立方（`³`）、平方根（`√`）、圓周率（`π`）及隱式乘法，例如 `2π`、`3(2+5)`。
  * 支援全形數字與運算符號、千分位、科學記號及更多乘法符號（`⋅`、`x`、`X`）。
  * 顯示、複製及輸入的計算結果從最多 3 位小數提高至 6 位。極小的非零結果會以科學記號顯示，避免四捨五入後變成零。
  * 改善一般文字及標點符號後的算式辨識。完整日期不會自動觸發計算，除非在末尾加上 `=` 或 `＝`。
  * 新增 **×** 關閉按鈕，可暫時移除目前的計算機推薦列，不影響輸入內容，也不會停用計算機。
  * 調整推薦列的圓角與上下留白，並為較長的計算結果保留更多顯示空間。
  * 新增可搜尋的**支援範圍與限制**說明頁，提供 11 個主題及 28 組算式範例，支援全部 13 種內建語言。
  * 最佳化輸入時的效能，減少不必要的計算、輸入框文字讀取及推薦列重繪。

### 🐛 修復

* **Gboard:** **簡易計算機**：修復快速點擊較長的算式時，可能無法輸入計算結果的問題。
* **Gboard:** 修復部分應用程式拒絕刪除文字或切換輸入框時，可能將計算結果直接附加至原文的問題。
* **Gboard:** 避免簡易計算機讀取密碼欄位，或使用部分應用程式回傳的不完整文字進行計算。
* **Gboard:** 修復在 **Morphe Manager 2.14.0-dev.1**（內建 **Morphe Patcher 2.10.0-dev.1**）上套用**進階語音輸入**及其他補丁時，可能發生修補失敗（`Helper assembler already supplied exception metadata`）的問題。([#320](https://github.com/jasonwu1994/Gboard-patches/issues/320))
  * 自動處理新版 Morphe Patcher 提供的例外處理資訊，同時維持與舊版的相容性。
* **Gboard:** **剪貼簿增強**：修復釘選項目超過 100 筆後，新複製的內容無法顯示於**最近使用**區域，且繼續釘選項目時可能導致 Gboard 閃退的問題。([#317](https://github.com/jasonwu1994/Gboard-patches/issues/317))
  * **最大數量**現在僅限制未釘選項目，釘選項目不再占用此額度。
  * 修復剪貼簿自動清理時可能意外刪除釘選項目的問題。
  * 適用於所有**最大數量**選項，包含 **100（預設）**、**自訂**及**無上限**。

## [5.2.1-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v5.2.0...v5.2.1-dev.1) (2026-12-26)

### 🐛 Bug Fixes

* **Gboard:** **Select all when nothing is selected**: fix an issue where copying or cutting in some apps would only select all text on the first attempt, requiring a second attempt to actually copy or cut. ([#312](https://github.com/jasonwu1994/Gboard-patches/issues/312))
  * Applies to toolbar buttons, long-press shortcuts, and globe-key drag gestures.
  * Pending copy or cut actions are now canceled if you switch input fields, change the selection, or perform another editing action, preventing unintended changes.

### 🐛 修復

* **Gboard:** **未選取時自動全選**：修復在部分應用程式中，首次執行複製或剪下時只會全選文字，需要再次操作才能完成複製或剪下的問題。([#312](https://github.com/jasonwu1994/Gboard-patches/issues/312))
  * 適用於工具列按鈕、長按快捷鍵及地球鍵拖曳操作。
  * 切換輸入框、變更選取內容或執行其他編輯操作時，會自動取消尚未執行的複製或剪下操作，避免誤操作。

## [5.2.0](https://github.com/jasonwu1994/Gboard-patches/compare/v5.1.1...v5.2.0) (2026-12-26)

### ✨ New Features

* **Gboard:** add **Show All Emoji**. Gboard hides emoji that your system font can't draw; turn this on to keep them in the emoji panel.
  * These emoji usually appear as empty boxes on your device, but the person you send them to may see them normally.
  * The settings page shows how many emoji your device is missing, what they look like, and which emoji sit next to them in the panel, so you can tell the boxes apart. This list is available even when the feature is off.
  * Off by default. Restart Gboard after turning it on or off.
  * Emoji images are downloaded from Google Noto Emoji when you open the settings page. If a download fails, only the code point is shown.

### ✨ 新功能

* **Gboard:** 新增**顯示所有表情符號**。Gboard 會隱藏系統字型無法顯示的表情符號，開啟後會將它們保留在表情符號面板中。
  * 這些表情符號在你的裝置上通常顯示為方框，但對方的裝置仍可能正常顯示。
  * 設定頁會列出這台裝置缺少的表情符號數量、實際圖片，以及它們在面板中的左右相鄰表情符號，方便辨認面板上的方框。功能關閉時也能查看。
  * 預設關閉，開啟或關閉後需要重新啟動 Gboard。
  * 開啟設定頁時會從 Google Noto Emoji 下載圖片；下載失敗時只顯示字碼。

## [5.2.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v5.1.1...v5.2.0-dev.1) (2026-12-23)

### ✨ New Features

* **Gboard:** add **Show All Emoji**. Gboard hides emoji that your system font can't draw; turn this on to keep them in the emoji panel.
  * These emoji usually appear as empty boxes on your device, but the person you send them to may see them normally.
  * The settings page shows how many emoji your device is missing, what they look like, and which emoji sit next to them in the panel, so you can tell the boxes apart. This list is available even when the feature is off.
  * Off by default. Restart Gboard after turning it on or off.
  * Emoji images are downloaded from Google Noto Emoji when you open the settings page. If a download fails, only the code point is shown.

### ✨ 新功能

* **Gboard:** 新增**顯示所有表情符號**。Gboard 會隱藏系統字型無法顯示的表情符號，開啟後會將它們保留在表情符號面板中。
  * 這些表情符號在你的裝置上通常顯示為方框，但對方的裝置仍可能正常顯示。
  * 設定頁會列出這台裝置缺少的表情符號數量、實際圖片，以及它們在面板中的左右相鄰表情符號，方便辨認面板上的方框。功能關閉時也能查看。
  * 預設關閉，開啟或關閉後需要重新啟動 Gboard。
  * 開啟設定頁時會從 Google Noto Emoji 下載圖片；下載失敗時只顯示字碼。

## [5.1.1](https://github.com/jasonwu1994/Gboard-patches/compare/v5.1.0...v5.1.1) (2026-12-21)

### 🐛 Bug Fixes

* **Gboard:** **Backup & Restore**: fix the clipboard suggestion no longer appearing above the keyboard after importing **Gboard settings** from a Gboard personal data backup.
  * Exported Gboard settings no longer include the time of the last clipboard suggestion you tapped, so a backup can't hide clips you copy later.
  * If clipboard suggestions are already missing, import a backup again with **Gboard settings** selected, then tap **Restart Gboard** on the result page. Older backups that still contain this time work too.

### 🐛 修復

* **Gboard:** **備份與還原**：修復從 Gboard 個人化資料備份匯入 **Gboard 設定**後，鍵盤上方不再出現剪貼簿建議的問題。
  * 匯出的 Gboard 設定不再包含上次點選剪貼簿建議的時間，備份不會再擋住之後複製的內容。
  * 如果剪貼簿建議已經不見，重新匯入一次備份並勾選 **Gboard 設定**，再按結果頁的**重新啟動 Gboard** 即可恢復；仍含這個時間的舊備份也可以使用。

## [5.1.1-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v5.1.0...v5.1.1-dev.1) (2026-12-20)

### 🐛 Bug Fixes

* **Gboard:** **Backup & Restore**: fix the clipboard suggestion no longer appearing above the keyboard after importing **Gboard settings** from a Gboard personal data backup.
  * Exported Gboard settings no longer include the time of the last clipboard suggestion you tapped, so a backup can't hide clips you copy later.
  * If clipboard suggestions are already missing, import a backup again with **Gboard settings** selected, then tap **Restart Gboard** on the result page. Older backups that still contain this time work too.

### 🐛 修復

* **Gboard:** **備份與還原**：修復從 Gboard 個人化資料備份匯入 **Gboard 設定**後，鍵盤上方不再出現剪貼簿建議的問題。
  * 匯出的 Gboard 設定不再包含上次點選剪貼簿建議的時間，備份不會再擋住之後複製的內容。
  * 如果剪貼簿建議已經不見，重新匯入一次備份並勾選 **Gboard 設定**，再按結果頁的**重新啟動 Gboard** 即可恢復；仍含這個時間的舊備份也可以使用。

## [5.1.0](https://github.com/jasonwu1994/Gboard-patches/compare/v5.0.1...v5.1.0) (2026-12-13)

### ✨ New Features

* **Gboard:** **Second Toolbar Row**: add **Auto-close after tap**. When it is on, tapping a button on the second toolbar row hides the row.
  * Add **Pin second toolbar** in **Edit toolbar buttons** to switch this right from the keyboard: a filled pin keeps the row open, an outlined pin hides it after a tap.
* **Gboard:** **Frosted Glass**: the emoji, GIF and sticker pages now get the Frosted Glass effect too.
  * The bottom toolbar follows **Background transparency**, like the keyboard background.
  * The tabs on the bottom toolbar and the search box and back button in the top-left corner follow **Key transparency**, like the keys. The selected tab keeps the theme's accent color.

### 🐛 Bug Fixes

* **Gboard:** **Clipboard**: fix a just-copied clip staying in "Recent" after you pin it, while the "Pinned" section stays empty.

### ✨ 新功能

* **Gboard:** **第二排工具列**：新增**點擊後自動收起**。開啟後，點擊第二排的按鈕會自動收起第二排。
  * 在**編輯第二排按鈕**加入**釘選第二排工具列**，即可直接在鍵盤上切換：實心圖釘表示保持開啟，空心圖釘表示點擊後收起。
* **Gboard:** **磨砂玻璃**：表情符號、GIF 和貼圖頁面也套用磨砂玻璃效果。
  * 底部工具列會跟鍵盤背景一樣，套用**背景透明度**。
  * 底部的分頁按鈕、左上角的搜尋框和返回按鈕，會跟按鍵一樣套用**按鍵透明度**；選中的分頁維持主題的強調色。

### 🐛 修復

* **Gboard:** **剪貼簿**：修復釘選剛複製的剪貼簿項目後，項目仍留在「最近」、「已固定」區卻是空的問題。

## [5.1.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v5.1.0-dev.1...v5.1.0-dev.3) (2026-12-12)

### ✨ New Features

* **Gboard:** **Frosted Glass**: the emoji, GIF and sticker pages now get the Frosted Glass effect too.
  * The bottom toolbar follows **Background transparency**, like the keyboard background.
  * The tabs on the bottom toolbar and the search box and back button in the top-left corner follow **Key transparency**, like the keys. The selected tab keeps the theme's accent color.

### ✨ 新功能

* **Gboard:** **磨砂玻璃**：表情符號、GIF 和貼圖頁面也套用磨砂玻璃效果。
  * 底部工具列會跟鍵盤背景一樣，套用**背景透明度**。
  * 底部的分頁按鈕、左上角的搜尋框和返回按鈕，會跟按鍵一樣套用**按鍵透明度**；選中的分頁維持主題的強調色。

## [5.1.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v5.0.1...v5.1.0-dev.1) (2026-12-12)

### ✨ New Features

* **Gboard:** **Second Toolbar Row**: add **Auto-close after tap**. When it is on, tapping a button on the second toolbar row hides the row.
  * Add **Pin second toolbar** in **Edit toolbar buttons** to switch this right from the keyboard: a filled pin keeps the row open, an outlined pin hides it after a tap.

### 🐛 Bug Fixes

* **Gboard:** **Clipboard**: fix a just-copied clip staying in "Recent" after you pin it, while the "Pinned" section stays empty.

### ✨ 新功能

* **Gboard:** **第二排工具列**：新增**點擊後自動收起**。開啟後，點擊第二排的按鈕會自動收起第二排。
  * 在**編輯第二排按鈕**加入**釘選第二排工具列**，即可直接在鍵盤上切換：實心圖釘表示保持開啟，空心圖釘表示點擊後收起。

### 🐛 修復

* **Gboard:** **剪貼簿**：修復釘選剛複製的剪貼簿項目後，項目仍留在「最近」、「已固定」區卻是空的問題。

## [5.0.1](https://github.com/jasonwu1994/Gboard-patches/compare/v5.0.0...v5.0.1) (2026-12-10)

### 🐛 Bug Fixes

* **Gboard:** `AI Writing Tools`: fix every writing tool showing "Can't use this tool right now" when the Gboard server backend is selected.
* **Gboard:** `Inline Suggestions`: fix the gray inline completion still not appearing after **Text correction > Smart Compose** is turned on.
* **Gboard:** `Signature Bypass`: fix the landscape keyboard on Android 15 and later leaving an empty strip beside the camera cutout.
* **Gboard:** **Frosted Glass**: fix the keyboard losing the Frosted Glass effect after switching to one-handed mode.
  * The empty area beside the keyboard is now tinted too, without drawing the keyboard body's border.
  * The side buttons now follow **Key transparency** like the keys.
  * Full-width keyboards keep the theme's rounded corners.

### 🐛 修復

* **Gboard:** `AI Writing Tools`：修復選擇 Gboard 伺服器後端時，所有寫作工具都顯示「目前無法使用這個工具」的問題。
* **Gboard:** `Inline Suggestions`：修復開啟**修正和建議 > 智慧撰寫**後，仍不會出現灰色自動完成文字的問題。
* **Gboard:** `Signature Bypass`：修復 Android 15 以上的橫向鍵盤，在相機挖孔旁留下一條空白的問題。
* **Gboard:** **磨砂玻璃**：修復切換到單手模式後，鍵盤失去磨砂玻璃效果的問題。
  * 鍵盤旁的空白區域會一起著色，但不會畫出鍵盤本體的邊框。
  * 側邊按鈕會跟按鍵一樣，套用**按鍵透明度**。
  * 一般寬度的鍵盤會保留主題的圓角。

## [5.0.1-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v5.0.0...v5.0.1-dev.1) (2026-12-10)

### 🐛 Bug Fixes

* **Gboard:** `AI Writing Tools`: fix every writing tool showing "Can't use this tool right now" when the Gboard server backend is selected.
* **Gboard:** `Inline Suggestions`: fix the gray inline completion still not appearing after **Text correction > Smart Compose** is turned on.
* **Gboard:** `Signature Bypass`: fix the landscape keyboard on Android 15 and later leaving an empty strip beside the camera cutout.
* **Gboard:** **Frosted Glass**: fix the keyboard losing the Frosted Glass effect after switching to one-handed mode.
  * The empty area beside the keyboard is now tinted too, without drawing the keyboard body's border.
  * The side buttons now follow **Key transparency** like the keys.
  * Full-width keyboards keep the theme's rounded corners.

### 🐛 修復

* **Gboard:** `AI Writing Tools`：修復選擇 Gboard 伺服器後端時，所有寫作工具都顯示「目前無法使用這個工具」的問題。
* **Gboard:** `Inline Suggestions`：修復開啟**修正和建議 > 智慧撰寫**後，仍不會出現灰色自動完成文字的問題。
* **Gboard:** `Signature Bypass`：修復 Android 15 以上的橫向鍵盤，在相機挖孔旁留下一條空白的問題。
* **Gboard:** **磨砂玻璃**：修復切換到單手模式後，鍵盤失去磨砂玻璃效果的問題。
  * 鍵盤旁的空白區域會一起著色，但不會畫出鍵盤本體的邊框。
  * 側邊按鈕會跟按鍵一樣，套用**按鍵透明度**。
  * 一般寬度的鍵盤會保留主題的圓角。

## [5.0.0](https://github.com/jasonwu1994/Gboard-patches/compare/v4.7.0...v5.0.0) (2026-12-08)

### ✨ New Features

* **Gboard:** add a standalone **Emoji Kitchen Browse** patch that restores the Emoji Kitchen expand browse button, mix animation, and share confirmation preview popup on patched builds and enables search language support.
* **Gboard:** **Advanced Voice Typing**: enable Rambler's **Voice corrections** settings and start the user feature cache so newly added voice corrections are saved properly.
* **Gboard:** **Second Toolbar Row**: add an **Icons per row** slider under **Patches → Second Toolbar Row → Layout**. Set how many icons fit across one row from **3** to **10**, or slide all the way left to **Sync** to follow the primary toolbar.
* **Gboard:** **Snippets & Scripts**: actions can now be pinned to the toolbar. Pinned actions can also be added to **Second Toolbar Row**.
  * **Toolbar icon**: choose an auto-generated badge, a borderless text icon, or one of 15 built-in icons.
  * **Short badge text**: set your own badge text, with multi-line support.
* **Gboard:** **Snippets & Scripts**: add undo/redo for text replaced by JavaScript actions.
  * The floating panel header shows an **Undo last** button whenever there is text that can be undone.
  * Gboard's undo/redo actions and the **Undo**/**Redo** entries in **Long-Press Editing Shortcuts** revert or reapply the script text first, then fall back to regular undo/redo.
* **Gboard:** **Frosted Glass**: **Key transparency** now also applies to suggestion chips, toolbar menu items, and clipboard cards.
* **Gboard:** **Web Clipboard**: add a **Wrong code limit**. After 5 wrong pairing codes, that IP address is blocked for 1 minute, and it cannot connect during the block even with the correct pairing code.
  * The web portal shows a retry countdown while blocked.
  * The settings page adds **Blocked IP addresses (last 24 hours)**, which lists the blocked IP addresses and marks the ones that are still blocked.
  * Turning Web Clipboard off and on again clears all blocks.
* **Gboard:** **Web Clipboard**: the pairing code can now be set to your own code with 4 to 20 letters or digits; generated pairing codes are still 4 digits.
* **Gboard:** **Dictionaries & Predictions**: update the dictionary and grammar model versions.

### 🐛 Bug Fixes

* **Gboard:** remove three patches that are no longer needed on Gboard 18.8.3.
  * `Change emoji size`: Gboard 18.8.3 now shows the emoji size setting natively by default.
  * `Access Points menu style`: Gboard 18.8.3 removed the legacy Access Points menu style implementation.
  * `Quick Insert`: Gboard 18.8.3 removed the touch-keyboard Quick Insert implementation.
* **Gboard:** **Advanced Voice Typing**: automatically restart Gboard when switching between **Rambler** and **Standard** voice typing.
* **Gboard:** **Enable split keyboard**: fix **Auto** mode switching to split layout on phones in portrait mode.
* **Gboard:** **Frosted Glass**: fix the floating toolbar not showing when a hardware keyboard is connected or a stylus is used with Frosted Glass enabled, and the keyboard flickering and then disappearing when switching from the on-screen keyboard to a stylus.
* **Gboard:** **Frosted Glass**: fix the Frosted Glass restore time not following the system animation speed on Android 12L when animations are turned off or their speed is changed, as the keyboard closes.
* **Gboard:** **Frosted Glass**: stop rewriting the window attributes every time the keyboard is shown, which removes one unnecessary window relayout.

### 🚀 Updated App Support

* **Gboard:** update the supported Gboard version to `18.8.3.1022711984-release-arm64-v8a`.

### ✨ 新功能

* **Gboard:** 新增獨立的 **Emoji Kitchen Browse** Patch，在修補版本上恢復 Emoji Kitchen 展開瀏覽按鈕、混搭動畫與分享確認預覽視窗，並啟用搜尋語言支援。
* **Gboard:** **進階語音輸入**：啟用 Rambler 的**語音修正**相關設定，並啟動使用者功能快取，確保新增的語音修正字詞能正確保存。
* **Gboard:** **第二排工具列**：在 **Patches → 第二排工具列 → 版面配置**新增**每排顯示數量**滑桿，可設定單排顯示 **3–10** 個圖示，或滑到最左側選擇**同步**，跟隨主工具列。
* **Gboard:** **常用片段與腳本**：動作現在可以釘選到工具列。釘選的動作也能加入**第二排工具列**。
  * **工具列圖示**：可選擇自動產生的徽章、無邊框文字圖示，或 15 種內建圖示。
  * **徽章短文字**：可自訂徽章文字並支援多行。
* **Gboard:** **常用片段與腳本**：新增 JavaScript 動作取代文字後的復原/重做。
  * 有可復原的文字時，懸浮面板標題列會顯示**復原上次**按鈕。
  * Gboard 的復原/重做動作，以及**長按編輯快捷鍵**的**復原**/**重做**，會優先還原或重新套用腳本文字，之後才回到一般的復原/重做。
* **Gboard:** **磨砂玻璃**：**按鍵透明度**現在也會套用到建議字詞標籤、工具列選單項目與剪貼簿卡片。
* **Gboard:** **Web Clipboard**：新增**配對碼錯誤次數限制**。同一個 IP 位址輸入錯誤的配對碼 5 次後，會被封鎖 1 分鐘，封鎖期間即使輸入正確的配對碼也無法連線。
  * 網頁端在封鎖期間會顯示重試倒數。
  * 設定頁新增**封鎖紀錄（最近 24 小時）**，列出被封鎖的 IP 位址並標示仍在封鎖中的項目。
  * 關閉再重新開啟 Web Clipboard 會清除所有封鎖。
* **Gboard:** **Web Clipboard**：配對碼現在可以自訂為 4 到 20 位的英文字母或數字；自動產生的配對碼仍是 4 位數。
* **Gboard:** **Dictionaries & Predictions**：更新字典與文法模型版本。

### 🐛 修復

* **Gboard:** 移除 3 個在 Gboard 18.8.3 已不再需要的 Patch。
  * `Change emoji size`：Gboard 18.8.3 官方已預設顯示表情符號大小調整設定。
  * `Access Points menu style`：Gboard 18.8.3 官方已移除舊版快捷選單樣式實作。
  * `Quick Insert`：Gboard 18.8.3 官方已移除觸控鍵盤的快速插入實作。
* **Gboard:** **進階語音輸入**：切換 **Rambler** 與**標準**語音輸入模式時，現在會自動重啟 Gboard。
* **Gboard:** **啟用分割鍵盤**：修復在手機直向畫面下選擇**自動**模式會誤切換為分割鍵盤的問題。
* **Gboard:** **磨砂玻璃**：修復啟用磨砂玻璃後，連接實體鍵盤或使用手寫筆時不會顯示懸浮工具列，以及從螢幕鍵盤切換到手寫筆時鍵盤閃一下就消失的問題。
* **Gboard:** **磨砂玻璃**：修復在 Android 12L 上關閉或調整系統動畫速度後，鍵盤收起時磨砂玻璃的還原時間沒有跟著改變的問題。
* **Gboard:** **磨砂玻璃**：每次顯示鍵盤時不再重複寫入視窗屬性，減少一次多餘的視窗重新排版。

### 🚀 支援版本更新

* **Gboard:** 更新支援的 Gboard 版本至 `18.8.3.1022711984-release-arm64-v8a`。

## [5.0.0-dev.5](https://github.com/jasonwu1994/Gboard-patches/compare/v5.0.0-dev.2...v5.0.0-dev.5) (2026-12-08)

### ✨ New Features

* **Gboard:** **Web Clipboard**: add a **Wrong code limit**. After 5 wrong pairing codes, that IP address is blocked for 1 minute, and it cannot connect during the block even with the correct pairing code.
  * The web portal shows a retry countdown while blocked.
  * The settings page adds **Blocked IP addresses (last 24 hours)**, which lists the blocked IP addresses and marks the ones that are still blocked.
  * Turning Web Clipboard off and on again clears all blocks.
* **Gboard:** **Web Clipboard**: the pairing code can now be set to your own code with 4 to 20 letters or digits; generated pairing codes are still 4 digits.
* **Gboard:** **Dictionaries & Predictions**: update the dictionary and grammar model versions.

### 🐛 Bug Fixes

* **Gboard:** **Frosted Glass**: fix the floating toolbar not showing when a hardware keyboard is connected or a stylus is used with Frosted Glass enabled, and the keyboard flickering and then disappearing when switching from the on-screen keyboard to a stylus.
* **Gboard:** **Frosted Glass**: fix the Frosted Glass restore time not following the system animation speed on Android 12L when animations are turned off or their speed is changed, as the keyboard closes.
* **Gboard:** **Frosted Glass**: stop rewriting the window attributes every time the keyboard is shown, which removes one unnecessary window relayout.

### ✨ 新功能

* **Gboard:** **Web Clipboard**：新增**配對碼錯誤次數限制**。同一個 IP 位址輸入錯誤的配對碼 5 次後，會被封鎖 1 分鐘，封鎖期間即使輸入正確的配對碼也無法連線。
  * 網頁端在封鎖期間會顯示重試倒數。
  * 設定頁新增**封鎖紀錄（最近 24 小時）**，列出被封鎖的 IP 位址並標示仍在封鎖中的項目。
  * 關閉再重新開啟 Web Clipboard 會清除所有封鎖。
* **Gboard:** **Web Clipboard**：配對碼現在可以自訂為 4 到 20 位的英文字母或數字；自動產生的配對碼仍是 4 位數。
* **Gboard:** **Dictionaries & Predictions**：更新字典與文法模型版本。

### 🐛 修復

* **Gboard:** **磨砂玻璃**：修復啟用磨砂玻璃後，連接實體鍵盤或使用手寫筆時不會顯示懸浮工具列，以及從螢幕鍵盤切換到手寫筆時鍵盤閃一下就消失的問題。
* **Gboard:** **磨砂玻璃**：修復在 Android 12L 上關閉或調整系統動畫速度後，鍵盤收起時磨砂玻璃的還原時間沒有跟著改變的問題。
* **Gboard:** **磨砂玻璃**：每次顯示鍵盤時不再重複寫入視窗屬性，減少一次多餘的視窗重新排版。

## [5.0.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v5.0.0-dev.1...v5.0.0-dev.2) (2026-12-06)

### ✨ New Features

* **Gboard:** **Second Toolbar Row**: add an **Icons per row** slider under **Patches → Second Toolbar Row → Layout**. Set how many icons fit across one row from **3** to **10**, or slide all the way left to **Sync** to follow the primary toolbar.
* **Gboard:** **Snippets & Scripts**: actions can now be pinned to the toolbar. Pinned actions can also be added to **Second Toolbar Row**.
  * **Toolbar icon**: choose an auto-generated badge, a borderless text icon, or one of 15 built-in icons.
  * **Short badge text**: set your own badge text, with multi-line support.
* **Gboard:** **Snippets & Scripts**: add undo/redo for text replaced by JavaScript actions.
  * The floating panel header shows an **Undo last** button whenever there is text that can be undone.
  * Gboard's undo/redo actions and the **Undo**/**Redo** entries in **Long-Press Editing Shortcuts** revert or reapply the script text first, then fall back to regular undo/redo.
* **Gboard:** **Frosted Glass**: **Key transparency** now also applies to suggestion chips, toolbar menu items, and clipboard cards.

### ✨ 新功能

* **Gboard:** **第二排工具列**：在 **Patches → 第二排工具列 → 版面配置**新增**每排顯示數量**滑桿，可設定單排顯示 **3–10** 個圖示，或滑到最左側選擇**同步**，跟隨主工具列。
* **Gboard:** **常用片段與腳本**：動作現在可以釘選到工具列。釘選的動作也能加入**第二排工具列**。
  * **工具列圖示**：可選擇自動產生的徽章、無邊框文字圖示，或 15 種內建圖示。
  * **徽章短文字**：可自訂徽章文字並支援多行。
* **Gboard:** **常用片段與腳本**：新增 JavaScript 動作取代文字後的復原/重做。
  * 有可復原的文字時，懸浮面板標題列會顯示**復原上次**按鈕。
  * Gboard 的復原/重做動作，以及**長按編輯快捷鍵**的**復原**/**重做**，會優先還原或重新套用腳本文字，之後才回到一般的復原/重做。
* **Gboard:** **磨砂玻璃**：**按鍵透明度**現在也會套用到建議字詞標籤、工具列選單項目與剪貼簿卡片。

## [5.0.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v4.7.0...v5.0.0-dev.1) (2026-12-06)

### ✨ New Features

* **Gboard:** add a standalone **Emoji Kitchen Browse** patch that restores the Emoji Kitchen expand browse button, mix animation, and share confirmation preview popup on patched builds and enables search language support.
* **Gboard:** **Advanced Voice Typing**: enable Rambler's **Voice corrections** settings and start the user feature cache so newly added voice corrections are saved properly.

### 🐛 Bug Fixes

* **Gboard:** remove three patches that are no longer needed on Gboard 18.8.3.
  * `Change emoji size`: Gboard 18.8.3 now shows the emoji size setting natively by default.
  * `Access Points menu style`: Gboard 18.8.3 removed the legacy Access Points menu style implementation.
  * `Quick Insert`: Gboard 18.8.3 removed the touch-keyboard Quick Insert implementation.
* **Gboard:** **Advanced Voice Typing**: automatically restart Gboard when switching between **Rambler** and **Standard** voice typing.
* **Gboard:** **Enable split keyboard**: fix **Auto** mode switching to split layout on phones in portrait mode.

### 🚀 Updated App Support

* **Gboard:** update the supported Gboard version to `18.8.3.1022711984-release-arm64-v8a`.

### ✨ 新功能

* **Gboard:** 新增獨立的 **Emoji Kitchen Browse** Patch，在修補版本上恢復 Emoji Kitchen 展開瀏覽按鈕、混搭動畫與分享確認預覽視窗，並啟用搜尋語言支援。
* **Gboard:** **進階語音輸入**：啟用 Rambler 的**語音修正**相關設定，並啟動使用者功能快取，確保新增的語音修正字詞能正確保存。

### 🐛 修復

* **Gboard:** 移除 3 個在 Gboard 18.8.3 已不再需要的 Patch。
  * `Change emoji size`：Gboard 18.8.3 官方已預設顯示表情符號大小調整設定。
  * `Access Points menu style`：Gboard 18.8.3 官方已移除舊版快捷選單樣式實作。
  * `Quick Insert`：Gboard 18.8.3 官方已移除觸控鍵盤的快速插入實作。
* **Gboard:** **進階語音輸入**：切換 **Rambler** 與**標準**語音輸入模式時，現在會自動重啟 Gboard。
* **Gboard:** **啟用分割鍵盤**：修復在手機直向畫面下選擇**自動**模式會誤切換為分割鍵盤的問題。

### 🚀 支援版本更新

* **Gboard:** 更新支援的 Gboard 版本至 `18.8.3.1022711984-release-arm64-v8a`。

## [4.7.0](https://github.com/jasonwu1994/Gboard-patches/compare/v4.6.0...v4.7.0) (2026-12-02)

### ✨ New Features

* **Gboard:** new **Hide Long-Press Accents** patch: hides accented Latin letter variants in letter long-press popups while keeping long-press symbols (such as `@`, `#`, and digits), editing shortcuts, and non-Latin keyboards (such as Zhuyin and Japanese) untouched. Disabled by default; enable it under **Patches → Keys, Layout & Symbols → Hide Long-Press Accents**.
* **Gboard:** **Second Toolbar Row**: add a **Layout** section under **Patches → Second Toolbar Row** with three new controls:
  * **Button alignment**: choose between **Align left (match primary toolbar)**, **Center**, or **Distribute evenly** when there are fewer buttons than the full row width (automatically switches back to horizontal scrolling when buttons overflow).
  * **Icon size**: adjust icon size from **50%** to **150%** relative to Gboard's primary toolbar icons (default **Auto (100%)**).
  * **Row height**: adjust vertical row height and padding from **0%** (flush to the icons) to **150%** (default **Auto (100%)**).
  * The new sliders use a Material 3 Expressive track-and-handle control with a live value badge, haptic detents, and a one-tap **Reset** chip.
* **Gboard:** **Clipboard Enhancements**: **Columns** (under **Patches → Clipboard → Layout**) now adds a **Custom** option supporting **1–10** columns, in addition to the existing `1`, `2 (Default)`, and `3` presets.
* **Gboard:** **Hide Long-Press Accents**: add **Kept accented letters** and **Language presets** (supporting multi-select across 10 common language presets: FR, DE, ES, PT, IT, TR, PL, Nordic, CS/SK, and VI). Any letter in the kept list is automatically preserved in both lowercase and uppercase forms while other accented variants stay hidden; leaving the list empty hides all accented letters.
* **Gboard:** **Settings & Keyboard Preview**: text input dialogs and the bottom-right keyboard preview test box now automatically wrap to multiple lines (up to 6 lines) instead of scrolling on a single line, making longer entries easier to read at a glance.

### 🐛 Bug Fixes

* **Gboard:** **Second Toolbar Row**: match Gboard's primary toolbar icon size accurately by default (respecting `centerInside` intrinsic drawable bounds and live layout updates) so second-row icons no longer appear larger than stock toolbar icons on some devices.
* **Gboard:** **Second Toolbar Row**: fix toolbar buttons appearing disabled or missing on the first keyboard open after switching to Gboard or restarting the process. Buttons now automatically refresh in place as soon as Gboard finishes registering its toolbar actions.
* **Gboard:** **Clipboard Enhancements** and **Custom Symbols**: fix patching failure (`IndexOutOfBoundsException: Index 0 out of bounds for length 0`) on **Morphe Manager 2.10.0** (which bundles **Morphe Patcher 2.8.0**) by terminating trailing smali labels with `nop`, keeping full compatibility with both Morphe Manager 2.10.0 and earlier versions.

### ✨ 新功能

* **Gboard:** 新增 **Hide Long-Press Accents** Patch：隱藏拉丁字母長按彈窗中的重音字母變體，同時保留長按輸入符號（如 `@`、`#`、數字等）、長按編輯快捷鍵，且不影響注音、日文等非拉丁鍵盤。預設關閉，可在 **Patches → 按鍵、版面與符號 → 隱藏長按重音字母**開啟。
* **Gboard:** **第二排工具列**：在 **Patches → 第二排工具列** 下新增**版面配置**區塊，提供三項自訂選項：
  * **按鈕對齊方式**：按鈕數量少於一整排寬度時，可選擇**靠左（對齊主工具列）**、**置中**或**平均分散**（按鈕超出寬度時會自動回復左右滑動）。
  * **圖示大小**：可相對於 Gboard 主工具列圖示在 **50%–150%** 之間微調大小（預設**自動 (100%)**）。
  * **工具列高度**：可在 **0%**（完全貼合圖示、無額外上下留白）至 **150%** 之間調整垂直高度（預設**自動 (100%)**）。
  * 滑桿採用全新 Material 3 Expressive 樣式，支援即時數值標籤、震動刻度回饋與一鍵**重設**。
* **Gboard:** **剪貼簿增強**：**剪貼簿欄數**（位於 **Patches → 剪貼簿 → 版面配置**）除了既有的 `1`、`2（預設）`、`3` 欄外，新增**自訂**選項，支援設定 **1–10** 欄。
* **Gboard:** **隱藏長按重音字母**：新增**保留的重音字母**自訂清單與**語言範本**（支援複選 10 種常見語言範本：法文、德文、西班牙文、葡萄牙文、義大利文、土耳其文、波蘭文、北歐語系、捷克／斯洛伐克文、越南文）。清單內的字母會自動同時保留大小寫，其餘重音變體則繼續隱藏；清單留空即隱藏全部重音字母。
* **Gboard:** **設定頁與鍵盤預覽**：設定頁的文字輸入對話框與右下角鍵盤測試輸入框改為多行自動換行（最多顯示 6 行），輸入較長內容時能一眼檢視全部文字，不再單行向右捲動。

### 🐛 修復

* **Gboard:** **第二排工具列**：修正部分裝置上第二排圖示預設比主工具列偏大的問題，改為直接對齊 Gboard 原生主工具列圖示實際大小（包含 `centerInside` 內建尺寸與版面更新後即時同步）。
* **Gboard:** **第二排工具列**：修復首次切換到 Gboard 或冷啟動開啟鍵盤時，第二排工具列出現部分按鈕反灰無法點擊或短暫缺漏的問題；現在會在 Gboard 完成工具列動作註冊後自動原地更新按鈕狀態。
* **Gboard:** **剪貼簿增強**與**自訂符號**：修復在 **Morphe Manager 2.10.0**（內建 **Morphe Patcher 2.8.0**）上修補失敗（`IndexOutOfBoundsException: Index 0 out of bounds for length 0`）的問題，補齊所有結尾空 smali 標籤後的 `nop` 指令，同時相容 Morphe Manager 2.10.0 與先前版本。

## [4.7.0-dev.4](https://github.com/jasonwu1994/Gboard-patches/compare/v4.7.0-dev.2...v4.7.0-dev.4) (2026-12-02)

### ✨ New Features

* **Gboard:** **Hide Long-Press Accents**: add **Kept accented letters** and **Language presets** (supporting multi-select across 10 common language presets: FR, DE, ES, PT, IT, TR, PL, Nordic, CS/SK, and VI). Any letter in the kept list is automatically preserved in both lowercase and uppercase forms while other accented variants stay hidden; leaving the list empty hides all accented letters.
* **Gboard:** **Settings & Keyboard Preview**: text input dialogs and the bottom-right keyboard preview test box now automatically wrap to multiple lines (up to 6 lines) instead of scrolling on a single line, making longer entries easier to read at a glance.

### 🐛 Bug Fixes

* **Gboard:** **Second Toolbar Row**: fix toolbar buttons appearing disabled or missing on the first keyboard open after switching to Gboard or restarting the process. Buttons now automatically refresh in place as soon as Gboard finishes registering its toolbar actions.
* **Gboard:** **Clipboard Enhancements** and **Custom Symbols**: fix patching failure (`IndexOutOfBoundsException: Index 0 out of bounds for length 0`) on **Morphe Manager 2.10.0** (which bundles **Morphe Patcher 2.8.0**) by terminating trailing smali labels with `nop`, keeping full compatibility with both Morphe Manager 2.10.0 and earlier versions.

### ✨ 新功能

* **Gboard:** **隱藏長按重音字母**：新增**保留的重音字母**自訂清單與**語言範本**（支援複選 10 種常見語言範本：法文、德文、西班牙文、葡萄牙文、義大利文、土耳其文、波蘭文、北歐語系、捷克／斯洛伐克文、越南文）。清單內的字母會自動同時保留大小寫，其餘重音變體則繼續隱藏；清單留空即隱藏全部重音字母。
* **Gboard:** **設定頁與鍵盤預覽**：設定頁的文字輸入對話框與右下角鍵盤測試輸入框改為多行自動換行（最多顯示 6 行），輸入較長內容時能一眼檢視全部文字，不再單行向右捲動。

### 🐛 修復

* **Gboard:** **第二排工具列**：修復首次切換到 Gboard 或冷啟動開啟鍵盤時，第二排工具列出現部分按鈕反灰無法點擊或短暫缺漏的問題；現在會在 Gboard 完成工具列動作註冊後自動原地更新按鈕狀態。
* **Gboard:** **剪貼簿增強**與**自訂符號**：修復在 **Morphe Manager 2.10.0**（內建 **Morphe Patcher 2.8.0**）上修補失敗（`IndexOutOfBoundsException: Index 0 out of bounds for length 0`）的問題，補齊所有結尾空 smali 標籤後的 `nop` 指令，同時相容 Morphe Manager 2.10.0 與先前版本。

## [4.7.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v4.7.0-dev.1...v4.7.0-dev.2) (2026-12-02)

### ✨ New Features

* **Gboard:** **Second Toolbar Row**: add a **Layout** section under **Patches → Second Toolbar Row** with three new controls:
  * **Button alignment**: choose between **Align left (match primary toolbar)**, **Center**, or **Distribute evenly** when there are fewer buttons than the full row width (automatically switches back to horizontal scrolling when buttons overflow).
  * **Icon size**: adjust icon size from **50%** to **150%** relative to Gboard's primary toolbar icons (default **Auto (100%)**).
  * **Row height**: adjust vertical row height and padding from **0%** (flush to the icons) to **150%** (default **Auto (100%)**).
  * The new sliders use a Material 3 Expressive track-and-handle control with a live value badge, haptic detents, and a one-tap **Reset** chip.
* **Gboard:** **Clipboard Enhancements**: **Columns** (under **Patches → Clipboard → Layout**) now adds a **Custom** option supporting **1–10** columns, in addition to the existing `1`, `2 (Default)`, and `3` presets.

### 🐛 Bug Fixes

* **Gboard:** **Second Toolbar Row**: match Gboard's primary toolbar icon size accurately by default (respecting `centerInside` intrinsic drawable bounds and live layout updates) so second-row icons no longer appear larger than stock toolbar icons on some devices.

### ✨ 新功能

* **Gboard:** **第二排工具列**：在 **Patches → 第二排工具列** 下新增**版面配置**區塊，提供三項自訂選項：
  * **按鈕對齊方式**：按鈕數量少於一整排寬度時，可選擇**靠左（對齊主工具列）**、**置中**或**平均分散**（按鈕超出寬度時會自動回復左右滑動）。
  * **圖示大小**：可相對於 Gboard 主工具列圖示在 **50%–150%** 之間微調大小（預設**自動 (100%)**）。
  * **工具列高度**：可在 **0%**（完全貼合圖示、無額外上下留白）至 **150%** 之間調整垂直高度（預設**自動 (100%)**）。
  * 滑桿採用全新 Material 3 Expressive 樣式，支援即時數值標籤、震動刻度回饋與一鍵**重設**。
* **Gboard:** **剪貼簿增強**：**剪貼簿欄數**（位於 **Patches → 剪貼簿 → 版面配置**）除了既有的 `1`、`2（預設）`、`3` 欄外，新增**自訂**選項，支援設定 **1–10** 欄。

### 🐛 修復

* **Gboard:** **第二排工具列**：修正部分裝置上第二排圖示預設比主工具列偏大的問題，改為直接對齊 Gboard 原生主工具列圖示實際大小（包含 `centerInside` 內建尺寸與版面更新後即時同步）。

## [4.7.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v4.6.0...v4.7.0-dev.1) (2026-12-01)

### ✨ New Features

* **Gboard:** new **Hide Long-Press Accents** patch: hides accented Latin letter variants in letter long-press popups while keeping long-press symbols (such as `@`, `#`, and digits), editing shortcuts, and non-Latin keyboards (such as Zhuyin and Japanese) untouched. Disabled by default; enable it under **Patches → Keys, Layout & Symbols → Hide Long-Press Accents**.

### ✨ 新功能

* **Gboard:** 新增 **Hide Long-Press Accents** Patch：隱藏拉丁字母長按彈窗中的重音字母變體，同時保留長按輸入符號（如 `@`、`#`、數字等）、長按編輯快捷鍵，且不影響注音、日文等非拉丁鍵盤。預設關閉，可在 **Patches → 按鍵、版面與符號 → 隱藏長按重音字母**開啟。

## [4.6.0](https://github.com/jasonwu1994/Gboard-patches/compare/v4.5.0...v4.6.0) (2026-12-01)

### ✨ New Features

* **Gboard:** **Swipeable Custom Top Row** is renamed to `Snippets & Scripts`. The top-row left/right swipe is gone; instead, a new **Snippets & Scripts** button in the Gboard toolbar opens a more powerful floating panel that works on any keyboard.
* **Gboard:** **Snippets & Scripts**: organize your actions into groups. The settings page now includes a searchable reference for all 32 built-in Host APIs and 14 example scripts.
* **Gboard:** **Snippets & Scripts**: the QuickJS engine is upgraded to v0.18.0.
* **Gboard:** **Snippets & Scripts**: new **Script persistent storage** Host API that keeps values saved across script runs and is shared by all your scripts.
* **Gboard:** **Snippets & Scripts**: new **Auto-use all input when nothing is selected** option. JavaScript scripts can use the whole input field as input, so you no longer have to select text first.
* **Gboard:** new **Second Toolbar Row** patch: adds an always-visible second row of Gboard toolbar buttons. Pick its buttons from Gboard's own toolbar buttons and place the row above or below the main toolbar. You can also add a **Second toolbar** button to the main toolbar to show or hide the row instantly without closing the keyboard.
* **Gboard:** the language model page adds a searchable **About** list that explains what each of the 9 model families does. The dictionary language list and the backup and Flag diff views now support search, filters, and copying.
* **Gboard:** update morphe-patcher to **v2.6.0**.

### 🐛 Bug Fixes

* **Gboard:** **Advanced Voice Typing**: fix battery drain when **Rambler** is selected as the voice input.
* **Gboard:** **Advanced Voice Typing**: fix Rambler voice typing stopping when the screen is rotated.
* **Gboard:** **Advanced Voice Typing**: with **Standard** voice typing, Gboard now remembers the on-device recognizer check result instead of repeating it every time the keyboard opens, which reduces background work in **Speech Recognition & Synthesis**.

### ✨ 新功能

* **Gboard:** **Swipeable Custom Top Row** 更名為 `Snippets & Scripts`，並取消第一排左右滑動。現在改從 Gboard 工具列新增的「Snippets & Scripts」按鈕開啟功能更強大的懸浮面板，任何鍵盤都能使用。
* **Gboard:** **Snippets & Scripts**：動作可以分群組管理。設定頁新增可搜尋的 32 個內建 Host API 說明，另附 14 個腳本範例。
* **Gboard:** **Snippets & Scripts**：QuickJS 引擎升級到 v0.18.0。
* **Gboard:** **Snippets & Scripts**：新增「腳本持久化儲存」Host API，資料在每次執行之間都會保留，所有腳本也能共用。
* **Gboard:** **Snippets & Scripts**：新增「未選取文字時自動使用全部輸入內容」選項。執行 JavaScript 腳本時，不必先選取文字就能把整個輸入欄當作輸入，大幅提升效率。
* **Gboard:** 新增 **Second Toolbar Row** Patch：新增一排常駐的 Gboard 工具列按鈕。按鈕可以從 Gboard 自己的工具列按鈕中挑選，這一排可以放在主工具列上方或下方。也可以在主工具列加上「Second toolbar」按鈕，不必關閉鍵盤就能即時顯示或隱藏第二排。
* **Gboard:** 語言模型頁面新增可搜尋的「關於」清單，說明 9 種模型各自的用途；字典語言清單，以及備份與 Flag 的差異檢視，也都加上了搜尋、篩選與複製功能。
* **Gboard:** 將 morphe-patcher 更新至 **v2.6.0**。

### 🐛 修復

* **Gboard:** **進階語音輸入**：修復選擇 **Rambler** 語音輸入時的耗電問題。
* **Gboard:** **進階語音輸入**：修復旋轉螢幕時，Rambler 語音輸入會被中斷的問題。
* **Gboard:** **進階語音輸入**：使用**標準**語音輸入時，改為沿用裝置端辨識器的檢查結果，不再每次開啟鍵盤都重新檢查，減少「語音辨識與合成」的背景耗電。

## [4.6.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v4.6.0-dev.1...v4.6.0-dev.2) (2026-11-30)

### ✨ New Features

* **Gboard:** update morphe-patcher to **v2.6.0**.

### 🐛 Bug Fixes

* **Gboard:** **Advanced Voice Typing**: fix battery drain when **Rambler** is selected as the voice input.
* **Gboard:** **Advanced Voice Typing**: fix Rambler voice typing stopping when the screen is rotated.
* **Gboard:** **Advanced Voice Typing**: with **Standard** voice typing, Gboard now remembers the on-device recognizer check result instead of repeating it every time the keyboard opens, which reduces background work in **Speech Recognition & Synthesis**.

### ✨ 新功能

* **Gboard:** 將 morphe-patcher 更新至 **v2.6.0**。

### 🐛 修復

* **Gboard:** **進階語音輸入**：修復選擇 **Rambler** 語音輸入時的耗電問題。
* **Gboard:** **進階語音輸入**：修復旋轉螢幕時，Rambler 語音輸入會被中斷的問題。
* **Gboard:** **進階語音輸入**：使用**標準**語音輸入時，改為沿用裝置端辨識器的檢查結果，不再每次開啟鍵盤都重新檢查，減少「語音辨識與合成」的背景耗電。

## [4.6.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v4.5.0...v4.6.0-dev.1) (2026-11-29)

### ✨ New Features

* **Gboard:** **Swipeable Custom Top Row** is renamed to `Snippets & Scripts`. The top-row left/right swipe is gone; instead, a new **Snippets & Scripts** button in the Gboard toolbar opens a more powerful floating panel that works on any keyboard.
* **Gboard:** **Snippets & Scripts**: organize your actions into groups. The settings page now includes a searchable reference for all 32 built-in Host APIs and 14 example scripts.
* **Gboard:** **Snippets & Scripts**: the QuickJS engine is upgraded to v0.18.0.
* **Gboard:** **Snippets & Scripts**: new **Script persistent storage** Host API that keeps values saved across script runs and is shared by all your scripts.
* **Gboard:** **Snippets & Scripts**: new **Auto-use all input when nothing is selected** option. JavaScript scripts can use the whole input field as input, so you no longer have to select text first.
* **Gboard:** new **Second Toolbar Row** patch: adds an always-visible second row of Gboard toolbar buttons. Pick its buttons from Gboard's own toolbar buttons and place the row above or below the main toolbar. You can also add a **Second toolbar** button to the main toolbar to show or hide the row instantly without closing the keyboard.
* **Gboard:** the language model page adds a searchable **About** list that explains what each of the 9 model families does. The dictionary language list and the backup and Flag diff views now support search, filters, and copying.

### ✨ 新功能

* **Gboard:** **Swipeable Custom Top Row** 更名為 `Snippets & Scripts`，並取消第一排左右滑動。現在改從 Gboard 工具列新增的「Snippets & Scripts」按鈕開啟功能更強大的懸浮面板，任何鍵盤都能使用。
* **Gboard:** **Snippets & Scripts**：動作可以分群組管理。設定頁新增可搜尋的 32 個內建 Host API 說明，另附 14 個腳本範例。
* **Gboard:** **Snippets & Scripts**：QuickJS 引擎升級到 v0.18.0。
* **Gboard:** **Snippets & Scripts**：新增「腳本持久化儲存」Host API，資料在每次執行之間都會保留，所有腳本也能共用。
* **Gboard:** **Snippets & Scripts**：新增「未選取文字時自動使用全部輸入內容」選項。執行 JavaScript 腳本時，不必先選取文字就能把整個輸入欄當作輸入，大幅提升效率。
* **Gboard:** 新增 **Second Toolbar Row** Patch：新增一排常駐的 Gboard 工具列按鈕。按鈕可以從 Gboard 自己的工具列按鈕中挑選，這一排可以放在主工具列上方或下方。也可以在主工具列加上「Second toolbar」按鈕，不必關閉鍵盤就能即時顯示或隱藏第二排。
* **Gboard:** 語言模型頁面新增可搜尋的「關於」清單，說明 9 種模型各自的用途；字典語言清單，以及備份與 Flag 的差異檢視，也都加上了搜尋、篩選與複製功能。

## [4.5.0](https://github.com/jasonwu1994/Gboard-patches/compare/v4.4.0...v4.5.0) (2026-11-26)

### ✨ New Features

* **Gboard:** **Web Clipboard**: add bidirectional image and screenshot sync. Copy an image or take a screenshot on your phone to see it in the web portal right away, or upload, paste, or drag-and-drop one or multiple images from your browser directly into your phone's clipboard and Gboard clipboard history.
* **Gboard:** **Web Clipboard**: upgrade the image viewer and workspace UI with a fullscreen lightbox featuring fixed full-height left/right navigation edges, a bottom thumbnail filmstrip for quick switching, top-right copy/download/close actions, compact upload previews, a checkerboard backdrop for transparent images, and refined empty states and same-day timestamps.
* **Gboard:** add 11 more languages to the `Patches` settings page: Simplified Chinese, Japanese, Korean, Spanish, Brazilian Portuguese, Russian, German, French, Vietnamese, Indonesian, and Turkish. When **Language** is set to **System default**, the settings page follows your system language if it is supported; you can also pick any of the 13 bundled languages manually. Any text that is not translated yet is shown in English.
* **Gboard:** add 9 more buttons to the `Toolbar Editing Buttons` patch: Forward Delete, Paste as plain text, Home, End, Tab, and the Left, Right, Up, and Down arrow keys.
* **Gboard:** toolbar button labels for `Toolbar Editing Buttons`, `Floating Web Search`, and `Incognito Mode Toggle` now follow the **Language** setting on the `Patches` settings page instead of always showing English.
* **Gboard:** **Clipboard Enhancements** adds an optional **Select All** button at the far left of the clipboard edit toolbar. Enable it under **Patches → Clipboard → General**, where the setting includes a description and preview. **Select All** includes pinned clips by default. Turn on **Exclude pinned clips** to select only unpinned clips, then use Gboard’s built-in **Delete** button to remove the selection.
* **Gboard:** **Backup & Restore** can now export Gboard's own personal data to a ZIP file. You choose what to include: learned words, personal dictionary, blocked suggestions, emoji and GIF history, custom themes, pinned clipboard items, and Gboard settings.
* **Gboard:** **Import Gboard data** restores the items you choose. Before importing, it lists everything that will be replaced. Afterwards, it shows the result for each item and offers **Restart Gboard**. Backups from a newer Gboard are rejected. Only pinned clipboard items are included, and Gboard may ask for contacts access after you restore settings.

### 🐛 Bug Fixes

* **Gboard:** **Web Clipboard**: fix cleared messages reappearing after reloading the page by clearing the phone-hosted latest clipboard snapshot along with the browser thread.
* **Gboard:** **Web Clipboard**: fix message ordering when phone and computer clocks differ by ordering thread items using the browser's local receive time.
* **Gboard:** **Web Clipboard**: fix top action button clipping in the image lightbox, corner border clipping on the drag-and-drop overlay, and potential history entry collisions when uploading multiple images at once.
* **Gboard:** **Toolbar Editing Buttons**: redraw the Select All icon so it no longer looks identical to Gboard's built-in Resize button.
* **Gboard:** **Frosted Glass**: fix an issue where invoking the keyboard could leave the background transparent without blur until you tap a key, by scheduling a single next-frame redraw after a new blur surface is created.

### ✨ 新功能

* **Gboard:** **Web Clipboard**：新增雙向圖片與截圖同步。在手機複製圖片或截圖後會即時顯示在網頁端；在電腦網頁點選、貼上或拖曳單張／多張圖片，也會直接同步到手機系統剪貼簿與 Gboard 剪貼簿歷史中。
* **Gboard:** **Web Clipboard**：優化圖片檢視與介面體驗，包含全新全螢幕圖片預覽燈箱（固定左右全高切換區域、底部所有圖片縮圖預覽列、右上角複製／下載／關閉按鈕）、精簡的待傳圖片列、透明圖片棋盤格底紋，以及更俐落的空狀態與同日時間戳顯示。
* **Gboard:** `Patches` 設定頁新增 11 種語言：簡體中文、日文、韓文、西班牙文、巴西葡萄牙文、俄文、德文、法文、越南文、印尼文與土耳其文。「語言」設為「跟隨系統」時，若系統語言在支援範圍內，設定頁會自動切換；也可以手動選擇任一種內建語言（共 13 種）。尚未翻譯的文字會以英文顯示。
* **Gboard:** `Toolbar Editing Buttons` Patch 新增 9 個按鈕：向前刪除、純文字貼上、行首、行尾、Tab，以及上、下、左、右方向鍵。
* **Gboard:** `Toolbar Editing Buttons`、`Floating Web Search` 與 `Incognito Mode Toggle` 的工具列按鈕文字改為跟隨 `Patches` 設定頁的「語言」設定，不再固定顯示英文。
* **Gboard:** **剪貼簿增強**新增「編輯時新增全選按鈕」，預設關閉。可在 **Patches → 剪貼簿 → 一般**查看說明、預覽並開啟。啟用後，「全選」會出現在編輯工具列最左側，預設包含釘選項目。開啟「排除釘選」後，全選只勾選未釘選項目，再按 Gboard 原生刪除鍵即可批次刪除。
* **Gboard:** **備份與還原**新增 Gboard 個人化資料匯出，可以自選要存進 ZIP 檔的項目：記憶字詞、個人字典、封鎖的建議字詞、表情符號與 GIF 紀錄、自訂主題、已固定的剪貼簿項目和 Gboard 設定。
* **Gboard:** 「匯入 Gboard 資料」可以自選要還原的項目。匯入前會列出所有會被覆蓋的內容，完成後逐項顯示結果，並提供「重新啟動 Gboard」。較新版本 Gboard 的備份無法匯入。剪貼簿只包含已固定的項目；還原 Gboard 設定後，Gboard 可能會要求聯絡人權限。

### 🐛 修復

* **Gboard:** **Web Clipboard**：修復清空對話後重新整理網頁時舊訊息會再次出現的問題，現在清空時會一併重置手機端快取的最新剪貼簿狀態。
* **Gboard:** **Web Clipboard**：修復手機與電腦系統時間存在誤差時訊息排序錯亂的問題，改以電腦端實際收到訊息的時間排序。
* **Gboard:** **Web Clipboard**：修復圖片預覽燈箱頂部按鈕裁切、拖曳上傳外框四角邊線被遮擋，以及連續上傳多張圖片時 Gboard 剪貼簿歷史項目可能互相覆蓋的問題。
* **Gboard:** **Toolbar Editing Buttons**：重新繪製「全選」圖示，不再與 Gboard 內建的「調整大小」按鈕完全相同。
* **Gboard:** **磨砂玻璃**：修復開啟鍵盤時背景可能只剩透明、沒有顯示模糊效果，必須按下任意按鍵後才恢復的問題；現在建立新的模糊表面後會自動補排一次下一幀重繪。

## [4.5.0-dev.7](https://github.com/jasonwu1994/Gboard-patches/compare/v4.5.0-dev.4...v4.5.0-dev.7) (2026-11-25)

### ✨ New Features

* **Gboard:** **Backup & Restore** can now export Gboard's own personal data to a ZIP file. You choose what to include: learned words, personal dictionary, blocked suggestions, emoji and GIF history, custom themes, pinned clipboard items, and Gboard settings.
* **Gboard:** **Import Gboard data** restores the items you choose. Before importing, it lists everything that will be replaced. Afterwards, it shows the result for each item and offers **Restart Gboard**. Backups from a newer Gboard are rejected. Only pinned clipboard items are included, and Gboard may ask for contacts access after you restore settings.

### 🐛 Bug Fixes

* **Gboard:** **Frosted Glass**: fix an issue where invoking the keyboard could leave the background transparent without blur until you tap a key, by scheduling a single next-frame redraw after a new blur surface is created.

### ✨ 新功能

* **Gboard:** **備份與還原**新增 Gboard 個人化資料匯出，可以自選要存進 ZIP 檔的項目：記憶字詞、個人字典、封鎖的建議字詞、表情符號與 GIF 紀錄、自訂主題、已固定的剪貼簿項目和 Gboard 設定。
* **Gboard:** 「匯入 Gboard 資料」可以自選要還原的項目。匯入前會列出所有會被覆蓋的內容，完成後逐項顯示結果，並提供「重新啟動 Gboard」。較新版本 Gboard 的備份無法匯入。剪貼簿只包含已固定的項目；還原 Gboard 設定後，Gboard 可能會要求聯絡人權限。

### 🐛 修復

* **Gboard:** **磨砂玻璃**：修復開啟鍵盤時背景可能只剩透明、沒有顯示模糊效果，必須按下任意按鍵後才恢復的問題；現在建立新的模糊表面後會自動補排一次下一幀重繪。

## [4.5.0-dev.4](https://github.com/jasonwu1994/Gboard-patches/compare/v4.5.0-dev.3...v4.5.0-dev.4) (2026-11-24)

### ✨ New Features

* **Gboard:** **Clipboard Enhancements** adds an optional **Select All** button at the far left of the clipboard edit toolbar. Enable it under **Patches → Clipboard → General**, where the setting includes a description and preview. **Select All** includes pinned clips by default. Turn on **Exclude pinned clips** to select only unpinned clips, then use Gboard’s built-in **Delete** button to remove the selection.

### ✨ 新功能

* **Gboard:** **剪貼簿增強**新增「編輯時新增全選按鈕」，預設關閉。可在 **Patches → 剪貼簿 → 一般**查看說明、預覽並開啟。啟用後，「全選」會出現在編輯工具列最左側，預設包含釘選項目。開啟「排除釘選」後，全選只勾選未釘選項目，再按 Gboard 原生刪除鍵即可批次刪除。

## [4.5.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v4.5.0-dev.2...v4.5.0-dev.3) (2026-11-23)

### ✨ New Features

* **Gboard:** add 9 more buttons to the `Toolbar Editing Buttons` patch: Forward Delete, Paste as plain text, Home, End, Tab, and the Left, Right, Up, and Down arrow keys.
* **Gboard:** toolbar button labels for `Toolbar Editing Buttons`, `Floating Web Search`, and `Incognito Mode Toggle` now follow the **Language** setting on the `Patches` settings page instead of always showing English.

### 🐛 Bug Fixes

* **Gboard:** **Toolbar Editing Buttons**: redraw the Select All icon so it no longer looks identical to Gboard's built-in Resize button.

### ✨ 新功能

* **Gboard:** `Toolbar Editing Buttons` Patch 新增 9 個按鈕：向前刪除、純文字貼上、行首、行尾、Tab，以及上、下、左、右方向鍵。
* **Gboard:** `Toolbar Editing Buttons`、`Floating Web Search` 與 `Incognito Mode Toggle` 的工具列按鈕文字改為跟隨 `Patches` 設定頁的「語言」設定，不再固定顯示英文。

### 🐛 修復

* **Gboard:** **Toolbar Editing Buttons**：重新繪製「全選」圖示，不再與 Gboard 內建的「調整大小」按鈕完全相同。

## [4.5.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v4.5.0-dev.1...v4.5.0-dev.2) (2026-11-23)

### ✨ New Features

* **Gboard:** add 11 more languages to the `Patches` settings page: Simplified Chinese, Japanese, Korean, Spanish, Brazilian Portuguese, Russian, German, French, Vietnamese, Indonesian, and Turkish. When **Language** is set to **System default**, the settings page follows your system language if it is supported; you can also pick any of the 13 bundled languages manually. Any text that is not translated yet is shown in English.

### ✨ 新功能

* **Gboard:** `Patches` 設定頁新增 11 種語言：簡體中文、日文、韓文、西班牙文、巴西葡萄牙文、俄文、德文、法文、越南文、印尼文與土耳其文。「語言」設為「跟隨系統」時，若系統語言在支援範圍內，設定頁會自動切換；也可以手動選擇任一種內建語言（共 13 種）。尚未翻譯的文字會以英文顯示。

## [4.5.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v4.4.0...v4.5.0-dev.1) (2026-11-22)

### ✨ New Features

* **Gboard:** **Web Clipboard**: add bidirectional image and screenshot sync. Copy an image or take a screenshot on your phone to see it in the web portal right away, or upload, paste, or drag-and-drop one or multiple images from your browser directly into your phone's clipboard and Gboard clipboard history.
* **Gboard:** **Web Clipboard**: upgrade the image viewer and workspace UI with a fullscreen lightbox featuring fixed full-height left/right navigation edges, a bottom thumbnail filmstrip for quick switching, top-right copy/download/close actions, compact upload previews, a checkerboard backdrop for transparent images, and refined empty states and same-day timestamps.

### 🐛 Bug Fixes

* **Gboard:** **Web Clipboard**: fix cleared messages reappearing after reloading the page by clearing the phone-hosted latest clipboard snapshot along with the browser thread.
* **Gboard:** **Web Clipboard**: fix message ordering when phone and computer clocks differ by ordering thread items using the browser's local receive time.
* **Gboard:** **Web Clipboard**: fix top action button clipping in the image lightbox, corner border clipping on the drag-and-drop overlay, and potential history entry collisions when uploading multiple images at once.

### ✨ 新功能

* **Gboard:** **Web Clipboard**：新增雙向圖片與截圖同步。在手機複製圖片或截圖後會即時顯示在網頁端；在電腦網頁點選、貼上或拖曳單張／多張圖片，也會直接同步到手機系統剪貼簿與 Gboard 剪貼簿歷史中。
* **Gboard:** **Web Clipboard**：優化圖片檢視與介面體驗，包含全新全螢幕圖片預覽燈箱（固定左右全高切換區域、底部所有圖片縮圖預覽列、右上角複製／下載／關閉按鈕）、精簡的待傳圖片列、透明圖片棋盤格底紋，以及更俐落的空狀態與同日時間戳顯示。

### 🐛 修復

* **Gboard:** **Web Clipboard**：修復清空對話後重新整理網頁時舊訊息會再次出現的問題，現在清空時會一併重置手機端快取的最新剪貼簿狀態。
* **Gboard:** **Web Clipboard**：修復手機與電腦系統時間存在誤差時訊息排序錯亂的問題，改以電腦端實際收到訊息的時間排序。
* **Gboard:** **Web Clipboard**：修復圖片預覽燈箱頂部按鈕裁切、拖曳上傳外框四角邊線被遮擋，以及連續上傳多張圖片時 Gboard 剪貼簿歷史項目可能互相覆蓋的問題。

## [4.4.0](https://github.com/jasonwu1994/Gboard-patches/compare/v4.3.0...v4.4.0) (2026-11-21)

### ✨ New Features

* **Gboard:** switch icon sizing in the G logo patch from dp to percentages. Your icons can now get biiiiiig!
* **Gboard:** add support for custom package names in Package Rename.
* **Gboard:** add the Shift + Backspace Forward Delete patch. Hold Shift and press Backspace to delete the character after the cursor, like the Delete key on a computer keyboard.
* **Gboard:** add a **Rambler Auto Stop** option (Off, 3 seconds, 5 seconds, or custom 1–59 seconds) to **Advanced Voice Typing** to automatically stop Rambler voice typing and keep the text after the chosen period of silence.
* **Gboard:** add a **Shortcut position** option (**First** or **Last**) to **Long-Press Editing Shortcuts** to choose where the editing shortcut appears in a key's long-press popup.

### 🐛 Bug Fixes

* **Gboard:** fix **Key transparency** in **Frosted Glass** not applying to the circular background behind the microphone or other shortcut in the top-right toolbar slot, while keeping the icon clear and preserving transparent idle states.
* **Gboard:** keep standard voice typing in Traditional Chinese (zh-TW) on Gboard's built-in S3 recognizer with **Advanced Voice Typing**, and allow S3 voice typing in airplane mode when a usable network (such as Wi-Fi) is connected.

### ✨ 新功能

* **Gboard:** G logo patch：圖示大小從 dp 改為百分比調整，現在你的圖示可以變得超級大！
* **Gboard:** Package Rename 新增自訂套件名稱功能。
* **Gboard:** 新增「Shift + Backspace Forward Delete」Patch。按住 Shift 再按退格鍵，就能刪除游標右邊的字，就像電腦鍵盤上的 Delete 鍵。
* **Gboard:** 在「進階語音輸入」新增「Rambler 自動停止」選項（關閉、3 秒、5 秒或自訂 1–59 秒），停止說話達設定時間後自動結束 Rambler 語音輸入並保留文字。
* **Gboard:** 在「長按編輯快捷鍵」新增「快捷鍵位置」選項（第一個／最後一個），可自訂快捷鍵在長按選單中的位置。

### 🐛 修復

* **Gboard:** 修復「磨砂玻璃」的「按鍵透明度」未套用到工具列最右側麥克風或其他快捷按鈕圓底的問題，同時保持前景圖示清晰並保留自訂主題的待機透明狀態。
* **Gboard:** 搭配「進階語音輸入」時，讓繁體中文（zh-TW）標準語音輸入維持使用 Gboard 內建 S3 辨識器，並修復飛航模式下已連上可用網路（如 Wi-Fi）時 S3 語音輸入被拒絕的問題。

## [4.4.0-dev.5](https://github.com/jasonwu1994/Gboard-patches/compare/v4.4.0-dev.3...v4.4.0-dev.5) (2026-11-21)

### ✨ New Features

* **Gboard:** add a **Rambler Auto Stop** option (Off, 3 seconds, 5 seconds, or custom 1–59 seconds) to **Advanced Voice Typing** to automatically stop Rambler voice typing and keep the text after the chosen period of silence.
* **Gboard:** add a **Shortcut position** option (**First** or **Last**) to **Long-Press Editing Shortcuts** to choose where the editing shortcut appears in a key's long-press popup.

### 🐛 Bug Fixes

* **Gboard:** fix **Key transparency** in **Frosted Glass** not applying to the circular background behind the microphone or other shortcut in the top-right toolbar slot, while keeping the icon clear and preserving transparent idle states.
* **Gboard:** keep standard voice typing in Traditional Chinese (zh-TW) on Gboard's built-in S3 recognizer with **Advanced Voice Typing**, and allow S3 voice typing in airplane mode when a usable network (such as Wi-Fi) is connected.

### ✨ 新功能

* **Gboard:** 在「進階語音輸入」新增「Rambler 自動停止」選項（關閉、3 秒、5 秒或自訂 1–59 秒），停止說話達設定時間後自動結束 Rambler 語音輸入並保留文字。
* **Gboard:** 在「長按編輯快捷鍵」新增「快捷鍵位置」選項（第一個／最後一個），可自訂快捷鍵在長按選單中的位置。

### 🐛 修復

* **Gboard:** 修復「磨砂玻璃」的「按鍵透明度」未套用到工具列最右側麥克風或其他快捷按鈕圓底的問題，同時保持前景圖示清晰並保留自訂主題的待機透明狀態。
* **Gboard:** 搭配「進階語音輸入」時，讓繁體中文（zh-TW）標準語音輸入維持使用 Gboard 內建 S3 辨識器，並修復飛航模式下已連上可用網路（如 Wi-Fi）時 S3 語音輸入被拒絕的問題。

## [4.4.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v4.4.0-dev.2...v4.4.0-dev.3) (2026-11-18)

### ✨ New Features

* **Gboard:** add the Shift + Backspace Forward Delete patch. Hold Shift and press Backspace to delete the character after the cursor, like the Delete key on a computer keyboard.

### ✨ 新功能

* **Gboard:** 新增「Shift + Backspace Forward Delete」Patch。按住 Shift 再按退格鍵，就能刪除游標右邊的字，就像電腦鍵盤上的 Delete 鍵。

## [4.4.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v4.4.0-dev.1...v4.4.0-dev.2) (2026-11-14)

### ✨ New Features

* **Gboard:** add support for custom package names in Package Rename.

### ✨ 新功能

* **Gboard:** Package Rename 新增自訂套件名稱功能。

## [4.4.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v4.3.0...v4.4.0-dev.1) (2026-11-12)

### ✨ New Features

* **Gboard:** switch icon sizing in the G logo patch from dp to percentages. Your icons can now get biiiiiig!

### ✨ 新功能

* **Gboard:** G logo patch：圖示大小從 dp 改為百分比調整，現在你的圖示可以變得超級大！

## [4.3.0](https://github.com/jasonwu1994/Gboard-patches/compare/v4.2.0...v4.3.0) (2026-11-12)

### ✨ New Features

* **Gboard:** add an FAQ section to the Frosted Glass page, with links for when the effect isn't working and for flickering on Pixel phones.
* **Gboard:** change the defaults of two settings: English Up-Flick Uppercase is now off and the Access Points menu style is now on. Settings you have already saved are kept.

### 🐛 Bug Fixes

* **Gboard:** fix the keyboard closing by itself with Frosted Glass enabled ("Software rendering doesn't support drawRenderNode"). If blur fails to draw, the keyboard now falls back to its theme.
* **Gboard:** make "Extend to navigation bar" work on Android 15 and below. The navigation bar follows the keyboard's transparency, without blur.
* **Gboard:** make "Extend to navigation bar" work with narrower docked keyboards, such as one-handed mode.

### ✨ 新功能

* **Gboard:** 在「磨砂玻璃」頁面新增 FAQ 區塊，提供「為什麼磨砂玻璃沒有效果？」和「為什麼 Pixel 手機輸入文字時會閃爍？」的說明連結。
* **Gboard:** 調整兩項設定的預設值：「英文鍵盤上滑大小寫」改為關閉，「Access Points 選單樣式」改為開啟。已儲存的設定不受影響。

### 🐛 修復

* **Gboard:** 修復啟用磨砂玻璃後鍵盤自行關閉的問題（`Software rendering doesn't support drawRenderNode`）。模糊效果繪製失敗時，鍵盤會改回使用主題背景。
* **Gboard:** 修復「延伸到導覽列」在 Android 15 以下沒有效果的問題。導覽列會跟隨鍵盤的透明度，但沒有模糊效果。
* **Gboard:** 修復「延伸到導覽列」在單手模式等較窄的固定式鍵盤上沒有效果的問題。

## [4.3.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v4.2.0...v4.3.0-dev.1) (2026-11-06)

### ✨ New Features

* **Gboard:** add an FAQ section to the Frosted Glass page, with links for when the effect isn't working and for flickering on Pixel phones.
* **Gboard:** change the defaults of two settings: English Up-Flick Uppercase is now off and the Access Points menu style is now on. Settings you have already saved are kept.

### 🐛 Bug Fixes

* **Gboard:** fix the keyboard closing by itself with Frosted Glass enabled ("Software rendering doesn't support drawRenderNode"). If blur fails to draw, the keyboard now falls back to its theme.
* **Gboard:** make "Extend to navigation bar" work on Android 15 and below. The navigation bar follows the keyboard's transparency, without blur.
* **Gboard:** make "Extend to navigation bar" work with narrower docked keyboards, such as one-handed mode.

### ✨ 新功能

* **Gboard:** 在「磨砂玻璃」頁面新增 FAQ 區塊，提供「為什麼磨砂玻璃沒有效果？」和「為什麼 Pixel 手機輸入文字時會閃爍？」的說明連結。
* **Gboard:** 調整兩項設定的預設值：「英文鍵盤上滑大小寫」改為關閉，「Access Points 選單樣式」改為開啟。已儲存的設定不受影響。

### 🐛 修復

* **Gboard:** 修復啟用磨砂玻璃後鍵盤自行關閉的問題（`Software rendering doesn't support drawRenderNode`）。模糊效果繪製失敗時，鍵盤會改回使用主題背景。
* **Gboard:** 修復「延伸到導覽列」在 Android 15 以下沒有效果的問題。導覽列會跟隨鍵盤的透明度，但沒有模糊效果。
* **Gboard:** 修復「延伸到導覽列」在單手模式等較窄的固定式鍵盤上沒有效果的問題。

## [4.2.0](https://github.com/jasonwu1994/Gboard-patches/compare/v4.1.1...v4.2.0) (2026-11-03)

### ✨ New Features

* **Gboard:** add an option to automatically select all text before copying or cutting when nothing is selected, available through the toolbar, long-press shortcuts, and globe-key drag gestures.
* **Gboard:** update morphe-patcher to **v2.1.0**.
* **Gboard:** add a search button to the Patches settings page to quickly find settings.
* **Gboard:** extend the G Logo on Spacebar patch with custom image support, a full-color Google G icon, and adjustable icon sizes.

### 🐛 Bug Fixes

* **Gboard:** fix paste shortcuts from the toolbar, long-press actions, and globe-key drag gestures in terminal input fields such as Termux.

### ✨ 新功能

* **Gboard:** 新增「未選取文字時自動全選」選項，支援透過工具列、長按及地球鍵拖曳快捷操作，全選並複製或剪下文字。
* **Gboard:** 將 morphe-patcher 更新至 **v2.1.0**。
* **Gboard:** 在 Patches 設定頁面新增搜尋按鈕，方便快速尋找設定項目。
* **Gboard:** 「G Logo on Spacebar」Patch 新增自訂圖片與「Google G（全彩）」圖示，並支援自訂圖示大小。

### 🐛 修復

* **Gboard:** 修復工具列、長按及地球鍵拖曳快捷貼上在 Termux 等終端機輸入介面中無法正常運作的問題。

## [4.2.0-dev.5](https://github.com/jasonwu1994/Gboard-patches/compare/v4.2.0-dev.4...v4.2.0-dev.5) (2026-11-03)

### ✨ New Features

* **Gboard:** extend the G Logo on Spacebar patch with custom image support, a full-color Google G icon, and adjustable icon sizes.

### ✨ 新功能

* **Gboard:** 「G Logo on Spacebar」Patch 新增自訂圖片與「Google G（全彩）」圖示，並支援自訂圖示大小。

## [4.2.0-dev.4](https://github.com/jasonwu1994/Gboard-patches/compare/v4.2.0-dev.2...v4.2.0-dev.4) (2026-11-02)

### ✨ New Features

* **Gboard:** update morphe-patcher to **v2.1.0**.
* **Gboard:** add a search button to the Patches settings page to quickly find settings.

### ✨ 新功能

* **Gboard:** 將 morphe-patcher 更新至 **v2.1.0**。
* **Gboard:** 在 Patches 設定頁面新增搜尋按鈕，方便快速尋找設定項目。

## [4.2.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v4.1.1...v4.2.0-dev.2) (2026-10-31)

### ✨ New Features

* **Gboard:** add an option to automatically select all text before copying or cutting when nothing is selected, available through the toolbar, long-press shortcuts, and globe-key drag gestures.

### 🐛 Bug Fixes

* **Gboard:** fix paste shortcuts from the toolbar, long-press actions, and globe-key drag gestures in terminal input fields such as Termux.

### ✨ 新功能

* **Gboard:** 新增「未選取文字時自動全選」選項，支援透過工具列、長按及地球鍵拖曳快捷操作，全選並複製或剪下文字。

### 🐛 修復

* **Gboard:** 修復工具列、長按及地球鍵拖曳快捷貼上在 Termux 等終端機輸入介面中無法正常運作的問題。

## [4.1.1](https://github.com/jasonwu1994/Gboard-patches/compare/v4.1.0...v4.1.1) (2026-10-31)

### 🐛 Bug Fixes

* **Gboard:** fix a crash when opening the keyboard on Android 13 and earlier.
* **Gboard:** fix Android stopping Web Clipboard after 6 hours and a crash when restarting the service.

### 🐛 修復

* **Gboard:** 修復在 Android 13 及更早版本上開啟鍵盤時閃退的問題。
* **Gboard:** 修復 Web Clipboard 執行 6 小時後被 Android 停止，以及重新啟動服務時閃退的問題。

## [4.1.1-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v4.1.0...v4.1.1-dev.1) (2026-10-31)

### 🐛 Bug Fixes

* **Gboard:** fix a crash when opening the keyboard on Android 13 and earlier.
* **Gboard:** fix Android stopping Web Clipboard after 6 hours and a crash when restarting the service.

### 🐛 修復

* **Gboard:** 修復在 Android 13 及更早版本上開啟鍵盤時閃退的問題。
* **Gboard:** 修復 Web Clipboard 執行 6 小時後被 Android 停止，以及重新啟動服務時閃退的問題。

## [4.1.0](https://github.com/jasonwu1994/Gboard-patches/compare/v4.0.0...v4.1.0) (2026-10-30)

### ✨ New Features

* **Gboard:** add the Dictionaries & Predictions patch to customize resource versions for dictionaries, text predictions, and input correction models, greatly improving the typing experience.
* **Gboard:** add Key Opacity to Frosted Glass, allowing keys to follow the theme or use a custom percentage independently of background opacity.
* **Gboard:** add Extend to Navigation Bar to Frosted Glass, extending the blur effect into the bottom navigation area for a seamless appearance and automatically adjusting navigation button colors.
* **Gboard:** add the Keypress Vibration Intensity Control patch to control keypress vibration strength instead of duration.

### 🐛 Bug Fixes

* **Gboard:** fix the lingering colored light bar and missing word suggestions after official Rambler voice input ends.
* **Gboard:** fix duplicate countdown updates and card recycling issues when clipboard items are hidden or kept permanently, and reduce unnecessary settings reads to lower resource usage.
* **Gboard:** fix the Split Keyboard patch so the split state is preserved after closing and reopening the keyboard.
* **Gboard:** fix an issue that prevented the Developer options page from opening.
* **Gboard:** reduce excessive power consumption in Frosted Glass by eliminating redundant calculations during drawing and layout updates.
* **Gboard:** fix background color blocks remaining after tapping suggestions when custom key opacity is enabled.

### ✨ 新功能

* **Gboard:** 新增Dictionaries & Predictions Patch，可自訂字典、文字預測與輸入修正的模型資源版本，將大幅提升輸入體驗。
* **Gboard:** 磨砂玻璃新增「按鍵透明度」設定，可跟隨主題或自訂百分比，並與背景透明度分開調整。
* **Gboard:** 磨砂玻璃新增「延伸到導覽列」設定，將模糊效果延伸至底部導覽區，讓鍵盤與導覽列融為一體，並自動調整導覽按鈕的顏色。
* **Gboard:** 新增 Keypress Vibration Intensity Control Patch，將按鍵震動從持續時間控制改為力度控制。

### 🐛 修復

* **Gboard:** 修復官方 Rambler 語音輸入結束後，彩色光帶殘留及候選字詞消失的問題。
* **Gboard:** 修復剪貼簿隱藏與永久保留時的重複倒數更新及卡片回收問題，並減少不必要的設定讀取，降低額外資源消耗。
* **Gboard:** 修復「分離式鍵盤」(split keyboard) Patch 在關閉並重新開啟鍵盤後，無法保留分離狀態的問題。
* **Gboard:** 修復無法開啟「開發人員選項」（Developer options）頁面的問題。
* **Gboard:** 修復磨砂玻璃耗電偏高的問題，移除繪製與重新排版時的重複運算，降低資源消耗。
* **Gboard:** 修復啟用自訂按鍵透明度時，點選候選詞後背景色塊仍然殘留的問題。

## [4.1.0-dev.4](https://github.com/jasonwu1994/Gboard-patches/compare/v4.1.0-dev.3...v4.1.0-dev.4) (2026-10-30)

### ✨ New Features

* **Gboard:** add the Keypress Vibration Intensity Control patch to control keypress vibration strength instead of duration.

### 🐛 Bug Fixes

* **Gboard:** fix background color blocks remaining after tapping suggestions when custom key opacity is enabled.

### ✨ 新功能

* **Gboard:** 新增 Keypress Vibration Intensity Control Patch，將按鍵震動從持續時間控制改為力度控制。

### 🐛 修復

* **Gboard:** 修復啟用自訂按鍵透明度時，點選候選詞後背景色塊仍然殘留的問題。

## [4.1.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v4.1.0-dev.2...v4.1.0-dev.3) (2026-10-30)

### ✨ New Features

* **Gboard:** add Key Opacity to Frosted Glass, allowing keys to follow the theme or use a custom percentage independently of background opacity.
* **Gboard:** add Extend to Navigation Bar to Frosted Glass, extending the blur effect into the bottom navigation area for a seamless appearance and automatically adjusting navigation button colors.

### 🐛 Bug Fixes

* **Gboard:** reduce excessive power consumption in Frosted Glass by eliminating redundant calculations during drawing and layout updates.

### ✨ 新功能

* **Gboard:** 磨砂玻璃新增「按鍵透明度」設定，可跟隨主題或自訂百分比，並與背景透明度分開調整。
* **Gboard:** 磨砂玻璃新增「延伸到導覽列」設定，將模糊效果延伸至底部導覽區，讓鍵盤與導覽列融為一體，並自動調整導覽按鈕的顏色。

### 🐛 修復

* **Gboard:** 修復磨砂玻璃耗電偏高的問題，移除繪製與重新排版時的重複運算，降低資源消耗。

## [4.1.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v4.1.0-dev.1...v4.1.0-dev.2) (2026-10-28)

### 🐛 Bug Fixes

* **Gboard:** fix an issue that prevented the Developer options page from opening.

### 🐛 修復

* **Gboard:** 修復無法開啟「開發人員選項」（Developer options）頁面的問題。

## [4.1.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v4.0.0...v4.1.0-dev.1) (2026-10-28)

### ✨ New Features

* **Gboard:** add the Dictionaries & Predictions patch to customize resource versions for dictionaries, text predictions, and input correction models, greatly improving the typing experience.

### 🐛 Bug Fixes

* **Gboard:** fix the lingering colored light bar and missing word suggestions after official Rambler voice input ends.
* **Gboard:** fix duplicate countdown updates and card recycling issues when clipboard items are hidden or kept permanently, and reduce unnecessary settings reads to lower resource usage.
* **Gboard:** fix the Split Keyboard patch so the split state is preserved after closing and reopening the keyboard.

### ✨ 新功能

* **Gboard:** 新增Dictionaries & Predictions Patch，可自訂字典、文字預測與輸入修正的模型資源版本，將大幅提升輸入體驗。

### 🐛 修復

* **Gboard:** 修復官方 Rambler 語音輸入結束後，彩色光帶殘留及候選字詞消失的問題。
* **Gboard:** 修復剪貼簿隱藏與永久保留時的重複倒數更新及卡片回收問題，並減少不必要的設定讀取，降低額外資源消耗。
* **Gboard:** 修復「分離式鍵盤」(split keyboard) Patch 在關閉並重新開啟鍵盤後，無法保留分離狀態的問題。

## [4.0.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.13.0...v4.0.0) (2026-10-26)

### 🐛 Bug Fixes

* **Gboard:** fix the occasionally blank shortcut toolbar when opening the keyboard with Rambler enabled.
* **Gboard:** remove the `Hyperspeed Typing Animation` patch because Gboard 18.5.3 no longer includes its core implementation.
* **Gboard:** fix runtime settings access before the first unlock after boot to prevent errors when swiping down to dismiss the keyboard.
* **Gboard:** fix the `Zhuyin Bottom Row Key Sizes` patch so bottom-row keys retain their configured sizes while typing on the Zhuyin keyboard.
* **Gboard:** eliminate brief white or dark background flashes when opening or switching keyboards with custom opacity enabled.
* **Gboard:** fix black borders around keyboard corners when adjusting custom opacity.

### 🚀 Updated App Support

* **Gboard:** update the supported Gboard version to `18.5.4.993608717-release-arm64-v8a`.

### 🐛 修復

* **Gboard:** 修復啟用 Rambler 時，開啟鍵盤後快捷工具列偶爾空白的問題。
* **Gboard:** 移除 `Hyperspeed Typing Animation` Patch，因 Gboard 18.5.3 已移除所需的核心實作。
* **Gboard:** 修復開機後首次解鎖前，向下滑動關閉鍵盤功能存取設定時可能發生的錯誤。
* **Gboard:** 修復「注音底排按鍵大小」Patch 在注音輸入時無法維持自訂按鍵大小的問題。
* **Gboard:** 修復啟用自訂透明度後，開啟或切換鍵盤時背景短暫閃白或閃黑的問題。
* **Gboard:** 修復調整自訂透明度時，鍵盤邊角出現黑邊的問題。

### 🚀 支援版本更新

* **Gboard:** 更新支援的 Gboard 版本至 `18.5.4.993608717-release-arm64-v8a`。

## [4.0.0-dev.5](https://github.com/jasonwu1994/Gboard-patches/compare/v4.0.0-dev.4...v4.0.0-dev.5) (2026-10-25)

### 🚀 Updated App Support

* **Gboard:** update the supported Gboard version to `18.5.4.993608717-release-arm64-v8a`.

### 🚀 支援版本更新

* **Gboard:** 更新支援的 Gboard 版本至 `18.5.4.993608717-release-arm64-v8a`。

## [4.0.0-dev.4](https://github.com/jasonwu1994/Gboard-patches/compare/v4.0.0-dev.3...v4.0.0-dev.4) (2026-10-24)

### 🐛 Bug Fixes

* **Gboard:** fix the occasionally blank shortcut toolbar when opening the keyboard with Rambler enabled.
* **Gboard:** remove the `Hyperspeed Typing Animation` patch because Gboard 18.5.3 no longer includes its core implementation.

### 🐛 修復

* **Gboard:** 修復啟用 Rambler 時，開啟鍵盤後快捷工具列偶爾空白的問題。
* **Gboard:** 移除 `Hyperspeed Typing Animation` Patch，因 Gboard 18.5.3 已移除所需的核心實作。

## [4.0.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v4.0.0-dev.2...v4.0.0-dev.3) (2026-10-23)

### 🐛 Bug Fixes

* **Gboard:** fix runtime settings access before the first unlock after boot to prevent errors when swiping down to dismiss the keyboard.

### 🐛 修復

* **Gboard:** 修復開機後首次解鎖前，向下滑動關閉鍵盤功能存取設定時可能發生的錯誤。

## [4.0.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v4.0.0-dev.1...v4.0.0-dev.2) (2026-10-23)

### 🐛 Bug Fixes

* **Gboard:** fix the `Zhuyin Bottom Row Key Sizes` patch so bottom-row keys retain their configured sizes while typing on the Zhuyin keyboard.

### 🐛 修復

* **Gboard:** 修復「注音底排按鍵大小」Patch 在注音輸入時無法維持自訂按鍵大小的問題。

## [4.0.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v3.13.0...v4.0.0-dev.1) (2026-10-22)

### 🐛 Bug Fixes

* **Gboard:** eliminate brief white or dark background flashes when opening or switching keyboards with custom opacity enabled.
* **Gboard:** fix black borders around keyboard corners when adjusting custom opacity.

### 🚀 Updated App Support

* **Gboard:** update the supported Gboard version to `18.5.3.993608717-release-arm64-v8a`.

### 🐛 修復

* **Gboard:** 修復啟用自訂透明度後，開啟或切換鍵盤時背景短暫閃白或閃黑的問題。
* **Gboard:** 修復調整自訂透明度時，鍵盤邊角出現黑邊的問題。

### 🚀 支援版本更新

* **Gboard:** 更新支援的 Gboard 版本至 `18.5.3.993608717-release-arm64-v8a`。

## [3.13.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.12.0...v3.13.0) (2026-10-15)

### ✨ New Features

* **Gboard:** add the `Swipe Down to Dismiss Keyboard` patch, allowing you to dismiss the keyboard by swiping down from the suggestion strip or toolbar.

### 🐛 Bug Fixes

* **Gboard:** fix an issue where the `Frosted Glass` patch could cause the keyboard to crash when entering the password upon device startup (Direct Boot).
* **Gboard:** fix the `Swipe Down to Dismiss Keyboard` patch to prevent accidental dismissal during toolbar icon sorting and candidate drag-to-delete.

### ✨ 新功能

* **Gboard:** 新增 `Swipe Down to Dismiss Keyboard` Patch，支援從建議列或工具列向下滑動以關閉鍵盤。

### 🐛 修復

* **Gboard:** 修復 `Frosted Glass` Patch 在裝置開機輸入密碼時（Direct Boot）可能導致鍵盤崩潰的問題。
* **Gboard:** 修復 `Swipe Down to Dismiss Keyboard` Patch，避免在排序工具列圖示及拖曳候選字刪除時誤觸關閉鍵盤。

## [3.13.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v3.13.0-dev.1...v3.13.0-dev.2) (2026-10-14)

### 🐛 Bug Fixes

* **Gboard:** fix the `Swipe Down to Dismiss Keyboard` patch to prevent accidental dismissal during toolbar icon sorting and candidate drag-to-delete.

### 🐛 修復

* **Gboard:** 修復 `Swipe Down to Dismiss Keyboard` Patch，避免在排序工具列圖示及拖曳候選字刪除時誤觸關閉鍵盤。

## [3.13.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v3.12.1-dev.1...v3.13.0-dev.1) (2026-10-14)

### ✨ New Features

* **Gboard:** add the `Swipe Down to Dismiss Keyboard` patch, allowing you to dismiss the keyboard by swiping down from the suggestion strip or toolbar.

### ✨ 新功能

* **Gboard:** 新增 `Swipe Down to Dismiss Keyboard` Patch，支援從建議列或工具列向下滑動以關閉鍵盤。

## [3.12.1-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v3.12.0...v3.12.1-dev.1) (2026-10-13)

### 🐛 Bug Fixes

* **Gboard:** fix an issue where the `Frosted Glass` patch could cause the keyboard to crash when entering the password upon device startup (Direct Boot).

### 🐛 修復

* **Gboard:** 修復 `Frosted Glass` Patch 在裝置開機輸入密碼時（Direct Boot）可能導致鍵盤崩潰的問題。

## [3.12.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.11.0...v3.12.0) (2026-10-04)

### ✨ New Features

* **Gboard:** add the `Frosted Glass` patch, bringing real-time background blur and customizable theme transparency to the keyboard. 👀

### ✨ 新功能

* **Gboard:** 新增 `Frosted Glass` Patch，為鍵盤加入即時背景模糊效果，並支援自訂主題透明度。👀

## [3.12.0-dev.5](https://github.com/jasonwu1994/Gboard-patches/compare/v3.11.0...v3.12.0-dev.5) (2026-09-26)

### ✨ New Features

* **Gboard:** add the `Frosted Glass` patch, bringing real-time background blur and customizable theme transparency to the keyboard. 👀

### ✨ 新功能

* **Gboard:** 新增 `Frosted Glass` Patch，為鍵盤加入即時背景模糊效果，並支援自訂主題透明度。👀

## [3.11.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.10.0...v3.11.0) (2026-09-22)

### ✨ New Features

* **Gboard:** add the `Toolbar Editing Buttons` patch, which adds Select all, Copy, Cut, and Paste actions to the toolbar menu.
* **Gboard:** add the `Custom Theme` patch, supporting custom ZIP theme imports and a selection of beautiful themes from Rboard's official repository.

### 🐛 Bug Fixes

* **Gboard:** fix an issue where `Custom Symbols` history entries were incorrectly saved to `Emoticon` history.

### ✨ 新功能

* **Gboard:** 新增 `Toolbar Editing Buttons` Patch，將「全選」、「複製」、「剪下」與「貼上」操作加入工具列選單。
* **Gboard:** 新增 `Custom Theme` Patch，支援匯入自訂 ZIP 主題，也能從 Rboard 官方儲存庫匯入精美主題。

### 🐛 修復

* **Gboard:** 修復 `Custom Symbols` 歷史記錄誤寫入 `Emoticon` 歷史記錄的問題。

## [3.11.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v3.11.0-dev.2...v3.11.0-dev.3) (2026-09-20)

### ✨ New Features

* **Gboard:** add the `Toolbar Editing Buttons` patch, which adds Select all, Copy, Cut, and Paste actions to the toolbar menu.

### ✨ 新功能

* **Gboard:** 新增 `Toolbar Editing Buttons` Patch，將「全選」、「複製」、「剪下」與「貼上」操作加入工具列選單。

## [3.11.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v3.10.0...v3.11.0-dev.2) (2026-09-18)

### ✨ New Features

* **Gboard:** add the `Custom Theme` patch, supporting custom ZIP theme imports and a selection of beautiful themes from Rboard's official repository.

### 🐛 Bug Fixes

* **Gboard:** fix an issue where `Custom Symbols` history entries were incorrectly saved to `Emoticon` history.

### ✨ 新功能

* **Gboard:** 新增 `Custom Theme` Patch，支援匯入自訂 ZIP 主題，也能從 Rboard 官方儲存庫匯入精美主題。

### 🐛 修復

* **Gboard:** 修復 `Custom Symbols` 歷史記錄誤寫入 `Emoticon` 歷史記錄的問題。

## [3.10.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.9.0...v3.10.0) (2026-09-02)

### ✨ New Features

* **Gboard:** add the `Backup & Restore` patch for exporting and restoring all patch settings, and for backing up, comparing, and restoring Gboard's PB/XML flag stores.

### ✨ 新功能

* **Gboard:** 新增 `Backup & Restore` Patch，可匯出與還原所有 Patch 設定，並支援備份、比較及還原 Gboard 的 PB/XML flag store。

## [3.10.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v3.9.0...v3.10.0-dev.3) (2026-09-01)

### ✨ New Features

* **Gboard:** add the `Backup & Restore` patch for exporting and restoring all patch settings, and for backing up, comparing, and restoring Gboard's PB/XML flag stores.

### ✨ 新功能

* **Gboard:** 新增 `Backup & Restore` Patch，可匯出與還原所有 Patch 設定，並支援備份、比較及還原 Gboard 的 PB/XML flag store。

## [3.9.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.8.0...v3.9.0) (2026-09-01)

### ✨ New Features

* **Gboard:** add the `Simple Calculator` patch. Enter an expression directly to display both the expression and its result in Gboard's suggestion strip.

### ✨ 新功能

* **Gboard:** 新增 `Simple Calculator` Patch；直接輸入算式，即可在 Gboard 推薦列顯示算式與計算結果。

## [3.9.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v3.8.0...v3.9.0-dev.1) (2026-09-01)

### ✨ New Features

* **Gboard:** add the `Simple Calculator` patch. Enter an expression directly to display both the expression and its result in Gboard's suggestion strip.

### ✨ 新功能

* **Gboard:** 新增 `Simple Calculator` Patch；直接輸入算式，即可在 Gboard 推薦列顯示算式與計算結果。

## [3.8.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.7.0...v3.8.0) (2026-08-31)

### ✨ New Features

* **Gboard:** add the `FTP Server` patch, providing a LAN FTP server for browsing and transferring files with resume support. Why would a keyboard app need an FTP server? You're right—it doesn't, but I do 😂

### 🐛 Bug Fixes

* **Gboard:** fix an issue in the `Long-Press Editing Shortcuts` patch that could occasionally enter unintended text when switching languages.

### ✨ 新功能

* **Gboard:** 新增 `FTP Server` Patch，提供區域網路 FTP 伺服器，支援檔案瀏覽、傳輸與續傳。為什麼鍵盤 App 會需要 FTP 伺服器？沒錯，鍵盤不需要，但我需要 😂

### 🐛 修復

* **Gboard:** 修復 `Long-Press Editing Shortcuts` Patch 在某些情況下切換語言時會意外輸入文字的問題。

## [3.8.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v3.7.0...v3.8.0-dev.3) (2026-08-31)

### ✨ New Features

* **Gboard:** add the `FTP Server` patch, providing a LAN FTP server for browsing and transferring files with resume support. Why would a keyboard app need an FTP server? You're right—it doesn't, but I do 😂

### 🐛 Bug Fixes

* **Gboard:** fix an issue in the `Long-Press Editing Shortcuts` patch that could occasionally enter unintended text when switching languages.

### ✨ 新功能

* **Gboard:** 新增 `FTP Server` Patch，提供區域網路 FTP 伺服器，支援檔案瀏覽、傳輸與續傳。為什麼鍵盤 App 會需要 FTP 伺服器？沒錯，鍵盤不需要，但我需要 😂

### 🐛 修復

* **Gboard:** 修復 `Long-Press Editing Shortcuts` Patch 在某些情況下切換語言時會意外輸入文字的問題。

## [3.7.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.6.0...v3.7.0) (2026-08-30)

### ✨ New Features

* **Gboard:** expand the `Long-Press Editing Shortcuts` patch to support additional keyboard layouts.

* **Gboard:** expand the `Long-Press Editing Shortcuts` patch with globe-key drag shortcuts. Press and hold the globe key, then drag to the corresponding letter to trigger an editing action—for example, drag to `C` to copy.

### 🐛 Bug Fixes

* **Gboard:** fix the `Long-Press Editing Shortcuts` patch so `Copy` and `Cut` do nothing when the target text is empty, preventing empty copy or cut operations.

### ✨ 新功能

* **Gboard:** 擴充 `Long-Press Editing Shortcuts` Patch，現在支援更多鍵盤配置。

* **Gboard:** 擴充 `Long-Press Editing Shortcuts` Patch，新增地球鍵拖曳快捷操作；按住地球鍵後拖曳至對應字母，即可執行編輯操作，例如拖曳至 `C` 即可複製。

### 🐛 修復

* **Gboard:** 修復 `Long-Press Editing Shortcuts` Patch：當要複製或剪下的文字為空字串時，不再執行 `Copy` 或 `Cut`，避免空內容的複製／剪下操作。

## [3.7.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v3.7.0-dev.1...v3.7.0-dev.2) (2026-08-30)

### ✨ New Features

* **Gboard:** expand the `Long-Press Editing Shortcuts` patch to support additional keyboard layouts.

### ✨ 新功能

* **Gboard:** 擴充 `Long-Press Editing Shortcuts` Patch，現在支援更多鍵盤配置。

## [3.7.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v3.6.0...v3.7.0-dev.1) (2026-08-28)

### ✨ New Features

* **Gboard:** expand the `Long-Press Editing Shortcuts` patch with globe-key drag shortcuts. Press and hold the globe key, then drag to the corresponding letter to trigger an editing action—for example, drag to `C` to copy.

### 🐛 Bug Fixes

* **Gboard:** fix the `Long-Press Editing Shortcuts` patch so `Copy` and `Cut` do nothing when the target text is empty, preventing empty copy or cut operations.

### ✨ 新功能

* **Gboard:** 擴充 `Long-Press Editing Shortcuts` Patch，新增地球鍵拖曳快捷操作；按住地球鍵後拖曳至對應字母，即可執行編輯操作，例如拖曳至 `C` 即可複製。

### 🐛 修復

* **Gboard:** 修復 `Long-Press Editing Shortcuts` Patch：當要複製或剪下的文字為空字串時，不再執行 `Copy` 或 `Cut`，避免空內容的複製／剪下操作。

## [3.6.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.5.0...v3.6.0) (2026-08-27)

### ✨ New Features

* **Gboard:** add the `Floating Web Search` patch, which opens a floating web page directly from Gboard so you can quickly search for the information you need.

### ✨ 新功能

* **Gboard:** 新增 `Floating Web Search` Patch，可直接從 Gboard 開啟懸浮網頁，快速搜尋需要的資訊。

## [3.6.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v3.5.0...v3.6.0-dev.1) (2026-08-26)

### ✨ New Features

* **Gboard:** add the `Floating Web Search` patch, which opens a floating web page directly from Gboard so you can quickly search for the information you need.

### ✨ 新功能

* **Gboard:** 新增 `Floating Web Search` Patch，可直接從 Gboard 開啟懸浮網頁，快速搜尋需要的資訊。

## [3.5.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.4.0...v3.5.0) (2026-08-26)

### ✨ New Features

* **Gboard:** add the `Top Toolbar Item Count` patch, which lets you customize how many items appear in the Gboard top toolbar.

### ✨ 新功能

* **Gboard:** 新增 `Top Toolbar Item Count` Patch，可自訂 Gboard 頂端工具列項目數量。

## [3.5.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v3.4.0...v3.5.0-dev.1) (2026-08-25)

### ✨ New Features

* **Gboard:** add the `Top Toolbar Item Count` patch, which lets you customize how many items appear in the Gboard top toolbar.

### ✨ 新功能

* **Gboard:** 新增 `Top Toolbar Item Count` Patch，可自訂 Gboard 頂端工具列項目數量。

## [3.4.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.3.0...v3.4.0) (2026-08-25)

### ✨ New Features

* **Gboard:** add the `Rounded Keyboard Panel` patch, which lets you choose which corners of the keyboard panel are rounded and configure the top and bottom corner radii independently.

### ✨ 新功能

* **Gboard:** 新增 `Rounded Keyboard Panel` Patch，可自訂鍵盤面板哪些角落呈現圓角，並可分別設定上方與下方半徑。

## [3.4.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v3.3.0...v3.4.0-dev.1) (2026-08-25)

### ✨ New Features

* **Gboard:** add the `Rounded Keyboard Panel` patch, which lets you choose which corners of the keyboard panel are rounded and configure the top and bottom corner radii independently.

### ✨ 新功能

* **Gboard:** 新增 `Rounded Keyboard Panel` Patch，可自訂鍵盤面板哪些角落呈現圓角，並可分別設定上方與下方半徑。

## [3.3.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.2.0...v3.3.0) (2026-08-25)

### ✨ New Features

* **Gboard:** add a restart button to the top-right corner of the `Patches` page.<br>
  🤡 Previously, applying changes required long-pressing the app icon → opening App info → tapping Force stop → returning to the Home screen → opening Gboard → selecting Gboard as the keyboard.<br>
  😎 Now, one tap quickly restarts Gboard, applies your changes, and automatically returns you to the `Patches` page—greatly improving the experience.

### ✨ 新功能

* **Gboard:** 在 `Patches` 頁面右上角新增重新啟動按鈕。<br>
  🤡 過去要讓修改生效，必須長按 App 圖示 → 進入系統 App 資訊 → 點選強制停止 → 回到桌面開啟 Gboard → 選擇 Gboard 為鍵盤，才能看到修改效果。<br>
  😎 現在只需點一下，就能快速重新啟動 Gboard、讓修改生效，並在重啟後自動回到 `Patches` 頁面，大幅提升使用體驗。

## [3.3.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v3.2.0...v3.3.0-dev.1) (2026-08-24)

### ✨ New Features

* **Gboard:** add a restart button to the top-right corner of the `Patches` page.<br>
  🤡 Previously, applying changes required long-pressing the app icon → opening App info → tapping Force stop → returning to the Home screen → opening Gboard → selecting Gboard as the keyboard.<br>
  😎 Now, one tap quickly restarts Gboard, applies your changes, and automatically returns you to the `Patches` page—greatly improving the experience.

### ✨ 新功能

* **Gboard:** 在 `Patches` 頁面右上角新增重新啟動按鈕。<br>
  🤡 過去要讓修改生效，必須長按 App 圖示 → 進入系統 App 資訊 → 點選強制停止 → 回到桌面開啟 Gboard → 選擇 Gboard 為鍵盤，才能看到修改效果。<br>
  😎 現在只需點一下，就能快速重新啟動 Gboard、讓修改生效，並在重啟後自動回到 `Patches` 頁面，大幅提升使用體驗。

## [3.2.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.1.0...v3.2.0) (2026-08-24)

### ✨ New Features

* **Gboard:** add the `Package Rename` patch, which lets you customize the app name. It defaults to `GboardWu` 😂 so you can distinguish it from the official `Gboard` when switching keyboards, and you can change it to any name you prefer.

### ✨ 新功能

* **Gboard:** 新增 `Package Rename` Patch，可自訂 App 名稱；預設為 `GboardWu` 😂，方便在切換鍵盤時與官方 `Gboard` 名稱區分，也可自行改成任何想要的名稱。

## [3.2.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v3.1.0...v3.2.0-dev.1) (2026-08-23)

### ✨ New Features

* **Gboard:** add the `Package Rename` patch, which lets you customize the app name. It defaults to `GboardWu` 😂 so you can distinguish it from the official `Gboard` when switching keyboards, and you can change it to any name you prefer.

### ✨ 新功能

* **Gboard:** 新增 `Package Rename` Patch，可自訂 App 名稱；預設為 `GboardWu` 😂，方便在切換鍵盤時與官方 `Gboard` 名稱區分，也可自行改成任何想要的名稱。

## [3.1.0](https://github.com/jasonwu1994/Gboard-patches/compare/v3.0.0...v3.1.0) (2026-08-23)

### ✨ New Features

* **Gboard:** add the `Quick Insert` patch, which enables the Quick Insert panel and toolbar access point.
* **Gboard:** add the `Hyperspeed Typing Animation` patch, which shows an animation during sustained fast typing on all keyboards.
* **Gboard:** add the `Close Proactive Suggestions` patch, which adds a dismiss button to the proactive suggestions bar.

### 🐛 Bug Fixes

* **Gboard:** harden QuickJS native library loading for Android 17.

### ✨ 新功能

* **Gboard:** 新增 `Quick Insert` Patch，啟用 Quick Insert 面板與工具列入口。
* **Gboard:** 新增 `Hyperspeed Typing Animation` Patch，在所有鍵盤持續快速輸入時顯示動畫。
* **Gboard:** 新增 `Close Proactive Suggestions` Patch，在主動建議列顯示關閉按鈕。

### 🐛 修復

* **Gboard:** 強化 Android 17 的 QuickJS 原生程式庫載入相容性。

## [3.1.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v3.0.0...v3.1.0-dev.1) (2026-08-23)

### ✨ New Features

* **Gboard:** add the `Quick Insert` patch, which enables the Quick Insert panel and toolbar access point.
* **Gboard:** add the `Hyperspeed Typing Animation` patch, which shows an animation during sustained fast typing on all keyboards.
* **Gboard:** add the `Close Proactive Suggestions` patch, which adds a dismiss button to the proactive suggestions bar.

### 🐛 Bug Fixes

* **Gboard:** harden QuickJS native library loading for Android 17.

### ✨ 新功能

* **Gboard:** 新增 `Quick Insert` Patch，啟用 Quick Insert 面板與工具列入口。
* **Gboard:** 新增 `Hyperspeed Typing Animation` Patch，在所有鍵盤持續快速輸入時顯示動畫。
* **Gboard:** 新增 `Close Proactive Suggestions` Patch，在主動建議列顯示關閉按鈕。

### 🐛 修復

* **Gboard:** 強化 Android 17 的 QuickJS 原生程式庫載入相容性。

## [3.0.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.11.0...v3.0.0) (2026-08-22)

### ✨ New Features

* **Gboard:** update the supported Gboard version to `18.0.3.954559732-release-arm64-v8a`.

### ✨ 新功能

* **Gboard:** 更新支援的 Gboard 版本至 `18.0.3.954559732-release-arm64-v8a`。

## [3.0.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v2.11.0...v3.0.0-dev.1) (2026-08-22)

### ✨ New Features

* **Gboard:** update the supported Gboard version to `18.0.3.954559732-release-arm64-v8a`.

### ✨ 新功能

* **Gboard:** 更新支援的 Gboard 版本至 `18.0.3.954559732-release-arm64-v8a`。

## [2.11.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.10.0...v2.11.0) (2026-08-15)

### ✨ New Features

* **Gboard:** nothing was added.

### ✨ 新功能

* **Gboard:** 什麼都沒有添加。

## [2.11.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v2.10.0...v2.11.0-dev.1) (2026-08-14)

### ✨ New Features

* **Gboard:** nothing was added.

### ✨ 新功能

* **Gboard:** 什麼都沒有添加。

## [2.10.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.9.0...v2.10.0) (2026-08-14)

### ✨ New Features

* **Gboard:** add the `G Logo on Spacebar` patch.

### ✨ 新功能

* **Gboard:** 新增 `G Logo on Spacebar` Patch。

## [2.10.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v2.9.0...v2.10.0-dev.1) (2026-08-14)

### ✨ New Features

* **Gboard:** add the `G Logo on Spacebar` patch.

### ✨ 新功能

* **Gboard:** 新增 `G Logo on Spacebar` Patch。

## [2.9.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.8.0...v2.9.0) (2026-08-13)

### ✨ New Features

* **Gboard:** add the `Change emoji size` patch, which enables Gboard's emoji size setting.
* **Gboard:** add the `Enable cursor trackpad mode` patch, which enables long-press-spacebar trackpad and cursor lock modes.
* **Gboard:** add the `Access Points menu style` patch, which lets you switch between the new and legacy Access Points menu styles.
* **Gboard:** add the `Enable split keyboard` patch, with Access Point controls and an optional Auto split setting.
* **Gboard:** add the `Enable accessibility layout` patch, which exposes Gboard's accessibility layout setting.

### ✨ 新功能

* **Gboard:** 新增 `Change emoji size` Patch，啟用 Gboard 的表情符號大小設定。
* **Gboard:** 新增 `Enable cursor trackpad mode` Patch，啟用長按空白鍵觸控板與游標鎖定模式。
* **Gboard:** 新增 `Access Points menu style` Patch，可切換新版與舊版 Access Points 選單樣式。
* **Gboard:** 新增 `Enable split keyboard` Patch，提供 Access Point 控制與可選的自動分離設定。
* **Gboard:** 新增 `Enable accessibility layout` Patch，顯示 Gboard 的無障礙鍵盤配置設定。

## [2.9.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v2.8.0...v2.9.0-dev.2) (2026-08-13)

### ✨ New Features

* **Gboard:** add the `Change emoji size` patch, which enables Gboard's emoji size setting.
* **Gboard:** add the `Enable cursor trackpad mode` patch, which enables long-press-spacebar trackpad and cursor lock modes.
* **Gboard:** add the `Access Points menu style` patch, which lets you switch between the new and legacy Access Points menu styles.
* **Gboard:** add the `Enable split keyboard` patch, with Access Point controls and an optional Auto split setting.
* **Gboard:** add the `Enable accessibility layout` patch, which exposes Gboard's accessibility layout setting.

### ✨ 新功能

* **Gboard:** 新增 `Change emoji size` Patch，啟用 Gboard 的表情符號大小設定。
* **Gboard:** 新增 `Enable cursor trackpad mode` Patch，啟用長按空白鍵觸控板與游標鎖定模式。
* **Gboard:** 新增 `Access Points menu style` Patch，可切換新版與舊版 Access Points 選單樣式。
* **Gboard:** 新增 `Enable split keyboard` Patch，提供 Access Point 控制與可選的自動分離設定。
* **Gboard:** 新增 `Enable accessibility layout` Patch，顯示 Gboard 的無障礙鍵盤配置設定。

## [2.8.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.7.0...v2.8.0) (2026-08-12)

### ✨ New Features

* **Gboard:** add the `Incognito Mode Toggle` patch, which adds an Incognito toggle to the Access Point toolbar and lets you configure clipboard and voice typing availability while Incognito mode is active.
* **Gboard:** refactor the `Patches` settings page with clearer feature categories and improved navigation and scroll-position handling.

### 🐛 Bug Fixes

* **Gboard:** disable the custom top row by default to reduce confusion after users repeatedly mistook the feature for a bug and reported it on Reddit.

### ✨ 新功能

* **Gboard:** 新增 `Incognito Mode Toggle` Patch，在 Access Point 工具列加入無痕模式切換按鈕，並可設定無痕模式啟用時是否允許使用剪貼簿與語音輸入。
* **Gboard:** 重構 `Patches` 設定頁，重新整理功能分類，並改善頁面導覽與捲動位置保留體驗。

### 🐛 修復

* **Gboard:** 因多位使用者誤將自訂頂部列視為 Bug 並在 Reddit 回報，現將此功能改為預設停用，以減少使用上的困惑。

## [2.8.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v2.7.0...v2.8.0-dev.2) (2026-08-11)

### ✨ New Features

* **Gboard:** add the `Incognito Mode Toggle` patch, which adds an Incognito toggle to the Access Point toolbar and lets you configure clipboard and voice typing availability while Incognito mode is active.
* **Gboard:** refactor the `Patches` settings page with clearer feature categories and improved navigation and scroll-position handling.

### 🐛 Bug Fixes

* **Gboard:** disable the custom top row by default to reduce confusion after users repeatedly mistook the feature for a bug and reported it on Reddit.

### ✨ 新功能

* **Gboard:** 新增 `Incognito Mode Toggle` Patch，在 Access Point 工具列加入無痕模式切換按鈕，並可設定無痕模式啟用時是否允許使用剪貼簿與語音輸入。
* **Gboard:** 重構 `Patches` 設定頁，重新整理功能分類，並改善頁面導覽與捲動位置保留體驗。

### 🐛 修復

* **Gboard:** 因多位使用者誤將自訂頂部列視為 Bug 並在 Reddit 回報，現將此功能改為預設停用，以減少使用上的困惑。

## [2.7.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.6.0...v2.7.0) (2026-08-08)

### ✨ New Features

* **Gboard:** add the `OCR / Scan Text` patch with support for Latin, Chinese, Japanese, Korean, and Devanagari recognition backends.
* **Gboard:** add OCR model downloads through Google Play services for the official recognition models.

### 🐛 Bug Fixes

* **Gboard:** harden Web Clipboard loopback authentication.

### ✨ 新功能

* **Gboard:** 新增 `OCR / Scan Text` Patch，支援拉丁文、中文、日文、韓文與天城文辨識後端。
* **Gboard:** OCR 功能新增模型下載，透過 Google Play services 下載官方辨識模型。

### 🐛 修復

* **Gboard:** 強化 Web Clipboard 的 loopback 驗證機制。

## [2.7.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v2.7.0-dev.2...v2.7.0-dev.3) (2026-08-08)

### 🐛 Bug Fixes

* **Gboard:** harden Web Clipboard loopback authentication.

### 🐛 修復

* **Gboard:** 強化 Web Clipboard 的 loopback 驗證機制。

## [2.7.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v2.7.0-dev.1...v2.7.0-dev.2) (2026-08-08)

### ✨ New Features

* **Gboard:** add OCR model downloads through Google Play services for the official recognition models.

### ✨ 新功能

* **Gboard:** OCR 功能新增模型下載，透過 Google Play services 下載官方辨識模型。

## [2.7.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v2.6.0...v2.7.0-dev.1) (2026-08-07)

### ✨ New Features

* **Gboard:** add the `OCR / Scan Text` patch with support for Latin, Chinese, Japanese, Korean, and Devanagari recognition backends.

### ✨ 新功能

* **Gboard:** 新增 `OCR / Scan Text` Patch，支援拉丁文、中文、日文、韓文與天城文辨識後端。

## [2.6.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.5.0...v2.6.0) (2026-08-06)

### ✨ New Features

* **Gboard:** add a `Show sensitive clipboard contents` option to reveal the original text of clipboard items marked as sensitive.

### ✨ 新功能

* **Gboard:** 新增「顯示敏感剪貼簿內容」選項，可顯示被標記為敏感的剪貼簿項目原文。

## [2.6.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v2.5.0...v2.6.0-dev.1) (2026-08-06)

### ✨ New Features

* **Gboard:** add a `Show sensitive clipboard contents` option to reveal the original text of clipboard items marked as sensitive.

### ✨ 新功能

* **Gboard:** 新增「顯示敏感剪貼簿內容」選項，可顯示被標記為敏感的剪貼簿項目原文。

## [2.5.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.4.0...v2.5.0) (2026-08-03)

### ✨ New Features

* **Gboard:** add the `Clipboard Custom Character Limit` patch, allowing you to customize the maximum character count for each text clipboard item.
* **Gboard:** add an option to render only the first `1,000` characters on each clipboard card.

### ✨ 新功能

* **Gboard:** 新增 `Clipboard Custom Character Limit` Patch，可自訂每個文字剪貼簿項目的最大字元數。
* **Gboard:** 新增選項，可讓每張剪貼簿卡片僅渲染前 `1,000` 個字元。

## [2.5.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v2.4.0...v2.5.0-dev.1) (2026-08-02)

### ✨ New Features

* **Gboard:** add the `Clipboard Custom Character Limit` patch, allowing you to customize the maximum character count for each text clipboard item.
* **Gboard:** add an option to render only the first `1,000` characters on each clipboard card.

### ✨ 新功能

* **Gboard:** 新增 `Clipboard Custom Character Limit` Patch，可自訂每個文字剪貼簿項目的最大字元數。
* **Gboard:** 新增選項，可讓每張剪貼簿卡片僅渲染前 `1,000` 個字元。

## [2.4.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.3.0...v2.4.0) (2026-07-31)

### ✨ New Features

* **Gboard:** add the `Advanced Voice Typing` patch. See `Patches > Keyboard > Advanced Voice Typing` for the requirements to enable it.

### ✨ 新功能

* **Gboard:** 新增 `Advanced Voice Typing` Patch；請前往 `Patches > Keyboard > Advanced Voice Typing` 查看啟用所需條件。

## [2.4.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v2.3.0...v2.4.0-dev.2) (2026-07-31)

### ✨ New Features

* **Gboard:** add the `Advanced Voice Typing` patch. See `Patches > Keyboard > Advanced Voice Typing` for the requirements to enable it.

### ✨ 新功能

* **Gboard:** 新增 `Advanced Voice Typing` Patch；請前往 `Patches > Keyboard > Advanced Voice Typing` 查看啟用所需條件。

## [2.3.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.2.0...v2.3.0) (2026-07-30)

### ✨ New Features

* **Gboard:** add the `Long-Press Editing Shortcuts` patch.

### ✨ 新功能

* **Gboard:** 新增 `Long-Press Editing Shortcuts` Patch。

## [2.3.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v2.2.0...v2.3.0-dev.1) (2026-07-30)

### ✨ New Features

* **Gboard:** add the `Long-Press Editing Shortcuts` patch.

### ✨ 新功能

* **Gboard:** 新增 `Long-Press Editing Shortcuts` Patch。

## [2.2.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.1.0...v2.2.0) (2026-07-29)

### ✨ New Features

* **Gboard:** add the `Use Bluetooth Microphone` patch.

### ✨ 新功能

* **Gboard:** 新增 `Use Bluetooth Microphone` Patch。

## [2.2.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v2.1.0...v2.2.0-dev.1) (2026-07-28)

### ✨ New Features

* **Gboard:** add the `Use Bluetooth Microphone` patch.

### ✨ 新功能

* **Gboard:** 新增 `Use Bluetooth Microphone` Patch。

## [2.1.0](https://github.com/jasonwu1994/Gboard-patches/compare/v2.0.0...v2.1.0) (2026-07-26)

### ✨ New Features

* **Gboard:** add `Developer options`, allowing you to modify flag values at any time.

### ✨ 新功能

* **Gboard:** 新增 `Developer options`，可隨時修改 Flag 值。

## [2.1.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v2.0.0...v2.1.0-dev.1) (2026-07-25)

### ✨ New Features

* **Gboard:** add `Developer options`, allowing you to modify flag values at any time.

### ✨ 新功能

* **Gboard:** 新增 `Developer options`，可隨時修改 Flag 值。

## [2.0.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.14.0...v2.0.0) (2026-07-24)

### ✨ New Features

* **Gboard:** update the supported Gboard version to `17.7.7.932364120-release-arm64-v8a`.
* **Gboard:** remove the `Chinese Online Voice Input`, `Clipboard Entity Extraction`, `Clipboard Item Edit`, and `Enable Undo/Redo` feature patches because these features are built into the new Gboard version.

### ✨ 新功能

* **Gboard:** 更新支援的 Gboard 版本至 `17.7.7.932364120-release-arm64-v8a`。
* **Gboard:** 移除 `Chinese Online Voice Input`、`Clipboard Entity Extraction`、`Clipboard Item Edit` 與 `Enable Undo/Redo` 功能 Patch，因為新版 Gboard 已內建這些功能。

## [2.0.0-dev.4](https://github.com/jasonwu1994/Gboard-patches/compare/v2.0.0-dev.3...v2.0.0-dev.4) (2026-07-24)

### ✨ New Features

* **Gboard:** update the supported Gboard version to `17.7.7.932364120-release-arm64-v8a`.
* **Gboard:** remove the `Chinese Online Voice Input`, `Clipboard Entity Extraction`, `Clipboard Item Edit`, and `Enable Undo/Redo` feature patches because these features are built into the new Gboard version.

### ✨ 新功能

* **Gboard:** 更新支援的 Gboard 版本至 `17.7.7.932364120-release-arm64-v8a`。
* **Gboard:** 移除 `Chinese Online Voice Input`、`Clipboard Entity Extraction`、`Clipboard Item Edit` 與 `Enable Undo/Redo` 功能 Patch，因為新版 Gboard 已內建這些功能。

## [1.14.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.13.0...v1.14.0) (2026-06-30)

### ✨ New Features

* **Gboard:** add `Zhuyin Bottom Row Key Sizes` so you can adjust the seven bottom-row slot sizes on the Zhuyin keyboard, including `?123`, `，`, the globe key, space, `ㄦ`, backspace, and the IME action key.

### ✨ 新功能

* **Gboard:** 新增 `Zhuyin Bottom Row Key Sizes`，可調整注音鍵盤底排 7 個欄位的按鍵大小，包含 `?123`、`，`、地球鍵、空白鍵、`ㄦ`、刪除鍵，以及搜尋 / 送出 / Enter 鍵。

## [1.14.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v1.13.0...v1.14.0-dev.1) (2026-06-30)

### ✨ New Features

* **Gboard:** add `Zhuyin Bottom Row Key Sizes` so you can adjust the seven bottom-row slot sizes on the Zhuyin keyboard, including `?123`, `，`, the globe key, space, `ㄦ`, backspace, and the IME action key.

### ✨ 新功能

* **Gboard:** 新增 `Zhuyin Bottom Row Key Sizes`，可調整注音鍵盤底排 7 個欄位的按鍵大小，包含 `?123`、`，`、地球鍵、空白鍵、`ㄦ`、刪除鍵，以及搜尋 / 送出 / Enter 鍵。

## [1.13.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.12.0...v1.13.0) (2026-06-26)

### ✨ New Features

* **Gboard:** add `Swipeable Custom Top Row` so you can swipe left or right to switch between the stock top row and custom input keys, and run JavaScript scripts.

### ✨ 新功能

* **Gboard:** 新增 `Swipeable Custom Top Row`，可透過左右滑動在原生頂排與自訂輸入按鍵之間切換，並執行 JavaScript 腳本。

## [1.13.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v1.12.0-dev.1...v1.13.0-dev.3) (2026-06-22)

### ✨ New Features

* **Gboard:** add `Swipeable Custom Top Row` so you can swipe left or right to switch between the stock top row and custom input keys, and run JavaScript scripts.

### ✨ 新功能

* **Gboard:** 新增 `Swipeable Custom Top Row`，可透過左右滑動在原生頂排與自訂輸入按鍵之間切換，並執行 JavaScript 腳本。

## [1.12.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.11.0...v1.12.0) (2026-06-22)

### ✨ New Features

* **Gboard:** add `Enable Inline Autofill Suggestions` to restore inline autofill suggestions from password managers and other supported autofill providers.

### ✨ 新功能

* **Gboard:** 新增 `Enable Inline Autofill Suggestions`，恢復密碼管理員與其他支援的自動填入提供者所提供的內嵌自動填入建議。

## [1.12.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v1.11.0...v1.12.0-dev.1) (2026-06-22)

### ✨ New Features

* **Gboard:** add `Enable Inline Autofill Suggestions` to restore inline autofill suggestions from password managers and other supported autofill providers.

### ✨ 新功能

* **Gboard:** 新增 `Enable Inline Autofill Suggestions`，恢復密碼管理員與其他支援的自動填入提供者所提供的內嵌自動填入建議。

## [1.11.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.10.0...v1.11.0) (2026-06-19)

### ✨ New Features

* **Gboard:** replace `English QWERTY Slide Symbols` with `English QWERTY Up-Flick Uppercase`, remove the patch's down-flick symbol input on the English keyboard, keep the up-flick uppercase/lowercase toggle, and add a matching settings entry under `Patches > Keyboard`.

### ✨ 新功能

* **Gboard:** 將原本的 `English QWERTY Slide Symbols` 調整為 `English QWERTY Up-Flick Uppercase`，取消英文鍵盤的下滑符號輸入，保留上滑切換大小寫，並在 `Patches > Keyboard` 新增對應設定入口。

## [1.11.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v1.10.0...v1.11.0-dev.1) (2026-06-19)

### ✨ New Features

* **Gboard:** replace `English QWERTY Slide Symbols` with `English QWERTY Up-Flick Uppercase`, remove the patch's down-flick symbol input on the English keyboard, keep the up-flick uppercase/lowercase toggle, and add a matching settings entry under `Patches > Keyboard`.

### ✨ 新功能

* **Gboard:** 將原本的 `English QWERTY Slide Symbols` 調整為 `English QWERTY Up-Flick Uppercase`，取消英文鍵盤的下滑符號輸入，保留上滑切換大小寫，並在 `Patches > Keyboard` 新增對應設定入口。

## [1.10.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.9.1...v1.10.0) (2026-06-19)

### ✨ New Features

* **Gboard:** add AI Writing Tools

### ✨ 新功能

* **Gboard:** 新增 AI 撰寫工具

## [1.10.0-dev.2](https://github.com/jasonwu1994/Gboard-patches/compare/v1.9.1-dev.1...v1.10.0-dev.2) (2026-06-18)

### ✨ New Features

* **Gboard:** add AI Writing Tools

### ✨ 新功能

* **Gboard:** 新增 AI 撰寫工具

## [1.9.1](https://github.com/jasonwu1994/Gboard-patches/compare/v1.9.0...v1.9.1) (2026-06-16)

### ✨ New Features

* **Gboard:** add English category labels to `Custom Symbols`, so category headers now show Chinese for Chinese locales and English everywhere else.

### ✨ 新功能

* **Gboard:** 為 `Custom Symbols` 新增英文分類標籤，讓分類 header 現在在中文語系顯示中文，其餘語系顯示英文。

## [1.9.1-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v1.9.0...v1.9.1-dev.1) (2026-06-16)

### ✨ New Features

* **Gboard:** add English category labels to `Custom Symbols`, so category headers now show Chinese for Chinese locales and English everywhere else.

### ✨ 新功能

* **Gboard:** 為 `Custom Symbols` 新增英文分類標籤，讓分類 header 現在在中文語系顯示中文，其餘語系顯示英文。

## [1.9.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.8.0...v1.9.0) (2026-06-13)

### ✨ New Features

* **Gboard:** add the `English Globe Key Ignore Delay` setting so you can override the post-typing language-switch delay on the English keyboard, keep the stock default at `500ms`, and adjust it anywhere between `0-1000ms`, including `0ms` to remove the wait entirely.
* **Gboard:** refactor the `Patches` settings page to make feature grouping clearer and improve multilingual copy and page details for a more complete settings experience.

### ✨ 新功能

* **Gboard:** 新增 `English Globe Key Ignore Delay` 設定，讓你可以覆寫英文鍵盤在輸入字母後切換語言前的等待時間；保留 stock 預設值 `500ms`，並可在 `0-1000ms` 間調整，包含設成 `0ms` 來完全取消等待。
* **Gboard:** 重構 `Patches` 設定頁，讓功能分組更清楚，並改善多語系文案與頁面細節，提供更完整的設定體驗。

## [1.9.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v1.8.0...v1.9.0-dev.1) (2026-06-13)

### ✨ New Features

* **Gboard:** add the `English Globe Key Ignore Delay` setting so you can override the post-typing language-switch delay on the English keyboard, keep the stock default at `500ms`, and adjust it anywhere between `0-1000ms`, including `0ms` to remove the wait entirely.
* **Gboard:** refactor the `Patches` settings page to make feature grouping clearer and improve multilingual copy and page details for a more complete settings experience.

### ✨ 新功能

* **Gboard:** 新增 `English Globe Key Ignore Delay` 設定，讓你可以覆寫英文鍵盤在輸入字母後切換語言前的等待時間；保留 stock 預設值 `500ms`，並可在 `0-1000ms` 間調整，包含設成 `0ms` 來完全取消等待。
* **Gboard:** 重構 `Patches` 設定頁，讓功能分組更清楚，並改善多語系文案與頁面細節，提供更完整的設定體驗。

## [1.8.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.7.0...v1.8.0) (2026-06-09)

### ✨ New Features

* **Gboard:** add `Web Clipboard` to sync clipboard content between desktop browsers on the same local network and a patched Gboard instance, with support for browser-to-phone text sending, phone-to-browser clipboard sync, 4-digit pairing-code verification, a Quick Settings toggle, and a bundled Web UI.

### ✨ 新功能

* **Gboard:** 新增 `Web Clipboard` 功能，讓同一個區域網路中的桌面瀏覽器與已套用 patch 的 Gboard 之間同步剪貼簿內容，支援瀏覽器傳送文字到手機、手機剪貼簿同步到瀏覽器、4 碼配對碼驗證、快速設定開關，以及隨 patch 提供的內建 Web UI。

## [1.8.0-dev.1](https://github.com/jasonwu1994/Gboard-patches/compare/v1.7.0...v1.8.0-dev.1) (2026-06-09)

### ✨ New Features

* **Gboard:** add `Web Clipboard` to sync clipboard content between desktop browsers on the same local network and a patched Gboard instance, with support for browser-to-phone text sending, phone-to-browser clipboard sync, 4-digit pairing-code verification, a Quick Settings toggle, and a bundled Web UI.

### ✨ 新功能

* **Gboard:** 新增 `Web Clipboard` 功能，讓同一個區域網路中的桌面瀏覽器與已套用 patch 的 Gboard 之間同步剪貼簿內容，支援瀏覽器傳送文字到手機、手機剪貼簿同步到瀏覽器、4 碼配對碼驗證、快速設定開關，以及隨 patch 提供的內建 Web UI。

## [1.7.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.6.2...v1.7.0) (2026-05-21)

### ✨ New Features

* **Gboard:** add the `Emojis, Stickers & GIFs Tab Order` patch to reorder the emoji, sticker, and GIF tabs.

### 🚀 Updated App Support

* **Gboard:** support the official Gboard `17.0.10.880768217-release-arm64-v8a`.

### ✨ 新功能

* **Gboard:** 新增 `Emojis, Stickers & GIFs Tab Order` patch，可調整 emoji、sticker 與 GIF 分頁的排序。

### 🚀 支援版本更新

* **Gboard:** 支援官方 Gboard `17.0.10.880768217-release-arm64-v8a`。

## [1.6.2](https://github.com/jasonwu1994/Gboard-patches/compare/v1.6.1...v1.6.2) (2026-05-20)

### 🐛 Bug Fixes

* **Gboard:** harden the `Settings Homepage Override` flow with retry, timeout, recovery, and UI fail-safe protections so crashes do not lock you out of settings.

### 🚀 Updated App Support

* **Gboard:** support the official Gboard `17.0.10.880768217-release-arm64-v8a`.

### 🐛 修復

* **Gboard:** 強化 `Settings Homepage Override` 流程，加入重試、timeout、復原與 UI 保底保護，避免異常閃退導致你無法再進入設定頁。

### 🚀 支援版本更新

* **Gboard:** 支援官方 Gboard `17.0.10.880768217-release-arm64-v8a`。

## [1.6.1](https://github.com/jasonwu1994/Gboard-patches/compare/v1.6.0...v1.6.1) (2026-05-20)

### 🐛 Bug Fixes

* **Gboard:** improve clipboard live refresh by restoring items that were temporarily hidden when the stock live-update path kept only the latest `5` timestamp groups, and reapply the full overridden list after stock live trim runs.
* **Gboard:** fix `Show order index` causing clipboard item content to mismatch or appear to reorder while scrolling because `RecyclerView` view holders were being reused during live updates.
* **Gboard:** fix `Show order index` labels not refreshing consistently for already visible clipboard items after new clipboard entries were added.

### 🚀 Updated App Support

* **Gboard:** support the official Gboard `17.0.10.880768217-release-arm64-v8a`.

### 🐛 修復

* **Gboard:** 改善剪貼簿即時刷新，在官方 live update 只保留最近 `5` 個 timestamp group 時補回暫時被隱藏的項目，並在官方 live trim 執行後重新套回完整覆寫清單。
* **Gboard:** 修正 `Show order index` 在即時更新期間因 `RecyclerView` 的 `ViewHolder` 重用，導致剪貼簿內容錯位、看起來像重新排序，或滑動時顯示異常的問題。
* **Gboard:** 修正 `Show order index` 在新增剪貼內容後，已顯示中的剪貼簿項目編號不會穩定同步更新的問題。

### 🚀 支援版本更新

* **Gboard:** 支援官方 Gboard `17.0.10.880768217-release-arm64-v8a`。

## [1.6.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.5.0...v1.6.0) (2026-05-20)

### ✨ New Features

* **Gboard:** add a `Clipboard columns` setting so the clipboard grid can switch between `1 / 2 (default) / 3` columns.
* **Gboard:** add `Show order index` to display labels such as `[1]`, `[2]`, and more above each clipboard item.
* **Gboard:** add `Order index direction` so the clipboard numbering can switch between ascending and descending order.

### 🚀 Updated App Support

* **Gboard:** support the official Gboard `17.0.10.880768217-release-arm64-v8a`.

### ✨ 新功能

* **Gboard:** 新增 `Clipboard columns` 設定，讓剪貼簿格線可在 `1 / 2（預設）/ 3` 欄之間切換。
* **Gboard:** 新增 `Show order index`，可在每個剪貼簿項目上方顯示 `[1]`、`[2]` 等順序編號。
* **Gboard:** 新增 `Order index direction`，可切換剪貼簿編號要使用正序還是倒序。

### 🚀 支援版本更新

* **Gboard:** 支援官方 Gboard `17.0.10.880768217-release-arm64-v8a`。

## [1.5.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.4.0...v1.5.0) (2026-05-19)

### ✨ New Features

* **Gboard:** add a `Patches` settings entry at the bottom of the Gboard settings page, and add preview images that can be opened by long-pressing supported settings items.
* **Gboard:** add the `Clipboard Retention` patch so you can adjust clipboard retention time, item-count limits, and preview-line counts, with support for showing creation time and expiry countdowns.
* **Gboard:** add the `Settings Homepage Override` patch so you can switch between the new and legacy Gboard settings styles.
* **Gboard:** add `Clipboard Entity Extraction` to enable `Clipboard > Show information extracted from recently copied text, such as addresses, phone numbers, and other items`.
* **Gboard:** add `Clipboard Item Edit` so long-pressing a clipboard item shows the `Edit` action.
* **Gboard:** add `Grammar Checker` and `Inline Suggestions` to enable `Text correction > Grammar check` and `Text correction > Smart Compose`.
* **Gboard:** add `Key Shape Selection` to enable rounded keys in `Theme details > Key shape`.

### 🚀 Updated App Support

* **Gboard:** support the official Gboard `17.0.10.880768217-release-arm64-v8a`.

### ✨ 新功能

* **Gboard:** 新增位於 Gboard 設定頁底部的 `Patches` 設定入口，並加入設定預覽圖機制，支援長按特定設定項目直接查看實際預覽畫面。
* **Gboard:** 新增 `Clipboard Retention` patch，可調整剪貼簿保留時間、項目數量上限與預覽行數，並支援顯示建立時間與到期倒數。
* **Gboard:** 新增 `Settings Homepage Override` patch，可在新版與舊版 Gboard 設定頁樣式之間切換。
* **Gboard:** 新增 `Clipboard Entity Extraction`，可啟用 `剪貼簿 > 顯示從最近複製文字中攝取的資訊，例如地址、電話號碼和其他項目`。
* **Gboard:** 新增 `Clipboard Item Edit`，讓長按剪貼簿項目時會顯示 `Edit` 功能。
* **Gboard:** 新增 `Grammar Checker` 與 `Inline Suggestions`，可啟用 `修正和建議 > 文法檢查` 與 `修正和建議 > 智慧撰寫`。
* **Gboard:** 新增 `Key Shape Selection`，可在 `主題詳情 > 按鍵形狀` 啟用圓角按鍵。

### 🚀 支援版本更新

* **Gboard:** 支援官方 Gboard `17.0.10.880768217-release-arm64-v8a`。

## [1.5.0-dev.3](https://github.com/jasonwu1994/Gboard-patches/compare/v1.4.0...v1.5.0-dev.3) (2026-05-19)

### ✨ New Features

* **Gboard:** add a `Patches` settings entry at the bottom of the Gboard settings page, and add preview images that can be opened by long-pressing supported settings items.
* **Gboard:** add the `Clipboard Retention` patch so you can adjust clipboard retention time, item-count limits, and preview-line counts, with support for showing creation time and expiry countdowns.
* **Gboard:** add the `Settings Homepage Override` patch so you can switch between the new and legacy Gboard settings styles.
* **Gboard:** add `Clipboard Entity Extraction` to enable `Clipboard > Show information extracted from recently copied text, such as addresses, phone numbers, and other items`.
* **Gboard:** add `Clipboard Item Edit` so long-pressing a clipboard item shows the `Edit` action.
* **Gboard:** add `Grammar Checker` and `Inline Suggestions` to enable `Text correction > Grammar check` and `Text correction > Smart Compose`.
* **Gboard:** add `Key Shape Selection` to enable rounded keys in `Theme details > Key shape`.

### ✨ 新功能

* **Gboard:** 新增位於 Gboard 設定頁底部的 `Patches` 設定入口，並加入設定預覽圖機制，支援長按特定設定項目直接查看實際預覽畫面。
* **Gboard:** 新增 `Clipboard Retention` patch，可調整剪貼簿保留時間、項目數量上限與預覽行數，並支援顯示建立時間與到期倒數。
* **Gboard:** 新增 `Settings Homepage Override` patch，可在新版與舊版 Gboard 設定頁樣式之間切換。
* **Gboard:** 新增 `Clipboard Entity Extraction`，可啟用 `剪貼簿 > 顯示從最近複製文字中攝取的資訊，例如地址、電話號碼和其他項目`。
* **Gboard:** 新增 `Clipboard Item Edit`，讓長按剪貼簿項目時會顯示 `Edit` 功能。
* **Gboard:** 新增 `Grammar Checker` 與 `Inline Suggestions`，可啟用 `修正和建議 > 文法檢查` 與 `修正和建議 > 智慧撰寫`。
* **Gboard:** 新增 `Key Shape Selection`，可在 `主題詳情 > 按鍵形狀` 啟用圓角按鍵。

## [1.4.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.3.1...v1.4.0) (2026-04-13)

### ✨ New Features

* **Gboard:** add `Signature Bypass`.
* **Gboard:** add `Enable Undo/Redo`.

### 🚀 Updated App Support

* **Gboard:** support the official Gboard `17.0.10.880768217-release-arm64-v8a`.

### ✨ 新功能

* **Gboard:** 新增 `Signature Bypass`。
* **Gboard:** 新增 `Enable Undo/Redo` 功能。

### 🚀 支援版本更新

* **Gboard:** 支援官方 Gboard `17.0.10.880768217-release-arm64-v8a`。

## [1.3.1](https://github.com/jasonwu1994/Gboard-patches/compare/v1.3.0...v1.3.1) (2026-04-10)

### 🐛 Bug Fixes

* **Gboard:** fix the `Custom Symbols` tab font colors so they now follow the Gboard theme's black-and-white styling.
* **Gboard:** fix inconsistent previews for some special symbols and keep the original symbol content consistently.
* **Gboard:** improve the internal vertical scrolling experience inside `Custom Symbols` for smoother navigation.

### 🚀 Updated App Support

* **Gboard:** support the official Gboard `17.0.10.880768217-release-arm64-v8a`.

### 🐛 修復

* **Gboard:** 修正 `Custom Symbols` 特殊符號分頁的字體顏色，現在會同步 Gboard 主題的黑白顯示。
* **Gboard:** 修正部分特殊符號預覽顯示不一致的問題，並統一保留原始符號內容。
* **Gboard:** 改善 `Custom Symbols` 內部上下滑動體驗，讓捲動更順暢。

### 🚀 支援版本更新

* **Gboard:** 支援官方 Gboard `17.0.10.880768217-release-arm64-v8a`。

## [1.3.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.2.0...v1.3.0) (2026-04-10)

### ✨ New Features

* **Gboard:** add `Custom Symbols` with a dedicated special-symbol tab that contains `4000` symbols.
* **Gboard:** let you open the special-symbol tab quickly by long-pressing the comma key.

### 🚀 Updated App Support

* **Gboard:** support the official Gboard `17.0.10.880768217-release-arm64-v8a`.

### ✨ 新功能

* **Gboard:** 新增 `Custom Symbols`，提供獨立的特殊符號分頁，內含 `4000` 個特殊符號。
* **Gboard:** 支援長按逗號鍵，快速進入特殊符號分頁。

### 🚀 支援版本更新

* **Gboard:** 支援官方 Gboard `17.0.10.880768217-release-arm64-v8a`。

## [1.2.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.1.0...v1.2.0) (2026-04-08)

### ✨ New Features

* **Gboard:** add `Chinese Online Voice Input` to force-enable Chinese voice input.
* **Gboard:** update `Package Rename` to use the new coexistence package name `dev.jason.com.google.android.inputmethod.latin`; if you were using the old `com.google.android.inputmethod.latin.jason.dev` package, this release installs under the new package name instead of overwriting the old install.

### 🚀 Updated App Support

* **Gboard:** support the official Gboard `17.0.10.880768217-release-arm64-v8a`.

### ✨ 新功能

* **Gboard:** 新增 `Chinese Online Voice Input`，可強制啟用中文語音輸入。
* **Gboard:** 更新 `Package Rename`，改用新的共存套件名稱 `dev.jason.com.google.android.inputmethod.latin`；若你先前使用的是舊套件名稱 `com.google.android.inputmethod.latin.jason.dev`，這次會以新套件名稱安裝，不會直接覆蓋舊安裝。

### 🚀 支援版本更新

* **Gboard:** 支援官方 Gboard `17.0.10.880768217-release-arm64-v8a`。

## [1.1.0](https://github.com/jasonwu1994/Gboard-patches/compare/v1.0.0...v1.1.0) (2026-04-07)

### ✨ New Features

* **Gboard:** let the `Author` and `Patch Version` items on the About page open their linked destinations directly.

### 🚀 Updated App Support

* **Gboard:** support the official Gboard `17.0.10.880768217-release-arm64-v8a`.

### ✨ 新功能

* **Gboard:** 讓 About 頁的 `Author` 與 `Patch Version` 項目可以直接點擊並開啟對應連結。

### 🚀 支援版本更新

* **Gboard:** 支援官方 Gboard `17.0.10.880768217-release-arm64-v8a`。
