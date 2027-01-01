plugins {
    id("activitytracker.kotlin.jvm")
    alias(libs.plugins.kotlin.serialization)
    application
    id("activitytracker.native.oauth")
}

application {
    mainClass.set("io.github.solcott.activitytracker.appview.ApplicationKt")
    // Link previews and photo thumbnails draw with AWT, which otherwise takes a macOS Dock icon for as long as the AppView runs.
    applicationDefaultJvmArgs = listOf("-Djava.awt.headless=true")
}

// What link previews draw and say with (feed/link-previews): the apps' strings, for sport names, and Inter, copied from :ui-resources
// so the AppView names a sport, sets type and draws a sport's icon as the apps do, without a second copy committed.
val previewResources: TaskProvider<Sync> =
    tasks.register<Sync>("previewResources") {
        description = "Copies the apps' strings and Inter into the AppView's resources for link previews."
        from(rootDir.resolve("ui/resources/src/commonMain/composeResources/values/strings.xml")) { into("preview") }
        from(rootDir.resolve("ui/resources/src/nonMobileMain/composeResources/font")) {
            include("inter_regular.ttf", "inter_medium.ttf", "inter_semibold.ttf")
            into("preview/font")
        }
        // The sports' Material Symbols, which a card with no route draws (SportIconNames names them).
        from(rootDir.resolve("ui/resources/src/commonMain/composeResources/drawable")) { into("preview/drawable") }
        into(layout.buildDirectory.dir("generated/preview-resources"))
    }

sourceSets.main { resources.srcDir(previewResources) }

// Every test starts its own H2 database and Flyway run, which the TestH2 rule drops afterwards, so the whole suite ends holding some
// 200 MB. If it outgrows this, look for what the tests keep before raising it.
tasks.test {
    maxHeapSize = "1g"
    // Always H2, also in a shell that has it set for postgresTest.
    environment("TEST_POSTGRES_URL", "")
}

// The same tests on a real PostgreSQL (TestH2), which H2 only imitates: its planner settings, locks, driver types and vendor migrations.
// Needs a server, so `check` doesn't run it; CI's `postgres` job does.
tasks.register<Test>("postgresTest") {
    group = "verification"
    description =
        "Runs the AppView's tests on the PostgreSQL at TEST_POSTGRES_URL, each in a database of its own that it drops (never run by check)."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    maxHeapSize = "1g"
    // Every test has its own database, so they can run side by side; Gradle caps this at its own worker count (2 in CI).
    maxParallelForks = 4
    val url = providers.environmentVariable("TEST_POSTGRES_URL")
    inputs.property("url", url).optional(true)
    doFirst {
        require(url.orNull.orEmpty().startsWith("jdbc:postgresql:")) {
            "Set TEST_POSTGRES_URL to a throwaway PostgreSQL (jdbc:postgresql://localhost:5441/postgres?user=…&password=…)."
        }
    }
}

// The read-path load harness (docs/perf/appview-read-path.md): seeds a throwaway PostgreSQL at scale and times the real routes against it.
// Its own source set and task, so neither `test` nor `check` runs it. It reuses the test helpers (TestAccountKey) and sees main's
// internals.
val loadTest: SourceSet =
    sourceSets.create("loadTest") {
        compileClasspath += sourceSets.main.get().output + sourceSets.test.get().output
        runtimeClasspath += sourceSets.main.get().output + sourceSets.test.get().output
    }

configurations[loadTest.implementationConfigurationName].extendsFrom(configurations.testImplementation.get())

configurations[loadTest.runtimeOnlyConfigurationName].extendsFrom(configurations.testRuntimeOnly.get())

kotlin.target.compilations.named(loadTest.name) { associateWith(kotlin.target.compilations.getByName("main")) }

