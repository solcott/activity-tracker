import java.io.File

/**
 * Adds an empty `:detekt-rules` project to a TestKit build: `activitytracker.quality` puts that project on every module's `detektPlugins`,
 * and the real one (the repo's rules) isn't part of these builds.
 */
fun File.addDetektRulesStub() {
    resolve("settings.gradle.kts").appendText("\ninclude(\":detekt-rules\")\n")
    resolve("detekt-rules").mkdirs()
    resolve("detekt-rules/build.gradle.kts").writeText("plugins { java }\n")
}

/**
 * Writes the detekt config `activitytracker.quality` hands every module, both files empty here: `detekt.yml`, and the generated lexicon
 * types `NameGeneratedLexiconArguments` reads (`generated-lexicon.yml`, which `:core-lexicon` writes in the real build).
 */
fun File.addDetektConfig() {
    resolve("config/detekt").mkdirs()
    resolve("config/detekt/detekt.yml").writeText("")
    resolve("config/detekt/generated-lexicon.yml").writeText("")
}

/** The compose-rules detekt plugin's version in the repo's catalog, so a fixture resolves the detekt the build does. */
val composeRulesVersion: String by lazy {
    val catalog = File(System.getProperty("activitytracker.versionCatalog")).readText()
    Regex("""^composeRules = "([^"]+)"""", RegexOption.MULTILINE).find(catalog)?.groupValues?.get(1)
        ?: error("No composeRules version in the catalog")
}
