plugins {
    id("activitytracker.kotlin.jvm")
    alias(libs.plugins.kotlin.serialization)
}

// The lexicon JSON read as a model, the check that core/lexicon's Kotlin mirror matches it, and the generator that writes the mirror for
// the namespaces it generates (dev/lexicon-mirror); and the check that vendored lexicons match their pins (dev/upstream-tracking). Build
// tooling only: nothing that ships depends on it.
dependencies {
    implementation(kotlin("reflect"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinx.serialization.json)
}

// The offline half of upstream tracking: vendored lexicons match lexicons/upstream.json's hashes, and its image digests are the ones the
// stack runs. Needs no network, so it is part of check.
val checkUpstreamPins by
    tasks.registering(JavaExec::class) {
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

addToCheck(checkUpstreamPins)

// UpstreamPinsTest reads the committed manifest and the files it pins, and LexiconSetTest the lexicons with both overrides files.
tasks.test {
    val repoRoot = isolated.rootProject.projectDirectory
    inputs.dir(repoRoot.dir("lexicons")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("lexicons")
    inputs
        .files(repoRoot.file("core/lexicon/lexicon-overrides.json"), repoRoot.file("core/lexicon-atproto/lexicon-overrides.json"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("overrides")
}
