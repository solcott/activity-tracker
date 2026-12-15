package io.github.solcott.activitytracker.segmentimporter

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.CliktError
import com.github.ajalt.clikt.core.PrintHelpMessage
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.core.parse
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.multiple
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.options.OptionWithValues
import com.github.ajalt.clikt.parameters.options.RawOption
import com.github.ajalt.clikt.parameters.options.convert
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.multiple
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.transformAll
import com.github.ajalt.clikt.parameters.options.validate
import com.github.ajalt.clikt.parameters.types.file
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.terrain.TerrainTiles
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import java.io.File
import java.io.IOException
import kotlin.system.exitProcess
import kotlinx.coroutines.runBlocking

/** The importer's commands, as the help every malformed command line prints. */
private const val USAGE =
    """Usage: segment-importer <command>

Commands:
  extract [file.osm.pbf] [--agency <kind>=<file.geojsonl>]... [--dataset <mapping.json>=<file.geojsonl>]... --region <id> [--lang <code>] --out <candidates.ndjson> [--paths <paths.ndjson>]
          [--terrain <dir> [--terrain-zoom <n>]] [--ref-bridge-m <meters>]
      Reads a region's OpenStreetMap extract and agency trail datasets, at least one of them, and writes its candidate segments, one JSON
      object per line. An agency dataset is a GeoJSON text sequence in WGS 84 (made with ogr2ogr, see the README), of the kind usfs (Forest
      Service trails, TrailNFS_Publish), nps (Park Service trails) or blm (BLM managed trails). A mapped dataset is a city, county or state
      trail layer read through its mapping file (scripts/segment-datasets/<id>.json, see the README), which names its openly licensed
      licence, its credit and how its fields give sport groups, closures and trail attributes; a mapping with another licence is refused.
      The region id is lower-case letters, digits
      and dashes, such as us-vermont. The language, a two-letter ISO 639-1 code (en unless given), picks the generic words names drop,
      such as Trail; a language with no list keeps names as their source has them. With --paths, also writes the region's trails and
      named roads as paths that segments may lie on, one JSON object per line. With --terrain, the folder of terrain tiles
      scripts/terrain-fetch.sh writes (at zoom 12 unless --terrain-zoom says), a whole trail that goes both ways and clearly climbs is named
      "<trail> (uphill)" and "<trail> (downhill)" where the tiles cover it, rather than by compass. A trail joins its other parts over
      up to 200 m of roads or other trails, or over up to --ref-bridge-m meters (1000 unless given) of ways that all carry its ref.
  extract-sites <file.osm.pbf> --region <id> --out <sites.ndjson> [--gnis <DomesticNames.txt>] [--wrecks <noaa-wrecks.geojsonl> [--wrecks-max-depth <m>]]
      Reads a region's OpenStreetMap extract and writes its named dive sites, of kind dive (sport=scuba_diving or free_diving, but no shops, amenities,
      clubs, buildings, healthcare or names like "Dive Center" or "Free diving platform"), one JSON object per line, each with a radius from its outline or kind (wreck, reef) and an id from its OSM element.
      With --gnis, adds a USGS GNIS file's summits no OSM summit is within 100 m of. With --wrecks, the NOAA charted wreck points
      scripts/noaa-wrecks-fetch.sh writes, adds each named wreck (its chart name, or a vessel named at the start of its chart note) that
      isn't an obstruction, always dry or charted deeper than --wrecks-max-depth meters (60 unless given), as a dive site credited to NOAA,
      with a radius from its chart's scale (100 m harbour to 500 m general); a wreck within 50 m of an OSM dive site is left to OSM, and
      one within 2 km of an OSM dive site of the same name is left out and listed in <sites>-wreck-review.tsv for review.
  extract-amenities <file.osm.pbf> --region <id> [--dir <dir>]
      Reads a region's whole OpenStreetMap extract for amenities (trailheads, parking, drinking water, toilets, shelters, huts,
      viewpoints, waterfalls, bike repair stations, slipways, dive centres, and whitewater put-ins, take-outs, portages and rapids,
      these only within 500 m of a line open to paddle) and writes those near what the region imports to
      <dir>/<id>-amenities.ndjson, one JSON object per line. What it imports is read from <dir>/<id>.ndjson, <id>-paths.ndjson and
      <id>-sites.ndjson, those that exist (<dir> is build/segment-import unless given): an amenity is kept within 500 m of a candidate's
      or path's line, but parking only within 300 m of a line's end or a kept trailhead; and any within a site's reach for its kind
      (a dive site: dive centres and slipways 20 km, parking 500 m; a summit, pass or crag: trailheads, parking, water, toilets,
      shelters and huts 3 km).
  stage-amenities <amenities.ndjson>
      Uploads an amenities file to the AppView as one import run of the dataset osm-<region>, in batches of 500, then finishes it,
      removing the region's amenities from earlier runs. Rejected amenities are listed; after a failed batch nothing is removed.
  publish-sites <sites.ndjson>
      Publishes a sites file's sites that have no live site of their kind within 50 m as feed.site records of their kind, keyed by their
      ids. A site already published, as a feed.site or a feed.diveSite not yet moved, is never written again.
  move-sites
      Moves every feed.diveSite in the importer's repo to a feed.site of kind dive under the same key, each in one commit that creates
      the site and deletes the dive site. A key that already holds a feed.site is left alone, so running it again moves nothing twice.
  stage <candidates.ndjson>
      Uploads a candidates file to the AppView as one import run, replacing the region's candidates from earlier runs.
  publish --region <id> [--all <candidates.ndjson>]
      Publishes the region's ridden candidates that duplicate no live segment as feed.segment records. With --all and the region's staged
      candidates file, publishes every candidate in it that is still staged and duplicates no live segment, ridden or not.
  handoff
      Republishes the segments and sites athletes deleted or left behind while others still used them, as listed by the AppView:
      each becomes a feed.segment or a feed.site of its kind keyed by its handoff id, with source athlete, CC0-1.0 and no attribution. A handoff
      already republished is never written again.
  publish-paths <paths.ndjson> [--rewrite] [--gauges <river-gauges.json>]
      Publishes as feed.path records the paths in the file that a live segment on no path lies on, as the AppView lists them, and
      rewrites published paths whose name, line or sports changed. Each path names the regions whose files list it: one the file no longer
      holds loses the file's region and is deleted once no region lists it. A road gets a path only once someone has made a segment on it. --rewrite rewrites every published path the file holds, for
      an AppView that missed them. Each whitewater section (a river path) takes its USGS gauge and runnable range, in litres a second,
      from the region's gauge mapping file, scripts/river-gauges/<region>.json unless --gauges names another; entries naming no
      imported river section, and upside-down ranges (the gauge kept), are refused and listed, and a section the file no longer lists
      loses its gauge.
  stage-boundaries <mapping.json>=<file.geojsonl>...
      Uploads boundary datasets (scripts/boundary-datasets/<id>.json and the GeoJSON text sequence scripts/boundary-fetch.sh wrote for it)
      to the AppView, one import run each, replacing the dataset's boundaries from earlier runs. Each feature's name and key come from the
      mapping; features sharing a key are joined, and each outline is simplified to about 20 m. Operators pick from them as a land
      manager's boundary on the admin site. A mapping whose licence isn't open is refused.
  refine <candidates.ndjson>
      Gives segments already published from the file's candidates their candidate's line when it's the same path drawn finer, within 6 m
      of the published line all along; a trail that moved further keeps its line. Each also takes its candidate's name.

stage, stage-boundaries, stage-amenities, publish, publish-sites, move-sites, publish-paths, handoff and refine act as the importer's service account: set SEGMENT_IMPORTER_IDENTIFIER, SEGMENT_IMPORTER_PASSWORD (an app password)
and SEGMENT_IMPORTER_PDS_URL, and APPVIEW_URL and APPVIEW_DID unless the AppView is the local one (Gradle's run task gives the local
one its DID, device mode included). Their repo writes go out in commits of up to 100 records, at most 2,400 commits an hour (under a
relay's limits for a PDS it doesn't trust) unless SEGMENT_IMPORTER_COMMITS_PER_HOUR says otherwise.

Long steps log their progress to stderr: each step's start and how long it took, and every 30 s how many of its items are done and about
how long is left. SEGMENT_IMPORTER_LOG=debug logs every 5 s with per-step detail; SEGMENT_IMPORTER_LOG=warn turns progress off."""

