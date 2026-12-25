package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.LinkCard
import io.github.solcott.activitytracker.data.activity.MediaEdit
import io.github.solcott.activitytracker.data.activity.NewPhoto
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.AppViewErrors
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

/** A description's mentions kept with it through every way it is written (feed/mentions), against the fake PDS. */
class TextMentionWritesTest {
    private val pds = FakeAthletePds()
    private val did = pds.did
    private val bob = Did("did:plc:bob")
    private val withBob = FacetedText("Näive line with @bob.test", listOf(mention(17, 26)))
    private val photo = NewPhoto(byteArrayOf(1, 2, 3), "image/webp", 4, 3)

    private fun draft(
        text: FacetedText? = withBob,
        visibility: String = Visibility.PUBLIC,
        start: String = "2026-10-14T09:00:00Z",
        heartRate: Int = 120,
    ) =
        ActivityDraft(
                type = ActivityType(Sport.RIDE),
                title = "Lunch loop",
                description = null,
                startedAt = Instant.parse(start),
                elapsed = 60.minutes,
                streams = ActivityStreamData(time = (0..3600 step 60).toList(), heartRate = List(61) { heartRate }),
            )
            .withDetails(text, diveSite = null, photos = emptyList())
            .withVisibility(VisibilityChoice(visibility))

    private fun record(uri: AtUri, visibility: String = Visibility.PUBLIC): ActivityRecord {
        val place = if (visibility == Visibility.PUBLIC) pds.repo else visibility
        return AtJson.decodeFromJsonElement(requireNotNull(pds.stored[place]?.get("${Nsid.FEED_ACTIVITY}/${uri.rkey}")))
    }

