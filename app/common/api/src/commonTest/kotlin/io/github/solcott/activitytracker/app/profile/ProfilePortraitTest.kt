package io.github.solcott.activitytracker.app.profile

import kotlin.test.Test
import kotlin.test.assertEquals

class ProfilePortraitTest {
    private fun layout(width: Double, height: Double, largeText: Boolean = false): Pair<PortraitForm, Double> =
        ProfilePortrait.layout(width, height, largeText).let { it.form to it.side }

    @Test
    fun aPhoneUprightHasASquareAtMost400() {
        assertEquals(PortraitForm.Full to 393.0, layout(393.0, 852.0))
        assertEquals(PortraitForm.Full to 400.0, layout(440.0, 956.0))
        assertEquals(PortraitForm.Full to 393.0, layout(393.0, 852.0, largeText = true), "the words grow it, not the photo")
    }

    @Test
    fun aSmallPhoneKeepsTheCountsInView() {
        assertEquals(PortraitForm.Full to 352.0, layout(360.0, 640.0))
    }

    @Test
    fun aPhoneOnItsSideHasTheBandWithTheSmallPhoto() {
        assertEquals(PortraitForm.Band to 96.0, layout(852.0, 393.0))
        assertEquals(PortraitForm.Band to 96.0, layout(956.0, 440.0))
        assertEquals(PortraitForm.Band to 96.0, layout(400.0, 450.0))
    }

    @Test
    fun betweenAPhoneAndASidePaneIsTheBand() {
        assertEquals(PortraitForm.Band to 160.0, layout(610.0, 900.0))
        assertEquals(PortraitForm.Band to 160.0, layout(834.0, 1_194.0))
        assertEquals(PortraitForm.Band to 96.0, layout(610.0, 900.0, largeText = true))
    }

    @Test
    fun fromASidePaneThePortraitHeadsIt() {
        assertEquals(PortraitForm.Pane to 400.0, layout(840.0, 900.0))
        assertEquals(PortraitForm.Pane to 400.0, layout(1_200.0, 800.0, largeText = true))
    }
}