/** Where `scripts/segment-import.sh` writes a region's files, from the repository's root. */
internal const val DEFAULT_IMPORT_DIR = "build/segment-import"

private val REGION_ID = Regex("[a-z0-9-]{1,64}")

private val LANGUAGE = Regex("[a-z]{2}")

fun main(args: Array<String>) {
    val command =
        try {
            parseOrFail(args.toList())
        } catch (e: DatasetMapping.Invalid) {
            System.err.println("Can't use this mapping: ${e.message}")
            exitProcess(1)
        } catch (e: BoundaryMapping.Invalid) {
            System.err.println("Can't use this mapping: ${e.message}")
            exitProcess(1)
        } catch (e: CliktError) {
            (e as? UsageError)?.message?.let(System.err::println)
            System.err.println(USAGE)
            exitProcess(2)
        }
    when (command) {
        is Command.Extract ->
            extract(
                command.pbf,
                command.agency,
                command.region,
                command.out,
                GenericWords.forLanguage(command.language),
                command.paths,
                command.terrain?.let { TerrainTiles(it, command.terrainZoom) },
                command.refBridgeM.toDouble(),
            )
        is Command.ExtractSites ->
            extractSites(command.pbf, command.region, command.out, command.gnis, command.wrecks, command.wrecksMaxDepthM)
        is Command.ExtractAmenities -> extractAmenities(command.pbf, RegionFiles(command.dir, command.region))
        is Command.Stage -> asServiceAccount { stageFile(it, command.file) }
        is Command.StageAmenities -> asServiceAccount { stageAmenitiesFile(it, command.file) }
        is Command.StageBoundaries -> asServiceAccount { stageBoundaryFiles(it, command.datasets) }
        is Command.Publish -> asServiceAccount { publishRegion(it, command.region, command.all) }
        is Command.Refine -> asServiceAccount { refineFile(it, command.file) }
        is Command.PublishPaths -> asServiceAccount { publishPathsFile(it, command.file, command.rewrite, command.gauges) }
        is Command.PublishSites -> asServiceAccount { publishSitesFile(it, command.file) }
        Command.Handoff -> asServiceAccount { handoffAll(it) }
        Command.MoveSites -> asServiceAccount { moveSitesAll(it) }
    }
}

