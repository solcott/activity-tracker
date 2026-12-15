package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.VerificationFakes
import io.github.solcott.activitytracker.app.identity.IdentityMarks
import io.github.solcott.activitytracker.app.identity.NameReservedKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** The header's identity chips and their sheets (identity/outside-verifications, identity/reserved-names). */
@OptIn(ExperimentalTestApi::class)
class IdentityMarkBadgesUiTest {
    @Test
    fun theVerifiedChipOpensASheetNamingTheVerifierAndItsDate() = runComposeUiTest {
        setContent {
            AppPreview {
                Column { IdentityMarkBadges(IdentityMarks(verifiedBy = persistentListOf(VerificationFakes.bluesky)), "Maya Lindqvist") }
            }
        }
        onNodeWithText("Verified by Bluesky").performClick()
        onNodeWithText("Bluesky verified Maya Lindqvist on Apr 21, 2026").assertExists()
    }

    @Test
    fun aDelegatedVouchNamesItsRootAndOpensTheClubThatWroteIt() = runComposeUiTest {
        val opened = mutableListOf<Pair<String, Boolean>>()
        setContent {
            AppPreview {
                Column {
                    IdentityMarkBadges(
                        IdentityMarks(verifiedBy = persistentListOf(VerificationFakes.delegatedVouch)),
                        "Park City Composite",
                        onOpen = { did, isClub -> opened += did to isClub },
                    )
                }
            }
        }
        onNodeWithText("Verified by Utah League · NICA").performClick()
        onNodeWithText("Team in Utah League, verified May 2, 2026").assertExists()
        onNodeWithText("NICA verifies Utah League").assertExists()
        onNodeWithText("Open Utah League").performClick()
        assertEquals(listOf("did:plc:utahleague" to true), opened)
    }

    @Test
    fun aPausedVerificationShowsOnlyWhileNothingCounts() = runComposeUiTest {
        val paused = VerificationFakes.paused("Maya Lindqvist", "maya.test")
        setContent {
            AppPreview {
                Column {
                    IdentityMarkBadges(IdentityMarks(paused = persistentListOf(paused)), "Maya L")
                    IdentityMarkBadges(
                        IdentityMarks(verifiedBy = persistentListOf(VerificationFakes.bluesky), paused = persistentListOf(paused)),
                        "Maya L",
                    )
                }
            }
        }
        // One paused chip: the second header's counted verification takes its place.
        onNodeWithText("Bluesky’s verification paused").performClick()
        onNodeWithText("Bluesky verified you as “Maya Lindqvist” (@maya.test)", substring = true).assertExists()
    }

    @Test
    fun aPausedSheetOffersEditProfileOnlyWhereTheHeaderCanOpenIt() = runComposeUiTest {
        val paused = VerificationFakes.paused("Maya Lindqvist", "maya.test")
        var edited = 0
        setContent {
            AppPreview {
                Column { IdentityMarkBadges(IdentityMarks(paused = persistentListOf(paused)), "Maya L", onEditProfile = { edited++ }) }
            }
        }
        onNodeWithText("Bluesky’s verification paused").performClick()
        onNodeWithText("Edit profile").performClick()
        assertEquals(1, edited)
    }

    @Test
    fun aPausedSheetWithNoWayToEditHasNoEditProfile() = runComposeUiTest {
        val paused = VerificationFakes.paused("Maya Lindqvist", "maya.test")
        setContent { AppPreview { Column { IdentityMarkBadges(IdentityMarks(paused = persistentListOf(paused)), "Maya L") } } }
        onNodeWithText("Bluesky’s verification paused").performClick()
        onNodeWithText("Edit profile").assertDoesNotExist()
    }

    @Test
    fun theNameReservedChipExplainsInTheClubsWords() = runComposeUiTest {
        setContent {
            AppPreview { Column { IdentityMarkBadges(IdentityMarks(nameReserved = NameReservedKind.Name), "spesh.test", club = true) } }
        }
        onNodeWithText("Name reserved").performClick()
        onNodeWithText("This club’s name is reserved", substring = true).assertExists()
    }
}
