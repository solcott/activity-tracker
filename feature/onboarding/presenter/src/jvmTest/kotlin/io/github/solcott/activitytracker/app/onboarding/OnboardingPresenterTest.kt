package io.github.solcott.activitytracker.app.onboarding

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.SessionTestFixture
import io.github.solcott.activitytracker.app.awaitUntil
import io.github.solcott.activitytracker.app.presenterTestOf
import io.github.solcott.activitytracker.app.profile.AvatarImage
import io.github.solcott.activitytracker.app.profile.EditProfileLimits
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.io.bytestring.ByteString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Onboarding (profile/onboarding): started from Bluesky, saved only on Continue, People you know only when anyone's in it. */
class OnboardingPresenterTest {
    private val fixture =
        SessionTestFixture().apply {
            bskyProfileRecord =
                """{"${'$'}type":"app.bsky.actor.profile","displayName":"Alice","description":"Rides bikes",""" +
                    """"avatar":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkbsky"},"mimeType":"image/jpeg","size":7}}"""
        }

    private fun someoneToFollow() {
        fixture.bskyFollows = listOf("did:plc:bob", "did:plc:nobody")
        fixture.blueskyUsers["did:plc:bob"] = """{"did":"did:plc:bob","handle":"bob.test","displayName":"Bob"}"""
    }

    /** Alice's profile records written, after the outbox ran. */
    private suspend fun profilesWritten(repos: SessionTestFixture.Repos): List<JsonObject> {
        repos.activities.sync()
        return fixture.putRecords.filter { it["${'$'}type"]?.jsonPrimitive?.content == Nsid.ACTOR_PROFILE }
    }

    @Composable
    private fun present(repos: SessionTestFixture.Repos, navigator: FakeNavigator = FakeNavigator(OnboardingScreen)) =
        OnboardingPresenter(navigator, repos.profiles, repos.bluesky, repos.blueskyFollows, repos.defaults, repos.onboarding)

    private fun bskyWrites() = fixture.putRecords.filter { it["${'$'}type"]?.jsonPrimitive?.content.orEmpty().startsWith("app.bsky.") }

