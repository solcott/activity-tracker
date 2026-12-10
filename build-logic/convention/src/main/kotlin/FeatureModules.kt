import org.gradle.api.Project

/** A feature's three modules (`feature/<name>/{api,presenter,ui}`), by the suffix of their paths. */
enum class FeatureModuleKind(val suffix: String) {
    API(API_SUFFIX),
    PRESENTER(PRESENTER_SUFFIX),
    UI(UI_SUFFIX),
}

internal const val FEATURE_PREFIX = ":feature-"

/** `:feature-search-presenter` -> `search`. */
internal fun featureName(path: String, kind: FeatureModuleKind): String = path.removePrefix(FEATURE_PREFIX).removeSuffix(kind.suffix)

/** The paths among [projectPaths] of every feature's module of [kind], sorted, leaving out the features named in [except]. */
internal fun featureModulePaths(projectPaths: Iterable<String>, kind: FeatureModuleKind, except: Set<String> = emptySet()): List<String> =
    projectPaths.filter { it.startsWith(FEATURE_PREFIX) && it.endsWith(kind.suffix) && featureName(it, kind) !in except }.sorted()

/**
 * The paths of this build's feature modules of [kind] (`:feature-<name>-<kind>`), for a module script to depend on every feature's modules
 * of one kind: `featureModules(PRESENTER).forEach { implementation(project(it)) }`. From the build's own module list, so a new feature
 * needs no line in the app shells, the graphs or the samples. [except] names features (`feedfilter`) to leave out. Only reads the module
 * paths `settings.gradle.kts` includes, at configuration time.
 */
fun Project.featureModules(kind: FeatureModuleKind, except: Set<String> = emptySet()): List<String> {
    val all = featureModulePaths(rootProject.childProjects.values.map { it.path }, kind)
    val unknown = except - all.map { featureName(it, kind) }.toSet()
    require(unknown.isEmpty()) { "$path leaves out features that have no ${kind.suffix} module: $unknown" }
    return all.filter { featureName(it, kind) !in except }
}
