plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

// Signing in and out, the stored OAuth session and the secret cipher that protects it, and the account's own runner
// (dev/module-boundaries): a
// bottom layer of :core-data's domains, which names no other domain. What a sign-out must clean up or ask about is contributed into it
// (AccountCleanup, PendingWorkCheck, SignInRedirect), and :core-data exposes this module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreDataBase)
            api(projects.coreLocation)

            implementation(libs.compose.runtime.annotation)
            implementation(libs.kotlinx.datetime)
        }
        nonWebMain.dependencies { implementation(libs.cryptography.core) }
        // The desktop app's secret key lives in the OS credential store (DesktopSecretCipher).
        jvmMain.dependencies { implementation(libs.java.keyring) }
        commonTest.dependencies {
            implementation(libs.kermit.test)
            implementation(libs.ktor.client.mock)
            implementation(libs.turbine)
        }
    }
}