/** Runs [block] as the service account, turning each way it can fail into a message and exit status 1. */
private fun asServiceAccount(block: suspend (Clients) -> Unit) {
    val failure =
        try {
            val settings = Settings.fromEnv()
            HttpClient(CIO) { expectSuccess = false }.use { http -> runBlocking { block(Clients(http, settings)) } }
            null
        } catch (e: Settings.Missing) {
            e.message
        } catch (e: Settings.Invalid) {
            e.message
        } catch (e: PasswordSession.SignInFailed) {
            e.message
        } catch (e: Clients.NotImporter) {
            e.message
        } catch (e: XrpcException) {
            e.message
        } catch (e: IllegalArgumentException) {
            "Can't use this file: ${e.message}"
        } catch (e: IOException) {
            e.message
        }
    if (failure != null) {
        System.err.println(failure)
        exitProcess(1)
    }
}

/** A parsed command line. */
internal sealed interface Command {
    data class Extract(
        val pbf: File?,
        val agency: List<AgencyDataset>,
        val region: String,
        val out: File,
        /** The region's language, as an ISO 639-1 code. */
        val language: String = "en",
        /** Where to write the region's paths, if anywhere. */
        val paths: File? = null,
        /** Terrain tiles to name two-way trails by their climb (segments/segment-direction), and their zoom. */
        val terrain: File? = null,
        val terrainZoom: Int = TerrainTiles.DEFAULT_ZOOM,
        /** How far a trail may follow ways carrying its own ref between two of its parts, in meters. */
        val refBridgeM: Int = TrailBuilder.DEFAULT_REF_BRIDGE_M.toInt(),
    ) : Command

    data class ExtractSites(
        val pbf: File,
        val region: String,
        val out: File,
        val gnis: File? = null,
        val wrecks: File? = null,
        val wrecksMaxDepthM: Int = NOAA_DEFAULT_MAX_DEPTH_M,
    ) : Command

    /** [dir]: where the region's candidates, paths and sites files are, and its amenities file goes. */
    data class ExtractAmenities(val pbf: File, val region: String, val dir: File = File(DEFAULT_IMPORT_DIR)) : Command

    data class Stage(val file: File) : Command

    data class StageAmenities(val file: File) : Command

