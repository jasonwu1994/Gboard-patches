# Typing History — Design (Banglish)

> Personal use only. Nijer phone, nijer lekha, nijer mone rakhar jonno.
> Kono server e jabe na, kono network e pathano hobe na. Default OFFLINE / LOCAL ONLY.

## 1. Ki banano hocche — ek line e

Gboard er vitor ekta switch thakbe. Switch ON korle, tumi jekono app / browser / website er
jekono input box e ja likhba, seta ekbar save hobe — app ba site er icon soho, field er naam
(Username / Password / Email / Search …) soho, alada ekta sundor list e.
List ta khulbe 4-digit PIN diye, alada ekta Activity te, Material Design e.

## 2. Architecture — text diagram

```
Gboard (patched APK, Morphe)
  │
  ├─ IME side (thin delegate, shudhu call kore)
  │    onStartInput(EditorInfo) ──► TypingHistoryCapture.onInputStarted(...)
  │    commitText / text change ──► TypingHistoryCapture.onTextCommitted(...)
  │    onFinishInput / Enter / keyboard hide ──► TypingHistoryCapture.onInputFinished() → SAVE ONCE
  │    Incognito hole: SAVE KORBE NA. (kokhono na)
  │    Incognito hole: SAVE KORBE NA — kintu eta best-effort (niche note dekho).
  │
  ├─ TypingHistoryBrowserResolver (last-known domain cache, 5-min TTL)
  │    AccessibilityService theke domain ashle ekhane rakhe.
  │    Cache miss hole: sourceType = UNKNOWN, domain = null.
  │
  ├─ TypingHistoryAccessibilityService (alada permission, alada switch)
  │    Shudhu browser package gulate kaj kore.
  │    Shudhu address-bar node ta pore (url_bar), page er content kokhono pore na.
  │    Domain ber kore resolver ke dey. Full URL kokhono save kore na.
  │
  ├─ TypingHistoryStore (Room / SQLite, AES-GCM encrypted)
  │    PIN er key Android Keystore theke ase. Password plaintext e kokhono thakbe na.
  │
  └─ Settings side (extension, Java, programmatic UI — repo r style)
       GboardPatchesSettingsActivity
         └─ GboardTypingHistorySettingsFeature (SettingsFeature object)
              ├─ Toggle gulo (master, password, website, per-app, auto-delete)
              └─ "Amar Lekha khulo" button ──► GboardTypingHistoryActivity (PIN + list)
```

**Keno dui vag?** Gboard patch (Kotlin, Morphe) shudhu manifest + thin delegate dey.
Asol kaj — PIN, list, database, Accessibility — sob extension Java code e thake,
repo te Web Clipboard / LAN FTP jevabe kore, sevabei.

## 3. Capture flow — kokhon save hobe

Per keystroke save hobe **na**. Eta lag komabe, ar duplicate entry hobe na.

1. `onStartInput(EditorInfo)` — notun field khulle:
   - `editorInfo.packageName` theke app ber koro.
   - `editorInfo.inputType` theke field type ber koro (password / email / text / number / URI).
   - `editorInfo.hintText` theke field naam ber koro (Username, Password, Search …).
     Hint na thakle type theke naam banao, jemon `TYPE_TEXT_VARIATION_PASSWORD` → "Password".
   - Incognito / `TYPE_TEXT_VARIATION_PASSWORD` + password-save OFF hole: ei field skip.
   - > NOTE (integration, 2026-12-06): Android IME ke kono reliable incognito
     > flag dey na. `TypingHistoryCapture` ekhon `IME_FLAG_NO_PERSONALIZED_LEARNING`
     > ke incognito hisabe dhore (Chrome / browser ra private field e ei flag dey).
     > Gboard er nijer manual-incognito state Gboard er internal — seta ekhono
     > verify kora hoy ni, tai "kokhono na" guarantee ta ekhon best-effort.
     > Phone e Chrome incognito + Gboard incognito diye verify korte hobe.
   - Age theke field e kichu lekha thakle (`getTextBeforeCursor`) seta baseline hisabe rakho,
     jate autofill kora lekha abar save na hoy. TODO: Gboard er khetre baseline
     kivabe pabo, seta target Gboard version e verify korte hobe.
2. Type korar somoy: `commitText()` / text-change e current full text ta memory te rakho,
   disk e lekho na.
3. Save trigger — jekono ekta holei **ekbar** save:
   - Field theke ber hole (`onFinishInput`)
   - Enter / IME_ACTION_DONE / NEXT chaple
   - Keyboard hide hole (`onWindowHidden` — ManualIncognitoLifecyclePatch er moto thin delegate)
4. Save korar age check:
   - Master switch ON? Na hole bad.
   - Text khali / sudhu space? Bad.
   - Ager save er moto ekdom same text + same field + 10 second er vitor? Bad (duplicate).
   - Incognito? Bad.
   - Per-app OFF? Bad.
5. Save: `TypingHistoryStore.insert(entry)` — ekta row, encrypted.

