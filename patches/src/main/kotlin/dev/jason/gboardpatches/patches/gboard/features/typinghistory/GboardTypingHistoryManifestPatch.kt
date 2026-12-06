package dev.jason.gboardpatches.patches.gboard.features.typinghistory

import app.morphe.patcher.patch.ResourcePatchContext
import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.shared.childElements
import dev.jason.gboardpatches.patches.gboard.shared.ensureManifestComponent
import dev.jason.gboardpatches.patches.gboard.shared.ensureManifestIntentFilter
import dev.jason.gboardpatches.patches.gboard.shared.ensureManifestMetaData
import dev.jason.gboardpatches.patches.gboard.shared.ensureManifestUsesPermission
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesSettingsPatch
import dev.jason.gboardpatches.patches.gboard.shared.setManifestAndroidAttribute
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD
import org.w3c.dom.Document

/**
 * Manifest patch for Typing History — follows GboardWebClipboardManifestPatch
 * (resourcePatch, compatibleWith COMPATIBILITY_GBOARD, dependsOn
 * gboardPatchesSettingsPatch, ensureManifestUsesPermission /
 * ensureManifestComponent helpers from the shared package).
 *
 * NOTE: this file was written from the public repo pattern only. The helper
 * signatures were read from GboardManifestXmlUtils.kt in the checked-out
 * clone — re-check them in the fork before building.
 */
internal val gboardTypingHistoryManifestPatch = resourcePatch(
    description = "注入 Typing History 所需 manifest components、permissions 與 AccessibilityService。"
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    dependsOn(gboardPatchesSettingsPatch)

    finalize {
        applyTypingHistoryManifest()
    }
}

context(context: ResourcePatchContext)
private fun applyTypingHistoryManifest() = with(context) {
    document("AndroidManifest.xml").use { document ->
        applyGboardTypingHistoryManifest(document)
    }
}

internal fun applyGboardTypingHistoryManifest(document: Document) {
    val manifest = document.documentElement
    val application = manifest.childElements("application").firstOrNull()
        ?: error("Could not find application element in AndroidManifest.xml")

    TYPING_HISTORY_PERMISSIONS.forEach { permissionName ->
        ensureManifestUsesPermission(document, manifest, permissionName)
    }

    // The existing Patches settings Activity — already present via the settings
    // patch; ensure it is declared (same call the Web Clipboard patch makes).
    ensureManifestComponent(
        document,
        application,
        "activity",
        PATCHES_SETTINGS_ACTIVITY_CLASS,
    ).setManifestAndroidAttribute("exported", "false")

    // The new PIN-protected list Activity. NOT exported: only Gboard itself
    // (and its own settings screen) may open it.
    ensureManifestComponent(
        document,
        application,
        "activity",
        TYPING_HISTORY_ACTIVITY_CLASS,
    ).setManifestAndroidAttribute("exported", "false")

    // Website resolver. NOT exported. BIND_ACCESSIBILITY_SERVICE is the
    // permission Android requires for an AccessibilityService.
    val a11yService = ensureManifestComponent(
        document,
        application,
        "service",
        TYPING_HISTORY_ACCESSIBILITY_SERVICE_CLASS,
    ).apply {
        setManifestAndroidAttribute("exported", "false")
        setManifestAndroidAttribute(
            "permission", "android.permission.BIND_ACCESSIBILITY_SERVICE")
    }
    ensureManifestMetaData(
        document,
        a11yService,
        "android.accessibilityservice",
        "@xml/accessibility_service_config",
    )

    // Autofill route — INTENTIONALLY NOT SHIPPED (see DESIGN.md section 9d).
    // A no-op AutofillService would be worse than none: once the user selects
    // it in Settings, Android would stop offering their real autofill service.
    // The Activity's autofill row already handles the missing service
    // gracefully ("Dewa nei", optional, not counted in the banner). If a real
    // getWebDomain() route is ever built, create
    // TypingHistoryAutofillService + res/xml/autofill_service_config.xml first,
    // then uncomment this block:
    // val autofillService = ensureManifestComponent(
    //     document, application, "service", TYPING_HISTORY_AUTOFILL_SERVICE_CLASS,
    // ).apply {
    //     setManifestAndroidAttribute("exported", "false")
    //     setManifestAndroidAttribute(
    //         "permission", "android.permission.BIND_AUTOFILL_SERVICE")
    // }
    // ensureManifestIntentFilter(
    //     document, autofillService,
    //     "android.service.autofill.AutofillService",
    //     "android.intent.category.DEFAULT",
    // )
    // ensureManifestMetaData(
    //     document, autofillService, "android.autofill",
    //     "@xml/autofill_service_config",
    // )

    // Quick Settings Tile — master ON/OFF. Follows the Web Clipboard tile
    // pattern (exported, BIND_QUICK_SETTINGS_TILE, ACTIVE + TOGGLEABLE
    // meta-data, navigation-path meta-data). No icon attribute: the extension
    // carrier merges dex only, not drawables, so the tile falls back to the
    // app icon (a dedicated drawable would need the Web Clipboard copy
    // pattern — see GboardWebClipboardManifestPatch.copyWebClipboardTileDrawable).
    val tileService = ensureManifestComponent(
        document,
        application,
        "service",
        TYPING_HISTORY_TILE_SERVICE_CLASS,
    ).apply { setManifestAndroidAttribute("exported", "true") }
    tileService.setManifestAndroidAttribute("label", "Typing History")
    tileService.setManifestAndroidAttribute(
        "permission", "android.permission.BIND_QUICK_SETTINGS_TILE")
    ensureManifestIntentFilter(document, tileService, ACTION_QS_TILE)
    ensureManifestMetaData(
        document,
        tileService,
        "android.service.quicksettings.ACTIVE_TILE",
        "true",
    )
    ensureManifestMetaData(
        document,
        tileService,
        "android.service.quicksettings.TOGGLEABLE_TILE",
        "true",
    )
    ensureManifestMetaData(
        document,
        tileService,
        TILE_NAVIGATION_PATH_META_DATA,
        TYPING_HISTORY_NAVIGATION_PATH,
    )
}

