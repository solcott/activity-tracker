plugins {
    id("activitytracker.kotlin.jvm")
    alias(libs.plugins.kotlin.serialization)
}

// What a mapped trail dataset's mapping file says about its live status (segments/official-trail-status), shared by the segment importer,
// which checks mapping files, and the AppView, which polls the status they name, so both accept and refuse the same files.
dependencies {
    implementation(libs.kotlinx.serialization.json)

    testImplementation(kotlin("test"))
}
