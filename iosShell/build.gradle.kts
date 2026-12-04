plugins {
    kotlin("multiplatform")
    id("activitytracker.quality")
    // Exported to Swift whole: checkSwiftExportSources keeps its sources to what the export can carry.
    id("activitytracker.swift.contract")
}

// The Kotlin entry points iosApp's Swift calls, in signatures Swift export can carry: the presenter host, FitDecoder with its DTOs, and
// plain values. :iosExport exports this module to Swift; :app-graph, which does the work behind it, is not exported, because a Metro graph
// or a Compose runtime type in an exported API breaks the iOS build (dev/ios-swift-interop).
kotlin {
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        iosMain.dependencies {
            // api, so Swift sees the presenter host's types, which IosApp's signatures name.
            api(projects.appHost)
            // api, so Swift sees FitDecoder and the DTOs SwiftFitDecoder builds.
            api(projects.coreActivityfile)
            // api, so Swift sees ExportArchive, which IosApp.writeArchive takes from the Account page's state.
            api(projects.coreData)
            // api, so Swift sees ByteString, which IosApp.heldPhoto returns and Swift turns into Data (toNSData).
            api(libs.kotlinx.io.bytestring)

            // The iOS graph and host, and the background tasks.
            implementation(projects.appGraph)
            // Bluetooth state restoration, turned on at launch (record/sensors).
            implementation(projects.coreSensors)
            // EditProfileLimits, the avatar's size and quality.
            implementation(projects.featureProfileApi)
        }
    }
}
