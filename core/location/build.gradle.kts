plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.metro)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)

            implementation(projects.coreCoroutines)
            // @Immutable on GeoPoint, which a route map's state carries (RouteEnds). Annotation-only, so harmless on the AppView classpath.
            implementation(libs.compose.runtime.annotation)
            // Encoded polylines (TrackMath, SegmentGeometry), kept out of every public signature: this module is exported to Swift.
            implementation(libs.spatialk.polyline.encoding)
            // Map circles (TrackMath.circleRing), drawing only; likewise internal.
            implementation(libs.spatialk.turf)
            // The track blob's GPX (Gpx), likewise internal.
            implementation(libs.xmlutil.core)
        }
        androidMain.dependencies {
            implementation(libs.androidx.core)
            implementation(libs.play.services.location)
        }
    }
}