// Full permission list. Two kinds — comment e mark kora ache:
//  (a) manifest-only: declare korlei hobe, user ke kichu korte hobe na.
//  (b) user-granted: manifest e declare + user ke Settings theke ON korte
//      hobe. Grant korar button Activity r vitor e ache (DESIGN.md 12 dekho),
//      tai user ke nije khujte hobe na.
// BIND_ACCESSIBILITY_SERVICE / BIND_AUTOFILL_SERVICE /
// BIND_QUICK_SETTINGS_TILE ekhane uses-permission hisabe nei — ogulo
// service er `permission` attribute hisabe declare hoy (upore dekho).
private val TYPING_HISTORY_PERMISSIONS = listOf(
    // (a) manifest-only: jekono app er naam + icon ber korar jonno.
    "android.permission.QUERY_ALL_PACKAGES",
    // (a) manifest-only: resolver ke foreground service hisabe chalano.
    "android.permission.FOREGROUND_SERVICE",
    // (a) manifest-only: phone restart hole resolver abar chalu korar jonno.
    "android.permission.RECEIVE_BOOT_COMPLETED",
    // (b) user-granted: foreground app ta ke, seta jachai korar backup.
    // Settings > Usage access theke dey (Activity theke button ache).
    "android.permission.PACKAGE_USAGE_STATS",
    // (b) user-granted (runtime, Android 13+): save howar notice er jonno.
    "android.permission.POST_NOTIFICATIONS",
    // (b) user-granted: battery optimisation theke service ke bachanor
    // jonno. Settings intent diye dey (Activity theke button ache).
    "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
    // (b) user-granted (optional): encrypted backup export korar jonno.
    // Na dile file picker (SAF) diye export hobe.
    "android.permission.MANAGE_EXTERNAL_STORAGE",
    // (a) manifest-only: favicon anar jonno. Default OFF thakbe
    // (TypingHistoryPreferences.isFaviconFetchEnabled), ON korleo sudhu
    // https://<domain>/favicon.ico anbe — kono typed text kokhono pathabe na.
    // Personal use bole declare kora holo; network na chaile ei line ta
    // soriye dileo feature cholbe, sudhu favicon asbe na.
    "android.permission.INTERNET",
)

private const val PATCHES_SETTINGS_ACTIVITY_CLASS =
    "dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsActivity"
private const val TYPING_HISTORY_ACTIVITY_CLASS =
    "dev.jason.gboardpatches.extension.typinghistory.GboardTypingHistoryActivity"
private const val TYPING_HISTORY_ACCESSIBILITY_SERVICE_CLASS =
    "dev.jason.gboardpatches.extension.typinghistory.TypingHistoryAccessibilityService"
// Autofill service — intentionally not shipped; see the commented-out block
// above and DESIGN.md section 9d. Kept here so the class name is recorded
// in one place if the route is ever built for real.
private const val TYPING_HISTORY_AUTOFILL_SERVICE_CLASS =
    "dev.jason.gboardpatches.extension.typinghistory.TypingHistoryAutofillService"
private const val TYPING_HISTORY_TILE_SERVICE_CLASS =
    "dev.jason.gboardpatches.extension.typinghistory.GboardTypingHistoryTileService"
private const val ACTION_QS_TILE = "android.service.quicksettings.action.QS_TILE"
private const val TILE_NAVIGATION_PATH_META_DATA =
    "dev.jason.gboardpatches.tile.NAVIGATION_PATH"
private const val TYPING_HISTORY_NAVIGATION_PATH =
    "dev.jason.gboardpatches.extension.keyboard.GboardKeyboardToolsSettingsGroupFeature;" +
        "dev.jason.gboardpatches.extension.typinghistory.GboardTypingHistorySettingsFeature"

