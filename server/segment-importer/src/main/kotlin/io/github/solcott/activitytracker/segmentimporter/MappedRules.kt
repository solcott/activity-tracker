package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.TrailSource
import io.github.solcott.activitytracker.segmentimporter.AgencyRules.Companion.attributeFields

/**
 * A mapped dataset's rules (segments/trail-datasets), read from its [mapping] rather than written as code. Its kind is the dataset's id,
 * its licence and credit the mapping's, and its trail attributes' source [TrailSource.LOCAL]. [AgencyReader] lower-cases a feature's field
 * names, so the mapping's are lower-cased here too; values match ignoring case and surrounding spaces.
 */
internal data class MappedRules(val mapping: DatasetMapping) : AgencyRules {
    override val kind: String
        get() = mapping.id

    override val license: String = requireNotNull(mapping.license).trim()

    override val attribution: String = requireNotNull(mapping.attribution).trim()

    private val keyField = requireNotNull(mapping.key).lowercase()
    private val nameField = requireNotNull(mapping.name).lowercase()
    private val open = tables(mapping.open)
    private val closed = tables(mapping.closed)
    private val required = mapping.require.entries.associate { (f, v) -> f.lowercase() to v.map(::normalized).toSet() }
    private val exclusions =
        mapping.exclude.entries.map { (f, e) -> Triple(f.lowercase(), e.blank, e.containing.map { it.trim().lowercase() }) }
    private val attributeTables =
        mapping.attributes.mapValues { (_, f) -> f to f.values?.entries?.associate { normalized(it.key) to it.value } }

    /**
     * Each mapped field with a value table, by its lower-cased name: its name as the mapping writes it, and the values the mapping lists.
     */
    private val listedValues: Map<String, Pair<String, Set<String>>> = buildMap {
        for (groups in listOf(mapping.open, mapping.closed)) {
            for ((field, values) in groups.values.flatMap { it.entries }) merge(field, values.map(::normalized).toSet())
        }
        for ((field, values) in mapping.require) merge(field, values.map(::normalized).toSet())
        for (attribute in mapping.attributes.values) {
            val values = attribute.values?.keys?.map(::normalized)?.toSet() ?: continue
            for (field in attribute.allFields()) merge(field, values)
        }
    }

    private fun MutableMap<String, Pair<String, Set<String>>>.merge(field: String, values: Set<String>) {
        val lower = field.lowercase()
        put(lower, field to (get(lower)?.second.orEmpty() + values))
    }

    /** The lower-cased field holding each feature's last edit date ([DatasetMapping.editDate]); null for none. */
    val editDateField: String? = mapping.editDate?.lowercase()

    private val descriptionField = mapping.description?.lowercase()?.takeIf { mapping.media }
    private val photoField = mapping.photo?.lowercase()?.takeIf { mapping.media }

    /**
     * The feature's description, cleaned ([OfficialTexts]), and its photo URL when http(s), spaces encoded as `%20` since datasets such as
     * Draper's name photos by trail ("Photos/Spring Hollow Trail.jpg"), if its mapping opts into media ([DatasetMapping.media],
     * segments/path-media); null when it gives neither.
     */
    fun mediaOf(properties: Map<String, String?>): FeatureMedia? {
        val description = descriptionField?.let { OfficialTexts.clean(properties[it]) }
        val photo = photoField?.let { properties[it]?.trim()?.replace(" ", "%20") }?.takeIf { PHOTO_URL.matches(it) }
        return if (description == null && photo == null) null else FeatureMedia(description, photo)
    }

    override fun nameOf(properties: Map<String, String?>): String? = properties[nameField]

    override fun featureKey(properties: Map<String, String?>): String? = properties[keyField]?.trim()?.takeIf { it.isNotEmpty() }

    /** The groups its open tables match, none unless it holds every [DatasetMapping.require]d value. */
    override fun groupsOf(properties: Map<String, String?>): Set<String> =
        if (required.all { (field, values) -> properties[field]?.let(::normalized) in values }) matching(open, properties) else emptySet()

    /** Whether the mapping leaves the feature with [properties] out of the run altogether ([DatasetMapping.exclude]). */
    fun excludes(properties: Map<String, String?>): Boolean = exclusions.any { (field, blank, containing) ->
        val value = properties[field]?.trim()?.lowercase()
        if (value.isNullOrEmpty()) blank else containing.any { it in value }
    }

    override fun closedTo(properties: Map<String, String?>): Set<String> = matching(closed, properties)

    override val attributeFields: List<String> = mapping.attributes.values.flatMap { it.allFields() }.map { it.lowercase() }.distinct()

    override fun facts(tags: Map<String, String>, group: String?): WayFacts {
        val fields = tags.attributeFields()
        fun mapped(attribute: String): String? {
            val (mapped, values) = attributeTables[attribute] ?: return null
            val raw = mapped.fieldFor(group)?.lowercase()?.let(fields::get)
            return raw?.let { if (values == null) it.trim() else values[normalized(it)] }
        }
        return WayFacts(
            surface = mapped("surface"),
            difficulty = mapped(DatasetMapping.DIFFICULTY),
            dog = mapped("dog"),
            horse = mapped("horse"),
            wheelchair = mapped("wheelchair"),
            widthCm = width(fields),
            operator = FactValues.operator(mapped("operator")),
            website = FactValues.website(mapped("website")),
            source = TrailSource.LOCAL,
        )
    }

    /** The mapped width field's number in its unit, in whole centimetres. */
    private fun width(fields: Map<String, String>): Int? {
        val mapped = mapping.attributes[DatasetMapping.WIDTH]
        val number = mapped?.field?.lowercase()?.let(fields::get)?.trim()?.takeIf { it.isNotEmpty() }
        return number?.let { FactValues.widthCm("$it ${mapped.unit ?: "m"}") }
    }

    /**
     * The values of [properties] that a mapped field with a value table doesn't list; blanks aren't counted. The run reports them so an
     * operator sees a dataset's values drift (segments/trail-datasets).
     */
    fun unmatched(properties: Map<String, String?>): List<UnmatchedValue> = listedValues.mapNotNull { (lower, listed) ->
        val value = properties[lower]?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        UnmatchedValue(listed.first, value).takeIf { normalized(value) !in listed.second }
    }

    private companion object {
        val PHOTO_URL = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

        fun normalized(value: String): String = value.trim().lowercase()

        /** Each group's fields, lower-cased, and the values that match it, normalized. */
        fun tables(groups: Map<String, Map<String, List<String>>>): Map<String, Map<String, Set<String>>> =
            groups.mapValues { (_, fields) ->
                fields.entries.associate { (f, v) -> f.lowercase() to v.map(::normalized).toSet() }
            }

        fun matching(tables: Map<String, Map<String, Set<String>>>, properties: Map<String, String?>): Set<String> =
            tables.filterValues { fields -> fields.any { (field, values) -> properties[field]?.let(::normalized) in values } }.keys
    }
}

/** A mapped feature's media (segments/path-media): its cleaned [description] and its [photo]'s URL, either or both. */
internal data class FeatureMedia(val description: String?, val photo: String?)

/** A field value a mapping's value tables don't list: the [field] as the mapping writes it, and the [value] as published. */
internal data class UnmatchedValue(val field: String, val value: String) : Comparable<UnmatchedValue> {
    override fun compareTo(other: UnmatchedValue): Int = compareValuesBy(this, other, { it.field }, { it.value })
}
