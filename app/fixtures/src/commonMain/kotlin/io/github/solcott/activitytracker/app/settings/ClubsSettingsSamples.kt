package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.fakeClub
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.dataresult.DataError
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Settings → Clubs (clubs/club-feed, clubs/club-stats): shown and listed by default, in three clubs, one off feeds and one off stats. */
object ClubsSettingsSamples {
    private val clubs: ImmutableList<ClubFeedChoiceRow> =
        persistentListOf(
            ClubFeedChoiceRow(
                "did:plc:lonepeak",
                "Lone Peak Runners",
                null,
                shown = true,
                membersShown = true,
                toNonMembers = true,
                club = fakeClub("did:plc:lonepeak", "Lone Peak Runners"),
            ),
            ClubFeedChoiceRow(
                "did:plc:wasatch",
                "Wasatch Gravel Collective",
                null,
                shown = false,
                club = fakeClub("did:plc:wasatch", "Wasatch Gravel Collective"),
            ),
            ClubFeedChoiceRow(
                "did:plc:nordic",
                "Solitude Nordic Club",
                null,
                shown = true,
                listed = false,
                club = fakeClub("did:plc:nordic", "Solitude Nordic Club"),
            ),
        )

    val all: Map<String, ClubsSettingsState>
        get() =
            contentSamples<ImmutableList<ClubFeedChoiceRow>, ClubsSettingsState>(persistentListOf(), clubs) {
                ClubsSettingsState(it, showByDefault = true, listedInStats = true)
            }

    /**
     * Beyond [all]: in no club, kept off by default, listed in no club's stats, a save that failed, a change still waiting to upload, and a
     * session that must sign in again.
     */
    val variants: Map<String, ClubsSettingsState>
        get() =
            mapOf(
                "noClubs" to ClubsSettingsState(ContentStates.loaded(persistentListOf()), showByDefault = true, listedInStats = true),
                "keptOffByDefault" to ClubsSettingsState(ContentStates.loaded(clubs), showByDefault = false, listedInStats = true),
                "statsOffEverywhere" to ClubsSettingsState(ContentStates.loaded(clubs), showByDefault = true, listedInStats = false),
                "saveFailed" to
                    ClubsSettingsState(
                        ContentStates.loaded(clubs),
                        showByDefault = true,
                        listedInStats = true,
                        error = UiError(UiError.Kind.SaveClubFeedChoice, DataError.Network),
                    ),
                "saveWaiting" to
                    ClubsSettingsState(ContentStates.loaded(clubs), showByDefault = true, listedInStats = true, saveWaiting = true),
                "unreadable" to ClubsSettingsState(ContentStates.loaded(clubs), readError = UiError(UiError.Kind.LoadSettings)),
                "signInAgain" to ClubsSettingsState(ContentStates.loaded(clubs), canUse = false),
            )
}
