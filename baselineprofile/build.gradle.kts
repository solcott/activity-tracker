plugins {
    id("activitytracker.android.test")
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "io.github.solcott.activitytracker.baselineprofile"
    targetProjectPath = ":androidApp"

    defaultConfig {
        // The journeys sign in as a local .test account (docker/scripts/create-account.sh), so the stack must be up (scripts/dev.sh).
        // Every local account's password is the example environment's, which is no secret.
        val env = providers.fileContents(isolated.rootProject.projectDirectory.file("docker/.env.example")).asText
        val password = env.map { text -> text.lineSequence().first { it.startsWith("TEST_ACCOUNT_PASSWORD=") }.substringAfter('=') }
        testInstrumentationRunnerArguments["accountHandle"] = providers.gradleProperty("baselineProfile.account").getOrElse("alice.test")
        testInstrumentationRunnerArguments["accountPassword"] = password.get()
    }
}

// The connected device or emulator (adb devices), not a Gradle-managed one: the journeys need the local stack and a browser to sign in.
baselineProfile { useConnectedDevices = true }

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.uiautomator)
}
