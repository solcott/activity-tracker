package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.HIKE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RIDE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RUN
import io.github.solcott.activitytracker.lexicon.app.TrailDifficulty
import io.github.solcott.activitytracker.lexicon.app.TrailSource
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * Jefferson County's and Denver's mapped datasets (segments/trail-datasets), through the repository's own mapping files and fixtures in the
 * form Socrata's GeoJSON endpoint writes them: string properties and MultiLineStrings.
 */
class ColoradoDatasetsTest {
    private fun resource(name: String) = File(requireNotNull(javaClass.getResource("/$name")).toURI())

    private fun repositoryMapping(id: String): File =
        generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "scripts/segment-datasets/$id.json") }.first { it.isFile }

    private val jeffco = MappedRules(DatasetMapping.read(repositoryMapping("us-co-jeffco-open-space")))
    private val denver = MappedRules(DatasetMapping.read(repositoryMapping("us-co-denver-trails")))

    /** Each fixture feature's properties as [AgencyReader] sees them, field names lower-cased, by trail name (or key when unnamed). */
    private fun features(fixture: String, rules: MappedRules): Map<String, Map<String, String?>> =
        resource(fixture)
            .readLines()
            .filter { it.isNotBlank() }
            .associate { line ->
                val properties =
                    Json.parseToJsonElement(line).jsonObject.getValue("properties").jsonObject.entries.associate { (field, value) ->
                        field.lowercase() to (value as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content
                    }
                (rules.nameOf(properties) ?: rules.featureKey(properties).orEmpty()) to properties
            }

    private val jeffcoTrails = features("jeffco-trails.geojsonl", jeffco)
    private val denverTrails = features("denver-trails.geojsonl", denver)

    /** The facts [rules] give the feature's way for [group], its attribute fields kept as `agency:<field>` tags as [AgencyReader] does. */
    private fun facts(rules: MappedRules, properties: Map<String, String?>, group: String? = null): WayFacts {
        val tags =
            rules.attributeFields.mapNotNull { f ->
                properties[f]?.trim()?.takeIf { it.isNotEmpty() }?.let { "${AgencyRules.FIELD}$f" to it }
            }
        return rules.facts(tags.toMap(), group)
    }

    @Test
    fun bothMappingsNameSocrataDatasets() {
        assertEquals(DatasetMapping.Service("socrata", host = "data.colorado.gov", dataset = "3ka2-m6zm"), jeffco.mapping.service)
        assertEquals("hmjx-udkf", denver.mapping.service?.dataset)
    }

    // Jefferson County's uses come from its user type

    @Test
    fun jeffcoMultiUse() {
        val sleepyS = jeffcoTrails.getValue("Sleepy S Trail")
        assertEquals(setOf(RIDE, RUN, HIKE), jeffco.groupsOf(sleepyS))
        assertEquals(emptySet(), jeffco.closedTo(sleepyS))
    }

    @Test
    fun jeffcoHikersOnly() {
        for (name in listOf("Painters Pause Trail", "Mount Falcon Summit Trail")) {
            val trail = jeffcoTrails.getValue(name)
            assertEquals(setOf(RUN, HIKE), jeffco.groupsOf(trail), name)
            assertEquals(setOf(RIDE), jeffco.closedTo(trail), name)
        }
    }

    @Test
    fun jeffcoBikesOnly() {
        val trail = jeffcoTrails.getValue("Rattlesnake Gulch Bike Trail")
        assertEquals(setOf(RIDE), jeffco.groupsOf(trail))
        assertEquals(setOf(RUN, HIKE), jeffco.closedTo(trail))
    }

    @Test
    fun jeffcoDifficulty() {
        assertEquals(TrailDifficulty.MODERATE, facts(jeffco, jeffcoTrails.getValue("Sleepy S Trail"), RIDE).difficulty)
        assertEquals(TrailDifficulty.EASY, facts(jeffco, jeffcoTrails.getValue("Painters Pause Trail"), HIKE).difficulty)
        assertEquals(TrailDifficulty.DIFFICULT, facts(jeffco, jeffcoTrails.getValue("Mount Falcon Summit Trail"), RUN).difficulty)
        assertEquals(TrailSource.LOCAL, facts(jeffco, jeffcoTrails.getValue("Sleepy S Trail")).source)
    }

    @Test
    fun jeffcoCredit() {
        assertEquals("public-domain" to "Jefferson County", jeffco.license to jeffco.attribution)
        val ways = AgencyReader.read(listOf(AgencyDataset(jeffco, resource("jeffco-trails.geojsonl")))).ways
        assertTrue(ways.any { it.tags[AgencyRules.KEY] == "us-co-jeffco-open-space:1" }, ways.map { it.tags[AgencyRules.KEY] }.toString())
    }

    @Test
    fun jeffcoUnnamedTrailStillCloses() {
        val data = AgencyReader.read(listOf(AgencyDataset(jeffco, resource("jeffco-trails.geojsonl"))))
        assertTrue(data.ways.none { it.tags[AgencyRules.KEY] == "us-co-jeffco-open-space:5" })
        assertEquals(5, data.lines.size, "every keyed line counts for closures, named or not")
        assertEquals(emptyMap(), data.skipped)
    }

    // Denver's trails open by their class

    @Test
    fun denverRedRocks() {
        val tradingPost = denverTrails.getValue("Trading Post")
        assertEquals(setOf(RUN, HIKE), denver.groupsOf(tradingPost))
        assertEquals(emptySet(), denver.closedTo(tradingPost))
        val facts = facts(denver, tradingPost)
        assertEquals(TrailSurfaces.DIRT, facts.surface)
        assertNull(facts.widthCm, "a blank width gives none")
        assertEquals("Jefferson County", facts.operator)
    }

    @Test
    fun denverClasses() {
        assertEquals(setOf(RIDE, RUN, HIKE), denver.groupsOf(denverTrails.getValue("High Line Canal Trail")))
        for (name in listOf("Goldsmith Gulch Trail", "Bear Creek Trail", "City Park Boardwalk", "Lookout Mountain Nature Trail")) {
            assertEquals(setOf(RUN, HIKE), denver.groupsOf(denverTrails.getValue(name)), name)
        }
        assertEquals(emptySet(), denver.groupsOf(mapOf("type_class" to "Park Circulation", "globalid" to "{X}")))
        assertEquals(emptySet(), denver.groupsOf(mapOf("type_class" to "Right of Way Walk", "globalid" to "{Y}")))
    }

    @Test
    fun denverGreenwayWidth() {
        val facts = facts(denver, denverTrails.getValue("Goldsmith Gulch Trail"))
        assertEquals(TrailSurfaces.PAVED, facts.surface)
        assertEquals(305, facts.widthCm)
        assertEquals("City and County of Denver", facts.operator)
        assertEquals(366, facts(denver, denverTrails.getValue("High Line Canal Trail")).widthCm)
    }

    @Test
    fun denverSurfaces() {
        val surfaces =
            mapOf(
                "High Line Canal Trail" to TrailSurfaces.COMPACTED,
                "Bear Creek Trail" to TrailSurfaces.GRAVEL,
                "Lookout Mountain Nature Trail" to TrailSurfaces.ROCK,
                "Cherry Creek Trail" to TrailSurfaces.PAVED,
                "City Park Boardwalk" to TrailSurfaces.WOOD,
            )
        for ((name, surface) in surfaces) assertEquals(surface, facts(denver, denverTrails.getValue(name)).surface, name)
        val decking = denverTrails.getValue("City Park Boardwalk") + ("surface_ty" to "Decking")
        assertEquals(TrailSurfaces.WOOD, facts(denver, decking).surface)
    }

    @Test
    fun denverOutsideDenverGivesNoOperator() {
        val outside = denverTrails.getValue("Cherry Creek Trail") + ("jurisdicti" to "Outside Denver")
        assertNull(facts(denver, outside).operator)
        assertEquals("Douglas County", facts(denver, denverTrails.getValue("Cherry Creek Trail")).operator)
    }

    @Test
    fun denverCredit() {
        assertEquals("ODC-By-1.0" to "City and County of Denver", denver.license to denver.attribution)
        val ways = AgencyReader.read(listOf(AgencyDataset(denver, resource("denver-trails.geojsonl")))).ways
        assertTrue(ways.any { it.tags[AgencyRules.KEY] == "us-co-denver-trails:{8C2D6E2A-0001}" })
    }

    @Test
    fun theFixturesHoldNoUnmatchedValues() {
        val data =
            AgencyReader.read(
                listOf(
                    AgencyDataset(jeffco, resource("jeffco-trails.geojsonl")),
                    AgencyDataset(denver, resource("denver-trails.geojsonl")),
                ),
            )
        assertEquals(emptyList(), unmatchedReport(data))
    }
}
