package io.github.solcott.activitytracker.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The iOS app's place sign colours (`PlaceSignTrailPanelColor`… in its asset catalog, ui/card-pages) hold [PlaceSignColors]' opaque values,
 * the same light and dark, since the two are kept by hand.
 */
class PlaceSignCatalogTest {
    private val catalog = File(System.getProperty("user.dir"), "../../iosApp/iosApp/Assets.xcassets")

    /** The colour set's universal and dark colours, as `RRGGBB`. */
    private fun colorSet(name: String): Pair<String, String> {
        val json = File(catalog, "$name.colorset/Contents.json").readText()
        val components = Regex(""""red" : "0x(..)",\s*"green" : "0x(..)",\s*"blue" : "0x(..)"""")
        val hex = components.findAll(json).map { it.groupValues.drop(1).joinToString("") }.toList()
        assertEquals(2, hex.size, "$name has a light and a dark colour")
        return hex[0] to hex[1]
    }

    private fun Color.hex() = "%06X".format(java.util.Locale.ROOT, toArgb() and 0xFFFFFF)

    private fun assertSet(color: Color, name: String) = assertEquals(color.hex() to color.hex(), colorSet(name), name)

    @Test
    fun theCatalogMatchesTheSignColours() {
        assertSet(PlaceSignColors.Trail.panel, "PlaceSignTrailPanelColor")
        assertSet(PlaceSignColors.Trail.ink, "PlaceSignTrailInkColor")
        assertSet(PlaceSignColors.Trail.muted, "PlaceSignTrailMutedColor")
        assertSet(PlaceSignColors.Paved.panel, "PlaceSignPavedPanelColor")
        assertSet(PlaceSignColors.Paved.muted, "PlaceSignPavedMutedColor")
        assertSet(PlaceSignColors.Dive.panel, "PlaceSignDivePanelColor")
        assertSet(PlaceSignColors.Dive.muted, "PlaceSignDiveMutedColor")
        assertSet(PlaceSignColors.Summit.panel, "PlaceSignSummitPanelColor")
        assertSet(PlaceSignColors.Summit.ink, "PlaceSignSummitInkColor")
        assertSet(PlaceSignColors.Summit.muted, "PlaceSignSummitMutedColor")
        assertSet(PlaceSignColors.Crag.panel, "PlaceSignCragPanelColor")
        assertSet(PlaceSignColors.Crag.ink, "PlaceSignCragInkColor")
        assertSet(PlaceSignColors.Crag.muted, "PlaceSignCragMutedColor")
        assertSet(PlaceSignColors.Water.panel, "PlaceSignWaterPanelColor")
        assertSet(PlaceSignColors.Water.ink, "PlaceSignWaterInkColor")
        assertSet(PlaceSignColors.Water.muted, "PlaceSignWaterMutedColor")
        assertSet(PlaceSignColors.Venue.panel, "PlaceSignVenuePanelColor")
        assertSet(PlaceSignColors.Venue.ink, "PlaceSignVenueInkColor")
        assertSet(PlaceSignColors.Venue.muted, "PlaceSignVenueMutedColor")
        assertSet(PlaceSignColors.Tartan.panel, "PlaceSignTartanPanelColor")
        assertSet(PlaceSignColors.Tartan.ink, "PlaceSignTartanInkColor")
        assertSet(PlaceSignColors.Tartan.muted, "PlaceSignTartanMutedColor")
        assertSet(PlaceSignColors.KerbRed, "PlaceSignKerbRedColor")
        assertSet(PlaceSignColors.CentreLine, "PlaceSignCentreLineColor")
        assertSet(PlaceSignColors.FlagRed, "PlaceSignFlagRedColor")
        assertSet(PlaceSignColors.RatingTile, "PlaceSignRatingTileColor")
        assertSet(PlaceSignColors.OverheadBand, "PlaceSignOverheadBandColor")
        assertSet(PlaceSignColors.OverheadLine, "PlaceSignOverheadLineColor")
    }
}
