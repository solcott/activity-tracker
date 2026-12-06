plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
}

// The generator (dev/lexicon-mirror), run from :tools-lexicon's runtime classpath.
val lexiconGenerator by configurations.creating { isCanBeConsumed = false }

dependencies { lexiconGenerator(projects.toolsLexicon) }

// Writes the Kotlin mirror of the namespaces lexicon-overrides.json marks generated; the rest of the mirror is hand-written.
val generateLexiconModels by
    tasks.registering(JavaExec::class) {
        group = "build"
        description = "Generates the Kotlin mirror of the generated lexicon namespaces from lexicons/ and lexicon-overrides.json."
        val lexicons = isolated.rootProject.projectDirectory.dir("lexicons")
        val overrides = layout.projectDirectory.file("lexicon-overrides.json")
        val output = layout.buildDirectory.dir("generated/lexicon/commonMain/kotlin")
        classpath = lexiconGenerator
        mainClass.set("io.github.solcott.activitytracker.tools.lexicon.GeneratorMainKt")
        inputs.dir(lexicons).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("lexicons")
        inputs.file(overrides).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("overrides")
        outputs.dir(output).withPropertyName("output")
        outputs.cacheIf { true }
        argumentProviders.add(
            CommandLineArgumentProvider {
                listOf(lexicons.asFile.absolutePath, overrides.asFile.absolutePath, output.get().asFile.absolutePath)
            },
        )
    }

kotlin {
    sourceSets {
        commonMain {
            kotlin.srcDir(generateLexiconModels.map { it.outputs.files.singleFile })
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
