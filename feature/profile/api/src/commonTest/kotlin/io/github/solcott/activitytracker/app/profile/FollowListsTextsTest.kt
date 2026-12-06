package io.github.solcott.activitytracker.app.profile

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.uistate.pagedStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentSetOf

/** What the follow lists say and offer (graph/follow-requests, dev/shared-display-text); the requests' are the Inbox's. */
class FollowListsTextsTest {
    private fun account(name: String) =
        ProfileViewBasic(did = Did("did:plc:$name"), handle = Handle("$name.test"), displayName = null, avatar = null)

    private val bob = account("bob")
    private val carol = account("carol")

    @Test
    fun eachListHasItsWords() {
        assertEquals(AppText.named("follow_list_followers"), FollowListTexts.title(FollowListKind.Followers))
        assertEquals(AppText.named("follow_list_following"), FollowListTexts.title(FollowListKind.Following))
        assertEquals(AppText.named("follow_list_no_followers"), FollowListTexts.empty(FollowListKind.Followers))
        assertEquals(AppText.named("follow_list_no_following"), FollowListTexts.empty(FollowListKind.Following))
        assertEquals(UiError.Kind.LoadFollowers, FollowListState(FollowListKind.Followers, pagedStateOf(), eventSink = {}).loadErrorKind)
        assertEquals(UiError.Kind.LoadFollowing, FollowListState(FollowListKind.Following, pagedStateOf(), eventSink = {}).loadErrorKind)
    }

    @Test
    fun theSubtitleIsWhoseListItIsOnceKnown() {
        assertEquals(LabelText.handle("bob.test"), FollowListTexts.subtitle(bob))
        assertNull(FollowListTexts.subtitle(null))
    }

    @Test
    fun aFollowerIsRemovingWhileItsRemovalIsWritten() {
        val state =
            FollowListState(FollowListKind.Followers, pagedStateOf(), canRemove = true, removing = persistentSetOf(bob.did), eventSink = {})
        assertTrue(state.isRemoving(bob))
        assertFalse(state.isRemoving(carol))
    }
}
