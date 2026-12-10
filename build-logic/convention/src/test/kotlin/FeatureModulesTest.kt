import kotlin.test.Test
import kotlin.test.assertEquals

class FeatureModulesTest {
    private val paths =
        listOf(
            ":feature-search-ui",
            ":feature-feed-presenter",
            ":feature-search-presenter",
            ":feature-feedfilter-api",
            ":feature-search-api",
            ":app-common-presenter",
            ":app-common-api",
            ":feature-gear-list-api",
        )

    @Test
    fun `a kind's modules are every feature's with that suffix, sorted, and no shared module`() {
        assertEquals(listOf(":feature-feed-presenter", ":feature-search-presenter"), featureModulePaths(paths, FeatureModuleKind.PRESENTER))
        assertEquals(
            listOf(":feature-feedfilter-api", ":feature-gear-list-api", ":feature-search-api"),
            featureModulePaths(paths, FeatureModuleKind.API),
        )
    }

    @Test
    fun `features named as exceptions are left out by name`() {
        assertEquals(
            listOf(":feature-gear-list-api", ":feature-search-api"),
            featureModulePaths(paths, FeatureModuleKind.API, except = setOf("feedfilter")),
        )
        assertEquals("gear-list", featureName(":feature-gear-list-api", FeatureModuleKind.API))
    }
}