tasks.register<JavaExec>("loadTest") {
    group = "verification"
    description =
        "Seeds the PostgreSQL at LOADTEST_JDBC_URL and times the AppView's read routes against it (never run by check). " +
            "LOADTEST_SKIP_SEED=true reuses a seeded database; LOADTEST_* sizes in LoadTestConfig."
    classpath = loadTest.runtimeClasspath
    mainClass.set("io.github.solcott.activitytracker.appview.loadtest.LoadTestKt")
    workingDir = rootDir
    maxHeapSize = "4g"
    systemProperty("java.awt.headless", "true")
    val url = providers.environmentVariable("LOADTEST_JDBC_URL")
    doFirst {
        require(url.isPresent && url.get().startsWith("jdbc:postgresql:")) {
            "Set LOADTEST_JDBC_URL to a throwaway PostgreSQL (jdbc:postgresql://localhost:5440/appview); never the local stack's database."
        }
    }
}

tasks.register<JavaExec>("spaceSyncLoadTest") {
    group = "verification"
    description =
        "Times the space syncer on a backlog against a slow fake PDS, in the PostgreSQL at LOADTEST_JDBC_URL, whose schema it drops " +
            "(never run by check; docs/perf/space-sync.md)."
    classpath = loadTest.runtimeClasspath
    mainClass.set("io.github.solcott.activitytracker.appview.loadtest.SpaceSyncLoadTestKt")
    workingDir = rootDir
    maxHeapSize = "1g"
    systemProperty("java.awt.headless", "true")
    val url = providers.environmentVariable("LOADTEST_JDBC_URL")
    doFirst {
        require(url.isPresent && url.get().startsWith("jdbc:postgresql:")) {
            "Set LOADTEST_JDBC_URL to a throwaway PostgreSQL (jdbc:postgresql://localhost:5440/appview); never the local stack's database."
        }
    }
}

/**
 * The local-stack defaults the AppView runs with, as the variables to add to the environment it would otherwise get: real env vars win.
 * APPVIEW_PUBLIC_URL defaults to the URL the native apps were built with (the device host's AppView sibling in device mode, else the quick
 * tunnel's), so the AppView serves matching OAuth client metadata and that host is its DID. In device mode every client addresses it by
 * that DID; otherwise the web and desktop apps address it as did:web:localhost:<port>, which is also accepted via APPVIEW_EXTRA_AUDIENCES.
 * Called at execution, so neither the env nor the properties are read during configuration.
 */
