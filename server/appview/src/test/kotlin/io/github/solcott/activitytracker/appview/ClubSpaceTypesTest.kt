package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.index.ClubSpaceTypes
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubDiscussionSpaceType
import io.github.solcott.activitytracker.lexicon.app.ClubSpaceType
import io.github.solcott.activitytracker.lexicon.atgrp.MembersSpaceType
import io.github.solcott.activitytracker.lexicon.atgrp.MetaSpaceType
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarCollectionSpaceType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The club spaces' indexed collections (clubs/club-records): each a choice from what the space's type declares, except the events space, a
 * community calendar space that also holds our details and labels, which indexes at least the calendar's own collections.
 */
class ClubSpaceTypesTest {
    private val club = Did("did:plc:club")

    @Test
    fun eachClubSpaceIndexesOnlyCollectionsItsTypeDeclares() {
        val declared =
            mapOf(
                MetaSpaceType.NSID to MetaSpaceType.collections,
                MembersSpaceType.NSID to MembersSpaceType.collections,
                ClubSpaceType.NSID to ClubSpaceType.collections,
                ClubDiscussionSpaceType.NSID to ClubDiscussionSpaceType.collections,
            )
        declared.forEach { (type, collections) ->
            val space = SpaceUri.of(club, type, ClubSpaceTypes.SKEY)
            assertTrue(ClubSpaceTypes.isClubSpace(space), type)
            val indexed = ClubSpaceTypes.collections(space)
            assertEquals(emptySet(), indexed - collections.toSet(), "$type indexes collections its type doesn't declare")
        }
        assertEquals(emptySet(), ClubSpaceTypes.WRITER_COLLECTIONS - ClubDiscussionSpaceType.collections.toSet())
    }

    @Test
    fun theEventsSpaceIsTheCalendarsAndIndexesItsDeclaredCollections() {
        val events = SpaceUri.of(club, CalendarCollectionSpaceType.NSID, ClubSpaceTypes.SKEY)
        assertTrue(ClubSpaceTypes.isClubSpace(events))
        assertTrue(ClubSpaceTypes.isEvents(events))
        val indexed = ClubSpaceTypes.collections(events) + ClubSpaceTypes.EVENT_WRITER_COLLECTIONS
        assertEquals(emptySet(), CalendarCollectionSpaceType.collections.toSet() - indexed, "the calendar's own collections are indexed")
        assertEquals(
            setOf(Nsid.CALENDAR_EVENT, Nsid.CLUB_EVENT_DETAILS, Nsid.LABEL_RECORD, Nsid.CALENDAR_RSVP, Nsid.CLUB_RSVP_DETAILS),
            indexed,
        )
        assertFalse(Nsid.LABEL_RECORD in ClubSpaceTypes.EVENT_WRITER_COLLECTIONS, "labels only from the club's own copy")
    }

    @Test
    fun theRetiredEventsSpaceIsNoClubSpace() {
        val old = SpaceUri.of(club, "app.activitytracker.space.clubEvents", ClubSpaceTypes.SKEY)
        assertFalse(ClubSpaceTypes.isClubSpace(old))
        assertEquals(emptySet(), ClubSpaceTypes.collections(old))
    }
}
