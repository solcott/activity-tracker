package io.github.solcott.activitytracker.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** ui/window-layout: a side pane needs the Expanded width and a window taller than any phone on its side. */
class SidePaneTest {
    @Test
    fun anIpadAtFullScreenFitsEitherWayUp() {
        assertTrue(sidePaneFits(1_032.0, 1_376.0))
        assertTrue(sidePaneFits(1_376.0, 1_032.0))
        assertTrue(sidePaneFits(1_133.0, 744.0), "an iPad mini on its side")
    }

    @Test
    fun aPhoneOnItsSideListsBesideAMap() {
        assertTrue(sideListFits(667.0, 375.0), "the smallest iPhone, on its side")
        assertTrue(sideListFits(956.0, 440.0))
        assertFalse(sideListFits(402.0, 874.0), "upright")
        assertFalse(sideListFits(1_133.0, 744.0), "an iPad has the panel")
        assertFalse(sideListFits(500.0, 400.0), "too narrow for both")
        assertEquals(360.0, sideListWidth(874.0))
        assertEquals(320.0, sideListWidth(640.0))
    }

    @Test
    fun aPhoneOnItsSideNeverDoes() {
        assertFalse(sidePaneFits(956.0, 440.0), "the widest iPhone, on its side")
        assertFalse(sidePaneFits(874.0, 402.0))
    }

    @Test
    fun theLeastWindowThatFits() {
        assertTrue(sidePaneFits(840.0, 500.0))
        assertFalse(sidePaneFits(839.0, 500.0))
        assertFalse(sidePaneFits(840.0, 499.0))
    }
}
