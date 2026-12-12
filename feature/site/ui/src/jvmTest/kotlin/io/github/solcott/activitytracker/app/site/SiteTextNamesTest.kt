package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.browse.BrowseList
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.NameScope
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeCaveSite
import io.github.solcott.activitytracker.app.fixtures.fakeCavernSite
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSiteConditions
import io.github.solcott.activitytracker.app.fixtures.fakeRegularEntry
import io.github.solcott.activitytracker.app.names.PlaceNameEvent
import io.github.solcott.activitytracker.app.names.PlaceNameFields
import io.github.solcott.activitytracker.app.names.PlaceNameTexts
import io.github.solcott.activitytracker.app.segment.CreatePlaceTexts
import io.github.solcott.activitytracker.app.segment.CreditLine
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.PlaceTexts
import io.github.solcott.activitytracker.app.segment.SiteKindTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatWhole
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.SegmentNameVoteDirection
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.TimeZone

/**
 * Every string the dive site page's and a place's names section's texts choose exists, and they read as both UIs show them
 * (dev/shared-display-text): `SharedTextNamesTest` can't see a feature's contracts.
 */
class SiteTextNamesTest {
    private val renamed = SiteSamples.renamed
    private val site = checkNotNull(renamed.site)
    private val bobs = renamed.proposals.first()
    private val alices = renamed.proposals.last()

