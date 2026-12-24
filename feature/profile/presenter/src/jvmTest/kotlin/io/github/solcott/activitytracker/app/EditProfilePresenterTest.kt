package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.profile.AvatarImage
import io.github.solcott.activitytracker.app.profile.EditProfileEvent
import io.github.solcott.activitytracker.app.profile.EditProfilePresenter
import io.github.solcott.activitytracker.app.profile.EditProfileScreen
import io.github.solcott.activitytracker.app.profile.EditProfileState
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.profile.DetailGroup
import io.github.solcott.activitytracker.data.profile.ProfileSports
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.ProfileRecord
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.isLoading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.io.bytestring.ByteString
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

class EditProfilePresenterTest {
    private val fixture = SessionTestFixture()

    @Test
    fun aReservedDisplayNameWarnsAndSaveStaysOffered() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice","sports":["run"]}"""
        fixture.reservedNames += "Specialized"
        val repos = fixture.repos()
        presenterTestOf({
            EditProfilePresenter(
                FakeNavigator(EditProfileScreen),
                repos.profiles,
                repos.units,
                repos.auth,
                repos.recentTypes,
                repos.mentions,
            )
        }) {
            val loaded = awaitUntil { it.loaded }
            assertNull(loaded.nameWarning)
            loaded.displayName.setTextAndPlaceCursorAtEnd("Specialized")
            val warned = awaitUntil { it.reservedName != null }
            assertEquals("Specialized", warned.reservedName)
            assertEquals(
                AppText.named("name_reserved_field_account", AppText.written("Specialized"), AppText.written(repos.profiles.handle)),
                warned.nameWarning,
            )
            assertTrue(warned.valid, "a warning never holds Save back")
            // The athlete's own account is the subject, so a reservation they own answers nothing.
            assertEquals("Specialized" to fixture.did.value, fixture.nameChecks.last())
            warned.displayName.setTextAndPlaceCursorAtEnd("Alice")
            awaitUntil { it.reservedName == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNewerNameWinsOverACheckInFlightAndAFailedCheckWarnsOfNothing() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice","sports":["run"]}"""
        fixture.reservedNames += "Specialized"
        val gate = CompletableDeferred<Unit>()
        fixture.nameCheckGate = gate
        val repos = fixture.repos()
        presenterTestOf({
            EditProfilePresenter(
                FakeNavigator(EditProfileScreen),
                repos.profiles,
                repos.units,
                repos.auth,
                repos.recentTypes,
                repos.mentions,
            )
        }) {
            val loaded = awaitUntil { it.loaded }
            loaded.displayName.setTextAndPlaceCursorAtEnd("Specialized")
            // The check of "Specialized" is in flight when the name changes again: only the newer name's answer shows.
            assertEquals("Specialized", fixture.nameChecksAsked.receive())
            fixture.failNameChecks = true
            loaded.displayName.setTextAndPlaceCursorAtEnd("Specialized Alice")
            assertEquals("Specialized Alice", fixture.nameChecksAsked.receive())
            gate.complete(Unit)
            // The failed check warns of nothing; a later one that answers does.
            fixture.failNameChecks = false
            loaded.displayName.setTextAndPlaceCursorAtEnd("Specialized Riders")
            assertEquals("Specialized Riders", fixture.nameChecksAsked.receive())
            val warned = awaitUntil {
                assertTrue(it.reservedName == null || it.displayName.text.toString() == "Specialized Riders", "only the last check warns")
                it.reservedName != null
            }
            assertEquals("Specialized", warned.reservedName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun sportsAreLoadedToggledCappedAndSaved() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice","sports":["run"]}"""
        val repos = fixture.repos()
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            assertEquals(listOf("run"), loaded.sports)
            assertTrue(loaded.isSportChosen("run"))

            loaded.eventSink(EditProfileEvent.ToggleSport("ride"))
            awaitUntil { it.sports == listOf("run", "ride") }.eventSink(EditProfileEvent.ToggleSport("run"))
            // The sheet's Cancel puts back the list it opened on.
            awaitUntil { it.sports == listOf("ride") }.eventSink(EditProfileEvent.ToggleSport("swim"))
            awaitUntil { it.sports == listOf("ride", "swim") }.eventSink(EditProfileEvent.SetSports(persistentListOf("ride")))
            val picked = awaitUntil { it.sports == listOf("ride") }
            // At most the lexicon's 16: a seventeenth pick is ignored.
            (1..20).forEach { picked.eventSink(EditProfileEvent.ToggleSport("s$it")) }
            awaitUntil { it.sports.size == ProfileSports.MAX }.eventSink(EditProfileEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued save is sent")
        val saved = fixture.putRecords.single()["sports"]?.jsonArray?.map { it.jsonPrimitive.content }
        assertEquals(listOf("ride") + (1..15).map { "s$it" }, saved)
    }

    @Test
    fun savingKeepsOtherFieldsAndShowsOnTheProfileAtOnce() = runTest {
        fixture.profileRecord =
            """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice","description":"Runner","units":"imperial"}"""
        val repos = fixture.repos()
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            assertEquals("Alice", loaded.displayName.text.toString())
            assertEquals("Runner", loaded.description.text.toString())

            loaded.displayName.setTextAndPlaceCursorAtEnd(" Alice A. ")
            loaded.description.clearText()
            loaded.eventSink(EditProfileEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued save is sent")

        val record = fixture.putRecords.single()
        assertEquals("Alice A.", record["displayName"]?.jsonPrimitive?.content)
        assertNull(record["description"], "a blank bio clears the field")
        assertEquals("imperial", record["units"]?.jsonPrimitive?.content)

        // The fake AppView still serves the old profile; the repository lays the saved edit over it.
        val shown = repos.profiles.profile(fixture.did.value)
        assertEquals("Alice A.", shown.displayName)
        assertNull(shown.description)
    }

    @Test
    fun aSaveWhileTheServerCantBeReachedClosesAndIsSentLater() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice"}"""
        val repos = fixture.repos()
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            fixture.failWrites = true
            loaded.displayName.setTextAndPlaceCursorAtEnd("Alice A.")
            loaded.eventSink(EditProfileEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, repos.activities.sync(), "queued until the server takes it")
        // The profile shows it at once, and edit profile, opened again, says it's waiting to upload.
        assertEquals("Alice A.", repos.profiles.profile(fixture.did.value).displayName)
        presenterTestOf({
            EditProfilePresenter(
                FakeNavigator(EditProfileScreen),
                repos.profiles,
                repos.units,
                repos.auth,
                repos.recentTypes,
                repos.mentions,
            )
        }) {
            val reopened = awaitUntil { it.loaded && it.saveWaiting }
            assertEquals("Alice A.", reopened.displayName.text.toString())
            cancelAndIgnoreRemainingEvents()
        }

        fixture.failWrites = false
        assertEquals(0, repos.activities.sync())
        assertEquals("Alice A.", fixture.putRecords.single()["displayName"]?.jsonPrimitive?.content)
    }

    @Test
    fun aFailedLoadSaysWhyAndRetryFillsTheForm() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice"}"""
        fixture.offline = true
        val repos = fixture.repos()
        presenterTestOf({
            EditProfilePresenter(
                FakeNavigator(EditProfileScreen),
                repos.profiles,
                repos.units,
                repos.auth,
                repos.recentTypes,
                repos.mentions,
            )
        }) {
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertEquals(DataError.Network, failed.content.errorOrNull)
            assertFalse(failed.loaded)
            assertNull(failed.error, "a load failure isn't the save's")

            fixture.offline = false
            val retry = CompletableDeferred<Unit>().also { fixture.gate = it }
            failed.eventSink(EditProfileEvent.Retry)
            assertTrue(awaitUntil { it.content.isLoading }.content.errorOrNull == null)
            retry.complete(Unit)
            assertEquals("Alice", awaitUntil { it.loaded }.displayName.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLaterLoadKeepsWhatWasTyped() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice"}"""
        val repos = fixture.repos()
        presenterTestOf({
            EditProfilePresenter(
                FakeNavigator(EditProfileScreen),
                repos.profiles,
                repos.units,
                repos.auth,
                repos.recentTypes,
                repos.mentions,
            )
        }) {
            val loaded = awaitUntil { it.loaded }
            val reads = fixture.profileReads
            loaded.displayName.setTextAndPlaceCursorAtEnd("Alice A.")
            fixture.offline = true
            loaded.eventSink(EditProfileEvent.Retry)
            awaitSettled { true }
            fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Someone else"}"""
            fixture.offline = false
            loaded.eventSink(EditProfileEvent.Retry)
            awaitSettled { fixture.profileReads > reads }

            val after = mostRecentItemOr(loaded)
            assertTrue(after.loaded, "a later load, failed or not, never hides the form")
            assertNull(after.content.errorOrNull)
            assertEquals("Alice A.", after.displayName.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionWithoutSpaceAccessAsksToSignInAgainAndStillEditsPublicDetails() = runTest {
        fixture.profileRecord =
            """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice","details":{"location":{"locality":"Portland"}}}"""
        fixture.scopeMissing = true
        val repos = fixture.repos()
        presenterTestOf({
            EditProfilePresenter(
                FakeNavigator(EditProfileScreen),
                repos.profiles,
                repos.units,
                repos.auth,
                repos.recentTypes,
                repos.mentions,
            )
        }) {
            val loaded = awaitUntil { it.loaded }
            assertTrue(loaded.needsSignIn)
            assertNull(loaded.error, "signing in again isn't a failed save")
            assertEquals("Portland", loaded.locality.text.toString())

            loaded.eventSink(EditProfileEvent.SignInAgain)
            repos.auth.session.first { it == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun savingAHiddenDetailWithoutSpaceAccessAsksToSignInAgainAndKeepsTheForm() = runTest {
        // A session whose grant doesn't cover the athlete's spaces: the save can't be queued.
        fixture.scope = "atproto"
        val repos = fixture.repos()
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            loaded.weight.setTextAndPlaceCursorAtEnd("60")
            loaded.eventSink(EditProfileEvent.VisibilityChanged(DetailGroup.Body, Visibility.MUTUALS))
            loaded.eventSink(EditProfileEvent.Save)
            val failed = awaitUntil { it.error != null && !it.saving }
            assertEquals(UiError.Kind.SignInAgain, failed.error?.kind)
            assertEquals("60", failed.weight.text.toString(), "what was entered stays")
            assertFalse(failed.saveWaiting, "nothing was queued")
            cancelAndIgnoreRemainingEvents()
        }
        navigator.assertPopIsEmpty()
    }

    @Test
    fun overLongNameIsInvalid() = runTest {
        val repos = fixture.repos()
        presenterTestOf({
            EditProfilePresenter(
                FakeNavigator(EditProfileScreen),
                repos.profiles,
                repos.units,
                repos.auth,
                repos.recentTypes,
                repos.mentions,
            )
        }) {
            val loaded = awaitUntil { it.loaded }
            loaded.displayName.setTextAndPlaceCursorAtEnd("a".repeat(EditProfileState.DISPLAY_NAME_MAX_LENGTH))
            assertTrue(loaded.valid)
            loaded.displayName.setTextAndPlaceCursorAtEnd("a".repeat(EditProfileState.DISPLAY_NAME_MAX_LENGTH + 1))
            assertFalse(loaded.valid)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun hiddenDetailsGoToTheirTierSpaceAndWeightIsStoredInGrams() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Imperial)
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            assertEquals(Visibility.SELF, loaded.visibility.weight, "unset details default to Only me")

            loaded.weight.setTextAndPlaceCursorAtEnd("150")
            loaded.eventSink(EditProfileEvent.VisibilityChanged(DetailGroup.Body, Visibility.MUTUALS))
            loaded.locality.setTextAndPlaceCursorAtEnd("Portland")
            loaded.eventSink(EditProfileEvent.VisibilityChanged(DetailGroup.Location, Visibility.PUBLIC))
            loaded.eventSink(EditProfileEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued save is sent")

        val record = fixture.putRecords.single()
        assertEquals("Portland", record["details"]?.jsonObject?.get("location")?.jsonObject?.get("locality")?.jsonPrimitive?.content)
        assertNull(record["details"]?.jsonObject?.get("weight"), "a Mutuals detail never goes in the public record")
        val hidden = fixture.privateDetailsPuts.last()
        assertEquals(68_039L, hidden["details"]?.jsonObject?.get("weight")?.jsonPrimitive?.long)
        assertEquals(Visibility.MUTUALS, hidden["visibility"]?.jsonPrimitive?.content)
    }

    @Test
    fun heightIsEnteredInFeetAndInchesAndDefaultsToOnlyMe() = runTest {
        fixture.privateDetails = """{"details":{"height":1803},"visibility":{}}"""
        val repos = fixture.repos(defaultUnits = UnitSystem.Imperial)
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            assertEquals("5", loaded.height.text.toString())
            assertEquals("11", loaded.heightInches.text.toString())
            assertEquals(Visibility.SELF, loaded.visibility.weight)

            loaded.heightInches.setTextAndPlaceCursorAtEnd("13")
            assertTrue(loaded.valid, "13 in past 5 ft is still a height")
            loaded.height.setTextAndPlaceCursorAtEnd("tall")
            assertFalse(loaded.valid)
            loaded.height.setTextAndPlaceCursorAtEnd("6")
            loaded.heightInches.clearText()
            loaded.eventSink(EditProfileEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued save is sent")

        assertNull(fixture.putRecords.single()["details"], "an Only me height never goes in the public record")
        val hidden = fixture.privateDetailsPuts.last()
        assertEquals(1_829L, hidden["details"]?.jsonObject?.get("height")?.jsonPrimitive?.long)
        assertEquals(Visibility.SELF, hidden["visibility"]?.jsonPrimitive?.content)
    }

    @Test
    fun heightIsEnteredInCentimeters() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Metric)
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            loaded.height.setTextAndPlaceCursorAtEnd("400")
            assertFalse(loaded.valid)
            loaded.height.setTextAndPlaceCursorAtEnd("168")
            loaded.eventSink(EditProfileEvent.VisibilityChanged(DetailGroup.Body, Visibility.PUBLIC))
            loaded.eventSink(EditProfileEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued save is sent")
        assertEquals(1_680L, fixture.putRecords.single()["details"]?.jsonObject?.get("height")?.jsonPrimitive?.long)
    }

    @Test
    fun pickedAvatarShowsThenUploadsOnSave() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            assertNull(loaded.avatar)
            val jpeg = ByteString(1, 2, 3)
            loaded.eventSink(EditProfileEvent.AvatarPicked(jpeg))
            val picked = awaitItem()
            assertEquals(AvatarImage.Picked(jpeg), picked.avatar)
            picked.eventSink(EditProfileEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued save is sent")
        assertEquals(
            "bafkavatar",
            fixture.putRecords.single()["avatar"]?.jsonObject?.get("ref")?.jsonObject?.get("\$link")?.jsonPrimitive?.content,
        )
    }

    @Test
    fun theBarNamesThreeChangesThenHowManyMore() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice","description":"Runner"}"""
        val repos = fixture.repos()
        presenterTestOf({
            EditProfilePresenter(
                FakeNavigator(EditProfileScreen),
                repos.profiles,
                repos.units,
                repos.auth,
                repos.recentTypes,
                repos.mentions,
            )
        }) {
            val loaded = awaitUntil { it.loaded }
            assertEquals(emptyList(), loaded.changes, "opening the form changes nothing")
            assertFalse(loaded.canSave)

            loaded.displayName.setTextAndPlaceCursorAtEnd("Alice B")
            loaded.description.setTextAndPlaceCursorAtEnd("Runner and rider")
            loaded.eventSink(EditProfileEvent.ToggleSport("ride"))
            awaitUntil { it.changes.size == 3 }.eventSink(EditProfileEvent.ApproveFollowersChanged(true))
            val four = awaitUntil { it.changes.size == 4 }
            assertEquals(
                listOf("edit_profile_display_name", "edit_profile_description", "edit_profile_sports", "edit_profile_approve_followers"),
                four.changes.map { (it as AppText.Named).name },
            )
            assertEquals(AppText.count("edit_changes", 4), four.changesTitle)
            assertEquals(ChangeTexts.line(four.changes), four.changesLine)
            assertEquals("edit_changes_and_more", (four.changesLine as AppText.Plural).name, "three names, then 1 more")
            assertTrue(four.canSave)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDetailsAudienceCountsAsThatDetailAndAWeightInPoundsIsntAChange() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice","units":"imperial"}"""
        fixture.privateDetails = """{"details":{"weight":61500},"visibility":{"weight":"mutuals"}}"""
        val repos = fixture.repos()
        presenterTestOf({
            EditProfilePresenter(
                FakeNavigator(EditProfileScreen),
                repos.profiles,
                repos.units,
                repos.auth,
                repos.recentTypes,
                repos.mentions,
            )
        }) {
            val loaded = awaitUntil { it.loaded && it.weight.text.isNotEmpty() }
            assertEquals(emptyList(), loaded.changes, "the weight, rounded through pounds, is as saved")

            loaded.eventSink(EditProfileEvent.VisibilityChanged(DetailGroup.Body, Visibility.SELF))
            assertEquals(listOf(LabelText.detailGroup(DetailGroup.Body)), awaitUntil { it.changes.isNotEmpty() }.changes)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun backAsksOnlyWithChanges() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice"}"""
        val repos = fixture.repos()
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            loaded.displayName.setTextAndPlaceCursorAtEnd("Al")
            awaitUntil { it.changes.isNotEmpty() }.eventSink(EditProfileEvent.Back)
            awaitUntil { it.confirmDiscard }.eventSink(EditProfileEvent.KeepEditing)
            val kept = awaitUntil { !it.confirmDiscard }
            assertEquals("Al", kept.displayName.text.toString())

            kept.displayName.setTextAndPlaceCursorAtEnd("Alice")
            awaitUntil { it.changes.isEmpty() }.eventSink(EditProfileEvent.Back)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun invalidWeightBlocksSaving() = runTest {
        val repos = fixture.repos()
        presenterTestOf({
            EditProfilePresenter(
                FakeNavigator(EditProfileScreen),
                repos.profiles,
                repos.units,
                repos.auth,
                repos.recentTypes,
                repos.mentions,
            )
        }) {
            val loaded = awaitUntil { it.loaded }
            loaded.weight.setTextAndPlaceCursorAtEnd("heavy")
            assertFalse(loaded.valid)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun turningOnApproveFollowersApprovesCurrentFollowersThenSavesThePolicy() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice"}"""
        fixture.followers = listOf("did:plc:bob", "did:plc:carol")
        val repos = fixture.repos()
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            assertFalse(loaded.approveFollowers)
            loaded.eventSink(EditProfileEvent.ApproveFollowersChanged(true))
            awaitUntil { it.approveFollowers }.eventSink(EditProfileEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued save is sent")

        val approved = fixture.appliedWrites.single().getValue("writes").jsonArray.map { it.jsonObject["rkey"]?.jsonPrimitive?.content }
        assertEquals(listOf("did:plc:bob", "did:plc:carol"), approved)
        assertEquals("approve", fixture.putRecords.single()["followPolicy"]?.jsonPrimitive?.content)
    }

    @Test
    fun theSwitchShowsTheSavedPolicyAndTurningItOffWritesNoApprovals() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice","followPolicy":"approve"}"""
        fixture.followers = listOf("did:plc:bob")
        val repos = fixture.repos()
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            assertTrue(loaded.approveFollowers)
            loaded.eventSink(EditProfileEvent.ApproveFollowersChanged(false))
            awaitUntil { !it.approveFollowers }.eventSink(EditProfileEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued save is sent")
        assertTrue(fixture.appliedWrites.isEmpty())
        assertNull(fixture.putRecords.single()["followPolicy"])
    }

    @Test
    fun aFailedApprovalLeavesThePolicyOpenUntilTheSaveIsSent() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice"}"""
        fixture.followers = listOf("did:plc:bob")
        val repos = fixture.repos()
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded }
            fixture.failWrites = true
            loaded.eventSink(EditProfileEvent.ApproveFollowersChanged(true))
            awaitUntil { it.approveFollowers }.eventSink(EditProfileEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, repos.activities.sync())
        assertTrue(fixture.putRecords.isEmpty(), "the policy stays open while approvals can't be written")

        fixture.failWrites = false
        assertEquals(0, repos.activities.sync())
        assertEquals("approve", fixture.putRecords.single()["followPolicy"]?.jsonPrimitive?.content)
    }

    /** feed/mentions: a bio's mentions are saved with it, and one opened on them keeps them through a change beside them. */
    @Test
    fun aBioKeepsWhomItMentions() = runTest {
        val saved = MentionText("Rides with @bob.test").withMention(11, 20, "@bob.test", "did:plc:bob")
        val facets = AtJson.encodeToString(ListSerializer(RichTextFacet.serializer()), saved.facets()!!)
        fixture.profileRecord =
            """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice","description":"${saved.text}","descriptionFacets":$facets}"""
        val repos = fixture.repos()
        val navigator = FakeNavigator(EditProfileScreen)
        presenterTestOf({ EditProfilePresenter(navigator, repos.profiles, repos.units, repos.auth, repos.recentTypes, repos.mentions) }) {
            val loaded = awaitUntil { it.loaded && it.mentions.draft.links.isNotEmpty() }
            assertEquals(emptyList(), loaded.changes, "opening it changed nothing")
            val written = typeMention(loaded.description, " and @car", "did:plc:carol") { it.mentions }
            assertNull(written.mentions.unseen, "a bio is for everyone")
            written.eventSink(EditProfileEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued save is sent")
        val record = AtJson.decodeFromJsonElement(ProfileRecord.serializer(), fixture.putRecords.single())
        assertEquals("Rides with @bob.test and @carol.test", record.description)
        assertEquals(
            listOf("did:plc:bob", "did:plc:carol"),
            MentionText.of(record.description.orEmpty(), record.descriptionFacets).links.map { it.target },
        )
        assertEquals(
            listOf(mapOf("q" to listOf("car"))),
            fixture.mentions.asked,
            "a bio is about nothing, and who is in it isn't looked up",
        )
    }
}
