@file:Suppress("UnstableApiUsage")

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        // Snapshots of io.github.solcott libraries (kmp-dataresult) from the Central Portal. Releases come from mavenCentral().
        maven("https://central.sonatype.com/repository/maven-snapshots/") {
            name = "MavenCentralSnapshots"
            mavenContent {
                snapshotsOnly()
                includeGroup("io.github.solcott")
            }
        }
    }
}

// A local kmp-dataresult checkout replaces the published artifacts when dataresult.dir (an absolute path, in
// ~/.gradle/gradle.properties) names it, so library changes build here without publishing.
providers.gradleProperty("dataresult.dir").orNull?.let(::file)?.takeIf { it.isDirectory }?.let { includeBuild(it) }

rootProject.name = "activity-tracker"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":composeApp", ":androidApp", ":baselineprofile", ":webApp", ":desktopApp", ":iosShell", ":iosExport", ":detekt-rules")

// Each feature is three modules: its contracts, presenters and UIs (feature/<name>/{api,presenter,ui}).
val features =
    listOf(
        "explore",
        "search",
        "report",
        "sensors",
        "media",
        "feedfilter",
        "map",
        "moderation",
        "login",
        "gear",
        "goals",
        "site",
        "edit",
        "segment",
        "trim",
        "settings",
        "feed",
        "uploads",
        "profile",
        "record",
        "detail",
        "inbox",
        "onboarding",
        "invites",
        "club",
        "post",
        "comments",
    )

// Flat names (core/data -> :core-data) so Gradle doesn't synthesize empty :core, :app, :web and :server parent projects.
val projectDirs =
    listOf(
        "core/coroutines",
        "core/lexicon",
        "core/lexicon-atproto",
        "tools/lexicon",
        "core/atproto",
        "core/location",
        "core/sensors",
        "core/activityfile",
        "core/model",
        "core/data",
        "core/data-activity",
        "core/data-amenities",
        "core/data-auth",
        "core/data-base",
        "core/data-clubs",
        "core/data-sites",
        "core/data-export",
        "core/data-feed",
        "core/data-feedstate",
        "core/data-gear",
        "core/data-goals",
        "core/data-importsave",
        "core/data-inbox",
        "core/data-invites",
        "core/data-moderation",
        "core/data-profile",
        "core/data-recording",
        "core/data-segments",
        "core/data-sport",
        "core/data-units",
        "core/textfield",
        "app/common/api",
        "app/common/presenter",
        "app/common/presenter-testing",
        "app/common/ui",
        "app/fixtures",
        "app/graph",
        "app/host",
        "app/links",
        "ui/designsystem",
        "ui/resources",
    ) +
        features.flatMap { name -> listOf("api", "presenter", "ui").map { "feature/$name/$it" } } +
        listOf(
            "web/sqlite-worker",
            "server/appview",
            "server/segment-importer",
            "server/terrain",
            "server/trail-datasets",
        )

projectDirs.forEach { dir ->
    val path = ":" + dir.replace('/', '-')
    include(path)
    project(path).projectDir = file(dir)
}
