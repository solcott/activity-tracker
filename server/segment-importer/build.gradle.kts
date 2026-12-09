plugins {
    id("activitytracker.kotlin.jvm")
    alias(libs.plugins.kotlin.serialization)
    application
    id("activitytracker.native.oauth")
}

// Turns public trail data into candidate segments (segments/trail-candidates), outside the AppView, which stays an indexer.
application { mainClass.set("io.github.solcott.activitytracker.segmentimporter.MainKt") }

// Relative paths in --args resolve from the repo root, where an operator runs ./gradlew. The service account's settings come from the
// environment, filled from docker/.env when unset there, as the AppView's are; read at execution, not during configuration. Calling the
// local AppView with no APPVIEW_DID set, the importer takes the DID that AppView's own run task gives it: its public URL's host (the device
// host's AppView sibling in device mode), so service-auth tokens carry the audience it checks.
tasks.named<JavaExec>(ApplicationPlugin.TASK_RUN_NAME) {
    val dockerEnv = rootDir.resolve("docker/.env")
    val appViewPublicUrl = nativeOAuth.effectiveAppviewPublicUrl
    workingDir = rootDir
    doFirst {
        with(this as JavaExec) {
            // The JVM's default heap is a quarter of the machine's memory; a large region may need more (README, Memory).
            System.getenv("SEGMENT_IMPORTER_HEAP")?.takeIf(String::isNotBlank)?.let { maxHeapSize = it }
            val lines = dockerEnv.takeIf { it.isFile }?.readLines()?.map(String::trim).orEmpty()
            for (key in
                listOf(
                    "SEGMENT_IMPORTER_IDENTIFIER",
                    "SEGMENT_IMPORTER_PASSWORD",
                    "SEGMENT_IMPORTER_PDS_URL",
                    "SEGMENT_IMPORTER_COMMITS_PER_HOUR",
                    "APPVIEW_URL",
                    "APPVIEW_DID",
                )) {
                if (key in environment) continue
                lines.firstOrNull { it.startsWith("$key=") }?.substringAfter('=')?.takeIf(String::isNotBlank)?.let { environment(key, it) }
            }
            if ("APPVIEW_URL" !in environment && "APPVIEW_DID" !in environment) {
                appViewPublicUrl.orNull?.let { url ->
                    environment("APPVIEW_DID", "did:web:" + url.substringAfter("://").substringBefore('/').replace(":", "%3A"))
                }
            }
        }
    }
}

dependencies {
    // XRPC on Ktor and service auth for the AppView: `stage` and `publish` act as the importer's service account.
    implementation(projects.coreAtproto)
    // Sport groups and segment sources.
    implementation(projects.coreLexicon)
    // Segment geometry (polyline encoding, length, the duplicate test, cells) and simplification, shared with the AppView.
    implementation(projects.coreLocation)
    // Terrain tiles, read as the AppView reads them, to name two-way trails by their climb (segments/segment-direction).
    implementation(projects.serverTerrain)
    // The mapping files' status block and licence allow-list, checked as the AppView checks them (segments/official-trail-status).
    implementation(projects.serverTrailDatasets)
    // A trail's official description, its HTML turned into plain text (segments/path-media).
    // The command line: its subcommands, flags and their checks.
    implementation(libs.clikt)
    implementation(libs.jsoup)
    // Spatial indexes (STR-tree, quadtree) that find nearby stretches, paths and candidates before the exact distance tests.
    implementation(libs.jts.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.client.cio)
    implementation(libs.osmpbf)
    // Agency datasets' GeoJSON line geometries.
    implementation(libs.spatialk.geojson)
    // A trail's official photo turned upright by its EXIF orientation, scaled and re-encoded with no metadata (segments/path-media).
    implementation(libs.thumbnailator)
    // Ktor's and core-atproto's logs go through SLF4J; warnings only, so a command prints just its own summary.
    runtimeOnly(libs.logback)

    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
}
