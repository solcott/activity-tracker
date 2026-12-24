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

// Flat names (core/data -> :core-data) so Gradle doesn't synthesize empty :core, :app, :web and :server parent projects.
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
        "feature/explore/api",
        "feature/explore/presenter",
        "feature/explore/ui",
        "feature/search/api",
        "feature/search/presenter",
        "feature/search/ui",
        "feature/report/api",
        "feature/report/presenter",
        "feature/report/ui",
        "feature/sensors/api",
        "feature/sensors/presenter",
        "feature/sensors/ui",
        "feature/media/api",
        "feature/media/presenter",
        "feature/media/ui",
        "feature/feedfilter/api",
        "feature/feedfilter/presenter",
        "feature/feedfilter/ui",
        "feature/map/api",
        "feature/map/presenter",
        "feature/map/ui",
        "feature/moderation/api",
        "feature/moderation/presenter",
        "feature/moderation/ui",
        "feature/login/api",
        "feature/login/presenter",
        "feature/login/ui",
        "feature/gear/api",
        "feature/gear/presenter",
        "feature/gear/ui",
        "feature/goals/api",
        "feature/goals/presenter",
        "feature/goals/ui",
        "feature/site/api",
        "feature/site/presenter",
        "feature/site/ui",
        "feature/edit/api",
        "feature/edit/presenter",
        "feature/edit/ui",
        "feature/segment/api",
        "feature/segment/presenter",
        "feature/segment/ui",
        "feature/trim/api",
        "feature/trim/presenter",
        "feature/trim/ui",
        "feature/settings/api",
        "feature/settings/presenter",
        "feature/settings/ui",
        "feature/feed/api",
        "feature/feed/presenter",
        "feature/feed/ui",
        "feature/uploads/api",
        "feature/uploads/presenter",
        "feature/uploads/ui",
        "feature/profile/api",
        "feature/profile/presenter",
        "feature/profile/ui",
        "feature/record/api",
        "feature/record/presenter",
        "feature/record/ui",
        "feature/detail/api",
        "feature/detail/presenter",
        "feature/detail/ui",
        "feature/inbox/api",
        "feature/inbox/presenter",
        "feature/inbox/ui",
        "feature/onboarding/api",
        "feature/onboarding/presenter",
        "feature/onboarding/ui",
        "feature/invites/api",
        "feature/invites/presenter",
        "feature/invites/ui",
        "feature/club/api",
        "feature/club/presenter",
        "feature/club/ui",
        "feature/post/api",
        "feature/post/presenter",
        "feature/post/ui",
        "feature/comments/api",
        "feature/comments/presenter",
        "feature/comments/ui",
        "web/sqlite-worker",
        "server/appview",
        "server/segment-importer",
        "server/terrain",
        "server/trail-datasets",
    )
    .forEach { dir ->
        val path = ":" + dir.replace('/', '-')
        include(path)
        project(path).projectDir = file(dir)
    }
