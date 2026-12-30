package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.data.layout.ClubRidge
import kotlinx.collections.immutable.persistentListOf

/**
 * A club header's colours as 0xRRGGBB, for both UIs: the [ground] its white words stand on and the three ranges of its ridge, lighter
 * toward the front. While a cover photo loads its place is [farRange], and [ground] once it has failed.
 */
@Immutable
data class ClubHeaderPalette(val ground: Int, val farRange: Int, val middleRange: Int, val frontRange: Int) {
    /** The sun over the ridge on a day with a club event, the same on every ground. */
    val sun: Int
        get() = SUN

    private companion object {
        const val SUN = 0xF6DDC9
    }
}

/** What a club page's header is drawn with (clubs/club-page), chosen from the club's DID for the shared and the native page. */
object ClubHeaderLook {
    /**
     * The colours of the header of the club whose DID is [did]: a deep step of its [ClubRowTexts.avatarToneOf], so a club keeps its colour
     * everywhere. The ground is the same light and [dark]; the ranges stop a step earlier in dark, so the front one doesn't glare against
     * the page.
     */
    fun paletteOf(did: String, dark: Boolean): ClubHeaderPalette =
        PALETTES[ClubRowTexts.avatarToneOf(did)].let {
            if (dark) it.copy(farRange = mix(it.ground, it.farRange), middleRange = it.farRange, frontRange = it.middleRange) else it
        }

    /** The colour halfway between two, channel by channel. */
    private fun mix(one: Int, other: Int): Int =
        listOf(RED, GREEN, 0).fold(0) { rgb, shift ->
            rgb or ((((one shr shift) and CHANNEL) + ((other shr shift) and CHANNEL)) / 2 shl shift)
        }

    /** The skyline at the foot of the header of the club whose DID is [did], while it has no cover photo. */
    fun ridgeOf(did: String): ClubRidge = ClubRidge.of(did)

    /** The header's palette for each of [ClubRowTexts.AVATAR_TONES], in the same order. */
    private val PALETTES =
        persistentListOf(
            ClubHeaderPalette(ground = 0x34503F, farRange = 0x4F7560, middleRange = 0x82A790, frontRange = 0xBED6C6), // sage
            ClubHeaderPalette(ground = 0x5A472B, farRange = 0x7C6542, middleRange = 0xAC946C, frontRange = 0xDCCBAA), // sand
            ClubHeaderPalette(ground = 0x2F4460, farRange = 0x4A6587, middleRange = 0x7F9BBB, frontRange = 0xBDCEE0), // slate
            ClubHeaderPalette(ground = 0x65333F, farRange = 0x8A4A54, middleRange = 0xB5747A, frontRange = 0xE3B6B4), // clay
        )

    private const val RED = 16
    private const val GREEN = 8
    private const val CHANNEL = 0xFF
}
