import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.plugins.JavaBasePlugin
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register

const val CHECK_MODULE_BOUNDARIES_TASK_NAME = "checkModuleBoundaries"

internal const val API_SUFFIX = "-api"
internal const val PRESENTER_SUFFIX = "-presenter"
internal const val UI_SUFFIX = "-ui"
internal const val APP_COMMON_API = ":app-common-api"
internal const val APP_COMMON_PRESENTER = ":app-common-presenter"
internal const val APP_COMMON_PRESENTER_TESTING = ":app-common-presenter-testing"
internal const val APP_COMMON_UI = ":app-common-ui"
internal const val APP_FIXTURES = ":app-fixtures"
internal const val APP_HOST = ":app-host"
internal const val APP_LINKS = ":app-links"
internal const val UI_DESIGNSYSTEM = ":ui-designsystem"
internal const val UI_RESOURCES = ":ui-resources"
internal const val CORE_DATA = ":core-data"
internal const val CORE_DATA_BASE = ":core-data-base"
internal const val CORE_DATA_FEEDSTATE = ":core-data-feedstate"
internal const val CORE_DATA_AUTH = ":core-data-auth"
internal const val CORE_DATA_MODERATION = ":core-data-moderation"
internal const val CORE_DATA_RECORDING = ":core-data-recording"
internal const val CORE_DATA_ACTIVITY = ":core-data-activity"
internal const val CORE_DATA_AMENITIES = ":core-data-amenities"
internal const val CORE_DATA_FEED = ":core-data-feed"
internal const val CORE_DATA_PROFILE = ":core-data-profile"
internal const val CORE_DATA_UNITS = ":core-data-units"
internal const val CORE_DATA_CLUBS = ":core-data-clubs"
internal const val CORE_DATA_SITES = ":core-data-sites"
internal const val CORE_DATA_EXPORT = ":core-data-export"
internal const val CORE_DATA_GEAR = ":core-data-gear"
internal const val CORE_DATA_GOALS = ":core-data-goals"
internal const val CORE_DATA_IMPORTSAVE = ":core-data-importsave"
internal const val CORE_DATA_INBOX = ":core-data-inbox"
internal const val CORE_DATA_INVITES = ":core-data-invites"
internal const val CORE_DATA_SEGMENTS = ":core-data-segments"
internal const val CORE_DATA_SPORT = ":core-data-sport"
internal const val CORE_MODEL = ":core-model"
internal const val CORE_ATPROTO = ":core-atproto"
internal const val CORE_LEXICON_ATPROTO = ":core-lexicon-atproto"

/**
 * The data layer's modules by layer, from the bottom (dev/module-boundaries): the shared plumbing, the bottom layer of the domains, one
 * domain per module above it (`units` beneath the nine independent domains, `goals` and `inbox` above them), and `:core-data`, which holds
 * no domain and exposes them all, on top. A data module depends only on modules of a lower layer, so none of them names its siblings or
 * anything above it.
 */
internal val DATA_MODULE_LAYERS: Map<String, Int> =
    mapOf(
        CORE_DATA_BASE to 1,
        CORE_DATA_FEEDSTATE to 2,
        CORE_DATA_AUTH to 2,
        CORE_DATA_MODERATION to 2,
        CORE_DATA_RECORDING to 2,
        CORE_DATA_ACTIVITY to 3,
        CORE_DATA_FEED to 4,
        CORE_DATA_PROFILE to 5,
        CORE_DATA_UNITS to 6,
        CORE_DATA_AMENITIES to 7,
        CORE_DATA_CLUBS to 7,
        CORE_DATA_SITES to 7,
        CORE_DATA_EXPORT to 7,
        CORE_DATA_GEAR to 7,
        CORE_DATA_IMPORTSAVE to 7,
        CORE_DATA_INVITES to 7,
        CORE_DATA_SEGMENTS to 7,
        CORE_DATA_SPORT to 7,
        CORE_DATA_GOALS to 8,
        CORE_DATA_INBOX to 8,
        CORE_DATA to Int.MAX_VALUE,
    )

/** The data layer: the domains' repositories and the plumbing they share. Kept off the same modules (dev/module-boundaries). */
internal val DATA_LAYER: Set<String> = DATA_MODULE_LAYERS.keys

