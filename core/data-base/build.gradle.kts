plugins {
    id("activitytracker.kmp.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.metro)
}

// The data layer's shared plumbing (dev/module-boundaries): the Room database, the outbox to the PDS, the signed-in session's clients, and
// the helpers that read and write the athlete's own records and spaces. It names no domain: :core-data's repositories contribute what
// they add (operation kinds, discard handlers), and :core-data exposes this module to its dependents.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.coreAtproto)
            api(projects.coreModel)
            api(libs.dataresult)
            // Page, which paged reads return.
            api(libs.dataresult.uistate)
            // Logger, which AtprotoBindings provides and every repository takes.
            api(libs.kermit)
            api(libs.room.runtime)

            implementation(libs.compose.runtime.annotation)
            implementation(libs.kotlin.retry)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.io.core)
            implementation(libs.kotlinx.serialization.json.io)
        }
        nonWebMain { dependencies { implementation(libs.sqlite.bundled) } }
        wasmJsMain.dependencies { implementation(projects.webSqliteWorker) }
    }
}

dependencies { listOf("kspAndroid", "kspJvm", "kspIosArm64", "kspIosSimulatorArm64", "kspWasmJs").forEach { add(it, libs.room.compiler) } }

room3 { schemaDirectory(layout.projectDirectory.dir("schemas")) }

// Each platform target's Room run must generate AppDatabaseConstructor, the actual for the commonMain expect. A run that generated
// nothing once succeeded and was stored in the build cache, so every later compileAndroidMain restored it and failed with
// NO_ACTUAL_FOR_EXPECT. Failing such a run keeps it out of the cache, and the next build runs KSP again.
val roomKspTasks = setOf("kspAndroidMain", "kspKotlinJvm", "kspKotlinIosArm64", "kspKotlinIosSimulatorArm64", "kspKotlinWasmJs")

tasks
    .named { it in roomKspTasks }
    .configureEach {
        val generated = outputs.files
        val taskName = name
        doLast {
            check(generated.asFileTree.any { it.name == "AppDatabaseConstructor.kt" }) {
                "$taskName generated no AppDatabaseConstructor; rerun with --rerun --no-build-cache"
            }
        }
    }
