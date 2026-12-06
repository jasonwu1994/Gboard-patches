# Typing History — Fork-ready design + integrated files

Banglish e poro. Eta **design + integrated file set**, compile kora / test kora APK **na**.

> INTEGRATION STATUS (2026-12-06): file gulo ekhon `typing-history/` folder er
> vitore pore nei — repo r asol path e boseche (patch registry, RuntimeAbi,
> settings group, feature availability, README). Pura list DESIGN.md section 13
> e ache. Morphe source hisabe `https://github.com/ZeronModz/Gboard-patches`
> paste korle `Typing History` patch ta registry theke asbe. Phone e test +
> `./gradlew :patches:generatePatchesList` ekhono baki (DESIGN.md section 13,
> point 6–7 dekho).

## Eta ki?

Gboard-patches repo (https://github.com/jasonwu1994/Gboard-patches) er jonno
ekta notun personal-use feature: tumi ja type koro, seta mone rakhar system.

- Gboard e switch ON korle jekono app / browser / website er jekono input box er
  lekha save hobe — app/site icon + field er naam (Username / Password / …) soho.
- List khulbe 4-digit PIN diye, alada Activity te, Material Design e.
- Website er naam er jonno alada permission (Accessibility) lagbe — alada switch.

**Non-breaking:** Patch e age theke ja ache (user v5.0.0-dev.1 screenshot e
confirm koreche), sob thik moto cholbe. Eta shudhu notun ekta feature add hobe,
kono purono feature bodlano / sorano hobe na.

## File gulo kothay

```
typing-history/
├── README.md                  ← ei file
├── DESIGN.md                  ← pura design: architecture, data model, PIN,
│                                 list design, browser coverage, permissions
├── extension/
│   ├── java/.../typinghistory/
│   │   ├── GboardTypingHistoryActivity.java          ← PIN + Material list
│   │   ├── TypingHistoryPinManager.java        ← 4-digit PIN, 5 vul = 30s lock
│   │   ├── TypingHistoryStore.java             ← SQLite + AES-GCM (TODO: Keystore)
│   │   ├── TypingHistoryEntry.java             ← data model
│   │   ├── TypingHistoryPreferences.java       ← toggles (master OFF default)
│   │   ├── GboardTypingHistorySettingsFeature.java   ← SettingsActivity te wiring
│   │   ├── TypingHistoryCapture.java           ← IME-side collector
│   │   ├── TypingHistoryBrowserResolver.java   ← browser + domain cache (5 min)
│   │   └── TypingHistoryAccessibilityService.java ← shudhu address bar pore
│   └── res/xml/accessibility_service_config.xml
└── patches/kotlin/.../typinghistory/
    ├── GboardTypingHistoryManifestPatch.kt      ← manifest + permissions + components
    ├── GboardTypingHistoryFeatureMarkerPatch.kt ← feature marker
    └── REGISTRY_NOTE.md                        ← registry te kothay ki bosabe
```

## Fork e kivabe bosabe

1. Fork koro https://github.com/jasonwu1994/Gboard-patches — clone ta read-only
   chilo, ekhane kono change kora hoy ni.
2. `extension/java/...` file gulo `extensions/extension/src/main/java/dev/jason/gboardpatches/extension/typinghistory/` e bosao.
3. `accessibility_service_config.xml` ta `extensions/extension/src/main/res/xml/` e bosao.
4. Kotlin file duto `patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/typinghistory/` e bosao.
5. `REGISTRY_NOTE.md` follow kore `GboardPatchRegistry.kt` + settings registry te
   entry add koro. Default **OFF** rakhbe — user nije ON korbe.
6. **Age implement koro:** `TypingHistoryStore.encrypt/decrypt` (Keystore + AES-GCM).
   Eta na kore feature ON koro na — nahole password plaintext e thakbe.
7. Morphe diye build koro (repo r README r Build section dekho). Gradle build /
   APK ei task e kora hoy ni.

## Permissions — Activity r vitor thekei dao

PIN diye list khulle sobar age ekta Permissions section dekhabe. Ja dewa nei,
tar pasher button e tap korlei thik Settings page ta khulbe — nije khujte hobe na.

**Je order e diba (ei order tai shohoj):**

1. **Saving ON koro** — Activity r vitor ei button, Settings e jete hobe na.
2. **Website tracking (Accessibility)** — Settings > Accessibility theke
   Typing History Resolver ON koro. Eta na dile browser er lekha save hobe,
   kintu site er naam `UNKNOWN_SITE` dekhabe.
3. **Notifications** — "Dao" button e tap korlei chay (Android 13+).
4. **Battery optimisation bondho** — service ke system jate mere na fele.
5. **Usage access, Autofill, Sob file access, QS Tile** — egulo optional.
   Na dileo cholbe; jokhon dorkar hobe tokhon ekhan thekei diye nio.

**Accessibility ON korte na parle (Android 13+):** App ta Play Store theke
na asle toggle ta grey hoye thakte pare. Tokhon age App info te giye
(⋮) > **Allow restricted settings** ON koro, tarpor abar ekhan theke
Accessibility dao. Eta section er nichei lekha thake.

Na dile ki hobe, seta list er uporer banner e lekha thakbe — jemon
Accessibility na thakle site er naam asbe na, kintu app er lekha thik motoi
save hobe. Details DESIGN.md section 12 e ache.

## Phone e test matrix — ki ki check korbe

| Test | Ki dekhbe |
|---|---|
| 5 app | Facebook, WhatsApp, Gmail, Chrome (app na, browser), Notes — prottek ta te ekta field e likhe list e asche kina, icon + field naam thik ache kina |
| 5 browser (ekhon 40 ta package) | Chrome, Edge, Brave, Firefox, Samsung Internet — site er naam (domain) asche kina; na asle `UNKNOWN_SITE` dekhabe kina. Tarpor ekbar kore: Opera, Vivaldi, Kiwi, Yandex, Whale, Ecosia, Via, Soul, UC, DuckDuckGo, Tor, Iceraven, FOSS, Dolphin, stock browser, ar channel gulo (Chrome Beta/Dev/Canary, Edge Canary, Brave Beta, Opera Beta/Mini/GX, Samsung Beta, Firefox Beta/Nightly/F-Droid, Focus Beta/Nightly) — prottek ta te domain asche kina, na asle card e "?" avatar + "Site unknown" dekhay kina |
| Search vs URL | Browser er address bar e search query likhe Enter na chaple site save hoy na kina; `reddit.com › r › nosurf` breadcrumb theke `reddit.com` hoy kina |
| Private tab | Incognito / private tab e likhle domain + text — konotai save hoy na kina |
| 1 WebView app | Facebook er vitor link khule type korle `WEBVIEW` hisabe save hoy kina |
| Custom Tab | Onno app theke link khule (Custom Tab) type korle domain asche kina, `CUSTOM_TAB` hisabe save hoy kina |
| PIN | Vul PIN 5 bar → 30s lock; app background e gele abar PIN chay kina |
| Password | Password switch OFF thakle password save hoy na; ON thakle `•••` dekhay kina |
| Incognito | Incognito te likhle kichu save hoy na |
| Switch OFF | Master OFF thakle kichu save hoy na |
| Permission screen | PIN khulle upore Permissions section dekhay kina; ekta row r button e tap korle thik Settings page khule kina; fire asle status chip bodlay kina |
| Accessibility OFF | Website tracking ON + Accessibility OFF thakle banner e lekha ashe kina, ar site `UNKNOWN_SITE` hisabe save hoy kina (text ta thik thake kina) |
| Restricted settings | Android 13+ e sideloaded app e Accessibility grey thakle App info > Allow restricted settings diye ON kora jay kina |

## Known limits — age theke jene rakho

- Keyboard diye type kora lekha chara autofill / voice / paste sobsomoy save hobe na.
- 40 ta browser package ekhon table e, kintu id VERIFIED shudhu 6 tar
  (Chrome, Brave, Opera, Samsung, Firefox, DuckDuckGo — DESIGN.md 9b).
  Baki 34 tar id phone e ekbar kore check korte hobe; na mille bounded
  shell walk generic id set diye try korbe, tao na mille `UNKNOWN_SITE`.
- In-app WebView e domain pawa jabe na.
- Private-tab check ta heuristic (Android private-mode flag dey na).
- Chrome update hole `url_bar` id bodle jete pare.
- Gboard er internal method naam TODO hisabe mark kora ache — target Gboard
  version er dex theke confirm korte hobe, invent kora hoy ni.
- Eta ekta keylogger er moto feature. Nijer phone, nijer jonno thik ache.
  Onno karo phone e kokhono na.

## Repo-r niyom — KICHU BODLABE NA, SHUDHU ADD HOBE (strict)

User er nirdesh: Oder GitHub repo te jemon ache, amader repo te sob kichu
**thik same bhabe** rakhte hobe.

- **Kono purano file move / rename / delete korba na.**
- **Kono purano feature er naam / structure bodlaba na.**
- Notun feature **shudhu oder pattern e add hobe**:
  - Patch: `patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/features/typinghistory/`
    (`GboardTypingHistoryManifestPatch.kt`, `GboardTypingHistoryFeatureMarkerPatch.kt`)
    — jemon `features/webclipboard/` ar `features/lanftp/` ache.
  - Extension: `extensions/extension/src/main/java/dev/jason/gboardpatches/extension/typinghistory/`
    (`GboardTypingHistoryActivity.java`, `GboardTypingHistorySettingsFeature.java`,
    `TypingHistory*.java` helper gulo) — jemon `extension/manualincognito/` (flat)
    ar `extension/webclipboard/` ache.
  - Registry: `GboardPatchRegistry.kt` te shudhu ekta notun
    `gboardTypingHistoryPatch` block + list e ekta entry add koro
    (REGISTRY_NOTE.md dekho). Purano kono block touch korba na.
- **`patches-list.json` / `patches-bundle.json` haat diye edit korba na.**
  Egulo `generatePatchesList` Gradle task diye generate hoy. Registry add kore
  `./gradlew generatePatchesList` chalale `Typing History` entry ta nijei
  alphabetically sorted list e bosbe (`"use": false`, karon default OFF).
  Release note likhte hole `patches-bundle.json` er `description` e shudhu
  ekta bullet append koro, purano bullet bodlaba na.
- **README.md te shudhu ekta `<details>` block add koro** (Project-Built
  Features, Web Clipboard block er pore), purano kono block sorabe / bodlabe /
  reorder korbe na. Pura format + example DESIGN.md section 11e te ache.
- Screenshot thakle `assets/features/typing-history/` e rakho, oder
  `assets/features/web-clipboard/` er moto.

Details DESIGN.md section 11 e ache.