    data class StageBoundaries(val datasets: List<BoundaryDataset>) : Command

    /** [all]: a candidates file of [region] whose every candidate is published, ridden or not. */
    data class Publish(val region: String, val all: File? = null) : Command

    data class Refine(val file: File) : Command

    /** [gauges]: the region's gauge mapping file, when not scripts/river-gauges/<region>.json. */
    data class PublishPaths(val file: File, val rewrite: Boolean = false, val gauges: File? = null) : Command

    data class PublishSites(val file: File) : Command

    data object Handoff : Command

    data object MoveSites : Command
}

/** [args] as a [Command], or null when they don't make one; [DatasetMapping.Invalid] when a `--dataset` mapping can't be used. */
internal fun parse(args: List<String>): Command? =
    try {
        parseOrFail(args)
    } catch (_: CliktError) {
        null
    }

/** [args] as a [Command]; a [CliktError] saying why when they don't make one, [DatasetMapping.Invalid] for a mapping that can't be used. */
private fun parseOrFail(args: List<String>): Command {
    var parsed: Command? = null
    val found: (Command) -> Unit = { parsed = it }
    Importer()
        .subcommands(
            ExtractCommand(found),
            ExtractSitesCommand(found),
            ExtractAmenitiesCommand(found),
            FileCommand("stage", found, Command::Stage),
            FileCommand("stage-amenities", found, Command::StageAmenities),
            StageBoundariesCommand(found),
            PublishCommand(found),
            FileCommand("refine", found, Command::Refine),
            PublishPathsCommand(found),
            FileCommand("publish-sites", found, Command::PublishSites),
            HandoffCommand(found),
            MoveSitesCommand(found),
        )
        .parse(args)
    return parsed ?: throw PrintHelpMessage(null)
}

/** The importer: one of its subcommands, each of which reports what it parsed to the caller rather than running it. */
private class Importer : CliktCommand(name = "segment-importer") {
    override fun run() = Unit
}

/** A subcommand that parses into a [Command] and hands it to [found]. */
private abstract class ParsedCommand(name: String, private val found: (Command) -> Unit) : CliktCommand(name) {
    abstract fun command(): Command

    final override fun run() = found(command())
}

/** An option given at most once: a second use is an error rather than the last one winning. */
private fun <EachT : Any, ValueT> OptionWithValues<EachT?, EachT, ValueT>.once() = transformAll { values ->
    if (values.size > 1) fail("given more than once")
    values.singleOrNull()
}

/** An option given exactly once. Clikt's `required` and `default` would let a repeat's last value win, so they aren't used. */
private fun RawOption.requiredOnce() =
    transformAll(showAsRequired = true) { values ->
        if (values.size != 1) fail(if (values.isEmpty()) "missing" else "given more than once")
        values.single()
    }

/** `--region <id>`, required once: lower-case letters, digits and dashes. */
private fun RawOption.region() =
    requiredOnce().validate { require(REGION_ID.matches(it)) { "a region id is lower-case letters, digits and dashes" } }

/** `stage`, `stage-amenities`, `refine` and `publish-sites`: one file and nothing else. */
private class FileCommand(name: String, found: (Command) -> Unit, private val make: (File) -> Command) : ParsedCommand(name, found) {
    private val file by argument().file()

    override fun command() = make(file)
}

private class ExtractCommand(found: (Command) -> Unit) : ParsedCommand("extract", found) {
    private val pbf by argument().file().optional()
    private val agency by
        option("--agency")
            .convert { value ->
                val rules = AgencyRules.ofKind(value.substringBefore('=', "")) ?: fail("an unknown agency kind")
                AgencyDataset(rules, File(value.substringAfter('=').takeIf { it.isNotEmpty() } ?: fail("no file")))
            }
            .multiple()
    private val mapped by
        option("--dataset")
            .convert { value ->
                val mapping = value.substringBefore('=', "").takeIf { it.isNotEmpty() } ?: fail("no mapping")
                File(mapping) to File(value.substringAfter('=').takeIf { it.isNotEmpty() && '=' in value } ?: fail("no file"))
            }
            .multiple()
    private val region by option("--region").region()
    private val out by option("--out").requiredOnce()
    private val language by option("--lang").once().validate { require(LANGUAGE.matches(it)) { "a two-letter code" } }
    private val paths by option("--paths").once()
    private val terrain by option("--terrain").once()
    private val terrainZoom by option("--terrain-zoom").convert { it.toIntOrNull() ?: fail("a whole number") }.once()
    private val refBridgeM by
        option("--ref-bridge-m").convert { it.toIntOrNull()?.takeIf { m -> m > 0 } ?: fail("a positive number") }.once()