fun localStackEnvironment(
    publicUrl: Provider<String>,
    deviceMode: Provider<Boolean>,
    webOrigin: Provider<String>,
    rootDir: File,
    dockerEnv: DockerEnv,
    permissionSets: Provider<Boolean>,
): (Map<String, String>) -> Map<String, String> = { current ->
    val added = linkedMapOf<String, String>()
    fun default(key: String, value: () -> String?) {
        if (key !in current && key !in added) value()?.let { added[key] = it }
    }
    fun fromDockerEnv(key: String): String? = dockerEnv[key]

    default("APPVIEW_PORT") { "8081" }
    default("APPVIEW_PUBLIC_URL") { publicUrl.orNull }
    if (("APPVIEW_PUBLIC_URL" in current || "APPVIEW_PUBLIC_URL" in added) && !deviceMode.get()) {
        default("APPVIEW_EXTRA_AUDIENCES") { "did:web:localhost%3A${current["APPVIEW_PORT"] ?: added["APPVIEW_PORT"]}" }
    }
    // The web dev server's tunnel in device mode (scripts/dev.sh), from which the web app signs in as the hosted web client
    // (auth/web-client).
    default("APPVIEW_WEB_ORIGINS") { webOrigin.orNull }
    // Whether its client metadata declares the app's permission sets, as the clients built here ask for them (auth/permission-sets).
    default("APPVIEW_PERMISSION_SETS") { permissionSets.get().toString() }
    // Every PDS and did:web on the local stack is localhost, which the AppView otherwise refuses (identity/outbound-requests).
    default("APPVIEW_ALLOW_PRIVATE_ADDRESSES") { "true" }
    // Every checkout and worktree migrates the local stack's one database, so another branch's migrations may be there.
    default("APPVIEW_SHARED_DEV_DATABASE") { "true" }
    // The signing key scripts/dev.sh generates into docker/.env, so the AppView can sync athletes' tier spaces.
    default("APPVIEW_SIGNING_KEY") { fromDockerEnv("APPVIEW_SIGNING_KEY") }
    // How many athletes make a proposed segment active, when docker/.env sets it.
    default("SEGMENT_ACTIVE_ATHLETES") { fromDockerEnv("SEGMENT_ACTIVE_ATHLETES") }
    // The segment importer's account and how many riders make a staged candidate ridden, when docker/.env sets them.
    for (key in listOf("SEGMENT_IMPORTER_DID", "SEGMENT_CANDIDATE_RIDERS")) default(key) { fromDockerEnv(key) }
    // What Android App Links and iOS Universal Links verify (ui/deep-links): the debug keystore's fingerprint and the Apple app id
    // scripts/dev.sh writes into docker/.env.
    for (key in listOf("ANDROID_CERT_SHA256", "APPLE_APP_IDS")) default(key) { fromDockerEnv(key) }
    // Terrain tiles scripts/terrain-fetch.sh writes into build/terrain, so segments get terrain elevation
    // (segments/segment-elevation).
    default("TERRAIN_TILES_DIR") { rootDir.resolve("build/terrain").takeIf { it.isDirectory }?.path }
    // Place search over the opt-in Photon profile, once docker/scripts/fetch-photon.sh has fetched its data (design D10).
    default("PLACE_SEARCH_PROVIDER") { "photon".takeIf { rootDir.resolve("build/photon/photon_data").isDirectory } }
    default("PHOTON_URL") { "http://localhost:2322" }
    // Club handles (.clubs.test) resolve only at the local group host (:2600), which DNS can't reach.
    default("HANDLE_RESOLVERS") { ".clubs.test=http://localhost:2600" }
    // The mapping files whose live trail status it polls (segments/official-trail-status), only when docker/.env names them, since
    // polling reads the land managers' real servers.
    default("TRAIL_DATASETS_DIR") { fromDockerEnv("TRAIL_DATASETS_DIR") }
    // Who may use the admin site (docker/scripts/setup-admin.sh; admin/admin-site).
    default("APPVIEW_ADMINS") { fromDockerEnv("APPVIEW_ADMINS") }
    // The internal metrics port and its address (dev/worker-telemetry), when docker/.env sets them.
    for (key in listOf("METRICS_PORT", "METRICS_HOST")) default(key) { fromDockerEnv(key) }
    // The AppView's account on the local Ozone's team (docker/scripts/setup-labeler.sh).
    for (key in listOf("APPVIEW_TRIAGE_DID", "APPVIEW_TRIAGE_PASSWORD")) default(key) { fromDockerEnv(key) }
    // The local Ozone's labeler account (docker/scripts/setup-labeler.sh), at the port compose publishes.
    if ("LABELER_DID" !in current) {
        fromDockerEnv("OZONE_SERVER_DID")?.let { did ->
            added["LABELER_DID"] = did
            default("LABELER_URL") { "http://localhost:3010" }
        }
    }
    added
}

/**
 * [localStackEnvironment] as this build is configured, for `run` and `localStackEnv` alike. Each takes it into a local val before its
 * action, so the action captures the result and not this script (the configuration cache).
 */
fun configuredLocalStackEnvironment(): (Map<String, String>) -> Map<String, String> =
    localStackEnvironment(
        nativeOAuth.effectiveAppviewPublicUrl,
        nativeOAuth.deviceMode,
        nativeOAuth.webOrigin,
        rootDir,
        nativeOAuth.dockerEnv,
        nativeOAuth.permissionSets,
    )