**Ja capture hobe na:** voice typing er text (jodi IME commit na kore), paste kora text
(jodi commit path diye na jay — TODO: verify), onno keyboard diye lekha, autofill diye
bhora text (keyboard diye type kora hoy ni bole).

## 4. Data model — TypingHistoryEntry

| Field | Type | Note |
|---|---|---|
| id | long | auto-increment, primary key |
| timestamp | long | millis, kokhon save holo |
| packageName | String | jemon `com.facebook.katana`, browser hole `com.android.chrome` |
| appLabel | String | PackageManager theke, jemon "Facebook" |
| appIcon | blob / cache key | PackageManager theke icon; DB te Drawable rakha jabe na, cache key rakho |
| sourceType | enum | `APP` / `WEB` / `WEBVIEW` / `UNKNOWN` |
| domain | String? | sudhu host, jemon `facebook.com`. **Full URL kokhono na, query (`?user=…`) kokhono na** |
| fieldHint | String? | hintText, jemon "Username" |
| fieldType | String | `USERNAME` / `PASSWORD` / `EMAIL` / `SEARCH` / `TEXT` / `NUMBER` / `URL` / `OTHER` |
| inputType | int | raw `EditorInfo.inputType`, debug er jonno |
| text | String (encrypted) | ja likhso; password hole AES-GCM e encrypted |
| isPassword | boolean | password field hole true — list e default masked (`•••`) |
| isIncognito | boolean | sobsomoy false hobe; true hole row toiri hobe na |

## 5. PIN flow — 4 digit

- Prothom bar list khulle: "4-digit PIN set koro" → abar type kore confirm.
- PIN hash `EncryptedSharedPreferences` e thakbe. PIN nije kokhono plaintext e thakbe na.
- Encryption key: Android Keystore theke AES-GCM key. Keystore na thakle fallback
  TODO: verify target device e Keystore available kina.
- Vul PIN 5 bar dile 30 second lock. Lock sesh hole abar try kora jabe.
- App background e gele ba 30 second inactive thakle auto-lock — abar PIN lagbe.
- PIN bodlano: purono PIN diye verify kore notun PIN.
- PIN bhule gele: kono "forgot PIN" nai — karon data encrypted. Eta iccha korei.
  Backup thakle (encrypted backup file + PIN) restore kora jabe.

## 6. Material list design — GboardTypingHistoryActivity

Programmatic UI (repo r `GboardPatchesSettingsActivity` 5823 line, programmatic style er moto;
XML layout na — repo pattern ei tai). RecyclerView na thakle `ScrollView + LinearLayout`
diye simple list banano hoyeche skeleton e; pore RecyclerView e bodlano jabe.

- **Top:** Search bar (app / site / field / text diye khuje pabe), filter chips:
  `All | Apps | Websites | Passwords`
- **Group:** Date onujayi — "Ajke", "Gotokal", "6 Dec 2026" …
- **Card (prottek entry):**
  ```
  [icon]  Facebook / facebook.com        [copy]
          Username • 17:03
          ramim_92
  ```
  Website hole icon er bodle domain er prothom letter er gol avatar (ager
  palette er accent colour, `domainAvatar()` — kono notun theme na), niche
  domain ta dekhabe (jemon `facebook.com`), ar tar niche browser er naam
  (jemon "Chrome"). Site na janle avatar e `?` thakbe ar lekha thakbe
  "Site unknown".
  Password hole text `•••` dekhabe, chokh icon e tap korle PIN abar chaibe, tarpor dekhabe.
- **Tap korle expand:** pura text, field type, time, app/site, Delete button.
- **Copy:** tap korle clipboard e jabe. **Paste-to-current-field:** jodi keyboard khola
  thake, tahole sorasori current field e bosano jabe (TODO: Gboard er commit path verify).
- **Delete:** ekta entry delete, ba "Sob muchhe felo" (PIN diye confirm).
- **Empty state:** "Ekhono kichu save hoy ni — switch ta ON ache to?"

## 7. Settings toggles — GboardTypingHistorySettingsFeature

| Toggle | Default | Ki kore |
|---|---|---|
| Typing History (master switch) | OFF | ON na hole kichu save hobe na |
| Password save koro | OFF | Alada switch. OFF thakle password field kokhono save hobe na |
| Website tracking | OFF | ON + Accessibility permission lagbe; site er naam save hobe |
| Per-app ON/OFF | sob ON | Je app e chai na, seta bondho kora jabe |
| Auto-delete | 90 din | 30 / 90 / kokhono na — purono entry auto muche jabe |
| Incognito te kokhono save koro na | ON (lock) | Bodlano jabe na |

## 8. Safety / Limits — sottita

- Eta ekta **keylogger er moto** feature. Nijer phone e, nijer jonno, thik ache.
  Onno karo phone e, ba onno keu na jane — kokhono na.
- Phone harale / keu APK khulle sob lekha peye jete pare — tai PIN + encryption
  must, kintu 100% guarantee keu dite parbe na.