    @Test
    fun startsFromTheBlueskyProfile() = runTest {
        val repos = fixture.repos()
        presenterTestOf({ present(repos) }) {
            val loaded = awaitUntil { it.loaded }
            assertEquals("Alice", loaded.displayName.text.toString())
            assertEquals("Rides bikes", loaded.description.text.toString())
            assertTrue(loaded.avatar is AvatarImage.Saved)
            assertTrue(loaded.canContinue)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun continueSavesReusingTheBlueskyPhotoThenShowsPeopleYouKnow() = runTest {
        someoneToFollow()
        val repos = fixture.repos()
        val navigator = FakeNavigator(OnboardingScreen)
        presenterTestOf({ present(repos, navigator) }) {
            val ready = awaitUntil { it.loaded && it.suggestions.items.isNotEmpty() }
            assertEquals(2, ready.stepCount)
            ready.displayName.setTextAndPlaceCursorAtEnd("Alice A.")
            ready.eventSink(OnboardingEvent.Continue)
            // A second tap while the first is saving writes nothing more.
            ready.eventSink(OnboardingEvent.Continue)
            val people = awaitUntil { it.step == OnboardingStep.People }
            assertEquals(listOf(Did("did:plc:bob")), people.suggestions.items.map { it.did })

            people.eventSink(OnboardingEvent.Open(Did("did:plc:bob")))
            assertEquals(ProfileScreen("did:plc:bob"), navigator.awaitNextScreen())
            people.eventSink(OnboardingEvent.Done)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val written = profilesWritten(repos).single()
        assertEquals("Alice A.", written["displayName"]?.jsonPrimitive?.content)
        assertEquals("Rides bikes", written["description"]?.jsonPrimitive?.content)
        assertEquals("bafkbsky", written["avatar"]?.jsonObject?.get("ref")?.jsonObject?.get("${'$'}link")?.jsonPrimitive?.content)
        assertTrue(bskyWrites().isEmpty(), "no app.bsky record is ever written")
        assertFalse(repos.onboarding.shouldOpen(), "Done ends onboarding on this device")
    }

    @Test
    fun withNoOneToFollowContinueEndsOnboardingAfterOnePage() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(OnboardingScreen)
        presenterTestOf({ present(repos, navigator) }) {
            val ready = awaitUntil { it.loaded && it.suggestions.hasLoaded }
            assertEquals(1, ready.stepCount)
            assertNull(ready.stepText, "no step count with one page")
            ready.eventSink(OnboardingEvent.RemoveAvatar)
            awaitUntil { it.avatar == null }.eventSink(OnboardingEvent.Continue)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertNull(profilesWritten(repos).single()["avatar"], "a removed photo isn't carried over")
        assertFalse(repos.onboarding.shouldOpen())
    }

    @Test
    fun aPickedPhotoIsUploadedInPlaceOfBlueskys() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(OnboardingScreen)
        presenterTestOf({ present(repos, navigator) }) {
            awaitUntil { it.loaded }.eventSink(OnboardingEvent.AvatarPicked(ByteString(1, 2, 3)))
            awaitUntil { it.avatar is AvatarImage.Picked }.eventSink(OnboardingEvent.Continue)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val link = profilesWritten(repos).single()["avatar"]?.jsonObject?.get("ref")?.jsonObject?.get("${'$'}link")?.jsonPrimitive?.content
        assertTrue(link != null && link != "bafkbsky", "the picked photo is its own blob")
    }

    @Test
    fun skipWritesNothingAndEndsOnboarding() = runTest {
        someoneToFollow()
        val repos = fixture.repos()
        val navigator = FakeNavigator(OnboardingScreen)
        presenterTestOf({ present(repos, navigator) }) {
            awaitUntil { it.loaded }.eventSink(OnboardingEvent.Skip)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(profilesWritten(repos).isEmpty())
        assertTrue(bskyWrites().isEmpty())
        assertFalse(repos.onboarding.shouldOpen())
    }

    @Test
    fun aBioOverTheLimitHoldsContinueBack() = runTest {
        val repos = fixture.repos()
        presenterTestOf({ present(repos) }) {
            val loaded = awaitUntil { it.loaded }
            loaded.description.setTextAndPlaceCursorAtEnd("x".repeat(EditProfileLimits.DESCRIPTION_MAX_LENGTH + 1))
            // The state reads the fields live, so typing publishes no state to wait for.
            assertTrue(loaded.bioTooLong)
            assertFalse(loaded.canContinue)
            assertTrue(loaded.bioCounter != null)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theChosenAudienceIsSavedOnContinue() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(OnboardingScreen)
        presenterTestOf({ present(repos, navigator) }) {
            val ready = awaitUntil { it.loaded && it.audience != null }
            assertEquals(Visibility.PUBLIC, ready.audience?.activity, "new activities start out Public")
            ready.audience?.eventSink?.invoke(VisibilityEvent.ActivityChanged(Visibility.FOLLOWERS))
            awaitUntil { it.audience?.activity == Visibility.FOLLOWERS }.eventSink(OnboardingEvent.Continue)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(Visibility.FOLLOWERS, repos.defaults.current.value?.activity)
    }

    @Test
    fun skipKeepsTheAudienceItStartedWith() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(OnboardingScreen)
        presenterTestOf({ present(repos, navigator) }) {
            awaitUntil { it.audience != null }.audience?.eventSink?.invoke(VisibilityEvent.ActivityChanged(Visibility.SELF))
            awaitUntil { it.audience?.activity == Visibility.SELF }.eventSink(OnboardingEvent.Skip)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(Visibility.PUBLIC, repos.defaults.current.value?.activity)
    }

    @Test
    fun backFromPeopleYouKnowReturnsToWelcome() = runTest {
        someoneToFollow()
        val repos = fixture.repos()
        presenterTestOf({ present(repos) }) {
            awaitUntil { it.loaded && it.suggestions.items.isNotEmpty() }.eventSink(OnboardingEvent.Continue)
            awaitUntil { it.step == OnboardingStep.People }.eventSink(OnboardingEvent.Back)
            val back = awaitUntil { it.step == OnboardingStep.Profile }
            assertEquals("Alice", back.displayName.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, profilesWritten(repos).size, "the profile stays saved")
    }
}
