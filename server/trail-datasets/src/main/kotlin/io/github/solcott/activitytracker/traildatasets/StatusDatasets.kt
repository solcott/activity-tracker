package io.github.solcott.activitytracker.traildatasets

import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A status-bearing dataset the AppView polls (segments/official-trail-status): its [id], the ArcGIS feature layer it reads ([layerUrl]),
 * the field holding each feature's stable [key], and its [status] block.
 */
data class StatusDataset(val id: String, val layerUrl: String, val key: String, val status: DatasetStatus)

/** A mapping file the AppView won't poll, and why. */
data class RefusedDataset(val file: String, val reason: String)

/**
 * A closure-bearing dataset the AppView polls with geometry (sites/crags): its [id], layer, the field holding each feature's [key], and its
 * [closures] block.
 */
data class ClosureDataset(val id: String, val layerUrl: String, val key: String, val closures: SiteClosures)

/**
 * The datasets [StatusDatasets.read] found: those to poll for status, and the status-bearing ones it refused, and those to poll for site
 * closures, with the closure-bearing ones it refused.
 */
data class StatusDatasetsRead(
    val datasets: List<StatusDataset>,
    val refused: List<RefusedDataset>,
    val closures: List<ClosureDataset> = emptyList(),
    val refusedClosures: List<RefusedDataset> = emptyList(),
)

/**
 * Reads a folder of mapping files (`scripts/segment-datasets/`) for their live status (segments/official-trail-status), reading only what
 * polling needs, so it accepts files the importer's fuller format adds to. A file with neither a `status` nor a `siteClosures` block is
 * passed over.
 */
object StatusDatasets {
    @Serializable private data class Service(val type: String? = null, val url: String? = null)

    @Serializable
    private data class Mapping(
        val id: String? = null,
        val license: String? = null,
        val key: String? = null,
        val service: Service? = null,
        val status: DatasetStatus? = null,
        val siteClosures: SiteClosures? = null,
    )

    private val json = Json { ignoreUnknownKeys = true }

    /** The service type whose layers can be polled: an ArcGIS feature layer, read by `<url>/query`. */
    const val ARCGIS = "arcgis"

    fun read(dir: File): StatusDatasetsRead {
        val datasets = mutableListOf<StatusDataset>()
        val refused = mutableListOf<RefusedDataset>()
        val closures = mutableListOf<ClosureDataset>()
        val refusedClosures = mutableListOf<RefusedDataset>()
        for (file in dir.listFiles { f -> f.isFile && f.extension == "json" }.orEmpty().sortedBy { it.name }) {
            val mapping = runCatching { json.decodeFromString(Mapping.serializer(), file.readText()) }
            val read = mapping.getOrNull()
            if (read != null && read.status == null && read.siteClosures == null) continue
            val problem =
                if (read == null) "not a mapping file (${mapping.exceptionOrNull()?.message?.lineSequence()?.firstOrNull()})"
                else problemOf(read, file.nameWithoutExtension)
            if (read == null) {
                refused += RefusedDataset(file.name, problem ?: "unreadable")
                continue
            }
            val status = read.status
            if (status != null) {
                val statusProblem = problem ?: status.problem()
                if (statusProblem != null) refused += RefusedDataset(file.name, statusProblem)
                else datasets += StatusDataset(read.id!!, read.service!!.url!!.trimEnd('/'), read.key!!.trim(), status)
            }
            val siteClosures = read.siteClosures ?: continue
            val closuresProblem = problem ?: siteClosures.problem()
            if (closuresProblem != null) refusedClosures += RefusedDataset(file.name, closuresProblem)
            else closures += ClosureDataset(read.id!!, read.service!!.url!!.trimEnd('/'), read.key!!.trim(), siteClosures)
        }
        return StatusDatasetsRead(datasets, refused, closures, refusedClosures)
    }

    @Suppress("ReturnCount") // One check per thing polling needs.
    private fun problemOf(mapping: Mapping, fileId: String): String? {
        if (mapping.id != fileId) return "id ${mapping.id} doesn't match the file's name"
        val license = mapping.license?.trim()
        if (license !in ALLOWED_DATASET_LICENSES) return "license $license isn't an open licence the importer accepts"
        if (mapping.key.isNullOrBlank()) return "no key"
        if (mapping.service?.type != ARCGIS) return "service isn't $ARCGIS, so its status can't be polled"
        val url = mapping.service.url
        if (url == null || !url.startsWith("https://")) return "service url isn't https"
        return null
    }
}
