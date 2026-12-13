package io.github.solcott.activitytracker.desktop

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The window reopening where it was (ui/desktop-window, "The window remembers itself"). */
class DesktopWindowPrefsTest {
    private val main = DisplayBounds("main", 0, 0, 1728, 1117)
    private val external = DisplayBounds("external", 1728, 0, 2560, 1440)

    @Test
    fun reopensInTheSamePlaceOnTheSameDisplay() {
        val saved = WindowPlace(2000, 120, 1000, 700, display = "external", sidebarHidden = true)
        assertEquals(WindowOpening(2000, 120, 1000, 700), DesktopWindowPrefs.opening(saved, listOf(main, external)))
    }

    @Test
    fun aMissingDisplayCentresItOnTheMainOne() {
        val saved = WindowPlace(2000, 120, 1000, 700, display = "external", sidebarHidden = false)
        assertEquals(WindowOpening(null, null, 1000, 700), DesktopWindowPrefs.opening(saved, listOf(main)))
    }

    @Test
    fun aPlaceOffItsDisplayCentresIt() {
        // The display is there, but the window's top isn't on it (it was moved there, then the arrangement changed).
        val saved = WindowPlace(-900, 120, 1000, 700, display = "main", sidebarHidden = false)
        assertEquals(WindowOpening(null, null, 1000, 700), DesktopWindowPrefs.opening(saved, listOf(main, external)))
    }

    @Test
    fun aSizeBelowTheMinimumGrowsToIt() {
        val saved = WindowPlace(40, 40, 200, 300, display = "main", sidebarHidden = false)
        assertEquals(
            WindowOpening(40, 40, DesktopWindowPrefs.MIN_WIDTH, DesktopWindowPrefs.MIN_HEIGHT),
            DesktopWindowPrefs.opening(saved, listOf(main)),
        )
    }

    @Test
    fun theFirstWindowIsTheDefaultSizeCentredAndNeverLargerThanTheDisplay() {
        assertEquals(WindowOpening(null, null, 1200, 800), DesktopWindowPrefs.opening(null, listOf(main)))
        val small = DisplayBounds("small", 0, 0, 1024, 640)
        assertEquals(WindowOpening(null, null, 1024, 640), DesktopWindowPrefs.opening(null, listOf(small)))
    }

    @Test
    fun savesAndLoadsThePlaceAndSidebar() {
        val prefs = DesktopWindowPrefs(createTempDirectory().resolve("window.properties"))
        assertNull(prefs.load())
        val place = WindowPlace(10, 20, 1000, 700, display = "main", sidebarHidden = true)
        prefs.save(place)
        assertEquals(place, prefs.load())
    }
}
