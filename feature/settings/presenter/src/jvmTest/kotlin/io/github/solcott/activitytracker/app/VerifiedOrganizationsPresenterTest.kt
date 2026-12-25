package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsEvent
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsPresenter
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsScreen
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsState
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.OwnVouch
import io.github.solcott.activitytracker.lexicon.app.VouchRefusal
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.VouchStatus
import io.github.solcott.activitytracker.lexicon.app.Vouchable
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** Verified organizations (clubs/delegated-verification): the scope, searching, vouching, Verify again and Revoke. */
class VerifiedOrganizationsPresenterTest {
    private val fixture = SessionTestFixture()
    private val nica = Did("did:plc:nica")
    private val pcc = Did("did:plc:pcc")

    private fun team(did: Did, name: String, allowed: Boolean = true, reason: String? = null) =
        Vouchable(
            organization =
                OrganizationView(did = did, handle = Handle("${did.value.substringAfterLast(':')}.org"), kind = OrganizationKind.TEAM),
            isClub = true,
            allowed = allowed,
            name = name,
            reason = reason,
        )

    private fun own(subject: Did, name: String, status: String = VouchStatus.COUNTED) =
        OwnVouch(
            subject = subject,
            handle = Handle("pcc.org"),
            kind = OrganizationKind.TEAM,
            isClub = true,
            relation = VouchRelation.TEAM,
            createdAt = Instant.parse("2026-12-01T00:00:00Z"),
            vouchedHandle = Handle("pcc.org"),
            vouchedName = if (status == VouchStatus.RENAMED) "Park City MTB" else name,
            vouchedKind = OrganizationKind.TEAM,
            status = status,
            displayName = name,
        )

    private fun rootScope() =
        VouchScope(
            root = nica,
            rootName = "NICA",
            kinds = listOf(OrganizationKind.LEAGUE, OrganizationKind.TEAM),
            regionName = "Utah",
            delegateKinds = listOf(OrganizationKind.TEAM),
        )

    private suspend fun presenter(
        screen: VerifiedOrganizationsScreen = VerifiedOrganizationsScreen(),
        navigator: FakeNavigator = FakeNavigator(screen),
        clubScope: String? = null,
        signIn: (suspend () -> ClubSignIn)? = null,
    ): @Composable () -> VerifiedOrganizationsState {
        val repos = fixture.repos()
        clubScope?.let { fixture.actAsClub(scope = it) }
        val clubSignIn = signIn?.invoke() ?: repos.clubSignIn
        return { VerifiedOrganizationsPresenter(screen, navigator, repos.vouches, Clock.System, clubSignIn) }
    }

    private val club = VerifiedOrganizationsScreen(SessionTestFixture.CLUB.value)

    /** What a club session granted before the app asked for vouches holds. */
    private val beforeVouches = AppScopes.CLUB_SCOPE.replace(" ${AppScopes.CLUB_VOUCH_SCOPE}", "")

