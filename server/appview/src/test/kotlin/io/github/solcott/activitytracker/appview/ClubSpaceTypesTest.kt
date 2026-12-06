package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.index.ClubSpaceTypes
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubDiscussionSpaceType
import io.github.solcott.activitytracker.lexicon.app.ClubEventsSpaceType
import io.github.solcott.activitytracker.lexicon.app.ClubSpaceType
import io.github.solcott.activitytracker.lexicon.atgrp.MembersSpaceType
import io.github.solcott.activitytracker.lexicon.atgrp.MetaSpaceType
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The club spaces' indexed collections are each a choice from what the space's type declares (clubs/club-records). */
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
                ClubEventsSpaceType.NSID to ClubEventsSpaceType.collections,
            )
        declared.forEach { (type, collections) ->
            val space = SpaceUri.of(club, type, ClubSpaceTypes.SKEY)
            assertTrue(ClubSpaceTypes.isClubSpace(space), type)
            val indexed = ClubSpaceTypes.collections(space)
            assertEquals(emptySet(), indexed - collections.toSet(), "$type indexes collections its type doesn't declare")
        }
        assertEquals(emptySet(), ClubSpaceTypes.WRITER_COLLECTIONS - ClubDiscussionSpaceType.collections.toSet())
        assertEquals(emptySet(), ClubSpaceTypes.EVENT_WRITER_COLLECTIONS - ClubEventsSpaceType.collections.toSet())
    }
}
