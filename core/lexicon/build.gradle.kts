plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
}

// Our generated namespaces (dev/lexicon-mirror), which refer to :core-lexicon-atproto's: the generator reads its overrides too.
val lexiconModels = registerLexiconModels(listOf(isolated.rootProject.projectDirectory.file("core/lexicon-atproto/lexicon-overrides.json")))
val generatedDetektTypes = lexiconModels.detektTypes

// The generated types as a detekt config (NameGeneratedLexiconArguments' `types`), committed beside detekt.yml so every module's detekt
// reads it with no dependency on this build. generateLexiconDetektTypes rewrites it; checkGeneratedLexiconTypes (in check) fails when the
// committed copy differs.
val committedDetektTypes = isolated.rootProject.projectDirectory.file("config/detekt/generated-lexicon.yml")

// Writes the one file, never declaring config/detekt as its output: detekt reads detekt.yml beside it.
val generateLexiconDetektTypes =
    tasks.register("generateLexiconDetektTypes") {
        group = "build"
        description = "Rewrites config/detekt/generated-lexicon.yml, the types NameGeneratedLexiconArguments checks, from the generator."
        dependsOn(lexiconModels.task)
        val generated = generatedDetektTypes
        val committed = committedDetektTypes.asFile
        inputs.file(generated).withPathSensitivity(PathSensitivity.NONE).withPropertyName("generated")
        outputs.file(committed).withPropertyName("committed")
        doLast { generated.get().asFile.copyTo(committed, overwrite = true) }
    }

val checkGeneratedLexiconTypes =
    tasks.register<CheckCommittedCopy>("checkGeneratedLexiconTypes") {
        group = "verification"
        description = "Fails when config/detekt/generated-lexicon.yml differs from the types the lexicon generator now writes."
        dependsOn(lexiconModels.task)
        generated.set(generatedDetektTypes)
        committed.from(committedDetektTypes)
        fix.set("./gradlew :core-lexicon:generateLexiconDetektTypes")
        marker.set(layout.buildDirectory.file("checkGeneratedLexiconTypes/ok"))
    }

addToCheck(checkGeneratedLexiconTypes)

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The upstream lexicons and the base types (dev/module-boundaries), which ours are built on.
            api(projects.coreLexiconAtproto)
            // @Immutable on the view models the UI renders. Annotation-only, so harmless on the AppView classpath.
            api(libs.compose.runtime.annotation)
            // Goal periods (app/Goals.kt): calendar weeks, months and years, which the AppView and clients must agree on.
            api(libs.kotlinx.datetime)
            api(libs.kotlinx.serialization.json)
            // Route names compared without accents (app/Climbing.kt's normalizedName): Unicode normalization on every target.
            implementation(libs.normalize)
        }
        // The drift check (LexiconMirrorTest, dev/lexicon-mirror) compares the lexicons with this module's types.
        jvmTest.dependencies { implementation(projects.toolsLexicon) }
    }
}

// The drift check reads the lexicons and the overrides file, so a change to either reruns the JVM tests.
tasks.named<Test>("jvmTest") {
    inputs.dir(rootDir.resolve("lexicons")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("lexicons")
    inputs.file("lexicon-overrides.json").withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("overrides")
    inputs.file("../lexicon-atproto/lexicon-overrides.json").withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("upstream")
}
