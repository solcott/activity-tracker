plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
}

/*
 * The lexicons this app shares with the rest of the Atmosphere (dev/module-boundaries): the base types (`Did`, `AtUri`, `Tid`, `AtJson`,
 * the XRPC descriptors), the hand-written `com.atproto.*` and `app.bsky.*` readers, and the generated `community.lexicon`, `org.atgrp` and
 * `space.for-my` namespaces. It depends on no app module, so it can move to a repository of its own; `:core-lexicon` builds ours on it.
 */
registerLexiconModels()

kotlin {
    sourceSets {
        commonMain.dependencies {
            // @Immutable on the identifiers the UI renders. Annotation-only, so harmless on the AppView classpath.
            api(libs.compose.runtime.annotation)
            api(libs.kotlinx.serialization.json)
            // The record validator's schemas ship deflated (SchemaJson); the web bundle has it already for activity files.
            implementation(libs.kmp.zlib)
        }
        // The drift check (LexiconMirrorTest, dev/lexicon-mirror) compares the upstream lexicons with this module's types.
        jvmTest.dependencies { implementation(projects.toolsLexicon) }
    }
}

// The drift check reads the lexicons and the overrides file, so a change to either reruns the JVM tests.
tasks.named<Test>("jvmTest") {
    inputs.dir(rootDir.resolve("lexicons")).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("lexicons")
    inputs.file("lexicon-overrides.json").withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("overrides")
}