- Password plaintext e kokhono save koro na, kokhono screenshot / backup e
  khola obosthay rekho na.
- Eta skeleton/design — compile kora / test kora APK **na**. Morphe + Gboard APK
  + nijer phone e test na korle kaj korbe kina bola jabe na.
- Encryption ekhon implement kora: Android Keystore + AES-GCM, Keystore na
  thakle clearly-mark kora fallback key (private SharedPreferences) — plaintext
  kokhono na. Details `TypingHistoryStore.java` te.
- Browser update hole address-bar id bodle jete pare; tokhon bounded shell
  walk generic id set diye try korbe, tao na mille `UNKNOWN_SITE` hobe.
  View id gulo kono public API na.
- In-app WebView (Facebook/WhatsApp er vitor link) e domain pawa jabe na.
- Private / incognito tab er domain na save korar check ta heuristic —
  Android private-mode flag dey na, tai 100% guarantee na.
- Autofill / voice / paste sobsomoy capture hobe na.

## 9. Browser + app coverage table

### 9a. Sob native app — IME diyei hobe, kono extra permission lagbe na

| Ki pawa jabe | Kotha theke |
|---|---|
| App er package + naam + icon | `EditorInfo.packageName` + PackageManager |
| Field er type | `EditorInfo.inputType` (`TYPE_TEXT_VARIATION_PASSWORD`, `WEB_PASSWORD`, `EMAIL`, `URI` …) |
| Field er naam / hint | `EditorInfo.hintText` (na thakle type theke guess) |
| Ki likhso | `commitText` / `getTextBeforeCursor` diff |

Ei jonno Facebook, WhatsApp, Messenger, Gmail, bKash, Nagad, bank app, Notes — sob
native app e kaj korbe.

### 9b. Browser — website er naam er jonno Accessibility lagbe (40 ta package, ekhon)

Service ta shudhu address bar pore, kokhono page er content pore na. Bar khujar
niom ta public source theke neoa: age view id diye khojo, na pele shell er
vitor bounded BFS walk (max 80 node, max depth 12), WebView / WebContents /
compositor node e kokhono dhukbe na, ar bar onno window e thakle sob window
check korbe (ReClaim article). Address-bar id er set tao oi article theke:
`url_bar, url_bar_title, url_bar_edit_text, location_bar_edit_text,
mozac_browser_toolbar_url_view, omnibarTextInput, url_field,
address_bar_edit_text, origin_bar`.

**VERIFIED mane ki:** oi browser er jonno oi exact id ta public source e naam
kore lekha ache. **TO-VERIFY mane:** package ta public source e ache (Mozilla
`Browsers.kt` KnownBrowser list ba Play listing), kintu id ta Chromium-pattern
ba generic set theke try kora hobe — phone e na dekhle "kaj kore" bola jabe na.
Kono guess ke VERIFIED bola hoy ni.

