package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.TrailDifficulty
import io.github.solcott.activitytracker.lexicon.app.TrailDog
import io.github.solcott.activitytracker.lexicon.app.TrailHorse
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces
import io.github.solcott.activitytracker.lexicon.app.TrailWheelchair
import io.github.solcott.activitytracker.traildatasets.ALLOWED_DATASET_LICENSES
import io.github.solcott.activitytracker.traildatasets.DatasetStatus
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A mapped dataset's mapping file (segments/trail-datasets), `scripts/segment-datasets/<id>.json`: where its features come from, its
 * licence and credit, and the field-equals-value tables that turn a feature into trails, closures and trail attributes. Field names are
 * matched ignoring case, values ignoring case and surrounding spaces.
 */
@Serializable
internal data class DatasetMapping(
    /** Lower-case letters, digits and hyphens, the file's own name. */
    val id: String,
    val title: String? = null,
    /** Where the fetch script downloads it from; the importer doesn't read it. */
    val service: Service? = null,
    /** One of [ALLOWED_LICENSES]. */
    val license: String? = null,
    /** Who to credit, at most [SegmentRecord.MAX_NAME_GRAPHEMES] graphemes. */
    val attribution: String? = null,
    /** The field holding each feature's stable id. */
    val key: String? = null,
    /** The field holding each feature's name. */
    val name: String? = null,
    /** Per sport group, the field values that open a feature to it. */
    val open: Map<String, Map<String, List<String>>> = emptyMap(),
    /** Per sport group, the field values that close a feature to it. */
    val closed: Map<String, Map<String, List<String>>> = emptyMap(),
    /** The values each listed field must hold before any [open] table applies; [closed] tables apply regardless. */
    val require: Map<String, List<String>> = emptyMap(),
    /** Per field, what leaves a feature out of the run altogether: no trail, path, closure or unmatched value. */
    val exclude: Map<String, Exclusion> = emptyMap(),
    /**
     * Per trail attribute ([ATTRIBUTES]), the field that gives it (or, for difficulty, a field per sport group) and, but for operator and
     * website, its value table.
     */
    val attributes: Map<String, AttributeField> = emptyMap(),
    /** Its live status field, which the AppView polls (segments/official-trail-status); the importer only checks it. */
    val status: DatasetStatus? = null,
    /** The field holding each feature's last edit date, for the run's freshness report (segments/trail-data-quality); null for none. */
    val editDate: String? = null,
    /**
     * Whether its licence covers the text and photos it publishes, so its [description] and [photo] fields are read (segments/path-media).
     * False unless the mapping opts in.
     */
    val media: Boolean = false,
    /** The field holding each feature's description, read only with [media]; null for none. */
    val description: String? = null,
    /** The field holding each feature's photo URL, read only with [media]; null for none. */
    val photo: String? = null,
) {
    /**
     * Where the fetch script reads the dataset: an ArcGIS layer by its [url], or a Socrata portal's dataset by its [host] and four-by-four
     * [dataset] id; [where] is the portal's own filter (SQL for ArcGIS, SoQL for Socrata).
     */
    @Serializable
    data class Service(
        val type: String,
        val url: String? = null,
        val host: String? = null,
        val dataset: String? = null,
        val where: String? = null,
    ) {
        /** The first thing wrong with it; null when the fetch can use it. */
        fun problem(): String? =
            when (type) {
                ARCGIS -> "service has no url".takeIf { url.isNullOrBlank() }
                SOCRATA ->
                    when {
                        host == null || !HOST.matches(host) -> "socrata service needs a host name"
                        dataset == null || !SOCRATA_ID.matches(dataset) ->
                            "socrata dataset ${dataset.orEmpty()} isn't a Socrata id (xxxx-xxxx)"
                        else -> null
                    }
                else -> "unknown service type $type ($ARCGIS or $SOCRATA)"
            }
    }

    /** A feature is left out when its field is missing or blank and [blank], or contains any of [containing], ignoring case. */
    @Serializable data class Exclusion(val blank: Boolean = false, val containing: List<String> = emptyList())

    /**
     * The field that gives an attribute for every sport group ([field]) or, only for difficulty, the field per sport group ([fields]),
     * exactly one of them, and its values' table, from field value to the attribute's own value; null for a field read as written. A
     * dataset's misspelt values go in the table beside the right ones.
     */
    @Serializable
    data class AttributeField(
        val field: String? = null,
        val fields: Map<String, String>? = null,
        val values: Map<String, String>? = null,
        /** Only for [WIDTH]: the unit its field's numbers are in, one of [WIDTH_UNITS]; metres when null. */
        val unit: String? = null,
    ) {
        /** The field giving it to a candidate of [group]; with [fields], none for a group they don't name or for no group. */
        fun fieldFor(group: String?): String? = field ?: group?.let { fields?.get(it) }

        /** Every field it reads. */
        fun allFields(): List<String> = listOfNotNull(field) + fields.orEmpty().values
    }

    /** A mapping file that can't be used: [message] names the file and what's wrong. */
    class Invalid(message: String) : IllegalArgumentException(message)

    companion object {
        /** The licences a mapped dataset may have: public domain, or attribution only (segments/trail-datasets). */
        val ALLOWED_LICENSES = ALLOWED_DATASET_LICENSES

        /** The trail attributes a mapping may give, and each one's vocabulary; null for free text. */
        val ATTRIBUTES: Map<String, List<String>?> =
            mapOf(
                "surface" to TrailSurfaces.all,
                DIFFICULTY to TrailDifficulty.all,
                "dog" to TrailDog.all,
                "horse" to TrailHorse.all,
                "wheelchair" to TrailWheelchair.all,
                "operator" to null,
                "website" to null,
                WIDTH to null,
            )

        /** The one attribute that may read a field per sport group, since a dataset may rate bikes and hikers apart. */
        const val DIFFICULTY = "difficulty"

        /** The one attribute read as a number, in the unit its field gives. */
        const val WIDTH = "width"

        /** The units a width field may be in. */
        val WIDTH_UNITS = setOf("m", "cm", "ft")

        const val ARCGIS = "arcgis"
        const val SOCRATA = "socrata"

        private val HOST = Regex("[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+")
        private val SOCRATA_ID = Regex("[a-z0-9]{4}-[a-z0-9]{4}")

        private val ID = Regex("[a-z0-9-]{1,64}")
        private val json = Json { ignoreUnknownKeys = false }

        /** [file] read and checked, or [Invalid] naming it and the first thing wrong. */
        fun read(file: File): DatasetMapping {
            val text = runCatching { file.readText() }
            val decoded = text.mapCatching { json.decodeFromString(serializer(), it) }
            val mapping = decoded.getOrNull()
            val problem =
                when {
                    text.isFailure -> "can't read the mapping file (${text.exceptionOrNull()?.message})"
                    mapping == null -> "not a mapping file (${decoded.exceptionOrNull()?.message?.lineSequence()?.firstOrNull()})"
                    else -> mapping.problem(file.nameWithoutExtension)
                }
            if (mapping == null || problem != null) throw Invalid("${file.path}: $problem")
            return mapping
        }
    }

    /** The first thing wrong with this mapping, read from a file named [fileId]; null when it's usable. */
    @Suppress("CyclomaticComplexMethod", "ReturnCount") // One check per rule of the file format.
    fun problem(fileId: String): String? {
        if (!ID.matches(id)) return "id must be lower-case letters, digits and hyphens"
        if (id != fileId) return "id $id doesn't match the file's name"
        if (id in setOf("usfs", "nps", "blm", "osm")) return "id $id is an agency kind"
        val license = license?.trim()?.takeIf { it.isNotEmpty() } ?: return "no license"
        if (license !in ALLOWED_LICENSES)
            return "license $license isn't an open licence the importer accepts (${ALLOWED_LICENSES.joinToString()})"
        val attribution = attribution?.trim()?.takeIf { it.isNotEmpty() } ?: return "no attribution"
        if (CandidateCutter.truncate(attribution) != attribution) return "attribution longer than 100 graphemes"
        if (key.isNullOrBlank()) return "no key"
        if (name.isNullOrBlank()) return "no name"
        service?.problem()?.let {
            return it
        }
        for ((table, groups) in listOf("open" to open, "closed" to closed)) {
            groups.keys
                .firstOrNull { it !in SegmentSportGroup.all }
                ?.let {
                    return "$table names an unknown sport group $it"
                }
        }
        filterProblem()?.let {
            return it
        }
        if (editDate?.isBlank() == true) return "editDate names a blank field"
        mediaProblem()?.let {
            return it
        }
        for ((attribute, mapped) in attributes) {
            if (attribute !in ATTRIBUTES) return "unknown attribute $attribute"
            fieldProblem(attribute, mapped)?.let {
                return it
            }
            val vocabulary = ATTRIBUTES.getValue(attribute)
            if (vocabulary != null && mapped.values == null) return "attribute $attribute needs a values table"
            mapped.values
                ?.values
                ?.firstOrNull { vocabulary != null && it !in vocabulary }
                ?.let {
                    return "attribute $attribute maps to $it, which isn't one of its values"
                }
        }
        return status?.problem()
    }

    /** The first thing wrong with [require] or [exclude]; null when both are usable. */
    private fun filterProblem(): String? =
        when {
            require.keys.any { it.isBlank() } || exclude.keys.any { it.isBlank() } -> "require and exclude can't name a blank field"
            require.values.any { values -> values.isEmpty() || values.any { it.isBlank() } } ->
                "require ${require.entries.first { (_, v) -> v.isEmpty() || v.any { it.isBlank() } }.key} needs values"
            exclude.values.any { !it.blank && it.containing.isEmpty() } ->
                "exclude ${exclude.entries.first { (_, e) -> !e.blank && e.containing.isEmpty() }.key} leaves nothing out"
            exclude.values.any { e -> e.containing.any { it.isBlank() } } -> "exclude can't contain blank text"
            else -> null
        }

    /** The first thing wrong with [media], [description] and [photo]; null when they're usable. */
    private fun mediaProblem(): String? =
        when {
            description?.isBlank() == true || photo?.isBlank() == true -> "description and photo can't name a blank field"
            media && description == null && photo == null -> "media needs a description or photo field"
            else -> null
        }

    private fun fieldProblem(attribute: String, mapped: AttributeField): String? =
        when {
            (mapped.field == null) == (mapped.fields == null) -> "attribute $attribute needs one of field and fields"
            mapped.field?.isBlank() == true -> "attribute $attribute has a blank field"
            mapped.fields != null && attribute != DIFFICULTY -> "attribute $attribute can't have a field per sport group"
            mapped.fields?.isEmpty() == true -> "attribute $attribute has no fields"
            mapped.fields?.keys?.any { it !in SegmentSportGroup.all } == true ->
                "attribute $attribute names an unknown sport group ${mapped.fields.keys.first { it !in SegmentSportGroup.all }}"
            mapped.fields?.values?.any { it.isBlank() } == true -> "attribute $attribute has a blank field"
            mapped.unit != null && attribute != WIDTH -> "attribute $attribute can't have a unit; only $WIDTH takes one"
            mapped.unit != null && mapped.unit !in WIDTH_UNITS ->
                "attribute $attribute has unknown unit ${mapped.unit} (${WIDTH_UNITS.joinToString()})"
            else -> null
        }
}