    private fun view(
        uri: AtUri,
        record: ActivityRecord = record(uri),
        visibility: String = Visibility.PUBLIC,
        combinedInto: AtUri? = null,
    ) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record = record,
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = visibility,
            combinedInto = combinedInto,
        )

    private fun edit(text: FacetedText?, media: List<MediaEdit> = emptyList()) =
        ActivityEdit(
            title = "Lunch loop",
            description = text?.text.orEmpty(),
            diveSite = null,
            media = media,
            descriptionFacets = text?.facets,
        )

    private val ActivityRecord.written: FacetedText?
        get() = description?.let { FacetedText(it, descriptionFacets) }

    @Test
    fun aNewActivityHoldsThemWhereItIsStoredAndNowhereElse() = runTest {
        val s = pds.session()
        for (visibility in listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF)) {
            val uri = s.activities.publish(draft(visibility = visibility))
            s.outbox.drain()
            assertEquals(withBob, record(uri, visibility).written, visibility)
            val place = if (visibility == Visibility.PUBLIC) pds.repo else visibility
            assertEquals(setOf(place), pds.stored.filterValues { "descriptionFacets" in it.toString() && uri.rkey!! in it.toString() }.keys)
            pds.stored.values.forEach { it.keys.removeAll { key -> key.endsWith(uri.rkey!!) } }
        }
    }

    @Test
    fun theBlanksTakenOffTheTextMoveThem() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft(FacetedText("\n  @bob.test  ", listOf(mention(3, 12)))))
        s.outbox.drain()
        assertEquals(FacetedText("@bob.test", listOf(mention(0, 9))), record(uri).written)
    }

    @Test
    fun ofTwoEditsOfflineTheLastTextGoesWithItsOwnMentions() = runTest {
        val s = pds.session()
        pds.offline = true
        val uri = s.activities.publish(draft())
        val first = view(uri, draft().toRecord(createdAt = Clock.System.now()))
        s.manager.edit(first, edit(FacetedText("First @bob.test", listOf(mention(6, 15)))))
        s.manager.edit(first, edit(FacetedText("Nobody now")))
        pds.offline = false
        s.outbox.drain()
        assertEquals(FacetedText("Nobody now"), record(uri).written)
    }

    @Test
    fun anEditOfThePhotosAloneKeepsThem() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        s.outbox.drain()
        s.manager.edit(view(uri), edit(record(uri).written, listOf(MediaEdit.Add(photo))))
        assertEquals(1, record(uri).media?.size)
        assertEquals(withBob, record(uri).written)
    }

    @Test
    fun aVisibilityChangeTakesThemAlong() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        s.outbox.drain()
        s.manager.setVisibility(view(uri), VisibilityChoice(Visibility.FOLLOWERS))
        s.outbox.drain()
        assertEquals(withBob, record(uri, Visibility.FOLLOWERS).written)
        assertNull(pds.stored[pds.repo]?.get("${Nsid.FEED_ACTIVITY}/${uri.rkey}"))
    }

    @Test
    fun aCombinedActivityStartsWithTheTextItComesFromAndARebuildKeepsItsOwn() = runTest {
        val s = pds.session()
        val watch = s.activities.publish(draft())
        val carols = FacetedText("@carol.test's file", listOf(mention(0, 11, Did("did:plc:carol"))))
        val edge = s.activities.publish(draft(carols, heartRate = 140))
        val third = s.activities.publish(draft(carols, start = "2026-10-14T09:01:00Z", heartRate = 130))
        s.outbox.drain()

        val combined = s.manager.combine(view(watch), view(edge))
        s.outbox.drain()
        assertEquals(withBob, record(combined).written)

        // Its text rewritten without anyone, then built again: a member's mentions never come back to words that aren't theirs.
        s.manager.edit(view(combined), edit(FacetedText("Just us")))
        s.outbox.drain()
        s.manager.combine(view(combined), view(third))
        s.outbox.drain()
        assertEquals(FacetedText("Just us"), record(combined).written)
        assertEquals(withBob, record(watch).written, "the member keeps its own")
    }

    // ---------------------------------------------------------------- Shown until the AppView has it

    @Test
    fun aRewriteShowsItsOwnMentionsUntilTheRecordIsServedWhateverIsServedOfThem() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft(text = FacetedText("Alone")))
        s.outbox.drain()
        val before = view(uri)
        s.manager.edit(before, edit(withBob))
        assertEquals(withBob.facets, s.feed.rewrites.applyTo(before).descriptionFacets, "shown at once")

        // The AppView has the record, and doesn't serve the mention: Bob refuses it.
        val served = view(uri).copy(descriptionFacets = null)
        assertNull(s.feed.rewrites.applyTo(served).descriptionFacets)
        val later = served.copy(record = served.record.copy(title = "Renamed elsewhere"))
        assertEquals("Renamed elsewhere", s.feed.rewrites.applyTo(later).record.title, "nothing is laid over it any more")
    }

    /** One save of the words and who sees them: the move is given the activity as it was before the edit. */
    @Test
    fun aSaveOfTheTextAndTheAudienceShowsTheNewTextAndThenWhatIsServed() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft(FacetedText("Alone"), visibility = Visibility.SELF))
        s.outbox.drain()
        val before = view(uri, record(uri, Visibility.SELF), Visibility.SELF)
        s.manager.edit(before, edit(withBob))
        s.manager.setVisibility(before, VisibilityChoice(Visibility.PUBLIC))
        s.outbox.drain()

        assertEquals(withBob, record(uri).written)
        val shown = s.feed.rewrites.applyTo(before)
        assertEquals(withBob, shown.record.written, "shown at once, so another edit starts from it")
        assertEquals(Visibility.PUBLIC, shown.visibility)
        s.feed.rewrites.applyTo(view(uri))
        val later = view(uri, record(uri).copy(title = "Renamed elsewhere"))
        assertEquals("Renamed elsewhere", s.feed.rewrites.applyTo(later).record.title, "nothing is laid over it any more")
    }

    @Test
    fun aRewriteThatLeavesTheTextKeepsWhatWasServedOfIt() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        s.outbox.drain()
        // Bob refuses: the author is served no link.
        val before = view(uri).copy(descriptionFacets = null)
        s.manager.edit(before, edit(withBob, listOf(MediaEdit.Add(photo))))
        val shown = s.feed.rewrites.applyTo(before)
        assertEquals(1, shown.media?.size)
        assertNull(shown.descriptionFacets)
    }

    // ---------------------------------------------------------------- Suggestions for one's own text

    private val bobs = GetMentionSuggestions.Person(ProfileViewBasic(did = bob, handle = Handle("bob.test")), within = Visibility.MUTUALS)
    private val found = GetMentionSuggestions.Output(people = listOf(bobs), places = emptyList())

    @Test
    fun aTextAboutNothingAsksWithoutASubject() = runTest {
        val s = pds.session()
        pds.mentionSuggestions = { found }
        assertEquals(found, s.feed.ownMentionSuggestions(null, " bo "))
        assertEquals(mapOf("q" to listOf("bo")), pds.suggestionsAsked.single())
    }

    @Test
    fun anActivityStillWaitingToUploadIsAskedAboutAsNone() = runTest {
        val s = pds.session()
        val uri = AtUri.of(did, Nsid.FEED_ACTIVITY, "3kd")
        pds.mentionSuggestions = { found.takeIf { _ -> "subject" !in it } }
        assertEquals(found, s.feed.ownMentionSuggestions(uri, "bo"))
        assertEquals(listOf(bobs), s.feed.alreadyMentioned(uri, listOf(bob)))
        assertEquals(
            listOf(setOf("subject", "q"), setOf("q"), setOf("subject", "mentioned"), setOf("mentioned")),
            pds.suggestionsAsked.map { it.keys },
        )
        assertEquals(listOf(bob.value), pds.suggestionsAsked.last()["mentioned"])
        // A comment's own call has no such second try: what it's on is gone.
        assertEquals(AppViewErrors.NOT_FOUND, assertFailsWith<XrpcException> { s.feed.mentionSuggestions(uri, "bo") }.error)
    }

    @Test
    fun aTextThatMentionsNobodyAsksNothing() = runTest {
        val s = pds.session()
        assertEquals(emptyList(), s.feed.alreadyMentioned(null, emptyList()))
        assertEquals(emptyList(), pds.suggestionsAsked)
    }

    @Test
    fun aSessionFromBeforeMentionsInTextsIsRefusedNothing() = runTest {
        // Its grant was made for the methods and collections of then, and nothing here adds one to either.
        val s = pds.session(AppScopes.DEFAULT_SCOPE)
        pds.mentionSuggestions = { found }
        val uri = s.activities.publish(draft(visibility = Visibility.FOLLOWERS))
        assertEquals(0, s.outbox.drain())
        assertEquals(withBob, record(uri, Visibility.FOLLOWERS).written)
        assertEquals(found, s.feed.ownMentionSuggestions(null, "bo"))
        assertEquals(listOf(bobs), s.feed.alreadyMentioned(null, listOf(bob)))
    }

    // ---------------------------------------------------------------- Copies take the words alone (D13)

    @Test
    fun theRecordSharedWithOtherAppsHoldsTheWordsAlone() = runTest {
        val s = pds.session()
        s.sharePrefs.save(true)
        s.outbox.drain()
        val uri = s.activities.publish(draft())
        s.outbox.drain()
        val shared = requireNotNull(pds.stored[pds.repo]?.get("${Nsid.FORMY_ACTIVITY}/${uri.rkey}")).jsonObject
        assertEquals(withBob.text, AtJson.decodeFromJsonElement<String>(shared.getValue("description")))
        assertEquals(emptySet(), shared.keys.filter { "acet" in it }.toSet())
        assertEquals(false, bob.value in shared.toString())
    }

    @Test
    fun aBlueskyPostNamesNobodyTheDescriptionMentions() = runTest {
        val s = pds.session()
        val rkey = s.activities.publish(draft()).rkey!!
        val link = "https://activitytracker.test/profile/$did/activity/$rkey"
        val uri = s.blueskyPosts.queue(rkey, "Lunch loop $link", LinkCard(link, "Lunch loop", withBob.text, image = null), language = null)
        s.outbox.drain()
        val post = requireNotNull(pds.stored[pds.repo]?.get("${Nsid.BSKY_FEED_POST}/${uri.rkey}")).toString()
        assertEquals(true, withBob.text in post, "the card's words")
        assertEquals(false, bob.value in post)
    }
}
