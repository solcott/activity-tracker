package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.profile.EditProfileScreen
import io.github.solcott.activitytracker.app.settings.OrganizationClubNotice
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsEvent
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsPresenter
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsScreen
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsState
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.BrandReview
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationRecord
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** Settings → Organization (clubs/organization-accounts): declaring, editing and ending the public `actor.organization` record. */
class OrganizationSettingsPresenterTest {
    private val fixture = SessionTestFixture()

    private suspend fun presenter(): @Composable () -> OrganizationSettingsState {
        val repos = fixture.repos()
        return {
            OrganizationSettingsPresenter(
                FakeNavigator(OrganizationSettingsScreen),
                repos.organizations,
                repos.clubs,
                repos.clubSignIn,
                repos.vouches,
            )
        }
    }

    private fun stored(): OrganizationRecord? =
        fixture.organizationRecord?.let { AtJson.decodeFromString(OrganizationRecord.serializer(), it) }

    @Test
    fun aReservedNameShowsTheNoticeWhoseActionOpensEditProfile() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Specialized"}"""
        fixture.reservedNames += "Specialized"
        val repos = fixture.repos()
        val navigator = FakeNavigator(OrganizationSettingsScreen)
        presenterTestOf({ OrganizationSettingsPresenter(navigator, repos.organizations, repos.clubs, repos.clubSignIn, repos.vouches) }) {
            val loaded = awaitUntil { it.content.hasLoaded }
            assertEquals(AppText.named("name_reserved_notice_title"), loaded.content.data.noticeTitle)
            assertEquals(
                AppText.named("name_reserved_notice_body", AppText.written("Specialized"), AppText.written(repos.organizations.handle)),
                loaded.content.data.noticeBody,
            )
            loaded.eventSink(OrganizationSettingsEvent.EditProfile)
            assertEquals(EditProfileScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNameNoOneReservedShowsNoNotice() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice"}"""
        fixture.reservedNames += "Specialized"
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.content.hasLoaded }
            assertNull(loaded.content.data.noticeTitle)
            assertNull(loaded.content.data.noticeBody)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun backPops() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(OrganizationSettingsScreen)
        presenterTestOf({ OrganizationSettingsPresenter(navigator, repos.organizations, repos.clubs, repos.clubSignIn, repos.vouches) }) {
            awaitItem().eventSink(OrganizationSettingsEvent.Back)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Declaring: Make this account an organization, then Save, writes the record with its kind, about and contact. */
    @Test
    fun declaringWritesTheRecord() = runTest {
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.content.hasLoaded }
            assertFalse(loaded.declared)
            assertNull(loaded.linkNote)
            loaded.eventSink(OrganizationSettingsEvent.Declare)
            val declared = awaitUntil { it.declared }
            assertEquals(OrganizationTexts.linkClub, declared.linkNote, "no club: link one")
            declared.eventSink(OrganizationSettingsEvent.KindChanged(OrganizationKind.LAND_MANAGER))
            awaitUntil { it.kind == OrganizationKind.LAND_MANAGER }
            declared.about.edit { replace(0, length, "  Salt Lake County Parks  ") }
            declared.contact.edit { replace(0, length, "trails@slco.gov") }
            awaitUntil { it.canSave }.eventSink(OrganizationSettingsEvent.Save)
            awaitUntil { it.stored && !it.saving }
            val record = assertNotNull(stored())
            assertEquals(OrganizationKind.LAND_MANAGER, record.kind)
            assertEquals("Salt Lake County Parks", record.about)
            assertEquals("trails@slco.gov", record.contact)
            assertNull(record.club)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Declaring (clubs/organization-accounts): Race organizer, offered as "Puts on races or race series", saved as `raceOrganizer`. */
    @Test
    fun declaringARaceOrganizerWritesItsKind() = runTest {
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.content.hasLoaded }
            val option = OrganizationSettingsTexts.kindOptions.single { it.key == OrganizationKind.RACE_ORGANIZER }
            assertEquals(AppText.named("org_kind_race_organizer"), option.title)
            assertEquals(AppText.named("org_settings_kind_race_organizer_help"), option.line)
            loaded.eventSink(OrganizationSettingsEvent.Declare)
            awaitUntil { it.declared }.eventSink(OrganizationSettingsEvent.KindChanged(OrganizationKind.RACE_ORGANIZER))
            val chosen = awaitUntil { it.kind == OrganizationKind.RACE_ORGANIZER }
            assertTrue(chosen.showsClub, "a race organizer holds its races in a linked club")
            chosen.about.edit { replace(0, length, "Wasatch Trail Series") }
            chosen.contact.edit { replace(0, length, "races@wasatchtrails.org") }
            awaitUntil { it.canSave }.eventSink(OrganizationSettingsEvent.Save)
            awaitUntil { it.stored && !it.saving }
            assertEquals(OrganizationKind.RACE_ORGANIZER, assertNotNull(stored()).kind)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * The save bar names what differs from the stored record, in the form's order, and nothing once saved; Back with changes asks first,
     * and Discard leaves.
     */
    @Test
    fun theBarNamesChangesAndBackAsks() = runTest {
        fixture.organizationRecord =
            """{"${'$'}type":"app.activitytracker.actor.organization","kind":"landManager","createdAt":"2026-01-01T00:00:00Z","about":"Parks"}"""
        val repos = fixture.repos()
        val navigator = FakeNavigator(OrganizationSettingsScreen)
        presenterTestOf({ OrganizationSettingsPresenter(navigator, repos.organizations, repos.clubs, repos.clubSignIn, repos.vouches) }) {
            val loaded = awaitUntil { it.content.hasLoaded && it.declared }
            assertTrue(loaded.changes.isEmpty())
            assertFalse(loaded.canSave, "nothing changed")
            loaded.contact.edit { replace(0, length, "trails@slco.gov") }
            loaded.eventSink(OrganizationSettingsEvent.KindChanged(OrganizationKind.TRAIL_ORGANIZATION))
            val changed = awaitUntil { it.changes.size == 2 }
            assertEquals(listOf(OrganizationSettingsTexts.kindLabel, OrganizationSettingsTexts.contact), changed.changes.toList())
            assertTrue(changed.canSave)
            changed.eventSink(OrganizationSettingsEvent.Back)
            awaitUntil { it.confirmDiscard }.eventSink(OrganizationSettingsEvent.KeepEditing)
            awaitUntil { !it.confirmDiscard }.eventSink(OrganizationSettingsEvent.Save)
            awaitUntil { it.changes.isEmpty() && !it.saving && stored()?.contact == "trails@slco.gov" }
                .eventSink(OrganizationSettingsEvent.Back)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Declaring names the kind, since saving it makes the organization. */
    @Test
    fun declaringNamesTheKind() = runTest {
        presenterTestOf(presenter()) {
            awaitUntil { it.content.hasLoaded }.eventSink(OrganizationSettingsEvent.Declare)
            val declared = awaitUntil { it.declared }
            assertEquals(listOf(OrganizationSettingsTexts.kindLabel), declared.changes.toList())
            assertTrue(declared.showsSaveBar)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The form starts from the stored record. */
    @Test
    fun loadsTheStoredDeclaration() = runTest {
        fixture.organizationRecord =
            """{"${'$'}type":"app.activitytracker.actor.organization","kind":"landManager","createdAt":"2026-01-01T00:00:00Z","about":"Parks"}"""
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.content.hasLoaded && it.declared }
            assertTrue(loaded.stored)
            assertEquals(OrganizationKind.LAND_MANAGER, loaded.kind)
            assertEquals("Parks", loaded.about.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Undeclaring: Stop being an organization asks first, then deletes the record. */
    @Test
    fun undeclaringDeletesTheRecord() = runTest {
        fixture.organizationRecord =
            """{"${'$'}type":"app.activitytracker.actor.organization","kind":"trailOrganization","createdAt":"2026-01-01T00:00:00Z"}"""
        presenterTestOf(presenter()) {
            awaitUntil { it.content.hasLoaded && it.stored }.eventSink(OrganizationSettingsEvent.Undeclare)
            awaitUntil { it.confirmingUndeclare }.eventSink(OrganizationSettingsEvent.ConfirmUndeclare)
            val ended = awaitUntil { !it.declared && !it.saving }
            assertFalse(ended.stored)
            assertNull(fixture.organizationRecord)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A save twice while the first runs writes once. */
    @Test
    fun aDoubleSaveWritesOnce() = runTest {
        presenterTestOf(presenter()) {
            awaitUntil { it.content.hasLoaded }.eventSink(OrganizationSettingsEvent.Declare)
            val declared = awaitUntil { it.canSave }
            declared.eventSink(OrganizationSettingsEvent.Save)
            declared.eventSink(OrganizationSettingsEvent.Save)
            awaitUntil { it.stored && !it.saving }
            assertEquals(1, fixture.putRecords.count { it["${'$'}type"].toString().contains("actor.organization") })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * Linking a club this device holds no session as saves the organization's side and says the club's is owed, offering Sign in as the
     * club, instead of failing the save (clubs/organization-accounts).
     */
    @Test
    fun aClubThisDeviceCantWriteAsIsOwedNotFailed() = runTest {
        presenterTestOf(presenter()) {
            awaitUntil { it.content.hasLoaded }.eventSink(OrganizationSettingsEvent.Declare)
            awaitUntil { it.declared }.eventSink(OrganizationSettingsEvent.ClubChanged(SessionTestFixture.CLUB.value))
            awaitUntil { it.club == SessionTestFixture.CLUB.value && it.canSave }.eventSink(OrganizationSettingsEvent.Save)
            val saved = awaitUntil { it.stored && !it.saving && it.clubNotices.isNotEmpty() }
            assertNull(saved.error, "the organization's side saved")
            assertEquals(SessionTestFixture.CLUB, stored()?.club)
            val notice = saved.clubNotices.single()
            assertEquals(SessionTestFixture.CLUB.value, notice.club)
            assertTrue(notice.linking)
            assertEquals(OrganizationClubNotice.Reason.NoSession, notice.reason)
            assertTrue(notice.offersSignIn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * With a session as the club whose write fails (the fake group host serves no club profile), the organization's side still saves and
     * the notice offers Try again, which writes the club's side once more.
     */
    @Test
    fun aClubWriteThatFailsOffersTryAgain() = runTest {
        val make = presenter()
        fixture.actAsClub()
        presenterTestOf(make) {
            awaitUntil { it.content.hasLoaded }.eventSink(OrganizationSettingsEvent.Declare)
            awaitUntil { it.declared }.eventSink(OrganizationSettingsEvent.ClubChanged(SessionTestFixture.CLUB.value))
            awaitUntil { it.club == SessionTestFixture.CLUB.value && it.canSave }.eventSink(OrganizationSettingsEvent.Save)
            val saved = awaitUntil { it.stored && !it.saving && it.clubNotices.isNotEmpty() }
            assertNull(saved.error, "the organization's side saved")
            val notice = saved.clubNotices.single()
            assertEquals(OrganizationClubNotice.Reason.Failed, notice.reason)
            assertTrue(notice.offersRetry)
            assertFalse(notice.offersSignIn)
            assertEquals("action_retry", (notice.action as AppText.Named).name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Ending the organization while its club can't be written as says the club still names it. */
    @Test
    fun undeclaringOwesTheClubsStop() = runTest {
        fixture.organizationRecord =
            """{"${'$'}type":"app.activitytracker.actor.organization","kind":"landManager","club":"${SessionTestFixture.CLUB.value}",""" +
                """"createdAt":"2026-01-01T00:00:00Z"}"""
        presenterTestOf(presenter()) {
            awaitUntil { it.content.hasLoaded && it.stored }.eventSink(OrganizationSettingsEvent.Undeclare)
            awaitUntil { it.confirmingUndeclare }.eventSink(OrganizationSettingsEvent.ConfirmUndeclare)
            val ended = awaitUntil { !it.declared && !it.saving && it.clubNotices.isNotEmpty() }
            assertNull(fixture.organizationRecord)
            val notice = ended.clubNotices.single()
            assertFalse(notice.linking)
            assertEquals(OrganizationClubNotice.Reason.NoSession, notice.reason)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private val brandRecord =
        """{"${'$'}type":"app.activitytracker.actor.organization","kind":"brand","createdAt":"2026-01-01T00:00:00Z","about":"Bikes"}"""

    /** The account's own profile as the AppView serves it, its brand's review at [review]. */
    private fun serveReview(review: String) {
        fixture.servedProfiles[fixture.did.value] =
            """{"did":"${fixture.did.value}","handle":"trek.test","organization":{"kind":"brand","brandReview":"$review"}}"""
    }

    /** A declared brand shows where its review stands, and no club strip or Link a club note (clubs/organization-accounts). */
    @Test
    fun aBrandShowsItsReviewAndNoClub() = runTest {
        for (review in listOf(BrandReview.WAITING_FOR_DOMAIN, BrandReview.WAITING_FOR_REVIEW, BrandReview.DECLINED)) {
            fixture.organizationRecord = brandRecord
            serveReview(review)
            presenterTestOf(presenter()) {
                val loaded = awaitUntil { it.content.hasLoaded && it.declared && it.brandReview != null }
                assertEquals(review, loaded.brandReview)
                assertEquals(OrganizationTexts.brandNotice(review), loaded.brandNotice)
                assertTrue(loaded.isBrand)
                assertFalse(loaded.showsClub)
                assertNull(loaded.linkNote)
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    /** An approved brand shows no notice. */
    @Test
    fun anApprovedBrandShowsNoNotice() = runTest {
        fixture.organizationRecord = brandRecord
        serveReview(BrandReview.APPROVED)
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.content.hasLoaded && it.brandReview == BrandReview.APPROVED }
            assertNull(loaded.brandNotice)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A review that can't be read shows no notice and no error: the form still works. */
    @Test
    fun aFailedReviewReadShowsNoNotice() = runTest {
        fixture.organizationRecord = brandRecord
        fixture.servedProfiles[fixture.did.value] = "not a profile"
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.content.hasLoaded && it.declared }
            testScheduler.runCurrent()
            assertNull(loaded.brandReview)
            assertNull(loaded.brandNotice)
            assertNull(loaded.error)
            assertTrue(loaded.isBrand)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Declaring a brand writes no club, whatever the hidden club strip held. */
    @Test
    fun declaringABrandWritesNoClub() = runTest {
        presenterTestOf(presenter()) {
            awaitUntil { it.content.hasLoaded }.eventSink(OrganizationSettingsEvent.Declare)
            awaitUntil { it.declared }.eventSink(OrganizationSettingsEvent.ClubChanged(SessionTestFixture.CLUB.value))
            awaitUntil { it.club == SessionTestFixture.CLUB.value }.eventSink(OrganizationSettingsEvent.KindChanged(OrganizationKind.BRAND))
            val brand = awaitUntil { it.isBrand }
            assertFalse(brand.showsClub)
            assertEquals(listOf(OrganizationSettingsTexts.kindLabel), brand.changes.toList(), "the hidden club isn't a change")
            brand.eventSink(OrganizationSettingsEvent.Save)
            awaitUntil { it.stored && !it.saving }
            val record = assertNotNull(stored())
            assertEquals(OrganizationKind.BRAND, record.kind)
            assertNull(record.club)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A brand just saved shows its review once the AppView indexes it, without a reload. */
    @Test
    fun aBrandJustSavedShowsItsReviewOnceIndexed() = runTest {
        presenterTestOf(presenter()) {
            awaitUntil { it.content.hasLoaded }.eventSink(OrganizationSettingsEvent.Declare)
            awaitUntil { it.declared }.eventSink(OrganizationSettingsEvent.KindChanged(OrganizationKind.BRAND))
            awaitUntil { it.isBrand }.eventSink(OrganizationSettingsEvent.Save)
            val saved = awaitUntil { it.stored && !it.saving }
            assertNull(saved.brandReview, "the AppView hasn't indexed it yet")
            serveReview(BrandReview.WAITING_FOR_REVIEW)
            val shown = awaitUntil { it.brandReview != null }
            assertEquals(BrandReview.WAITING_FOR_REVIEW, shown.brandReview)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A linked land manager switching to Brand drops its club in the saved record, and the form's club with it. */
    @Test
    fun switchingALinkedOrganizationToBrandDropsItsClub() = runTest {
        fixture.organizationRecord =
            """{"${'$'}type":"app.activitytracker.actor.organization","kind":"landManager","club":"${SessionTestFixture.CLUB.value}",""" +
                """"createdAt":"2026-01-01T00:00:00Z"}"""
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.content.hasLoaded && it.stored }
            assertTrue(loaded.showsClub)
            loaded.eventSink(OrganizationSettingsEvent.KindChanged(OrganizationKind.BRAND))
            val brand = awaitUntil { it.isBrand }
            assertEquals(listOf(OrganizationSettingsTexts.kindLabel, OrganizationSettingsTexts.clubLabel), brand.changes.toList())
            brand.eventSink(OrganizationSettingsEvent.Save)
            val saved = awaitUntil { stored()?.kind == OrganizationKind.BRAND && !it.saving }
            assertNull(stored()?.club)
            assertNull(saved.club)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