| Browser | Package name | Address-bar view id (try order) | Status |
|---|---|---|---|
| Chrome | `com.android.chrome` | `url_bar` | VERIFIED — Chromium source (`url_bar.xml`, `android:id="@+id/url_bar"`) |
| Chrome Beta | `com.chrome.beta` | `url_bar` | TO-VERIFY (package: Mozilla `Browsers.kt`) |
| Chrome Dev | `com.chrome.dev` | `url_bar` | TO-VERIFY |
| Chrome Canary | `com.chrome.canary` | `url_bar` | TO-VERIFY |
| Chrome (local build) | `com.google.android.apps.chrome` | `url_bar` | TO-VERIFY |
| Chromium | `org.chromium.chrome` | `url_bar` | TO-VERIFY |
| Edge | `com.microsoft.emmx` | `url_bar` | TO-VERIFY (Chromium) |
| Edge Canary | `com.microsoft.emmx.canary` | `url_bar` | TO-VERIFY |
| Brave | `com.brave.browser` | `url_bar` | VERIFIED — Digipaws table ("Chromium-based, identical to Chrome") |
| Brave Beta | `com.brave.browser_beta` | `url_bar` | TO-VERIFY |
| Opera | `com.opera.browser` | `url_field`, `url_bar` | VERIFIED (`url_field`) — Digipaws table |
| Opera Beta | `com.opera.browser.beta` | `url_field`, `url_bar` | TO-VERIFY |
| Opera Mini | `com.opera.mini.native` | `url_field`, `url_bar`, `address_bar_edit_text` | TO-VERIFY |
| Opera Mini Beta | `com.opera.mini.native.beta` | `url_field`, `url_bar`, `address_bar_edit_text` | TO-VERIFY |
| Opera GX | `com.opera.gx` | `url_field`, `url_bar` | TO-VERIFY |
| Vivaldi | `com.vivaldi.browser` | `url_bar` | TO-VERIFY |
| Samsung Internet | `com.sec.android.app.sbrowser` | `location_bar_edit_text`, `url_bar` | VERIFIED (`location_bar_edit_text`) — public Accessibility example |
| Samsung Internet Beta | `com.sec.android.app.sbrowser.beta` | `location_bar_edit_text`, `url_bar` | TO-VERIFY |
| Kiwi Browser | `com.kiwibrowser.browser` | `url_bar` | TO-VERIFY — discontinued Jan 2025, tobuo table e rakha |
| Yandex Browser | `com.yandex.browser` | `url_bar` | TO-VERIFY |
| Naver Whale | `com.naver.whale` | `url_bar` | TO-VERIFY |
| Ecosia | `com.ecosia.android` | `url_bar` | TO-VERIFY (Chromium-based) |
| UC Browser | `com.UCMobile.intl` | `url_bar`, `address_bar_edit_text` | TO-VERIFY |
| UC Mini | `com.uc.browser.en` | `url_bar`, `address_bar_edit_text` | TO-VERIFY |
| Firefox | `org.mozilla.firefox` | `mozac_browser_toolbar_url_view`, `mozac_browser_toolbar_edit_url_view` | VERIFIED — Bugzilla 1813450 / 1948000, MacroDroid example |
| Firefox Beta | `org.mozilla.firefox_beta` | `mozac_browser_toolbar_url_view`, `…_edit_url_view` | TO-VERIFY (same Fenix toolbar) |
| Firefox Nightly | `org.mozilla.fenix` | `mozac_browser_toolbar_url_view`, `…_edit_url_view` | TO-VERIFY |
| Firefox (F-Droid) | `org.mozilla.fennec_fdroid` | `mozac_browser_toolbar_url_view` | TO-VERIFY |
| Firefox Aurora | `org.mozilla.fennec_aurora` | `mozac_browser_toolbar_url_view` | TO-VERIFY |
| Firefox (Fennec) | `org.mozilla.fennec` | `mozac_browser_toolbar_url_view` | TO-VERIFY |
| Firefox Lite | `org.mozilla.rocket` | `mozac_browser_toolbar_url_view` | TO-VERIFY |
| Firefox Focus | `org.mozilla.focus` | `mozac_browser_toolbar_url_view` | TO-VERIFY |
| Firefox Focus Beta | `org.mozilla.focus.beta` | `mozac_browser_toolbar_url_view` | TO-VERIFY |
| Firefox Focus Nightly | `org.mozilla.focus.nightly` | `mozac_browser_toolbar_url_view` | TO-VERIFY |
| Firefox Focus (debug) | `org.mozilla.focus.debug` | `mozac_browser_toolbar_url_view` | TO-VERIFY |
| Tor Browser | `org.torproject.torbrowser_alpha` | `mozac_browser_toolbar_url_view` | TO-VERIFY (Firefox-based) |
| Iceraven | `io.github.forkmaintainers.iceraven` | `mozac_browser_toolbar_url_view` | TO-VERIFY |
| DuckDuckGo | `com.duckduckgo.mobile.android` | `omnibarTextInput`, `url_bar` | VERIFIED (`omnibarTextInput`) — ReClaim id set + DDG "Omnibar" docs |
| Via Browser | `mark.via.gp` | `address_bar_edit_text`, `url_field`, `url_bar` | TO-VERIFY (generic set) |
| Soul Browser | `com.mycompany.app.soulbrowser` | `address_bar_edit_text`, `url_field`, `url_bar` | TO-VERIFY (generic set) |
| FOSS Browser | `de.baumann.browser` | `address_bar_edit_text`, `url_field`, `url_bar` | TO-VERIFY (generic set) |
| Internet Browser (stock) | `com.android.browser` | `url_bar`, `address_bar_edit_text` | TO-VERIFY |
| Dolphin Browser | `mobi.mgeek.TunnyBrowser` | `url_bar`, `address_bar_edit_text` | TO-VERIFY |
| Adblock Browser | `org.adblockplus.browser` | `url_bar` | TO-VERIFY |

**Hisab:** 40 ta package. VERIFIED id: 6 ta browser (Chrome, Brave, Opera,
Samsung, Firefox, DuckDuckGo). TO-VERIFY id: 34 ta. Package naam 40 tar moddhe
sobgulo public source e ache (Mozilla `Browsers.kt`, Play listing, ba XenArmor
table).

**Chrome Custom Tabs:** alada package na — host browser er package ei chole
(Chrome / Samsung / Edge …), tai oi browser er id diyei kaj hobe. Entry ta
`CUSTOM_TAB` hisabe save hobe (TODO: Custom Tab activity naam verify).

### 9c. In-app WebView / Custom Tab / fallback matrix

