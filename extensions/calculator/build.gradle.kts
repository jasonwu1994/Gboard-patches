import groovy.json.JsonOutput
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

extension {
    name = "extensions/gboard-calculator.rve"
}

// Keep the keyboard extension independent of the settings classes. Only package
// the accessibility label used by its dismiss button.
val dismissLabels = fileTree("../extension/src/main/settings-text") {
    include("values*/gboard_settings_strings.xml")
}.files.sortedBy { it.parentFile.name }.mapNotNull { file ->
    val qualifier = file.parentFile.name
    val tag = when (qualifier) {
        "values" -> "en"
        "values-in" -> "id"
        else -> qualifier.removePrefix("values-").removePrefix("b+")
            .replace('+', '-').replace("-r", "-")
    }
    val strings = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(file).getElementsByTagName("string")
    val label = (0 until strings.length).asSequence().map { strings.item(it) as Element }
        .firstOrNull { it.getAttribute("name") == "gboard_patches_calculator_dismiss" }
        ?.textContent ?: return@mapNotNull null
    tag to label
}.toMap()

android {
    sourceSets.getByName("test").java.srcDir(
        "../extension/src/test/java/dev/jason/gboardpatches/extension/fixtures",
    )
    buildFeatures {
        buildConfig = true
    }

    namespace = "dev.jason.gboardpatches.calculator"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        minSdk = 26
        buildConfigField("String", "DISMISS_DEFAULT", JsonOutput.toJson(dismissLabels.getValue("en")))
        val labels = dismissLabels.entries.joinToString(", ") { (tag, label) ->
            "{${JsonOutput.toJson(tag)}, ${JsonOutput.toJson(label)}}"
        }
        buildConfigField("String[][]", "DISMISS_LABELS", "new String[][]{$labels}")
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
        checkOnly += "NewApi"
    }
}

tasks.named("syncExtension") {
    dependsOn("lintDebug")
}

// Both payloads are Android applications. Only compile against the keyboard API;
// the settings carrier provides the sole runtime definition.
val keyboardApi = tasks.register<JavaCompile>("compileKeyboardApi") {
    source("../extension/src/main/java/dev/jason/gboardpatches/extension/floatingpanel/GboardFloatingKeyboard.java")
    classpath = files(androidComponents.sdkComponents.bootClasspath)
    destinationDirectory.set(layout.buildDirectory.dir("keyboard-api"))
    options.release.set(17)
}

val keyboardApiJar = tasks.register<Jar>("keyboardApiJar") {
    from(keyboardApi.flatMap { it.destinationDirectory })
    archiveFileName.set("keyboard-api.jar")
    destinationDirectory.set(layout.buildDirectory.dir("compile-deps"))
}

dependencies {
    compileOnly(files(keyboardApiJar))
    testImplementation(files(keyboardApiJar))
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.ow2.asm:asm:9.7.1")
    testImplementation("org.ow2.asm:asm-commons:9.7.1")
}
