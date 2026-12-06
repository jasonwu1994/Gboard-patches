# REGISTRY_NOTE — kothay ki bosate hobe (fork e)

> Eta instruction, code na. Morphe build na korle ei step gulo kora jabe na —
> ar ei skeleton e kono Gradle build / APK banano hoy ni.

## 1. Non-breaking rule — age theke ja ache, sob thakbe

User screenshot diye confirm koreche (Gboard settings > Patches, v5.0.0-dev.1):
patch e ja ja ache, sob thik moto cholte hobe. Typing History **notun ekta
feature hisabe add hobe**, kono purono feature bodlano ba sorano jabe na.
Tai niche sob step **additive only**: notun file, notun registry entry,
notun settings feature — purono kono line delete koro na.

## 2. Patch registry — GboardPatchRegistry.kt

Web Clipboard er moto ekta `gboardPublicResourcePatch` block add koro,
`gboardWebClipboardPatch` er pashe (registry file er ~line 713 er kache):

```kotlin
val gboardTypingHistoryPatch = gboardPublicResourcePatch(
    featureId = "typing_history",
    name = "Typing History",
    description = "…",
    default = false, // <-- IMPORTANT: default OFF. User nije ON korbe.
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(
        gboardPatchesSettingsPatch,
        gboardTypingHistoryFeatureMarkerPatch,
        gboardTypingHistoryManifestPatch,
        // gboardTypingHistoryLifecyclePatch, // step 3 dekhun — pore add koro
    )
}
```

Tarpor oi `val` ta registry r patch list e add koro, `gboardWebClipboardPatch`
er pashe (registry file er ~line 997 er kache). Import gulo file er upore
add koro, Web Clipboard import gulo jevabe ache sevabe.

## 3. IME delegate — thin, ManualIncognito er moto

`GboardManualIncognitoLifecyclePatch` (bytecodePatch) jevabe kore, sevabe:

- `GboardManualIncognitoTargets` er moto ekta `GboardTypingHistoryTargets`
  file banate hobe — kintu **Gboard er internal class/method naam ekhane
  invent kora hoy ni**. Target Gboard version er dex theke ber korte hobe:
  kon method ta `onStartInput(EditorInfo, boolean)` ke call kore, kon ta
  `onFinishInput()`, kon ta keyboard hide (`onWindowHidden` er moto).
- Delegate ta **thin** hote hobe: shudhu `TypingHistoryCapture` er
  `onInputStarted / onTextCommitted / onInputFinished` ke call korbe.
  Kono save logic, kono DB call bytecode patch er vitor thakbe na.
- RuntimeAbi: ManualIncognito jevabe `RuntimeCallId.MANUAL_INCOGNITO_RUNTIME_*`
  use kore, sevabe `RuntimeCallId` e notun entry lagbe kina, seta
  `RuntimeAbiCatalog` dekhe thik koro. TODO: fork e verify koro.
- **Incognito check delegate er vitor thakbe na** — `TypingHistoryCapture`
  nije incognito hole save kore na. Tai incognito predicate patch kora lagbe na.

## 4. Settings registry — GboardPatchesSettingsFeatureRegistry

`GboardTypingHistorySettingsFeature` ke feature list e add koro — ManualIncognito
feature jevabe add ache, sevabe. SettingsActivity nije edit koro na:
Activity ta `GboardPatchesSettingsFeatureRegistry.features(this)` theke
feature gulo ney, tai registry te add korlei entry ta dekhabe.

Deep link / restart er jonno: `EXTRA_NAVIGATION_PATH`
(`dev.jason.gboardpatches.extension.extra.PATCHES_NAVIGATION_PATH`) e
feature er fully-qualified class name path hisabe jay — onno feature er
`GboardPatchesNavigationPath.capture(...)` usage dekhe nio.

## 5. Feature availability

`GboardPatchesFeatureAvailability` te `FEATURE_TYPING_HISTORY` constant
add korte hobe kina, seta fork e dekho — ManualIncognito te
`FEATURE_MANUAL_INCOGNITO` jevabe ache, sevabe. Marker string ta holo
`dev.jason.gboardpatches.feature.typing_history` (marker patch e ache).

## 6. Extension module e file bosano

- `extension/java/.../typinghistory/*.java` → `extensions/extension/src/main/java/dev/jason/gboardpatches/extension/typinghistory/`
- `extension/res/xml/accessibility_service_config.xml` → `extensions/extension/src/main/res/xml/`
- Strings (`R.string...`) — skeleton e kono string resource use kora hoy ni,
  shob hardcoded Banglish/English; fork e `GboardSettingsText` pattern e
  anle bhalo hobe (ManualIncognitoSettingsFeature dekho).
- `TypingHistoryStore.encrypt/decrypt` — Keystore + AES-GCM diye implement
  na kora porjonto build korleo feature ta ON koro na.

## 7. Ja ekhono verify korte hobe (phone + target Gboard version)

1. Gboard internal method naam (step 3).
2. `getTextBeforeCursor` baseline Gboard er InputConnection theke pawa jay kina.
3. Paste / voice typing commit path diye jay kina.
4. Prottek browser er address-bar view id (DESIGN.md section 9b).
5. `ensureManifestMetaData` / `ensureManifestComponent` / `ensureManifestIntentFilter`
   signature (shared utils).
6. Permission intent gulo target device e: `ACTION_APP_NOTIFICATION_SETTINGS`
   er `EXTRA_APP_PACKAGE`, `ACTION_REQUEST_SET_AUTOFILL_SERVICE` er
   `package:` data Uri, `ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION` vs
   app-specific action.
7. `TypingHistoryAutofillService` class + `res/xml/autofill_service_config.xml`
   banano — na howa porjonto manifest patch er autofill block ta comment kore rakho.
8. `GboardTypingHistoryTileService` class banano — na howa porjonto QS tile row ta
   manual instruction dekhabe (Activity te TODO ache).

## 8. Add-only niyom + generated file (DESIGN.md section 11 dekho)

- Kono purano file move/rename/delete korba na, kono purano feature er
  naam/structure bodlaba na. Shudhu notun entry add koro.
- `patches-list.json` / `patches-bundle.json` haat diye edit korba na —
  registry add kore `./gradlew generatePatchesList` chalao; `Typing History`
  entry (`"use": false`, Chinese+English description) nijei alphabetical
  order e bosbe.
- README.md te shudhu ekta `<details>` block add koro (Web Clipboard block
  er pore). Pura example DESIGN.md section 11e te ache.
