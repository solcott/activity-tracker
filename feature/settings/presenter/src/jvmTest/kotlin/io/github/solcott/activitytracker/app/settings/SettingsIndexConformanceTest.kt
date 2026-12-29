package io.github.solcott.activitytracker.app.settings

import com.slack.circuit.runtime.CircuitUiState
import io.github.solcott.activitytracker.app.SessionTestFixture
import io.github.solcott.activitytracker.app.awaitUntil
import io.github.solcott.activitytracker.app.presenterTestOf
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.settings.SettingsIndex.Keys
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.PrivacyZone
import io.github.solcott.activitytracker.lexicon.app.PrivacyZonesRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * The search's index against the pages (ui/settings-search), one table checked like `ContentLoadingConformanceTest`: every entry resolves
 * to a live value through the pages' holders, every switch and choice changes through its event, and every setting on Activity defaults,
 * Privacy zones, Segments & groups and the units is indexed.
 */
class SettingsIndexConformanceTest {
    private val fixture =
        SessionTestFixture().apply {
            segmentPrefs = """{"${'$'}type":"app.activitytracker.actor.segmentPrefs","matching":true,"updatedAt":"2026-10-15T12:00:00Z"}"""
            privacyZones =
                AtJson.encodeToString(
                    PrivacyZonesRecord.serializer(),
                    PrivacyZonesRecord(
                        revision = "3l2aaaaaaaa22",
                        zones =
                            listOf(PrivacyZone(latitudeE7 = 400_150_000, longitudeE7 = -1_052_700_000, radiusMeters = 400, label = "Home")),
                    ),
                )
        }

    /** Each page's settings, by the key its control is changed through. */
    private val pageSettings: Map<String, List<String>> =
        mapOf(
            "Settings" to listOf(Keys.UNITS, Keys.SIGNED_OUT, Keys.MENTIONS, Keys.BLUESKY_SEARCH),
            "Activity defaults" to listOf(Keys.DEFAULTS_ACTIVITY) + DetailCategory.all.map(Keys::category),
            "Privacy zones" to listOf(Keys.ZONE_RADIUS, Keys.HIDE_ENDS),
            "Segments & groups" to listOf(Keys.MATCHING, Keys.LEADERBOARDS, Keys.BRACKETS, Keys.GROUPS),
        )

    @Test
    fun everySettingOnThePagesIsIndexed() {
        val indexed = SettingsIndex.entries.map { it.key }.toSet()
        for ((page, keys) in pageSettings) {
            for (key in keys) assertTrue(key in indexed, "$page's $key isn't in SettingsIndex")
        }
    }

    @Test
    fun everyEntryResolvesToALiveValueAndEvent() = runTest {
        val repos = fixture.repos()
        val sources =
            SettingsSources(
                repos.units,
                repos.defaults,
                repos.privacy,
                repos.segmentPrefs,
                repos.leaderboardBrackets,
                repos.groupPrefs,
                repos.blueskySearch,
                repos.organizations,
            )
        val summaries = SettingsState("alice.test", needsSignIn = false, units = repos.units.units.value, saving = false, error = null) {}
        presenterTestOf({
            val flights = rememberSingleFlight()
            val signedOut = rememberSignedOutSetting(repos.profiles, flights) {}
            val mentions = rememberMentionSetting(repos.profiles, repos.organizations, flights) {}
            // Settings itself reads these two for its list.
            rememberSettingsRead(signedOut::read, mentions::read)
            val holders = rememberSearchHolders(sources, flights, signedOut, mentions) {}
            Live(holders, SettingsIndex.entries.associate { it.key to holders.matchesOf(it, summaries) })
        }) {
            val (holders, live) = awaitUntil { (_, matches) -> matches.values.all { it.isNotEmpty() } }
            // Those that change what others offer go last: new activities cap the categories, matching hides the boards.
            val last = listOf(Keys.DEFAULTS_ACTIVITY, Keys.MATCHING)
            for (entry in SettingsIndex.entries.sortedBy { last.indexOf(it.key) }) {
                val matches = live.getValue(entry.key)
                assertTrue(matches.isNotEmpty(), "${entry.key} resolves to no value")
                for (match in matches) {
                    when (match) {
                        is SettingsMatch.Page -> assertNotNull(pageOf(match.key), "${match.key} opens no page")
                        is SettingsMatch.Toggle -> {
                            holders.toggle(match.key, !match.checked)
                            awaitUntil { (_, now) -> now.getValue(entry.key).toggle(match.key)?.checked == !match.checked }
                        }
                        is SettingsMatch.Choice -> {
                            val other = match.options.first { it.key != match.selected && it.unavailable == null }.key
                            holders.choose(match.key, other)
                            awaitUntil { (_, now) ->
                                val choice = now.getValue(entry.key).choice(match.key)
                                choice?.selected == other && choice.enabled
                            }
                        }
                    }
                }
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun everyPageEntryOpensAPage() {
        val pages = SettingsIndex.entries.filter { it.kind == SettingKind.PAGE }
        assertEquals(pages.size, pages.count { pageOf(it.key) != null })
    }

    /** The holders and each entry's matches, as one state the test follows. */
    private data class Live(val holders: SearchHolders, val matches: Map<String, List<SettingsMatch>>) : CircuitUiState

    private fun List<SettingsMatch>.toggle(key: String) = filterIsInstance<SettingsMatch.Toggle>().firstOrNull { it.key == key }

    private fun List<SettingsMatch>.choice(key: String) = filterIsInstance<SettingsMatch.Choice>().firstOrNull { it.key == key }
}
