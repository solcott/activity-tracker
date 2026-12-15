package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.RiverGauge
import java.io.File
import java.net.URI
import java.net.URISyntaxException
import kotlin.math.roundToLong
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * A region's gauge mapping file, `scripts/river-gauges/<region>.json` (segments/whitewater-sections): which USGS monitoring location
 * measures each whitewater section's flow, and the flows it runs between, reviewed by the operator before an import.
 */
@Serializable internal data class GaugeMappingFile(val sections: List<GaugeEntry> = emptyList())

/**
 * One section's gauge: the section by its OSM element ([section], `r123` or `w456`), the USGS monitoring location ([usgsSite],
 * `USGS-09163500`), and optionally its runnable [range] with the public page it came from ([source]). [name] is for the reviewer only.
 */
@Serializable
internal data class GaugeEntry(
    val section: String,
    val usgsSite: String,
    val range: GaugeRange? = null,
    val source: String? = null,
    val name: String? = null,
)

/** A runnable range, [from] the lowest to [to] the highest runnable flow, in [unit]: `cfs` or `m3s` (cubic metres a second). */
@Serializable internal data class GaugeRange(val from: Double, val to: Double, val unit: String)

/** What a gauge mapping file gives a region's paths: each river path's gauge by path id, and each entry refused, with why. */
internal data class RiverGaugeLinks(val byPath: Map<String, RiverGauge>, val refused: List<String>)

/** Reads gauge mapping files and links their entries to a region's river paths (segments/whitewater-sections). */
internal object RiverGauges {
    /** Where a region's gauge mapping file is, from the repository's root. */
    fun fileFor(region: String): File = File("scripts/river-gauges/$region.json")

    private val SECTION = Regex("[wr][1-9][0-9]*")
    private val USGS_SITE = Regex("USGS-[0-9]{8,15}")
    private const val CFS = "cfs"
    private const val CUBIC_METRES = "m3s"

    /** Litres a second in a cubic foot a second (a cubic foot is exactly 28.316846592 litres). */
    const val LITRES_PER_CUBIC_FOOT = 28.316846592
    private const val LITRES_PER_CUBIC_METRE = 1_000.0

    private val PER_UNIT = mapOf(CFS to LITRES_PER_CUBIC_FOOT, CUBIC_METRES to LITRES_PER_CUBIC_METRE)

    private val json = Json { ignoreUnknownKeys = false }

    /** [file] read; throws [IllegalArgumentException] when it isn't a gauge mapping file. */
    fun read(file: File): GaugeMappingFile =
        try {
            json.decodeFromString(GaugeMappingFile.serializer(), file.readText())
        } catch (e: SerializationException) {
            throw IllegalArgumentException("$file isn't a gauge mapping file: ${e.message}", e)
        }

    /**
     * [mapping]'s entries linked to [paths]: each entry to the river path made from the section it names, with its range in whole litres a
     * second. An entry naming no imported river section, a malformed section or site, or a section another entry already linked is refused;
     * a range that is upside down, not above zero, in an unknown unit or without an http(s) [GaugeEntry.source] is refused and the gauge
     * kept without it. Each refusal says why.
     */
    fun link(mapping: GaugeMappingFile, paths: List<PathEntry>): RiverGaugeLinks {
        val bySection = mutableMapOf<String, PathEntry>()
        for (path in paths) for (element in path.sectionElements.orEmpty()) bySection.putIfAbsent(element, path)
        val byPath = linkedMapOf<String, RiverGauge>()
        val refused = mutableListOf<String>()
        for (entry in mapping.sections) {
            val what = entry.name?.let { "${entry.section} ($it)" } ?: entry.section
            val path = bySection[entry.section]
            val problem =
                when {
                    !SECTION.matches(entry.section) -> "its section isn't an OSM way or relation such as w456 or r123"
                    !USGS_SITE.matches(entry.usgsSite) -> "${entry.usgsSite} isn't a USGS site such as USGS-09163500"
                    path == null -> "no section of the region's paths file is made from ${entry.section}"
                    path.kind != PathKind.RIVER -> "${path.name} couldn't be oriented downstream, so it's a plain paddle trail, not a river"
                    path.id in byPath -> "${path.name} already has a gauge from an earlier entry"
                    else -> null
                }
            if (problem != null || path == null) {
                refused += "$what: $problem"
                continue
            }
            val (lps, rangeProblem) = rangeOf(entry)
            rangeProblem?.let { refused += "$what: range refused, gauge kept: $it" }
            byPath[path.id] = RiverGauge(entry.usgsSite, runnableFromLps = lps?.first, runnableToLps = lps?.second)
        }
        return RiverGaugeLinks(byPath, refused)
    }

    /** [entry]'s range in whole litres a second, or why it can't be used; neither without a range. */
    private fun rangeOf(entry: GaugeEntry): Pair<Pair<Int, Int>?, String?> {
        val range = entry.range ?: return null to null
        val perUnit = PER_UNIT[range.unit]
        val from = perUnit?.let { litres(range.from, it) }
        val to = perUnit?.let { litres(range.to, it) }
        return when {
            perUnit == null -> null to "its unit ${range.unit} is neither $CFS nor $CUBIC_METRES"
            from == null || to == null -> null to "its flows must be above zero and under ${Int.MAX_VALUE} litres a second"
            range.from >= range.to -> null to "it runs from ${range.from} down to ${range.to} ${range.unit}; the low must be below the high"
            !isWebAddress(entry.source) -> null to "it cites no public source (an http or https address)"
            from >= to -> null to "its low and high round to the same litres a second"
            else -> (from to to) to null
        }
    }

    /** [flow] in a unit of [perUnit] litres a second, rounded to whole litres a second; null when not above zero or too large. */
    fun litres(flow: Double, perUnit: Double): Int? {
        if (!flow.isFinite() || flow <= 0.0) return null
        return (flow * perUnit).roundToLong().takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt()
    }

    private fun isWebAddress(text: String?): Boolean {
        val uri =
            try {
                text?.let(::URI)
            } catch (_: URISyntaxException) {
                null
            }
        return uri?.scheme?.lowercase() in setOf("http", "https") && !uri?.host.isNullOrEmpty()
    }
}
