package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.BskyActorSuggestion
import io.github.solcott.activitytracker.lexicon.app.BskySearchActorsTypeahead
import kotlin.test.Test
import kotlin.test.assertEquals

/** Bluesky's typeahead answer, as its public AppView sends it, decodes to the fields sign-in shows (auth/handle-typeahead). */
class BskySearchActorsTypeaheadTest {
    @Test
    fun decodesAResponseWithFieldsWeDontModel() {
        val json =
            """
            {"actors":[
              {"did":"did:plc:abc","handle":"alice.bsky.social","displayName":"Alice","avatar":"https://cdn.bsky.app/img/avatar/plain/did:plc:abc/x@jpeg",
               "associated":{"chat":{"allowIncoming":"following"}},"viewer":{"muted":false,"blockedBy":false},
               "labels":[{"src":"did:plc:abc","uri":"at://did:plc:abc/app.bsky.actor.profile/self","val":"!no-unauthenticated","cts":"2024-01-01T00:00:00.000Z"}],
               "createdAt":"2023-05-01T00:00:00.000Z","verification":{"verifications":[],"verifiedStatus":"none","trustedVerifierStatus":"none"}},
              {"did":"did:plc:def","handle":"bob.example.com"}
            ]}
            """
                .trimIndent()
        val output = AtJson.decodeFromString(BskySearchActorsTypeahead.method.output, json)
        assertEquals(
            listOf(
                BskyActorSuggestion(
                    did = Did("did:plc:abc"),
                    handle = Handle("alice.bsky.social"),
                    displayName = "Alice",
                    avatar = "https://cdn.bsky.app/img/avatar/plain/did:plc:abc/x@jpeg",
                ),
                BskyActorSuggestion(did = Did("did:plc:def"), handle = Handle("bob.example.com")),
            ),
            output.actors,
        )
        assertEquals("app.bsky.actor.searchActorsTypeahead", BskySearchActorsTypeahead.method.nsid)
    }
}