/**
 * The modules that hold no app code, only atproto's and the upstream lexicons' (dev/module-boundaries): the upstream mirror and the client
 * on it, which may one day leave for a repository of their own. Each depends only on the others and [UPSTREAM_SHARED].
 */
internal val UPSTREAM_MODULES = setOf(CORE_LEXICON_ATPROTO, CORE_ATPROTO)

/**
 * Project modules the upstream ones may use besides each other, none holding app code: a dependency-free helper, and the lexicon tooling
 * whose drift check the mirror's tests run.
 */
internal val UPSTREAM_SHARED = setOf(":core-coroutines", ":tools-lexicon")

/** The only project modules the pure models (`:core-model`) may declare: no data layer, atproto client or sensors. */
internal val CORE_MODEL_DEPENDENCIES = setOf(":core-coroutines", ":core-lexicon", ":core-activityfile", ":core-location")

/** Library groups `:core-model` may not declare (Room and its SQLite driver, Ktor, Metro): it holds no storage, network or injection. */
private val CORE_MODEL_FORBIDDEN_GROUPS = setOf("androidx.room", "androidx.room3", "androidx.sqlite", "io.ktor", "dev.zacsweers.metro")

/** What a client module holds, read from its path alone (dev/module-boundaries). */
internal enum class ModuleKind {
    /** Screens, States, Events and shared contracts: `-api` modules. */
    Api,
    /** Presenters and their helpers: `-presenter` modules and `:app-common-presenter(-testing)`. */
    Presenter,
    /** Compose UI: `-ui` modules and the `:ui-*` modules (design system, resources). */
    Ui,
    /** Everything else (data, fixtures, the apps), which these rules don't restrict. */
    Other;

    companion object {
        fun of(path: String): ModuleKind =
            when {
                path.endsWith(API_SUFFIX) -> Api
                path.endsWith(PRESENTER_SUFFIX) || path == APP_COMMON_PRESENTER_TESTING -> Presenter
                path.endsWith(UI_SUFFIX) || path.startsWith(":ui-") -> Ui
                else -> Other
            }
    }
}

/** `:feature-search-ui` -> `search`; null for modules outside `feature/`. */
internal fun featureOf(path: String): String? =
    path.takeIf { it.startsWith(":feature-") }?.removePrefix(":feature-")?.substringBeforeLast('-')

/** Why [from] may not depend on [to], or null when it may. */
internal fun boundaryViolation(from: String, to: String): String? {
    val fromKind = ModuleKind.of(from)
    val toKind = ModuleKind.of(to)
    val fromFeature = featureOf(from)
    val toFeature = featureOf(to)
    return when {
        from.startsWith(":ui-") && to in DATA_LAYER -> "design-system modules depend on :core-model, never on the data layer ($to)"
        // The plumbing names no domain, and each domain module names only the layers below it (dev/module-boundaries).
        from in DATA_MODULE_LAYERS &&
            to in DATA_MODULE_LAYERS &&
            from != to &&
            DATA_MODULE_LAYERS.getValue(to) >= DATA_MODULE_LAYERS.getValue(from) ->
            "$from never depends on $to: a data module depends only on the layers below it"
        from in UPSTREAM_MODULES && to !in UPSTREAM_MODULES && to !in UPSTREAM_SHARED ->
            "$from holds no app code: it depends only on ${(UPSTREAM_MODULES + UPSTREAM_SHARED - from).sorted().joinToString()}"
        from == CORE_MODEL && to !in CORE_MODEL_DEPENDENCIES ->
            "$CORE_MODEL depends only on ${CORE_MODEL_DEPENDENCIES.sorted().joinToString()}"
        fromKind == ModuleKind.Presenter && toKind == ModuleKind.Ui -> "presenter modules never depend on UI modules"
        fromKind == ModuleKind.Ui && toKind == ModuleKind.Presenter -> "UI modules never depend on presenter modules"
        // A contract carries values, never the code that loads them: its types are in :core-model (dev/module-boundaries).
        fromKind == ModuleKind.Api && (to in DATA_LAYER || to == CORE_ATPROTO) ->
            "API modules never depend on the data layer or the atproto client: their types are in $CORE_MODEL"
        fromKind == ModuleKind.Api && toKind != ModuleKind.Api && !to.startsWith(":core-") ->
            "API modules depend only on other API modules, the shared contracts and :core-*"
        // The host runs presenters it is handed by the app's graph, so it needs no presenter module, and it draws nothing.
        from == APP_HOST && toKind != ModuleKind.Api && !to.startsWith(":core-") && to != APP_LINKS ->
            "the presenter host depends only on API modules, the shared contracts, :app-links and :core-*"
        // The link grammar (ui/deep-links) names screens and parses URLs before any graph exists: contracts alone.
        from == APP_LINKS && toKind != ModuleKind.Api && !to.startsWith(":core-") ->
            "the link module depends only on API modules, the shared contracts and :core-*"
        toFeature != null && fromFeature != toFeature && toKind != ModuleKind.Api && from !in APP_SHELLS ->
            "features depend on another feature only through its API module"
        else -> null
    }
}