tasks.named<JavaExec>(ApplicationPlugin.TASK_RUN_NAME) {
    val localStack = configuredLocalStackEnvironment()
    workingDir = rootDir
    doFirst { with(this as JavaExec) { environment(localStack(environment.mapValues { it.value.toString() })) } }
}

// The same environment as a file, for scripts/run-appview.sh: it starts the installed distribution as a plain JVM, so no Gradle
// daemon stays busy for as long as the AppView runs. JAVA_HOME is the toolchain's, the JDK `run` would use.
tasks.register("localStackEnv") {
    description = "Writes the AppView's local-stack environment to build/local-stack/appview.env."
    val localStack = configuredLocalStackEnvironment()
    val javaHome = javaToolchains.launcherFor(java.toolchain).map { it.metadata.installationPath.asFile.path }
    val envFile = layout.buildDirectory.file("local-stack/appview.env")
    doNotTrackState("Reads the caller's environment and docker/.env")
    doLast {
        val variables = localStack(System.getenv()) + ("JAVA_HOME" to javaHome.get())
        envFile.get().asFile.apply {
            parentFile.mkdirs()
            writeText(variables.entries.joinToString("\n", postfix = "\n") { "${it.key}=${it.value}" })
            // It holds the signing key and the triage password from docker/.env.
            setReadable(false, false)
            setReadable(true, true)
        }
    }
}

dependencies {
    // Not used by a route yet: keeps the FIT parser proven on the server classpath for when the AppView reads activity files.
    implementation(projects.coreActivityfile)
    implementation(projects.coreAtproto)
    // Our lexicons; :core-atproto brings only the upstream ones (dev/module-boundaries).
    implementation(projects.coreLexicon)
    // Segment geometry and cells (SegmentGeometry, SegmentCells), shared with clients.
    implementation(projects.coreLocation)
    // The web sky's colours and ranges (SkyRanges, ShellPalette) that link preview cards draw, shared with the web shell.
    implementation(projects.coreModel)
    // Terrain tiles for segment elevation (segments/segment-elevation), shared with the segment importer.
    implementation(projects.serverTerrain)
    // Mapping files' status blocks, read as the importer checks them (segments/official-trail-status).
    implementation(projects.serverTrailDatasets)
    implementation(libs.bouncycastle)
    implementation(libs.caffeine)
    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.flyway.core)
    implementation(libs.flyway.postgresql)
    implementation(libs.hikari)
    // The admin site's htmx, served from the classpath (admin/admin-site).
    implementation(libs.htmx)
    // Club calendar feeds (clubs/club-events).
    implementation(libs.ical4j)
    // Reserved names' matching (identity/reserved-names): NFKC case folding and confusable skeletons.
    implementation(libs.icu4j)
    implementation(libs.ipaddress)
    // Decodes labelers' subscribeLabels frames (DAG-CBOR); the server only, clients never see CBOR.
    implementation(libs.jackson.dataformat.cbor)
    // Sport icons (Material Symbols' path data) as shapes for preview cards (feed/link-previews).
    implementation(libs.jsvg)
    // Land managers' boundaries hold a trail's whole line (clubs/organization-accounts), with no PostGIS on H2.
    implementation(libs.jts.core)
    implementation(libs.kermit)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.websockets)
    implementation(libs.ktor.serialization.json)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cors)
    implementation(libs.ktor.server.html.builder)
    implementation(libs.ktor.server.metrics.micrometer)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.rate.limit)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.logback)
    implementation(libs.micrometer.registry.prometheus)
    implementation(libs.postgresql)
    // Photo thumbnails (feed/photo-thumbnails): ImageIO reads WebP with TwelveMonkeys, Thumbnailator scales and writes JPEG or PNG.
    implementation(libs.thumbnailator)
    implementation(libs.twelvemonkeys.imageio.webp)

    testImplementation(libs.garmin.fit)
    testImplementation(libs.h2)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.ktor.server.test.host)
}