| Situation | Ki hobe |
|---|---|
| Browser, bar theke host pawa gelo | `WEB`, domain + browser naam card e |
| Browser, bar er text search query / page title (host na) | Host save hobe na — query ke domain banano hobe na; entry `UNKNOWN`, text thik motoi save hobe |
| Browser, bar focused bare host (shudhu type kora, ekhono khola hoy ni) | 300 ms settle na howa porjonto save hobe na; suggestion pick na korle site hobe na |
| Browser, private / incognito / secret tab | Domain + text — konotai save hobe na (toolbar shell e "incognito / private / secret" thakle reading bad; IME side o incognito text save kore na — heuristic, 100% guarantee na, karon Android private-mode flag dey na) |
| Browser, id mille na | Bounded shell walk (max 80 node, depth 12, page e dhukbe na); tao na mille browser er naam + `UNKNOWN_SITE`, text save hobe |
| Browser-i table e nai | Bounded shell walk generic id set diye ekbar try korbe; na mille `UNKNOWN_SITE` |
| In-app WebView (Facebook / WhatsApp / Gmail er vitor link) | Address bar thake na, domain pawa jabe na. `WEBVIEW`, host app er naam + icon diye save hobe |
| Chrome Custom Tab (onno app theke khola) | Host browser er package, tai `WEB` ba `CUSTOM_TAB`, domain thakle dekhabe |

### 9e. Ekhon ki holo, pore ki baki

**Ekhon kora holo (ei update):** 40 ta browser package table e, 6 ta VERIFIED id,
generic id set + bounded shell walk + sob window check, host normalisation
(Chrome er `reddit.com › r › nosurf` breadcrumb thekeo `reddit.com`), search-vs-URL
alag kora, focused bare host er 300 ms settle, private-tab heuristic, Custom Tab
/ WebView fallback, card e domain letter-avatar + browser naam + "Site unknown"
state — sob ager design er vitor ei, UI er kono redesign na.

**Pore update er jonno baki:** prottek TO-VERIFY browser phone e ekbar kore
check kora (id thik ache kina), Autofill `getWebDomain()` route (Firefox er
backup hisabe), `TypingHistoryAutofillService` + `TileService` class, ar
Custom Tab activity naam verify. Eta chara ar kono browser add kora hoy ni —
notun browser asle shudhu `TypingHistoryBrowserResolver` e ekta line add korlei
hobe, service er code bodlate hobe na.

### 9d. Alternative route — Autofill getWebDomain()

Android er `AssistStructure.ViewNode.getWebDomain()` full URL er sudhu domain dey,
jemon `https://example.com/login?user=x` hole `example.com` dey. Eta AutofillService
banale pawa jay, kintu ekta puro AutofillService banano onek boro kaj, ar Chrome er
sathe integration o lagbe. Tai ekhon Accessibility route tai main, Autofill ta
future option hisabe note kore rakha holo.

## 10. Permissions table — sob permission, ek jaygay

User er nirdesh: joto permission lage, sob nao, osubidha nai (personal use).
Tai list ta ekhane pura — kono ta baad deoa hoy ni. Grant korar jaiga ta
Activity r vitor ei ache, section 12 dekho.

| Permission | Keno lagbe | Kivabe debe (Activity theke button ache) |
|---|---|---|
| `BIND_ACCESSIBILITY_SERVICE` | Browser er address bar pore site er naam ber korar jonno. Shudhu address bar, page er content na | Settings > Accessibility > Typing History Resolver ON koro |
| `QUERY_ALL_PACKAGES` | Jekono app er naam + icon ber korar jonno | Manifest e declare (Android 11+). Personal APK te thik ache |
| `PACKAGE_USAGE_STATS` (optional) | Foreground app ta ke, seta jachai korar jonno (resolver er backup) | Settings > Usage access — na dileo cholbe |
| `FOREGROUND_SERVICE` | Resolver ke foreground service hisabe chalano | Manifest e declare |
| `POST_NOTIFICATIONS` (optional, Android 13+) | Save howar notice / foreground service er jonno | Runtime permission — Activity theke "Dao" button e tap korlei chay |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (optional) | Battery optimisation theke Accessibility / resolver service ke bachano | Settings intent diye dey — Activity theke button ache |
| `BIND_AUTOFILL_SERVICE` (optional) | Website er domain er alternative rasta (`getWebDomain()`) | Settings > Autofill service — na dileo cholbe, Accessibility thaklei hobe |
| `MANAGE_EXTERNAL_STORAGE` (optional) | Encrypted backup export korar jonno | Settings > All files access — na dile file picker (SAF) diye export hobe |
| `BIND_QUICK_SETTINGS_TILE` (optional) | Master ON/OFF er jonno QS tile | QS panel theke haate add korte hobe (Activity te instruction ache) |
| `RECEIVE_BOOT_COMPLETED` | Phone restart hole resolver abar chalu korar jonno | Manifest e declare |
| `INTERNET` (declare kora, default OFF) | Favicon anar jonno — **default OFF thakbe**. ON korleo sudhu `https://<domain>/favicon.ico` anbe, kono typed text pathabe na | Settings e alada toggle, default OFF |

**Default: offline / local only.** INTERNET declare kora thakleo favicon toggle
OFF thakle kono network call hobe na; INTERNET chara sob feature cholbe.

## 12. Permission screen — Activity r vitor ei grant koro

### 12a. Flow

