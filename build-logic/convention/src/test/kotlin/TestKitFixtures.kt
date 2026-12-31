import java.io.File

/** The repo's version catalog, which a fixture applying the conventions reads versions and libraries from. */
val repoVersionCatalog: File
    get() = File(System.getProperty("activitytracker.versionCatalog"))

/** Gives a TestKit build the repo's own version catalog. */
fun File.addRepoVersionCatalog() {
    repoVersionCatalog.copyTo(resolve("gradle/libs.versions.toml"))
}

/** Gives a TestKit build a catalog of just [libraries], the lines of its `[libraries]` table. */
fun File.addVersionCatalog(vararg libraries: String) {
    resolve("gradle").mkdirs()
    resolve("gradle/libs.versions.toml").writeText("[libraries]\n" + libraries.joinToString("") { "$it\n" })
}

/** The compose-rules detekt plugin's version in the repo's catalog, so a fixture resolves the detekt the build does. */
private val composeRulesVersion: String by lazy {
    Regex("""^composeRules = "([^"]+)"""", RegexOption.MULTILINE).find(repoVersionCatalog.readText())?.groupValues?.get(1)
        ?: error("No composeRules version in the catalog")
}

/** The catalog entry of the compose-rules detekt plugin, which `activitytracker.quality` reads, at the repo's version. */
val composeRulesLibrary: String
    get() = """compose-rules-detekt = { module = "io.nlopez.compose.rules:detekt", version = "$composeRulesVersion" }"""

/** Points an Android build at this machine's SDK (`local.properties`). */
fun File.addAndroidSdk() {
    val sdk = System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT") ?: "${System.getProperty("user.home")}/Library/Android/sdk"
    resolve("local.properties").writeText("sdk.dir=$sdk")
}
