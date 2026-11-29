package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.HIKE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RIDE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RUN
import io.github.solcott.activitytracker.lexicon.app.TrailDifficulty
import io.github.solcott.activitytracker.lexicon.app.TrailDog
import io.github.solcott.activitytracker.lexicon.app.TrailHorse
import io.github.solcott.activitytracker.lexicon.app.TrailSource
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A mapped dataset's features as trails, closures and attributes (segments/trail-datasets), through the Draper test mapping. */
class MappedRulesTest {
    private fun resource(name: String) = File(requireNotNull(javaClass.getResource("/$name")).toURI())

    private val draper = MappedRules(DatasetMapping.read(resource("datasets/test-draper.json")))

    /** A Draper feature's properties as [AgencyReader] passes them: field names lower-cased. */
    private fun feature(vararg fields: Pair<String, String?>): Map<String, String?> =
        (mapOf("ID" to "TC_7", "Name" to "Oak Vista Trail") + fields).mapKeys { it.key.lowercase() }

    /** The facts a feature's way gives, as [AgencyReader] keeps its attribute fields in the way's tags. */
    private fun facts(vararg fields: Pair<String, String?>): WayFacts = facts(null, *fields)

    /** The facts a feature's way gives a candidate of [group]. */
    private fun facts(group: String?, vararg fields: Pair<String, String?>): WayFacts {
        val properties = feature(*fields)
        val tags =
            draper.attributeFields.mapNotNull { f ->
                properties[f]?.trim()?.takeIf { it.isNotEmpty() }?.let { "${AgencyRules.FIELD}$f" to it }
            }
        return draper.facts(tags.toMap(), group)
    }

    // Mapped features qualify by their mapped uses

    @Test
    fun draperMultiUseTrail() {
        assertEquals(setOf(RIDE, RUN, HIKE), draper.groupsOf(feature("BikesAllowed" to "Yes", "HikingAllowed" to "Yes")))
    }

    @Test
    fun draperFootPath() {
        assertEquals(
            setOf(RUN, HIKE),
            draper.groupsOf(feature("Name" to "Lone Peak Summit", "BikesAllowed" to "No", "HikingAllowed" to "Yes")),
        )
    }

    @Test
    fun valuesMatchIgnoringCaseAndSpaces() {
        assertEquals(setOf(RIDE), draper.groupsOf(feature("BikesAllowed" to "  yes ")))
    }

    // Mapped features close trails to sport groups

    @Test
    fun bikesNotAllowed() {
        assertEquals(setOf(RIDE), draper.closedTo(feature("BikesAllowed" to "No", "HikingAllowed" to "Yes")))
    }

    @Test
    fun unlistedValue() {
        assertEquals(emptySet(), draper.closedTo(feature("BikesAllowed" to "", "HikingAllowed" to "Yes")))
        assertEquals(emptySet(), draper.closedTo(feature("BikesAllowed" to "Maybe")))
    }

    // Mapped fields give trail attributes

    @Test
    fun draperDogRule() {
        assertEquals(TrailDog.LEASHED, facts("DogsAllowed" to "On-Leash").dog)
        assertEquals(TrailSource.LOCAL, facts("DogsAllowed" to "On-Leash").source)
    }

    @Test
    fun draperSurface() {
        assertEquals(TrailSurfaces.DIRT, facts("Surface" to "Unpaved").surface)
    }

    @Test
    fun oneDifficultyFieldForEveryGroup() {
        for (group in listOf(RIDE, RUN, HIKE)) {
            assertEquals(TrailDifficulty.MODERATE, facts(group, "Difficulty" to "Moderate").difficulty, group)
        }
        assertEquals(TrailDifficulty.VERY_DIFFICULT, facts(RIDE, "Difficulty" to " very difficult ").difficulty)
        assertNull(facts(RIDE, "Difficulty" to "Extreme").difficulty, "a value the table doesn't list")
        assertNull(facts(RIDE, "Difficulty" to "").difficulty)
    }

