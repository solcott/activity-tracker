plugins {
    id("activitytracker.kotlin.jvm")
    alias(libs.plugins.kotlin.serialization)
}

// What a mapped trail dataset's mapping file says about its live status (segments/official-trail-status), shared by the segment importer,
// which checks mapping files, and the AppView, which polls the status they name, so both accept and refuse the same files. Also the GeoJSON
// polygons both read and the importer writes for land managers' boundaries (clubs/organization-accounts).
dependencies {
    api(libs.jts.core)
    api(libs.kotlinx.serialization.json)
}

// DatasetLicensesTest reads the fetch scripts' allow-list.
tasks.test {
    inputs.file(rootDir.resolve("scripts/lib/datasets.sh")).withPropertyName("datasetsScript").withPathSensitivity(PathSensitivity.RELATIVE)
}