```
PIN unlock
  → "Permissions — ekhane thekei dao" section (list er AGE, upore)
  → prottek row: naam + technical naam + keno lagbe + status chip + button
  → button tap → thik Settings page ta khule (ba runtime permission chay)
  → Settings theke fire asle onResume() status abar check kore
  → tarpor niche search + filter + saved list
```

PIN er age permission screen dekhano hoy na — karon permission gulo sensitive,
age PIN diye proman korte hobe tumi e phone er malik.

### 12b. Row gulo — ki ki ache

| Row | Status chip | Button korle ki hobe |
|---|---|---|
| Saving ON koro (master switch) | ON / OFF ache | Activity r vitor ei toggle hobe, Settings e jete hobe na |
| Website tracking (Accessibility) | Dewa ache / Dewa nei | `Settings.ACTION_ACCESSIBILITY_SETTINGS` khulbe |
| Usage access | Dewa ache / Dewa nei | `Settings.ACTION_USAGE_ACCESS_SETTINGS` khulbe |
| Notifications | Dewa ache / Dewa nei | Android 13+ hole runtime permission chay; na hole notification settings khulbe |
| Battery optimisation bondho | Dewa ache / Dewa nei | `Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (+ package Uri) |
| Autofill service (optional) | Dewa ache / Dewa nei | `Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE` + `package:` data Uri (extra na — Android docs onujayi) — TODO: service class banate hobe |
| Sob file access — backup export (optional) | Dewa ache / Dewa nei | `Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION` — TODO: app-specific action verify koro |
| Quick Settings Tile (optional) | Haate add korte hobe (phone janay na) | QS panel theke haate add korar instruction dekhabe — TODO: TileService class banale `requestAddTileService` call koro |

Manifest-only gulo (grant UI lage na) section er niche choto kore lekha thake:
`QUERY_ALL_PACKAGES • FOREGROUND_SERVICE • RECEIVE_BOOT_COMPLETED • INTERNET
(favicon, default OFF)`.

### 12c. Na dile ki hobe — banner e lekha thakbe

List er upore ekta banner thake, jeta sobsomoy sotti kotha bole:

- **Accessibility dewa nei + Website tracking ON:** "Site er naam UNKNOWN_SITE
  hisabe save hobe. App er lekha thik motoi save hobe." — mane browser e
  likhleo text ta harabe na, sudhu site er naam thakbe na.
- **Master OFF:** kichu save hobe na — banner e lekha thakbe.
- **Baki optional gulo na dile:** oi ekta kaj ta hobe na (jemon backup export
  file picker diye hobe, notification asbe na), baki sob cholbe.
- **Sob joruri permission thik thakle:** sobuj banner — "Sob joruri permission thik ache."

Kono permission na dile app crash korbe na — prottek Settings intent
`try/catch (ActivityNotFoundException)` e rakha.

### 12d. Android 13+ restricted-settings note

App ta Play Store theke na asle (sideloaded / Morphe diye patch kora APK),
Android 13+ e Accessibility toggle ta grey hoye thakte pare. Tokhon age korte hobe:

```
App info > (⋮) > Allow restricted settings > ON
tarpor GboardTypingHistoryActivity > Website tracking > Settings khulo
```

Ei note ta permission section er nichei lekha thake, jate user atke na jay.

### 12e. Coverage er upor permission er effect

- **Sob native app:** kono extra permission **lagbe na** — IME nijei
  `EditorInfo.packageName / inputType / hintText` dey. Master switch ON
  thaklei Facebook, WhatsApp, Gmail, bank app, Notes — sob khane save hobe.
- **Sob browser (40 ta package, section 9b — Chrome, Edge, Brave, Opera,
  Samsung Internet, Firefox, DuckDuckGo, Vivaldi, Kiwi, Yandex, Whale,
  Ecosia, Via, Soul, UC, Tor, Iceraven, FOSS, Dolphin, stock browser):**
  site er naam er jonno **Accessibility lagbe**.
  Accessibility chara browser er lekha save hobe, kintu site er naam
  `UNKNOWN_SITE` hobe. Autofill service thakle seta backup rasta hisabe
  kaj korbe (section 9d).
- **In-app WebView:** kono permission diyeo domain pawa jabe na — host app
  er naam diye `WEBVIEW` hisabe save hobe (section 9c).

## 11. Repo-r niyom — KICHU BODLABE NA, SHUDHU ADD HOBE (strict)

User er notun nirdesh (2026-12-06): Oder GitHub repo te jemon ache, amader
Gboard-patches repository te sob kichu **thik same bhabe** rakhte hobe.

### 11a. Add-only niyom — eita na manle fork noshto hobe

- **Kono purano file move / rename / delete korba na.**
- **Kono purano feature er naam / structure bodlaba na** — jemon `webclipboard`
  ke `web_clipboard` korba na, `GboardWebClipboardSettingsFeature` er naam
  bodlaba na, `GboardPatchRegistry.kt` te purano kono `val ...Patch` block
  soraba / bodlaba na.
- **Notun feature shudhu ADD hobe**, oder pattern e — niche 11b dekho.
- Purano feature er kono bug / behaviour bodlale seta alada kaaj, ei feature er
  sathe misabe na. (User v5.0.0-dev.1 screenshot e confirm koreche: ja ache,
  sob thik moto cholte hobe.)

### 11b. Folder + naam — webclipboard / lanftp / manualincognito er motoi

Repo te feature folder gulo lowercase, ek shobdo, kono underscore na:

| Jaiga | Web Clipboard (example) | Typing History (notun) |
|---|---|---|
| Patch folder | `patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/webclipboard/` | `patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/typinghistory/` |
| Patch file | `GboardWebClipboardManifestPatch.kt`, `GboardWebClipboardFeatureMarkerPatch.kt` | `GboardTypingHistoryManifestPatch.kt`, `GboardTypingHistoryFeatureMarkerPatch.kt` |
| Extension folder | `extensions/extension/src/main/java/dev/jason/gboardpatches/extension/webclipboard/` (flat; `lanftp` er `settings/` subfolder o ache) | `extensions/extension/src/main/java/dev/jason/gboardpatches/extension/typinghistory/` (flat, manualincognito er moto) |
| Settings feature class | `GboardWebClipboardSettingsFeature` / `GboardManualIncognitoSettingsFeature` | `GboardTypingHistorySettingsFeature` |
| List Activity class | `GboardPatchesSettingsActivity`, `GboardTilePreferencesActivity` | `GboardTypingHistoryActivity` |
| Helper class | `WebClipboardPreferences`, `GboardManualIncognitoSettings` (mixed style) | `TypingHistoryPreferences`, `TypingHistoryStore`, `TypingHistoryCapture` — helper der `TypingHistory*` naam thik ache, WebClipboard helper der moto |

Registry wiring o oder motoi: `gboardPublicResourcePatch(featureId = "typing_history", …)`
+ `dependsOn(gboardPatchesSettingsPatch, gboardTypingHistoryFeatureMarkerPatch,
gboardTypingHistoryManifestPatch)` — details REGISTRY_NOTE.md e ache.
`featureId` ta holo `"typing_history"`, ar marker string ta
`"dev.jason.gboardpatches.feature.typing_history"`.

### 11c. patches-list.json — haat diye edit korba NA

`patches-list.json` **generated file**. `patches/build.gradle.kts` e
`generatePatchesList` task (`PatchListGeneratorKt`) ei file ta banay.
Tai:

1. Registry te `gboardTypingHistoryPatch` add koro (REGISTRY_NOTE.md step 2).
2. `./gradlew generatePatchesList` chalao — task ta nijei notun entry add korbe.
3. Haat diye kono purano entry bodlaba na, kono line delete korba na.

Entry ta kemon dekhabe (task generate korle — alphabetically sorted list e,
48 ta entry r moddhe `Typing History` ta `Top Toolbar Item Count` er pore bosbe):

```json
{
  "name": "Typing History",
  "description": "新增個人打字紀錄功能，輸入的文字會依 App／網站分類保存，並以 4 位數 PIN 保護\nAdd a personal typing history: everything you type is saved by app/website and field, protected by a 4-digit PIN.",
  "use": false,
  "dependencies": [],
  "compatiblePackages": {
    "com.google.android.inputmethod.latin": [
      "18.5.4.993608717-release-arm64-v8a"
    ]
  },
  "options": []
}
```

Khayal koro: `"use": false` — karon registry te `default = false`.
Web Clipboard / Incognito er `default = true` bole oder `"use": true`.
Description er style o oder moto: prothom line Traditional Chinese,
ditiyo line English, majhkhane `\n`.

### 11d. patches-bundle.json — haat diye edit korba NA

`patches-bundle.json` o oi ek-i `generatePatchesList` task diye generate hoy
(`created_at`, `version`, `description` soho). Haat diye kichu bodlaba na.
Release note likhte hole `description` er vitor notun bullet **append** koro,
purano bullet gulo touch korba na — oder style e:

```markdown
* **Gboard:** new **Typing History** patch: saves everything you type by app/website and field, protected by a 4-digit PIN. Disabled by default; enable it under **Patches → Typing History**.
```

### 11e. README.md — shudhu ekta block add koro

README r "Project-Built Features" section e prottek feature ekta
`<details>` block — jemon Web Clipboard:

```html
<details>
  <summary><code>Web Clipboard</code></summary>

  Hosts a phone-powered Web Clipboard portal that lets desktop browsers sync with Gboard over the same LAN, with a pairing code gate and an optional Quick Settings Tile.

  Preview:

  <img alt="Web Clipboard pairing gate" src="assets/features/web-clipboard/01-pairing-gate.png" width="720">

  <img alt="Web Clipboard conversation view" src="assets/features/web-clipboard/02-conversation-view.png" width="720">