    /** UGRC's shape: a bike and a hike rating, with a misspelt value in the table. */
    private val ugrc =
        MappedRules(
            DatasetMapping(
                id = "us-ut-ugrc",
                license = "CC-BY-4.0",
                attribution = "UGRC",
                key = "ID",
                name = "Name",
                attributes =
                    mapOf(
                        "difficulty" to
                            DatasetMapping.AttributeField(
                                fields = mapOf(RIDE to "BikeDifficulty", RUN to "HikeDifficulty", HIKE to "HikeDifficulty"),
                                values =
                                    mapOf(
                                        "Beginner" to "easy",
                                        "Beginer" to "easy",
                                        "Intermediate" to "moderate",
                                        "Advanced" to "difficult",
                                        "Expert" to "very_difficult",
                                    ),
                            ),
                    ),
            ),
        )

    @Test
    fun aDifficultyFieldPerGroup() {
        val tags = mapOf("${AgencyRules.FIELD}bikedifficulty" to "Expert", "${AgencyRules.FIELD}hikedifficulty" to "Intermediate")
        assertEquals(TrailDifficulty.VERY_DIFFICULT, ugrc.facts(tags, RIDE).difficulty)
        assertEquals(TrailDifficulty.MODERATE, ugrc.facts(tags, RUN).difficulty)
        assertEquals(TrailDifficulty.MODERATE, ugrc.facts(tags, HIKE).difficulty)
        assertNull(ugrc.facts(tags, null).difficulty, "no group, no field")
        assertEquals(listOf("bikedifficulty", "hikedifficulty"), ugrc.attributeFields)
    }

    @Test
    fun aMisspeltValueInTheTable() {
        assertEquals(TrailDifficulty.EASY, ugrc.facts(mapOf("${AgencyRules.FIELD}hikedifficulty" to "Beginer"), HIKE).difficulty)
    }

    @Test
    fun noFieldForTheGroup() {
        val rideOnly =
            MappedRules(
                ugrc.mapping.copy(
                    attributes =
                        mapOf(
                            "difficulty" to ugrc.mapping.attributes.getValue("difficulty").copy(fields = mapOf(RIDE to "BikeDifficulty")),
                        ),
                ),
            )
        assertNull(rideOnly.facts(mapOf("${AgencyRules.FIELD}bikedifficulty" to "Expert"), HIKE).difficulty)
    }

    @Test
    fun ownerAsOperator() {
        assertEquals("Draper City", facts("Owner" to " Draper City ").operator)
    }

    @Test
    fun unmappedValue() {
        val facts = facts("EquestriansAllowed" to "Seasonal", "DogsAllowed" to "")
        assertNull(facts.horse)
        assertNull(facts.dog)
        assertEquals(TrailHorse.YES, facts("EquestriansAllowed" to "yes").horse)
    }

    // A mapped feature's id is its key field

    @Test
    fun draperKey() {
        assertEquals("TC_7", draper.featureKey(feature()))
        val ways = AgencyReader.read(listOf(AgencyDataset(draper, resource("draper-trails.geojsonl")))).ways
        assertTrue(ways.any { it.tags[AgencyRules.KEY] == "test-draper:TC_7" }, ways.map { it.tags[AgencyRules.KEY] }.toString())
    }

    @Test
    fun noKey() {
        assertNull(draper.featureKey(feature("ID" to " ")))
        val data = AgencyReader.read(listOf(AgencyDataset(draper, resource("draper-trails.geojsonl"))))
        assertEquals(mapOf<AgencyRules, Int>(draper to 1), data.skipped, "Mystery Path has no ID")
        assertTrue(data.ways.none { it.tags[AgencyRules.NAME] == "Mystery Path" })
    }

    @Test
    fun theRunReportsEachMappedFieldsUnmatchedValues() {
        val data = AgencyReader.read(listOf(AgencyDataset(draper, resource("draper-trails.geojsonl"))))
        assertEquals(
            listOf(
                "Unmatched test-draper DogsAllowed values: Seasonal (1)",
                "Unmatched test-draper EquestriansAllowed values: Seasonal (1)",
            ),
            unmatchedReport(data),
        )
    }

    @Test
    fun aMappedDatasetsCreditIsItsMappings() {
        assertEquals("test-draper" to "CC-BY-4.0", draper.kind to draper.license)
        assertEquals("Draper City GIS Division", draper.attribution)
    }
}
