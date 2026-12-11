package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsEvent
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsPresenter
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsScreen
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsState
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.lexicon.AtJson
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
        return { OrganizationSettingsPresenter(FakeNavigator(OrganizationSettingsScreen), repos.organizations, repos.clubs) }
    }

    private fun stored(): OrganizationRecord? =
        fixture.organizationRecord?.let { AtJson.decodeFromString(OrganizationRecord.serializer(), it) }

    @Test
    fun backPops() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(OrganizationSettingsScreen)
        presenterTestOf({ OrganizationSettingsPresenter(navigator, repos.organizations, repos.clubs) }) {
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
}
