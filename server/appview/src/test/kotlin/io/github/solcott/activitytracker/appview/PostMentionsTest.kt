package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Mentions on a post's comments (feed/mentions): served as on an activity's, and suggested with no place as being on it. */
class PostMentionsTest : PostTestBase() {
    @Test
    fun aPostOffersItsConversationAndNoPlaceAsBeingOnIt() = testApplication {
        application { appView(config, db, verifier) }
        aliceProposes()
        share()
        val people = client.xrpcOk(GetMentionSuggestions.method, mapOf("subject" to postUri()), bob)
        assertEquals(emptyList(), people.people, "alice admits only mutuals")
        commit(alice, Nsid.ACTOR_PROFILE, "self", """{"mentionPolicy":"public"}""")
        val output = client.xrpcOk(GetMentionSuggestions.method, mapOf("subject" to postUri()), bob)
        assertEquals(listOf(alice to "author"), output.people.map { it.account.did.value to it.role })
        assertEquals(emptyList(), output.places)
        val place = client.xrpcOk(GetMentionSuggestions.method, mapOf("subject" to postUri(), "q" to "trail 2"), bob).places.single()
        assertEquals(seg, place.segment?.uri?.value)
        assertNull(place.onSubject)
        assertNull(place.distanceMeters)
    }

    @Test
    fun aPostsCommentServesItsMentions() = testApplication {
        application { appView(config, db, verifier) }
        aliceProposes()
        share()
        commit(alice, Nsid.ACTOR_PROFILE, "self", """{"mentionPolicy":"public"}""")
        val mention = """{"${'$'}type":"${Nsid.BSKY_RICHTEXT_FACET}#mention","did":"$alice"}"""
        commit(
            bob,
            Nsid.FEED_COMMENT,
            "3kc1",
            """{"subject":{"uri":"${postUri()}","cid":"bafypost"},"text":"@alice.test yes",""" +
                """"facets":[{"index":{"byteStart":0,"byteEnd":11},"features":[$mention]}],"createdAt":"$now"}""",
        )
        val comment = client.xrpcOk(GetComments.method, mapOf("uri" to postUri()), carol).threads!!.single().root!!
        assertEquals(listOf(alice), comment.facets!!.flatMap { it.features }.map { (it as FacetFeature.Mention).did.value })
    }
}
