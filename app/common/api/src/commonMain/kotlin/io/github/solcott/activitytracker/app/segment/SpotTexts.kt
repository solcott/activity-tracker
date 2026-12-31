package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.data.units.UnitFactors.MINUTES_PER_HOUR
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.SurfBreak
import io.github.solcott.activitytracker.lexicon.app.WaterBody
import io.github.solcott.activitytracker.lexicon.app.WaterSport

/**
 * The glyph a surf or swim spot shows on its sign's tile and its row's swatch (sites/water-spots): a wave for a surf spot, a kite when its
 * sports are only kite and windsurf, a swimmer for a swim spot. [drawable] names its image in both UIs' resources.
 */
enum class SpotGlyph(val drawable: String) {
    Wave("ic_spot_wave"),
    Kite("ic_spot_kite"),
    Swim("ic_spot_swim"),

    /** A whitewater section's current lines, on its swatch in place lists (segments/path-page). */
    River("ic_river"),
}

/**
 * A water spot's glyph tile on its sign (sites/water-spots): the [glyph] over one [word] of what it is, the break or the water, or the
 * glyph alone; [spoken] reads the tile for a screen reader ("Reef break").
 */
@Immutable data class SignSpot(val glyph: SpotGlyph, val word: AppText?, val spoken: AppText?)

/** What the apps say about a surf or swim spot (sites/water-spots, DESIGN.md "Place sign"): its glyph, kicker, row line and counts. */
@Suppress("TooManyFunctions") // One per line of the spot sign, row, card and About, which both UIs ask by name.
object SpotTexts {
    /** The most sports the kicker names before "Spot". */
    const val KICKER_SPORTS = 2

    private const val SECONDS_PER_MINUTE = 60L

    /** Whether [water]'s sports are kite and windsurf alone, a bay rather than a break. */
    fun isWindOnly(water: SiteWater?): Boolean =
        water?.sports?.let { it.isNotEmpty() && it.all { s -> s == WaterSport.KITE || s == WaterSport.WINDSURF } } == true

    /** The glyph of a spot of [kind]: a swimmer for a swim spot, a kite for a wind-only surf spot, else a wave. */
    fun glyph(kind: String, water: SiteWater?): SpotGlyph =
        when {
            kind == SiteKind.SWIM -> SpotGlyph.Swim
            isWindOnly(water) -> SpotGlyph.Kite
            else -> SpotGlyph.Wave
        }

    /** A board sport's name ("Surf", "Kite", "SUP"); null for one this app doesn't know. */
    fun sport(sport: String): AppText? = sport.takeIf { it in WaterSport.all }?.let { AppText.named("water_sport_$it") }

    /** The break's name ("Reef"); null when unknown. */
    fun breakName(water: SiteWater?): AppText? = water?.`break`?.takeIf { it in SurfBreak.all }?.let { AppText.named("surf_break_$it") }

    /** The water's name ("Lake"); null when unknown. */
    fun waterName(water: SiteWater?): AppText? = water?.water?.takeIf { it in WaterBody.all }?.let { AppText.named("water_body_$it") }

    /** The one word under the tile's glyph: a surf spot's break, else the water; null with neither known. */
    fun word(kind: String, water: SiteWater?): AppText? = (if (kind == SiteKind.SURF) breakName(water) else null) ?: waterName(water)

    /** The sign's tile. */
    fun tile(kind: String, water: SiteWater?): SignSpot {
        val word = word(kind, water)
        val spoken = if (kind == SiteKind.SURF && breakName(water) != null) word?.let { AppText.named("spot_break_spoken", it) } else word
        return SignSpot(glyph(kind, water), word, spoken)
    }

    /** The sign's kicker: up to [KICKER_SPORTS] known sports then "Spot" ("Surf · Kite · Spot"), "Spot" alone, or "Swim spot". */
    fun kicker(kind: String, water: SiteWater?): AppText {
        if (kind == SiteKind.SWIM) return AppText.named("swim_site_kind")
        val sports = water?.sports.orEmpty().mapNotNull(::sport).take(KICKER_SPORTS)
        return AppText.dotted(sports + AppText.named("spot_kind_spot")) ?: AppText.named("spot_kind_spot")
    }

    /** A place row's line: the kicker, then the break or water ("Surf · Spot · Reef"). */
    fun rowLine(kind: String, water: SiteWater?): AppText =
        listOfNotNull(kicker(kind, water), word(kind, water)).let { AppText.dotted(it) ?: kicker(kind, water) }

    /** The people figure's label: Swimmers at a swim spot, Riders at a wind-only spot, else Surfers. */
    fun peopleLabel(kind: String, water: SiteWater?): AppText =
        AppText.named(
            when {
                kind == SiteKind.SWIM -> "spot_figure_swimmers"
                isWindOnly(water) -> "spot_figure_riders"
                else -> "spot_figure_surfers"
            },
        )

    /** About's Break line ("Break: Reef"), or Water ("Water: Lake"); null with neither known. */
    fun about(kind: String, water: SiteWater?): AppText? =
        breakName(water)?.takeIf { kind == SiteKind.SURF }?.let { AppText.named("spot_about_break", it) }
            ?: waterName(water)?.let { AppText.named("spot_about_water", it) }

    /** About's Sports line ("Sports: Surf, SUP"); null with none known. */
    fun sports(water: SiteWater?): AppText? =
        AppText.joined(water?.sports.orEmpty().mapNotNull(::sport))?.let { AppText.named("spot_about_sports", it) }

    /** The time a session spent inside its spot, trailing its row: "48 min in", "1 h 48 min in". */
    fun inside(seconds: Long): AppText {
        val minutes = (seconds.coerceAtLeast(0) / SECONDS_PER_MINUTE).toInt()
        val time = if (minutes < MINUTES_PER_HOUR) AppText.count("duration_minutes", minutes) else DurationText.hoursMinutes(minutes)
        return AppText.named("spot_inside", time)
    }
}
