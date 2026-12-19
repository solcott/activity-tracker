package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * auth/permission-sets: the PDS refuses a call the session's grant doesn't cover with `ScopeMissingError`, naming the scope it wanted.
 * Outside the spaces, any action's failure becomes the one notice to sign in again.
 */
class PermissionErrorsTest {
    private fun refused(scope: String) = XrpcException(403, SpaceErrors.SCOPE_MISSING, "Missing required scope \"$scope\"")

    @Test
    fun `a refused like, upload or service auth asks to sign in again`() {
        for ((kind, scope) in
            listOf(
                UiError.Kind.LikeComment to "repo:app.activitytracker.feed.like?action=create",
                UiError.Kind.SaveActivity to "blob:image/jpeg",
                UiError.Kind.LoadFeed to "rpc:app.activitytracker.feed.getTimeline?aud=did:web:appview.test#activity_appview",
            )) {
            val error = UiError.of(kind, refused(scope))
            assertEquals(UiError(UiError.Kind.PermissionsSignInAgain), error, scope)
            assertTrue(error.asksSignInAgain)
            assertEquals(error, uiErrorOf(kind, refused(scope)), scope)
        }
    }

    @Test
    fun `a refused space call keeps the spaces' notice`() {
        val space = refused("space:app.activitytracker.space.athlete?collection=app.activitytracker.feed.like")

        assertEquals(UiError(UiError.Kind.SignInAgain), uiErrorOf(UiError.Kind.LikeComment, space))
        assertEquals(UiError.Kind.LikeComment, UiError.of(UiError.Kind.LikeComment, space).kind)
        // A missing scope the app made up itself (a space it can't read) names none.
        val made = XrpcException(403, SpaceErrors.SCOPE_MISSING, "No access to the space")
        assertEquals(UiError(UiError.Kind.SignInAgain), uiErrorOf(UiError.Kind.LikeComment, made))
    }
}