    @Test
    fun anOwnersClubSessionVouchesInTheClubsRepo() = runTest {
        fixture.vouchScope = rootScope()
        fixture.servedVouchable += team(pcc, "Park City Composite")
        presenterTestOf(presenter(club, clubScope = AppScopes.CLUB_SCOPE)) {
            val ready = awaitUntil { it.offersSearch }
            assertFalse(ready.needsClubSignIn)
            ready.query.setTextAndPlaceCursorAtEnd("park")
            val found = awaitUntil { it.shownResults.isNotEmpty() }
            found.eventSink(VerifiedOrganizationsEvent.Pick(found.shownResults.single()))
            awaitUntil { it.draft != null }.eventSink(VerifiedOrganizationsEvent.Confirm)
            val saved = awaitUntil { it.draft == null && !it.saving }
            assertNull(saved.error)
            assertFalse(saved.searching, "the search closes over the list, which shows it verified")
            assertEquals(listOf(pcc), saved.vouches.items.map { it.subject })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubSessionFromBeforeVouchesOffersTheSignInBeforeAnythingIsPicked() = runTest {
        fixture.vouchScope = rootScope()
        fixture.servedOwnVouches += own(pcc, "Park City Composite")
        presenterTestOf(presenter(club, clubScope = beforeVouches)) {
            val asked = awaitUntil { it.vouches.hasLoaded && it.needsClubSignIn }
            assertFalse(asked.offersSearch)
            assertFalse(asked.canAct)
            assertNull(asked.error, "a sign-in to offer, not a failure")
            assertEquals(listOf(pcc), asked.vouches.items.map { it.subject }, "what the club verified still shows")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withNoSessionAsTheClubItOffersTheSignIn() = runTest {
        fixture.vouchScope = rootScope()
        presenterTestOf(presenter(club)) {
            assertFalse(awaitUntil { it.vouches.hasLoaded && it.needsClubSignIn }.offersSearch)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A grant naming the permission set reads the same from before vouches joined it, so only the host's refusal tells. */
    @Test
    fun aVouchTheHostRefusesForItsScopeClosesTheSheetAndOffersTheSignIn() = runTest {
        fixture.vouchScope = rootScope()
        fixture.servedVouchable += team(pcc, "Park City Composite")
        fixture.clubRepoRefusal = "ScopeMissing"
        presenterTestOf(presenter(club, clubScope = AppScopes.club(permissionSets = true))) {
            awaitUntil { it.offersSearch }.query.setTextAndPlaceCursorAtEnd("park")
            val found = awaitUntil { it.shownResults.isNotEmpty() }
            found.eventSink(VerifiedOrganizationsEvent.Pick(found.shownResults.single()))
            awaitUntil { it.draft != null }.eventSink(VerifiedOrganizationsEvent.Confirm)
            val refused = awaitUntil { it.needsClubSignIn && !it.saving }
            assertNull(refused.draft)
            assertNull(refused.error)
            assertTrue(refused.searching, "the search is kept to try again after signing in")
            assertTrue(refused.vouches.items.isEmpty(), "nothing shows as verified")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun signingInAsAnOwnerOffersTheSearch() = runTest {
        fixture.vouchScope = rootScope()
        val host = ClubHostSignIn(fixture.did, SessionTestFixture.CLUB, grants = AppScopes.CLUB_SCOPE)
        presenterTestOf(presenter(club, clubScope = beforeVouches, signIn = { host.signIn(fixture.clubSessions) })) {
            awaitUntil { it.vouches.hasLoaded && it.needsClubSignIn }.eventSink(VerifiedOrganizationsEvent.SignInAsClub)
            host.finish()
            val signedIn = awaitUntil { it.offersSearch }
            assertFalse(signedIn.needsClubSignIn)
            assertNull(signedIn.error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun closingTheBrowserStopsWaitingWithNoError() = runTest {
        fixture.vouchScope = rootScope()
        val host = ClubHostSignIn(fixture.did, SessionTestFixture.CLUB, grants = AppScopes.CLUB_SCOPE)
        presenterTestOf(presenter(club, clubScope = beforeVouches, signIn = { host.signIn(fixture.clubSessions) })) {
            awaitUntil { it.vouches.hasLoaded && it.needsClubSignIn }.eventSink(VerifiedOrganizationsEvent.SignInAsClub)
            awaitUntil { it.signingIn }
            host.close()
            val closed = awaitUntil { !it.signingIn }
            assertTrue(closed.needsClubSignIn, "it can be tapped again")
            assertNull(closed.error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingBackStopsWaitingAndTheSignInMayStillFinish() = runTest {
        fixture.vouchScope = rootScope()
        val host = ClubHostSignIn(fixture.did, SessionTestFixture.CLUB, grants = AppScopes.CLUB_SCOPE)
        presenterTestOf(presenter(club, clubScope = beforeVouches, signIn = { host.signIn(fixture.clubSessions) })) {
            awaitUntil { it.vouches.hasLoaded && it.needsClubSignIn }.eventSink(VerifiedOrganizationsEvent.SignInAsClub)
            awaitUntil { it.signingIn }
            host.comeBack()
            assertNull(awaitUntil { !it.signingIn }.error)
            host.finish()
            assertNull(awaitUntil { it.offersSearch }.error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRefusalAfterComingBackIsStillShown() = runTest {
        fixture.vouchScope = rootScope()
        val host = ClubHostSignIn(fixture.did, SessionTestFixture.CLUB, grants = AppScopes.CLUB_SCOPE)
        presenterTestOf(presenter(club, clubScope = beforeVouches, signIn = { host.signIn(fixture.clubSessions) })) {
            awaitUntil { it.vouches.hasLoaded && it.needsClubSignIn }.eventSink(VerifiedOrganizationsEvent.SignInAsClub)
            awaitUntil { it.signingIn }
            host.comeBack()
            awaitUntil { !it.signingIn }
            host.refuse()
            assertEquals(UiError.Kind.SignInAsClub, awaitUntil { it.error != null }.error?.kind)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The host gives an admin's sign-in no vouches, so asking again would go round for ever. */
    @Test
    fun signingInAsAnAdminSaysOnlyOwnersVerify() = runTest {
        fixture.vouchScope = rootScope()
        val host = ClubHostSignIn(fixture.did, SessionTestFixture.CLUB, grants = beforeVouches)
        presenterTestOf(presenter(club, signIn = { host.signIn(fixture.clubSessions) })) {
            awaitUntil { it.vouches.hasLoaded && it.needsClubSignIn }.eventSink(VerifiedOrganizationsEvent.SignInAsClub)
            host.finish()
            val refused = awaitUntil { it.error != null }
            assertEquals(UiError.Kind.ClubVouchOwnersOnly, refused.error?.kind)
            assertFalse(refused.needsClubSignIn)
            assertFalse(refused.offersSearch)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRootSeesItsScopeAndItsVouches() = runTest {
        fixture.vouchScope = rootScope()
        fixture.servedOwnVouches += own(pcc, "Park City Composite")
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.vouches.hasLoaded }
            assertTrue(loaded.own)
            assertEquals(VouchTexts.scope(rootScope(), own = true), loaded.scopeLine)
            assertEquals(listOf(pcc), loaded.vouches.items.map { it.subject })
            assertNull(loaded.flag(loaded.vouches.items.single()))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDelegateIsOfferedNoDelegation() = runTest {
        fixture.vouchScope = rootScope().copy(delegateKinds = null)
        fixture.servedVouchable += team(pcc, "Park City Composite")
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.vouches.hasLoaded }
            assertFalse(loaded.own)
            loaded.query.setTextAndPlaceCursorAtEnd("park")
            val found = awaitUntil { it.shownResults.isNotEmpty() }
            found.eventSink(VerifiedOrganizationsEvent.Pick(found.shownResults.single()))
            val draft = assertNotNull(awaitUntil { it.draft != null }.draft)
            assertFalse(draft.offersDelegation)
            assertEquals(VouchRelation.TEAM, draft.relation, "a team defaults to Team")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anOutOfScopeResultSaysWhyAndCantBePicked() = runTest {
        fixture.vouchScope = rootScope()
        fixture.servedVouchable += team(Did("did:plc:boise"), "Boise Composite", allowed = false, reason = VouchRefusal.OUTSIDE_REGION)
        presenterTestOf(presenter()) {
            awaitUntil { it.vouches.hasLoaded }.query.setTextAndPlaceCursorAtEnd("boise")
            val found = awaitUntil { it.shownResults.isNotEmpty() }
            val result = found.shownResults.single()
            assertEquals(VouchTexts.reason(VouchRefusal.OUTSIDE_REGION), found.reason(result))
            found.eventSink(VerifiedOrganizationsEvent.Pick(result))
            testScheduler.runCurrent()
            // Picking it opens no sheet: nothing changes.
            expectNoEvents()
            assertNull(found.draft)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedSearchShowsNothingButItsFailure() = runTest {
        fixture.vouchScope = rootScope()
        fixture.servedVouchable += team(pcc, "Park City Composite")
        fixture.failVouchSearch = true
        presenterTestOf(presenter()) {
            awaitUntil { it.vouches.hasLoaded }.query.setTextAndPlaceCursorAtEnd("park")
            val failed = awaitUntil { it.searchFailed }
            assertTrue(failed.shownResults.isEmpty())
            fixture.failVouchSearch = false
            failed.eventSink(VerifiedOrganizationsEvent.RetrySearch)
            assertEquals(listOf(pcc), awaitUntil { it.shownResults.isNotEmpty() }.shownResults.map { it.organization.did })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun typingSearchesOnceItPauses() = runTest {
        fixture.vouchScope = rootScope()
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.vouches.hasLoaded }
            loaded.query.setTextAndPlaceCursorAtEnd("p")
            loaded.query.setTextAndPlaceCursorAtEnd("pa")
            loaded.query.setTextAndPlaceCursorAtEnd("park")
            awaitUntil { it.results.hasLoaded }
            assertEquals(listOf("park"), fixture.vouchSearches.toList(), "only what was typed last")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A root may let a team verify teams; confirming twice while the first write runs writes once. */
    @Test
    fun confirmingWritesOneVouchWithItsDelegation() = runTest {
        fixture.vouchScope = rootScope()
        fixture.servedVouchable += team(pcc, "Park City Composite")
        presenterTestOf(presenter()) {
            awaitUntil { it.vouches.hasLoaded }.query.setTextAndPlaceCursorAtEnd("park")
            val found = awaitUntil { it.shownResults.isNotEmpty() }
            found.eventSink(VerifiedOrganizationsEvent.Pick(found.shownResults.single()))
            val drafted = awaitUntil { it.draft != null }
            assertTrue(drafted.draft!!.offersDelegation)
            drafted.eventSink(VerifiedOrganizationsEvent.SetMayVouch(OrganizationKind.TEAM, on = true))
            drafted.eventSink(VerifiedOrganizationsEvent.SetMayVouch(OrganizationKind.LEAGUE, on = true))
            val ready = awaitUntil { it.draft?.mayVouch?.isNotEmpty() == true }
            assertEquals(setOf(OrganizationKind.TEAM), ready.draft!!.mayVouch, "only kinds the root may delegate")
            val gate = CompletableDeferred<Unit>()
            fixture.gate = gate
            ready.eventSink(VerifiedOrganizationsEvent.Confirm)
            awaitUntil { it.saving }.eventSink(VerifiedOrganizationsEvent.Confirm)
            fixture.gate = null
            gate.complete(Unit)
            val saved = awaitUntil { it.draft == null && !it.saving }
            assertEquals(listOf(pcc), saved.vouches.items.map { it.subject })
            val vouches = fixture.putRecords.filter { it["\$type"]?.jsonPrimitive?.content == Nsid.ACTOR_VOUCH }
            assertEquals(1, vouches.size)
            assertEquals(pcc.value, vouches.single().getValue("subject").jsonPrimitive.content)
            assertEquals(listOf(OrganizationKind.TEAM), vouches.single().getValue("mayVouch").jsonArray.map { it.jsonPrimitive.content })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun verifyAgainKeepsTheRelationAndWritesTheNameAsItIsNow() = runTest {
        fixture.vouchScope = rootScope()
        fixture.servedOwnVouches += own(pcc, "Park City Composite", status = VouchStatus.RENAMED)
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.vouches.hasLoaded }
            val stale = loaded.vouches.items.single()
            assertNotNull(loaded.flag(stale))
            assertTrue(loaded.canVerifyAgain(stale))
            loaded.eventSink(VerifiedOrganizationsEvent.VerifyAgain(stale))
            val draft = awaitUntil { it.draft != null }
            assertEquals("Park City Composite", draft.draft!!.name)
            assertEquals(VouchRelation.TEAM, draft.draft!!.relation)
            draft.eventSink(VerifiedOrganizationsEvent.Confirm)
            val saved = awaitUntil { it.draft == null && !it.saving }
            assertNull(saved.flag(saved.vouches.items.single()), "counted as written")
            val written = fixture.putRecords.single { it["\$type"]?.jsonPrimitive?.content == Nsid.ACTOR_VOUCH }
            assertEquals("Park City Composite", written.getValue("displayName").jsonPrimitive.content)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun revokeAsksThenDeletesTheVouch() = runTest {
        fixture.vouchScope = rootScope()
        fixture.servedOwnVouches += own(pcc, "Park City Composite")
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.vouches.hasLoaded }
            loaded.eventSink(VerifiedOrganizationsEvent.AskRevoke(loaded.vouches.items.single()))
            val asking = awaitUntil { it.revoking != null }
            assertEquals(VouchTexts.revokeBody("Park City Composite"), asking.revokeBody)
            assertTrue(fixture.repoDeletes.isEmpty(), "nothing deleted until confirmed")
            asking.eventSink(VerifiedOrganizationsEvent.Revoke)
            val revoked = awaitUntil { it.error != null || (it.revoking == null && it.vouches.items.isEmpty()) }
            assertNull(revoked.error)
            assertTrue(revoked.vouches.items.isEmpty())
            // The revoke drains the outbox before the row goes, so its delete has reached the PDS by now.
            assertEquals(listOf(Nsid.ACTOR_VOUCH to pcc.value), fixture.repoDeletes.toList())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun noScopeSearchesNothing() = runTest {
        fixture.servedVouchable += team(pcc, "Park City Composite")
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.vouches.hasLoaded }
            assertNull(loaded.scopeLine)
            loaded.query.setTextAndPlaceCursorAtEnd("park")
            testScheduler.runCurrent()
            assertTrue(expectMostRecentItem().shownResults.isEmpty())
            assertTrue(fixture.vouchSearches.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRowOpensTheOrganizationsPage() = runTest {
        fixture.vouchScope = rootScope()
        val screen = VerifiedOrganizationsScreen()
        val navigator = FakeNavigator(screen)
        presenterTestOf(presenter(screen, navigator)) {
            awaitUntil { it.vouches.hasLoaded }.eventSink(VerifiedOrganizationsEvent.Open(pcc.value, isClub = true))
            assertEquals(ClubScreen(pcc.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
