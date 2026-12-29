package io.github.solcott.activitytracker.detekt

import dev.detekt.api.Config
import dev.detekt.test.TestConfig
import dev.detekt.test.lint
import dev.detekt.test.utils.compileContentForTest
import kotlin.test.Test
import kotlin.test.assertEquals

class NoCardSurfaceTest {
    private fun findings(body: String, config: Config = Config.empty, pkg: String = "app.gear"): Int =
        NoCardSurface(config)
            .lint(compileContentForTest("package io.github.solcott.activitytracker.$pkg\n\nfun GearUi() {\n$body\n}\n", "GearUi.kt"))
            .size

    @Test
    fun flagsCardsAndBorderedSurfaces() {
        assertEquals(3, findings("AppCard { }\nAppStripCard(items) { _, _ -> }\nSurface(border = BorderStroke(1.dp, line)) { }"))
    }

    @Test
    fun allowsGroupsTilesAndPlainSurfaces() {
        assertEquals(0, findings("AppGroup { }\nAppRowGroup(items) { _, _ -> }\nAppTile { }\nSurface(color = ground) { }"))
    }

    @Test
    fun allowsTheAdaptivePackageAndFilesStillToMove() {
        assertEquals(0, findings("AppCard { }", pkg = "app.ui.adaptive"))
        assertEquals(0, findings("AppCard { }", TestConfig("allowed" to listOf("GearUi"))))
    }
}
