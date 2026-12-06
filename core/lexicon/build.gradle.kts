plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
}

// The generator (dev/lexicon-mirror), run from :tools-lexicon's runtime classpath.
val lexiconGenerator by configurations.creating { isCanBeConsumed = false }

dependencies { lexiconGenerator(projects.toolsLexicon) }

// Where generateLexiconModels writes the Kotlin mirror and the detekt config of its types.
val generatedLexiconSources = layout.buildDirectory.dir("generated/lexicon/commonMain/kotlin")
val generatedDetektTypes = layout.buildDirectory.file("generated/lexicon/detekt/generated-lexicon.yml")

// Writes the Kotlin mirror of the namespaces lexicon-overrides.json marks generated; the rest of the mirror is hand-written.
val generateLexiconModels by
    tasks.registering(JavaExec::class) {
        group = "build"
        description = "Generates the Kotlin mirror of the generated lexicon namespaces from lexicons/ and lexicon-overrides.json."
        val lexicons = isolated.rootProject.projectDirectory.dir("lexicons")
        val overrides = layout.projectDirectory.file("lexicon-overrides.json")
        val output = generatedLexiconSources
        val detektTypes = generatedDetektTypes
        classpath = lexiconGenerator
        mainClass.set("io.github.solcott.activitytracker.tools.lexicon.GeneratorMainKt")
        inputs.dir(lexicons).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("lexicons")
        inputs.file(overrides).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("overrides")
        outputs.dir(output).withPropertyName("output")
        outputs.file(detektTypes).withPropertyName("detektTypes")
        outputs.cacheIf { true }
        argumentProviders.add(
            CommandLineArgumentProvider {
                listOf(
                    lexicons.asFile.absolutePath,
                    overrides.asFile.absolutePath,
                    output.get().asFile.absolutePath,
                    detektTypes.get().asFile.absolutePath,
                )
            },
        )
    }

// The generated types as a detekt config (NameGeneratedLexiconArguments' `types`), committed beside detekt.yml so every module's detekt
// reads it with no dependency on this build. generateLexiconDetektTypes rewrites it; checkGeneratedLexiconTypes (in check) fails when the
// committed copy differs.
val committedDetektTypes = isolated.rootProject.projectDirectory.file("config/detekt/generated-lexicon.yml")

// Writes the one file, never declaring config/detekt as its output: detekt reads detekt.yml beside it.
val generateLexiconDetektTypes by tasks.registering {
    group = "build"
    description = "Rewrites config/detekt/generated-lexicon.yml, the types NameGeneratedLexiconArguments checks, from the generator."
    dependsOn(generateLexiconModels)
    val generated = generatedDetektTypes
    val committed = committedDetektTypes.asFile
    inputs.file(generated).withPathSensitivity(PathSensitivity.NONE).withPropertyName("generated")
    outputs.file(committed).withPropertyName("committed")
    doLast { generated.get().asFile.copyTo(committed, overwrite = true) }
}

val checkGeneratedLexiconTypes by tasks.registering {
    group = "verification"
    description = "Fails when config/detekt/generated-lexicon.yml differs from the types the lexicon generator now writes."
    dependsOn(generateLexiconModels)
    val generated = generatedDetektTypes
    val committed = committedDetektTypes.asFile
    inputs.file(generated).withPathSensitivity(PathSensitivity.NONE).withPropertyName("generated")
    inputs.file(committed).withPathSensitivity(PathSensitivity.NONE).withPropertyName("committed")
    val marker = layout.buildDirectory.file("checkGeneratedLexiconTypes/ok")
    outputs.file(marker).withPropertyName("marker")
    doLast {
        // Line endings aside, so a checkout that writes CRLF passes.
        fun text(file: File) = file.readText().replace("\r\n", "\n")
        if (!committed.isFile || text(committed) != text(generated.get().asFile)) {
            throw GradleException(
                "config/detekt/generated-lexicon.yml differs from the generated lexicon types. Run ./gradlew :core-lexicon:generateLexiconDetektTypes.",
            )
        }
        marker.get().asFile.writeText("ok")
    }
}

tasks.named("check") { dependsOn(checkGeneratedLexiconTypes) }

kotlin {
    sourceSets {
        commonMain {
            kotlin.srcDir(files(generatedLexiconSources).builtBy(generateLexiconModels))
        }
        commonMain.dependencies {
            // @Immutable on the view models the UI renders. Annotation-only, so harmless on the AppView classpath.
            api(libs.compose.runtime.annotation)
            api(libs.kotlinx.serialization.json)
        }
        // The drift check (LexiconMirrorTest, dev/lexicon-mirror) compares the lexicons with this module's types.
        jvmTest.dependencies { implementation(projects.toolsLexicon) }
    }
}

// The drift check reads the lexicons and the overrides file, so a change to either reruns the JVM tests.
tasks.named<Test>("jvmTest") {
    inputs.dir(rootDir.resolve("lexicons")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("lexicons")
    inputs.file("lexicon-overrides.json").withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("overrides")
}
