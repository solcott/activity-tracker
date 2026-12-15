package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.CourseGrantView
import io.github.solcott.activitytracker.lexicon.app.OrganizationClass
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/** The Course closures row's state (segments/trail-updates): the AppView's answer and the form's. */
class CourseGrantTextsTest {
    private val end = Instant.parse("2026-05-17T02:00:00Z")

    private fun served(state: String, changed: Boolean? = null) = CourseGrantView(state, windowEnd = end, changed = changed)

    @Test
    fun eachStateTheRowShows() {
        assertEquals(CourseGrantTexts.NOT_ASKED, CourseGrantTexts.state(null, asked = false, changed = false))
        assertEquals(CourseGrantTexts.NOT_ASKED, CourseGrantTexts.state(served("approved"), asked = false, changed = false), "withdrawn")
        assertEquals(CourseGrantTexts.WAITING, CourseGrantTexts.state(null, asked = true, changed = false), "asked, not saved yet")
        assertEquals(CourseGrantTexts.WAITING, CourseGrantTexts.state(served("waiting"), asked = true, changed = false))
        assertEquals(
            CourseGrantTexts.WAITING,
            CourseGrantTexts.state(served("someday"), asked = true, changed = false),
            "unknown reads waiting",
        )
        assertEquals(CourseGrantTexts.APPROVED, CourseGrantTexts.state(served("approved"), asked = true, changed = false))
        assertEquals(CourseGrantTexts.REJECTED, CourseGrantTexts.state(served("rejected"), asked = true, changed = false))
        assertEquals(CourseGrantTexts.REVOKED, CourseGrantTexts.state(served("revoked"), asked = true, changed = false))
    }

    @Test
    fun aChangedCourseOrWindowAsksAgain() {
        assertEquals(CourseGrantTexts.CHANGED, CourseGrantTexts.state(served("waiting", changed = true), asked = true, changed = false))
        assertEquals(
            CourseGrantTexts.CHANGED,
            CourseGrantTexts.state(served("approved"), asked = true, changed = true),
            "moved in the form",
        )
        assertEquals(
            CourseGrantTexts.WAITING,
            CourseGrantTexts.state(served("waiting"), asked = true, changed = true),
            "nothing decided yet",
        )
    }

    @Test
    fun anOrganizationIsVerifiedByADomainAClassOrAnOutsideVerification() {
        val org = OrganizationView(Did("did:plc:wts"), handle = Handle("wts.bsky.social"), kind = OrganizationKind.RACE_ORGANIZER)
        assertFalse(CourseGrantTexts.isVerified(org))
        assertTrue(CourseGrantTexts.isVerified(org.copy(domain = Handle("wasatchtrails.org"))))
        assertTrue(CourseGrantTexts.isVerified(org.copy(organizationClass = OrganizationClass.GOVERNMENT)))
    }
}
