plugins {
    id("activitytracker.kotlin.jvm")
    alias(libs.plugins.kotlin.serialization)
}

// The lexicon JSON read as a model, the check that core/lexicon's Kotlin mirror matches it, and the generator that writes the mirror for
// the namespaces it generates (dev/lexicon-mirror); and upstream tracking (dev/upstream-tracking). Build tooling only: nothing that ships
// depends on it.
dependencies {
    implementation(kotlin("reflect"))
    implementation(libs.jsoup)
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinx.serialization.json)
}

// The offline half of upstream tracking: vendored lexicons match lexicons/upstream.json's hashes, and its image digests are the ones the
// stack runs. Needs no network, so it is part of check.
val checkUpstreamPins =
    tasks.register<JavaExec>("checkUpstreamPins") {
        group = "verification"
        description = "Fails when a vendored lexicon or an image digest differs from its pin in lexicons/upstream.json."
        classpath = sourceSets.main.get().runtimeClasspath
        mainClass.set("io.github.solcott.activitytracker.tools.lexicon.UpstreamPinsKt")
        val repoRoot = isolated.rootProject.projectDirectory
        val marker = layout.buildDirectory.file("checkUpstreamPins/ok")
        inputs.dir(repoRoot.dir("lexicons")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("lexicons")
        inputs
            .files(repoRoot.file("docker/compose.yaml"), repoRoot.file("docker/pds.Dockerfile"))
            .withPathSensitivity(PathSensitivity.RELATIVE)
            .withPropertyName("images")
        outputs.file(marker).withPropertyName("marker")
        argumentProviders.add(CommandLineArgumentProvider { listOf(repoRoot.asFile.absolutePath, marker.get().asFile.absolutePath) })
    }

// The local Postgres and the production backup job's pg_dump run one image, pinned in two files.
val checkPostgresPin =
    tasks.register<CheckSameImagePin>("checkPostgresPin") {
        group = "verification"
        description = "Fails when docker/compose.yaml and docker/appview-backup.Dockerfile pin different Postgres images."
        val repoRoot = isolated.rootProject.projectDirectory
        image.set("postgres")
        files.from(repoRoot.file("docker/compose.yaml"), repoRoot.file("docker/appview-backup.Dockerfile"))
        marker.set(layout.buildDirectory.file("checkPostgresPin/ok"))
    }

addToCheck(checkUpstreamPins, checkPostgresPin)

// The online half: compares every source in lexicons/upstream.json with upstream and prints the report the weekly upstream-watch
// workflow posts, also written to build/upstream/report.md with a JSON summary beside it. Needs the network, so it is in no check, and
// never up to date. Changes no file in the repository.
tasks.register<JavaExec>("checkUpstream") {
    group = "verification"
    description = "Reports what moved upstream past lexicons/upstream.json's pins (needs the network; not in check)."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("io.github.solcott.activitytracker.tools.lexicon.UpstreamMainKt")
    val repoRoot = isolated.rootProject.projectDirectory.asFile.absolutePath
    val report = layout.buildDirectory.file("upstream/report.md")
    val summary = layout.buildDirectory.file("upstream/summary.json")
    outputs.files(report, summary).withPropertyName("report")
    outputs.upToDateWhen { false }
    argumentProviders.add(
        CommandLineArgumentProvider { listOf("check", repoRoot, report.get().asFile.absolutePath, summary.get().asFile.absolutePath) },
    )
}

// Moves one source to a new pin: -Psource=<id> [-Pto=<commit>], head by default. Copies the vendored files verbatim and rewrites the
// manifest entry (the upstream-lexicon-bump skill).
tasks.register<JavaExec>("updateUpstream") {
    group = "lexicon"
    description = "Copies a source's vendored lexicons verbatim at -Pto (default head) and rewrites its pin: -Psource=<id>."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("io.github.solcott.activitytracker.tools.lexicon.UpstreamMainKt")
    val repoRoot = isolated.rootProject.projectDirectory.asFile.absolutePath
    val source = providers.gradleProperty("source")
    val to = providers.gradleProperty("to")
    outputs.upToDateWhen { false }
    argumentProviders.add(
        CommandLineArgumentProvider {
            listOf("update", repoRoot, source.orNull ?: error("updateUpstream needs -Psource=<id> (an id in lexicons/upstream.json)")) +
                listOfNotNull(to.orNull)
        },
    )
}

// UpstreamPinsTest reads the committed manifest and the files it pins, and LexiconSetTest the lexicons with both overrides files.
tasks.test {
    val repoRoot = isolated.rootProject.projectDirectory
    inputs.dir(repoRoot.dir("lexicons")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("lexicons")
    inputs
        .files(repoRoot.file("core/lexicon/lexicon-overrides.json"), repoRoot.file("core/lexicon-atproto/lexicon-overrides.json"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("overrides")
    // AtprotoGuidelinesRuleTest reads the rule and looks for the checks it names among every module's tests.
    inputs
        .files(repoRoot.file(".agents/rules/atproto-guidelines.md"), repoRoot.file("iosApp/.swiftlint.yml"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("guidelinesRule")
    inputs
        .files(
            repoRoot.asFileTree.matching {
                include("**/src/*Test/**/*Test.kt", "**/src/test/**/*Test.kt", "detekt-rules/src/main/**/*.kt")
                exclude("**/build/**", "**/node_modules/**", "**/.*/**")
            },
        )
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("namedChecks")
}