</details>
```

Typing History er jonno **shudhu ekta notun block add koro**, Web Clipboard
block er pore (Project-Built Features er vitor), purano kono block sorabe /
bodlabe / reorder korbe na:

```html
<details>
  <summary><code>Typing History</code></summary>

  Saves everything you type in any app or website, organised by app/site icon and input-field name, in a 4-digit PIN-protected list. Disabled by default; website tracking needs a separate Accessibility permission.

</details>
```

Screenshot thakle oder moto `assets/features/typing-history/` folder e rakho
(`assets/features/web-clipboard/` er moto) — optional, na thakleo cholbe.

## 13. Integration status — Morphe te ekhon ki obostha (2026-12-06)

Skeleton ta ar `typing-history/` folder er vitore pore nei — file gulo ekhon
repo r asol jaigay boseche, Web Clipboard / Manual Incognito jevabe boseche
sevabei. Morphe source hisabe `https://github.com/ZeronModz/Gboard-patches`
paste korle `Typing History` patch ta registry theke asbe.

### Kothay ki boseche (asol path)

| File | Ki |
|---|---|
| `patches/.../features/typinghistory/GboardTypingHistoryManifestPatch.kt` | Manifest: permissions, PIN Activity, AccessibilityService, QS Tile |
| `patches/.../features/typinghistory/GboardTypingHistoryFeatureMarkerPatch.kt` | Marker `dev.jason.gboardpatches.feature.typing_history` |
| `patches/.../features/typinghistory/GboardTypingHistoryLifecyclePatch.kt` | Thin delegate: onStartInput / onFinishInput / onWindowHidden, shudhu Capture ke call kore |
| `patches/.../features/typinghistory/GboardTypingHistoryTargets.kt` | Targets; onFinishInput TO-VERIFY, commitText er kono target nei |
| `patches/.../registry/GboardPatchRegistry.kt` | `gboardTypingHistoryPatch` add (featureId `typing_history`, default OFF) |
| `patches/.../shared/runtimeabi/RuntimeAbi.kt` | 3 ta `TYPING_HISTORY_RUNTIME_*` entry |
| `patches/src/test/.../GboardTypingHistoryPatchContractTest.kt` | Registry contract test, onno patch der moto |
| `extensions/.../typinghistory/*.java` (10 ta) | Activity, SettingsFeature, Capture, Store, PIN, Prefs, Resolver, A11y service, Entry, TileService |
| `extensions/.../res/xml/accessibility_service_config.xml` | A11y service config |
| `extensions/.../keyboard/GboardKeyboardToolsSettingsGroupFeature.java` | Settings e entry — ManualIncognito er pore |
| `extensions/.../settings/GboardPatchesFeatureAvailability.java` | `FEATURE_TYPING_HISTORY` |
| `extensions/.../settings-text/values/gboard_settings_strings.xml` | `typing_history_accessibility_description` (a11y config er jonno) |
| `README.md` | Project-Built Features e ekta Typing History `<details>` block |

