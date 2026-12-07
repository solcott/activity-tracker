package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class CombineRulesTest {
    private val did = Did("did:plc:alice")

    private fun uri(rkey: String) = AtUri.of(did, Nsid.FEED_ACTIVITY, rkey)

    private fun view(members: Int = 0, combinedInto: AtUri? = null) =
        ActivityView(
            uri = uri("3kride"),
            cid = Cid("bafyride"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record =
                ActivityRecord(
                    Sport.RIDE,
                    startedAt = Instant.parse("2026-10-01T07:00:00Z"),
                    elapsedTime = 2700,
                    createdAt = Instant.parse("2026-10-01T08:00:00Z"),
                    combined = if (members == 0) null else CombinedActivity((1..members).map { uri("3kmember$it") }),
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.parse("2026-10-01T08:00:00Z"),
            combinedInto = combinedInto,
        )

    @Test fun aPlainActivityTakesAnother() = assertTrue(CombineRules.canCombine(view()))

    @Test
    fun aCombinedActivityTakesAnotherUnderItsLimit() = assertTrue(CombineRules.canCombine(view(members = CombinedActivity.MAX_MEMBERS - 1)))

    @Test fun aFullCombinedActivityTakesNoMore() = assertFalse(CombineRules.canCombine(view(members = CombinedActivity.MAX_MEMBERS)))

    @Test fun aMemberIsCombinedThroughItsCombinedActivity() = assertFalse(CombineRules.canCombine(view(combinedInto = uri("3kcombined"))))
}
