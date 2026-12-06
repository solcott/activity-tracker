plugins {
    id("activitytracker.kotlin.jvm")
    alias(libs.plugins.kotlin.serialization)
}

// The lexicon JSON read as a model, the check that core/lexicon's Kotlin mirror matches it, and the generator that writes the mirror for
// the namespaces it generates (dev/lexicon-mirror). Build tooling only: nothing that ships depends on it.
dependencies {
    implementation(kotlin("reflect"))
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(kotlin("test"))
}
