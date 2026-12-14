plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.metro)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreLocation)
            api(libs.kotlinx.coroutines.core)

            implementation(projects.coreCoroutines)
        }
        // Bluetooth only on the phones, which record; desktop and web bind UnsupportedSensorHub (nonMobileMain).
        mobileMain.dependencies { implementation(libs.kable.core) }
        androidMain.dependencies { implementation(libs.androidx.core) }
    }
}