    override fun command(): Command {
        if (pbf == null && agency.isEmpty() && mapped.isEmpty()) throw UsageError("an extract, an agency dataset or a mapped dataset")
        val zoom = terrainZoom
        if (zoom != null && (terrain == null || zoom !in 1..TerrainTiles.MAX_ZOOM))
            throw UsageError("--terrain-zoom needs --terrain, 1 to ${TerrainTiles.MAX_ZOOM}")
        // Mappings are read last, once the command line is known to be well formed: one that can't be used ends the run. Agency
        // datasets come first, as DatasetPrecedence ranks them anyway.
        val datasets = agency + mapped.map { (mapping, file) -> AgencyDataset(MappedRules(DatasetMapping.read(mapping)), file) }
        return Command.Extract(
            pbf,
            datasets,
            region,
            File(out),
            language ?: "en",
            paths?.let(::File),
            terrain?.let(::File),
            zoom ?: TerrainTiles.DEFAULT_ZOOM,
            refBridgeM ?: TrailBuilder.DEFAULT_REF_BRIDGE_M.toInt(),
        )
    }
}

private class ExtractSitesCommand(found: (Command) -> Unit) : ParsedCommand("extract-sites", found) {
    private val pbf by argument().file()
    private val region by option("--region").region()
    private val out by option("--out").requiredOnce()
    private val gnis by option("--gnis").once()
    private val wrecks by option("--wrecks").once()
    private val wrecksMaxDepth by
        option("--wrecks-max-depth").convert { it.toIntOrNull()?.takeIf { m -> m > 0 } ?: fail("a positive number") }.once()

    override fun command(): Command {
        if (wrecksMaxDepth != null && wrecks == null) throw UsageError("--wrecks-max-depth needs --wrecks")
        return Command.ExtractSites(
            pbf,
            region,
            File(out),
            gnis?.let(::File),
            wrecks?.let(::File),
            wrecksMaxDepth ?: NOAA_DEFAULT_MAX_DEPTH_M,
        )
    }
}

private class ExtractAmenitiesCommand(found: (Command) -> Unit) : ParsedCommand("extract-amenities", found) {
    private val pbf by argument().file()
    private val region by option("--region").region()
    private val dir by option("--dir").once()

    override fun command() = Command.ExtractAmenities(pbf, region, File(dir ?: DEFAULT_IMPORT_DIR))
}

private class PublishCommand(found: (Command) -> Unit) : ParsedCommand("publish", found) {
    private val region by option("--region").region()
    private val all by option("--all").once()

    override fun command() = Command.Publish(region, all?.let(::File))
}

private class PublishPathsCommand(found: (Command) -> Unit) : ParsedCommand("publish-paths", found) {
    private val file by argument().file()
    private val rewrite by option("--rewrite").flag()
    private val gauges by option("--gauges").once()

    override fun command() = Command.PublishPaths(file, rewrite, gauges?.let(::File))
}

/** `stage-boundaries <mapping.json>=<file.geojsonl>...`: each mapping read and checked as it's parsed. */
private class StageBoundariesCommand(found: (Command) -> Unit) : ParsedCommand("stage-boundaries", found) {
    private val datasets by argument().multiple(required = true)

    override fun command() =
        Command.StageBoundaries(
            datasets.map { value ->
                val mapping =
                    value.substringBefore('=', "").takeIf { it.isNotEmpty() } ?: throw UsageError("give <mapping.json>=<file.geojsonl>")
                val file = value.substringAfter('=', "").takeIf { it.isNotEmpty() } ?: throw UsageError("no file for $mapping")
                BoundaryDataset(BoundaryMapping.read(File(mapping)), File(file))
            },
        )
}

private class HandoffCommand(found: (Command) -> Unit) : ParsedCommand("handoff", found) {
    override fun command() = Command.Handoff
}

private class MoveSitesCommand(found: (Command) -> Unit) : ParsedCommand("move-sites", found) {
    override fun command() = Command.MoveSites
}
