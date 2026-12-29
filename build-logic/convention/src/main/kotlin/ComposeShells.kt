import org.gradle.api.Project

/**
 * What the Compose app shells with a module of their own share (`:desktopApp` and `:webApp`), added to [configuration]: the shared UI, the
 * modules their Metro graph must see, and the Compose libraries their entry points use. The graph is generated in the shell, so every
 * module that contributes bindings must be on its classpath, hence every feature's presenters and UIs. Call it in a module that already
 * applies the Compose plugin.
 */
fun Project.composeShell(configuration: String) {
    listOf(
            APP_COMMON_PRESENTER, // GearChoices, which the record, import and edit presenters inject.
            APP_COMMON_UI, // The place-name sheet's UI factory.
            ":composeApp",
            CORE_DATA,
            UI_RESOURCES,
            *featureModules(FeatureModuleKind.PRESENTER).toTypedArray(),
            *featureModules(FeatureModuleKind.UI).toTypedArray(),
        )
        .forEach { dependencies.add(configuration, dependencies.project(mapOf("path" to it))) }
    // Route maps (ActivityMap and the others in :app-common-ui) are MapLibre's.
    listOf("compose-components-resources", "compose-runtime", "compose-ui", "maplibre-compose").forEach {
        dependencies.add(configuration, libs.library(it))
    }
    allowZoomImageSkiko()
}
