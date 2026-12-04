package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.clubs.ClubMembersPrivateException
import kotlin.test.Test
import kotlin.test.assertEquals

class ClubErrorsTest {
    @Test
    fun `a host keeping the members list to members says so rather than a failed save`() {
        val refused = ClubMembersPrivateException(XrpcException(400, "MembersSpaceFixed", null))
        assertEquals(UiError.Kind.ClubMembersPrivate, uiErrorOf(UiError.Kind.SaveClub, refused).kind)
        assertEquals(UiError.Kind.ClubMembersPrivate, uiErrorOf(UiError.Kind.CreateClub, refused).kind)
    }
}