### Ja thik hoye geche (age TODO chilo)

- `TypingHistoryStore.encrypt/decrypt` — Keystore + AES-GCM implement kora.
  Keystore na thakle fallback key (code e clearly mark kora).
- QS Tile — `GboardTypingHistoryTileService` banano (WebClipboardTileService er
  moto), manifest e component add kora, Activity te `requestAddTileService`.
- Settings er "Amar Lekha khulo" row — ToggleRow theke NavigationRow kora.
- Manifest helper signature — `GboardManifestXmlUtils.kt` theke verify kora,
  skeleton er call gulo thik chilo, bodlate hoy ni.
- Autofill — iccha kore ship kora hoy **ni**: no-op AutofillService select
  korle user er asol autofill bondho hoye jeto. Manifest block comment kora,
  Activity row optional hisabe "Dewa nei" dekhay. Details section 9d.

### Ja ekhono TO-VERIFY (phone + target Gboard version) — APK kaj kore bolte hole

1. `onFinishInput` target (`Lphr;` onFinishInput) — target Gboard dex e ache
   kina. Na thakle patch ta gracefully `onWindowHidden` diyei save korbe.
2. `onStartInput` / `onWindowHidden` target (`Lphr;`) — ManualIncognito er
   same target, kintu target Gboard version er admission check e pass korte hobe.
3. Commit-text hook — ekhono kono verified target nei; save er somoy
   `InputConnection` theke field er lekha pora hoy (Capture te).
4. Incognito flag (`IME_FLAG_NO_PERSONALIZED_LEARNING`) — Chrome incognito +
   Gboard incognito diye phone e verify korte hobe (section 3 note dekho).
5. Browser address-bar id — 40 ta package, 6 ta VERIFIED, 34 ta TO-VERIFY
   (section 9b — ekhono eki, kono browser add / remove kora hoy ni).
6. `./gradlew :patches:generatePatchesList` — ei environment e Java / Android
   SDK nei bole chalano jay ni. Morphe build er age fork e chalate hobe;
   `patches-list.json` / `patches-bundle.json` haat diye edit kora hoy ni.
7. Full Morphe build + phone test — ekhono hoy ni. Morphe te patch dekhaleo
   APK kaj kore — eta phone e test na korle bola jabe na.