/** Why [from] may not declare the library [coordinates] (`group:name`), or null when it may. */
internal fun libraryViolation(from: String, coordinates: String): String? =
    if (from == CORE_MODEL && coordinates.substringBefore(':') in CORE_MODEL_FORBIDDEN_GROUPS) {
        "$CORE_MODEL holds no storage, network access or dependency injection"
    } else {
        null
    }

/**
 * Registers [CHECK_MODULE_BOUNDARIES_TASK_NAME] and wires it into `check`: fails when this module declares a project dependency that
 * [boundaryViolation] forbids, or a library [libraryViolation] forbids. Declared dependencies only (not the resolved graph), so it's cheap
 * and needs no resolution; a transitive violation is still caught at the module that declares the forbidden edge.
 */
internal fun Project.configureModuleBoundaries() {
    val declaring = provider {
        configurations.filter { configuration -> DECLARING_CONFIGURATIONS.any { configuration.name.endsWith(it, ignoreCase = true) } }
    }
    val declared = declaring.map { all ->
        all.flatMap { it.dependencies.withType(ProjectDependency::class.java) }.map { it.path }.distinct().sorted()
    }
    val libraries = declaring.map { all ->
        all.flatMap { it.dependencies.withType(ExternalModuleDependency::class.java) }.map { "${it.group}:${it.name}" }.distinct().sorted()
    }
    val projectPath = path
    val check =
        tasks.register<CheckModuleBoundaries>(CHECK_MODULE_BOUNDARIES_TASK_NAME) {
            group = JavaBasePlugin.VERIFICATION_GROUP
            description = "Fails when this module depends on a module the dev/module-boundaries rules forbid."
            modulePath.set(projectPath)
            dependencyPaths.set(declared)
            libraryCoordinates.set(libraries)
            marker.set(layout.buildDirectory.file("moduleBoundaries/check.txt"))
        }
    addToCheck(check)
}

/**
 * The apps, which depend on every feature's presenter and UI modules so their Metro graphs aggregate the factories, and `:app-graph`, which
 * declares the iOS graph and so depends on every presenter (never a UI: `checkIosDependencies` refuses one on iOS).
 */
private val APP_SHELLS = setOf(":composeApp", ":androidApp", ":webApp", ":desktopApp", ":app-graph")

private val DECLARING_CONFIGURATIONS = listOf("api", "implementation", "compileOnly", "runtimeOnly")

@CacheableTask
abstract class CheckModuleBoundaries : DefaultTask() {
    @get:Input abstract val modulePath: Property<String>

    @get:Input abstract val dependencyPaths: ListProperty<String>

    /** The declared libraries, as `group:name`. */
    @get:Input abstract val libraryCoordinates: ListProperty<String>

    @get:OutputFile abstract val marker: RegularFileProperty

    @TaskAction
    fun check() {
        val from = modulePath.get()
        val violations =
            dependencyPaths.get().mapNotNull { to -> boundaryViolation(from, to)?.let { "$from -> $to: $it" } } +
                libraryCoordinates.get().mapNotNull { library -> libraryViolation(from, library)?.let { "$from -> $library: $it" } }
        if (violations.isNotEmpty()) {
            throw GradleException("Module boundary violations (dev/module-boundaries):\n" + violations.joinToString("\n") { "  $it" })
        }
        marker.get().asFile.writeText("ok\n")
    }
}