    @Test
    fun everyNameTheCreateFormChoosesHasItsString() {
        val texts =
            UnitSystem.entries.map { CreateSiteTexts.radius(100, it) } +
                CreateSiteUnavailable.entries.map(CreateSiteTexts::unavailable) +
                CreateSiteTexts.publicNote(namesDive = true) +
                listOf(
                    CreateSiteTexts.radiusTitle,
                    CreateSiteTexts.radiusHelp,
                    CreatePlaceTexts.nameTitle,
                    CreatePlaceTexts.unnamed,
                    CreatePlaceTexts.visibilityTitle,
                    CreateSiteTexts.visibilitySummary,
                    CreateSiteTexts.barTitle,
                    CreatePlaceTexts.publish(true),
                    CreatePlaceTexts.publish(false),
                ) +
                listOf(CreateSiteSamples.all.getValue(SampleKind.LOADED), CreateSiteSamples.all.getValue(SampleKind.INVALID))
                    .flatMap { listOf(it, it.copy(limitReached = true)) }
                    .map(CreateSiteTexts::barLine)
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    @Test
    fun everyNameThePageChoosesHasItsString() {
        val conditions = fakeDiveSiteConditions()
        val statuses = listOf(SegmentStatus.PROPOSED, SegmentStatus.DUPLICATE, SegmentStatus.ARCHIVED).map { site.copy(status = it) }
        val texts =
            UnitSystem.entries.flatMap { units ->
                listOf(SiteTexts.radius(site, units)) +
                    SiteTexts.conditionLines(conditions, units) +
                    SiteTexts.monthLines(conditions, units)
            } +
                statuses.flatMap { listOfNotNull(SiteTexts.status(it), SiteTexts.statusHelp(it)) } +
                SiteTexts.credit(checkNotNull(SiteSamples.proposed.site)).map { it.text } +
                listOfNotNull(
                    SiteTexts.createdBy(site),
                    SiteTexts.regularsTitle,
                    SiteTexts.regularsNone,
                    SiteTexts.yourVisits(fakeRegularEntry(rank = 4, visits = 6)),
                    SiteTexts.conditionsTitle,
                    SiteTexts.conditionsFrom(conditions),
                    SiteTexts.dives,
                    SiteTexts.noDives,
                    PlaceTexts.openOriginal,
                    PlaceNameTexts.originally("Ras Mohammed"),
                    PlaceNameTexts.propose,
                    PlaceNameTexts.proposals,
                    PlaceNameTexts.history,
                    PlaceNameTexts.edit,
                    PlaceNameTexts.delete,
                    PlaceNameTexts.votingUnavailable,
                    PlaceNameTexts.proposedBy(bobs),
                    PlaceNameTexts.voteUp(bobs),
                    PlaceNameTexts.voteDown(bobs),
                    PlaceNameTexts.historyEntry(renamed.history.single(), TimeZone.UTC),
                    PlaceNameTexts.historyBy(renamed.history.single()),
                    PlaceNameTexts.summary("Blue Hole", 2, canPropose = false),
                    PlaceNameTexts.summary("Blue Hole", 0, canPropose = true),
                    SitePageTexts.conditionsTitle,
                    SitePageTexts.conditionsNone,
                    SitePageTexts.namesTitle,
                    SitePageTexts.aboutTitle,
                    SitePageTexts.topRegular,
                    SitePageTexts.yourDives,
                    SitePageTexts.yourDivesNone,
                    SitePageTexts.monthColumns.month,
                    SitePageTexts.monthColumns.water,
                    SitePageTexts.monthColumns.visibility,
                    SitePageTexts.monthColumns.dives,
                    SitePageTexts.regularValue(fakeRegularEntry(rank = 4, visits = 6), SiteKind.DIVE),
                    SitePageTexts.yourRank(fakeRegularEntry(rank = 4, visits = 6)),
                ) +
                (statuses + site).flatMap { listOf(SitePageTexts.eyebrow(it), SitePageTexts.aboutSummary(it)) } +
                pageFigureTexts(conditions)
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    @Test
    fun everyNameASummitOrPassChoosesHasItsString() {
        val summit = SiteSamples.summit
        val visits = checkNotNull(summit.yourVisits)
        val kinds = listOf(SiteKind.SUMMIT, SiteKind.PASS)
        val texts =
            UnitSystem.entries.flatMap { units ->
                listOf(SiteSamples.summit, SiteSamples.pass)
                    .mapNotNull { it.sign(units) }
                    .flatMap { sign ->
                        listOfNotNull(sign.kicker, sign.elevation?.value, sign.elevation?.unit, sign.elevation?.spoken) +
                            sign.figures.flatMap { listOf(it.value, it.label) }
                    }
            } +
                kinds.flatMap { kind ->
                    listOf(
                        SitePageTexts.yourVisitsTitle(kind),
                        SitePageTexts.yourBoardTitle(kind),
                        SiteTexts.visitsHeading(kind),
                        SiteTexts.noVisits(kind),
                        SiteTexts.regularsNone(kind),
                        SiteRegularsTexts.visits(4, kind),
                        SiteRegularsTexts.empty(kind),
                        SiteKindTexts.proposalPlace(kind, "Kings Peak"),
                    )
                } +
                SitePageTexts.yourVisitFigures(visits).flatMap { listOf(it.value, it.label) } +
                listOfNotNull(SitePageTexts.firstThisYear(visits))
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    @Test
    fun everyNameACaveOrCavernChoosesHasItsString() {
        val sites = listOf(fakeCaveSite(), fakeCavernSite())
        val texts =
            sites.map(SiteTexts::kicker) +
                sites.mapNotNull(SiteTexts::warning).flatMap { listOf(it.title, it.line, it.spoken) } +
                sites.mapNotNull(SiteTexts::access)
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    @Test
    fun aSummitsSignCarriesItsElevationAndCountsAndAPassWithoutThemItsGlyphAlone() {
        val summit = checkNotNull(SiteSamples.summit.sign(UnitSystem.Metric))
        assertEquals(PlaceSignLook.Summit, summit.look)
        assertEquals(AppText.written(formatWhole(4123)), summit.elevation?.value)
        assertEquals(AppText.named("unit_symbol_m"), summit.elevation?.unit)
        assertEquals(3, summit.figures.size, "Visits, This year and Athletes")
        assertEquals(AppText.named("unit_symbol_ft"), SiteSamples.summit.sign(UnitSystem.Imperial)?.elevation?.unit)
        val pass = checkNotNull(SiteSamples.pass.sign(UnitSystem.Metric))
        assertEquals(PlaceSignLook.Pass, pass.look)
        assertTrue(pass.showsSaddle)
        assertNull(pass.elevation, "no elevation known: the glyph alone")
        assertNull(SiteSamples.pass.yourVisits, "never crossed: no Your summits card")
        assertTrue(SiteSamples.loaded.sign(UnitSystem.Metric)?.elevation == null, "a dive site has no tile")
    }

    /** The page's figures, summaries and month rows from [conditions], in each unit system. */
    private fun pageFigureTexts(conditions: DiveSiteConditions): List<AppText> =
        UnitSystem.entries.flatMap { units ->
            (SitePageTexts.signFigures(conditions, units) + SitePageTexts.conditionFigures(conditions, units)).flatMap {
                listOf(it.value, it.label)
            } +
                listOfNotNull(SitePageTexts.morePhotos(9)) +
                SitePageTexts.conditionsSummary(conditions, units) +
                SitePageTexts.months(conditions, units).flatMap { listOf(it.month, it.water, it.visibility, it.dives) }
        }

    @Test
    fun conditionsReadInTheViewersUnits() {
        val metric = SiteTexts.conditionLines(fakeDiveSiteConditions(), UnitSystem.Metric).first() as AppText.Named
        val imperial = SiteTexts.conditionLines(fakeDiveSiteConditions(), UnitSystem.Imperial).first() as AppText.Named
        assertEquals("dive_site_conditions_temperature", metric.name)
        assertTrue(names(metric).contains("unit_temperature_c"))
        assertTrue(names(imperial).contains("unit_temperature_f"))
        assertEquals(2, SiteTexts.monthLines(fakeDiveSiteConditions(), UnitSystem.Metric).size)
        assertTrue(SiteTexts.monthLines(fakeDiveSiteConditions().copy(months = emptyList()), UnitSystem.Metric).isEmpty())
    }

    @Test
    fun aDuplicateOffersItsOriginalAndAnActiveSiteSaysNothing() {
        assertTrue(SiteTexts.offersOriginal(checkNotNull(SiteSamples.duplicate.site)))
        assertFalse(SiteTexts.offersOriginal(site))
        assertNull(SiteTexts.statusHelp(site))
        assertEquals(
            listOf(CreditLine(checkNotNull(PlaceTexts.license("CC0-1.0")))),
            SiteTexts.credit(site),
            "only its licence, unlinked",
        )
    }

    @Test
    fun aVoteTapSendsItsDirectionOrTakesTheVoteBack() {
        // Bob's proposal carries the viewer's vote for it.
        assertEquals(PlaceNameEvent.Vote(bobs.uri, null), PlaceNameTexts.voteEvent(bobs, up = true))
        assertEquals(PlaceNameEvent.Vote(bobs.uri, SegmentNameVoteDirection.DOWN), PlaceNameTexts.voteEvent(bobs, up = false))
        assertTrue(PlaceNameTexts.votedUp(bobs))
        assertFalse(PlaceNameTexts.votedDown(bobs))
        assertTrue(renamed.names.isOwn(alices))
        assertFalse(renamed.names.isOwn(bobs))
    }

    @Test
    fun totalsAreGroupedAndAnEmptySectionTakesNoSpace() {
        val entry = PlaceNameTexts.historyEntry(renamed.history.single(), TimeZone.UTC) as AppText.Named
        assertTrue(entry.args.contains(AppText.written(formatWhole(1_204))), "${entry.args}")
        assertFalse(PlaceNameTexts.shows(0, 0, canPropose = false, PlaceNameFields()))
        assertTrue(PlaceNameTexts.shows(0, 0, canPropose = true, PlaceNameFields()))
    }

    @Test
    fun everyNameBrowseChoosesHasItsString() {
        val browse = SiteBrowseSamples
        val texts =
            BrowseList.entries.mapNotNull(SiteBrowseTexts::message) +
                NameScope.entries.map(MapBrowseTexts::scope) +
                listOf(
                    SiteBrowseTexts.searchLabel,
                    SiteBrowseTexts.capped,
                    SiteBrowseTexts.noneHere,
                    MapBrowseTexts.searchEverywhere,
                    SiteBrowseTexts.noResults(browse.nothingHere),
                    SiteBrowseTexts.noResults(
                        browse.nothingHere.let { it.copy(browse = it.browse.copy(scope = NameScope.Everywhere)) },
                    ),
                )
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Written,
            is AppText.Zone,
            is AppText.Time -> emptyList()
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
        }
}
