plugins {
    id("activitytracker.kotlin.jvm")
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.metro)
}

// MapLibre's desktop renderer loads its native library through the FFM API. Declared before use: script vals initialize in order.
val maplibreJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")

// Compose 1.13's synchronous live resize: Metal on macOS and Direct3D on Windows draw each frame of a window resize in step with it,
// so the edges don't stutter or flash white. It needs the Compose content to fill the whole window, which the app's does.
val smoothResizeJvmArgs =
    listOf("-Dskiko.rendering.macos.metalSynchronousLiveResize=true", "-Dskiko.rendering.windows.direct3DSynchronousLiveResize=true")

// Desktop application shell (the JVM counterpart of :androidApp / :webApp): owns the Metro graph, main() and the OAuth loopback
// listener. Shared UI and JVM actuals live in :composeApp. Mostly a dev target: run it with hot reload (`hotRun --auto`).
dependencies {
    // The graph is generated here, so every module that contributes bindings must be on the classpath.
    // GearChoices, which the record, import and edit presenters inject.
    implementation(projects.appCommonPresenter)
    // The place-name sheet's UI factory.
    implementation(projects.appCommonUi)
    implementation(projects.composeApp)
    implementation(projects.coreData)
    implementation(projects.coreLocation)
    implementation(projects.featureClubPresenter)
    implementation(projects.featureClubUi)
    implementation(projects.featureCommentsPresenter)
    implementation(projects.featureCommentsUi)
    implementation(projects.featureDetailPresenter)
    implementation(projects.featureDetailUi)
    implementation(projects.featureDivesitePresenter)
    implementation(projects.featureDivesiteUi)
    implementation(projects.featureEditPresenter)
    implementation(projects.featureEditUi)
    implementation(projects.featureFeedPresenter)
    implementation(projects.featureFeedUi)
    implementation(projects.featureFeedfilterPresenter)
    implementation(projects.featureFeedfilterUi)
    implementation(projects.featureGearPresenter)
    implementation(projects.featureGearUi)
    implementation(projects.featureInboxPresenter)
    implementation(projects.featureInboxUi)
    implementation(projects.featureInvitesPresenter)
    implementation(projects.featureInvitesUi)
    implementation(projects.featureLoginPresenter)
    implementation(projects.featureLoginUi)
    implementation(projects.featureMapPresenter)
    implementation(projects.featureMapUi)
    implementation(projects.featureMediaPresenter)
    implementation(projects.featureMediaUi)
    implementation(projects.featureModerationPresenter)
    implementation(projects.featureModerationUi)
    implementation(projects.featurePostPresenter)
    implementation(projects.featurePostUi)
    implementation(projects.featureProfilePresenter)
    implementation(projects.featureProfileUi)
    implementation(projects.featureRecordPresenter)
    implementation(projects.featureRecordUi)
    implementation(projects.featureReportPresenter)
    implementation(projects.featureReportUi)
    implementation(projects.featureSearchPresenter)
    implementation(projects.featureSearchUi)
    implementation(projects.featureSegmentPresenter)
    implementation(projects.featureSegmentUi)
    implementation(projects.featureSensorsPresenter)
    implementation(projects.featureSensorsUi)
    implementation(projects.featureSettingsPresenter)
    implementation(projects.featureSettingsUi)
    implementation(projects.featureTrimPresenter)
    implementation(projects.featureTrimUi)
    implementation(projects.featureUploadsPresenter)
    implementation(projects.featureUploadsUi)
    implementation(projects.uiResources)
    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.runtime)
    implementation(libs.compose.ui)
    implementation(libs.dbus.java.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.utils)
    implementation(libs.maplibre.compose)

    runtimeOnly(libs.dbus.java.transport.native.unixsocket)
    runtimeOnly(maplibreDesktopRuntime())

    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
}

compose.desktop {
    application {
        mainClass = "io.github.solcott.activitytracker.desktop.MainKt"
        jvmArgs += maplibreJvmArgs + smoothResizeJvmArgs
    }
}

// macOS location for map browse (segments/segment-browse): Location Services answers only an app bundle that says why it wants the
// location, so `DesktopPlaceLocator` launches this small Swift helper app, which run and hotRun name in a system property. Built only
// on macOS hosts (it needs swiftc and codesign); elsewhere the desktop app asks Windows' or Linux's own service instead. Ad-hoc signed,
// and rebuilt only when its sources change, so macOS keeps the athlete's grant across builds.
val macLocationHelperSources = layout.projectDirectory.dir("src/macosHelper")
val macLocationHelperApp = layout.buildDirectory.dir("macosHelper/ActivityTrackerLocation.app")
val macLocationHelper =
    if (System.getProperty("os.name").lowercase().startsWith("mac")) {
        tasks.register<Exec>("buildMacLocationHelper") {
            description = "Builds the macOS location helper app the desktop app launches for map browse."
            inputs.dir(macLocationHelperSources)
            outputs.dir(macLocationHelperApp)
            val sources = macLocationHelperSources.asFile.path
            val app = macLocationHelperApp.get().asFile.path
            commandLine(
                "/bin/sh",
                "-ec",
                """
                rm -rf "${'$'}2"; mkdir -p "${'$'}2/Contents/MacOS"
                cp "${'$'}1/Info.plist" "${'$'}2/Contents/Info.plist"
                xcrun swiftc -O -o "${'$'}2/Contents/MacOS/ActivityTrackerLocation" "${'$'}1/main.swift"
                codesign --force --sign - "${'$'}2"
                """
                    .trimIndent(),
                "build-helper",
                sources,
                app,
            )
        }
    } else {
        null
    }

// Compose Hot Reload launches through its own tasks (hotRun, hotRunAsync), not `run`, so configure both. `-PoauthPort=` moves the
// OAuth loopback listener off its default port, e.g. to run two instances.
tasks.withType<JavaExec>().configureEach {
    if (name.startsWith("hotRun")) jvmArgs(maplibreJvmArgs + smoothResizeJvmArgs) // `run` gets them from compose.desktop.application.
    if (name == "run" || name.startsWith("hotRun")) {
        providers.gradleProperty("oauthPort").orNull?.let { systemProperty("activitytracker.oauthPort", it) }
        if (macLocationHelper != null) {
            dependsOn(macLocationHelper)
            systemProperty("activitytracker.macLocationHelper", macLocationHelperApp.get().asFile.path)
        }
    }
}

/** MapLibre's native renderer for the OS building the app (like compose.desktop.currentOs): Metal on macOS, Vulkan elsewhere. */
fun maplibreDesktopRuntime(): String {
    val os = System.getProperty("os.name").lowercase()
    val arch = if (System.getProperty("os.arch") in setOf("aarch64", "arm64")) "arm64" else "x64"
    val platform =
        when {
            os.startsWith("mac") -> "metal-macos-arm64"
            os.startsWith("windows") -> "vulkan-windows-$arch"
            else -> "vulkan-linux-$arch"
        }
    return "org.maplibre.compose:maplibre-compose-runtime-$platform:${libs.versions.maplibreCompose.get()}"
}
