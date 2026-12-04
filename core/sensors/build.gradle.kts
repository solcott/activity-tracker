plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.metro)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreLocation)
            api(libs.kotlinx.coroutines.core)
        }
        // Bluetooth only on the phones, which record; desktop and web bind UnsupportedSensorHub (nonMobileMain).
        getByName("mobileMain").dependencies { implementation(libs.kable.core) }
        androidMain.dependencies { implementation(libs.androidx.core) }
    }
}
