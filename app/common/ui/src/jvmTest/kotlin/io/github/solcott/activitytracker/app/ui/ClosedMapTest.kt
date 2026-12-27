package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.rememberMapState
import org.maplibre.spatialk.geojson.Position

/** MapLibre closes a map it can't draw while its screen still shows; moving that map does nothing, where MapLibre's own call throws. */
@OptIn(ExperimentalTestApi::class)
class ClosedMapTest {

    private val update = CameraUpdate(center = Position(-111.891, 40.7608), zoom = 16.0)

    @Test
    fun anOpenMapMoves() = runComposeUiTest {
        val map = mapState()
        runOnIdle {
            map.jumpTo(update)
            assertEquals(16.0, map.cameraPosition.zoom)
        }
    }

    @Test
    fun aClosedMapStaysWhereItIs() = runComposeUiTest {
        val map = mapState()
        runOnIdle {
            map.close()
            assertTrue(map.isClosed)
            assertFailsWith<IllegalStateException> { map.moveCamera(update) }
            map.jumpTo(update)
        }
        map.flyTo(update)
        map.zoomBy(1.0)
    }

    /** A map state that starts no MapLibre, as previews get. */
    private fun ComposeUiTest.mapState(): MapState {
        lateinit var map: MapState
        setContent { CompositionLocalProvider(LocalInspectionMode provides true) { map = rememberMapState() } }
        waitForIdle()
        return map
    }
}
