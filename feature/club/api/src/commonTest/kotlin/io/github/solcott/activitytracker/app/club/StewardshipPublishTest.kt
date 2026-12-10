package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** The stewardship application's publish bar (adopt-save-bar): each reason Submit waits, and what a ready one asks for. */
class StewardshipPublishTest {
    private val trail = ApplicationTrail("at://did:plc:importer/app.activitytracker.feed.path/clark", "Clark's Trail", picked = true)
    private val blank = StewardshipApplicationState("did:plc:draper")
    private val ready = blank.copy(picked = persistentListOf(trail), textsFit = true)

    @Test
    fun eachHeldReason() {
        assertEquals(AppText.named("steward_publish_needs_subject"), blank.publishLine)
        assertFalse(blank.canPublish)
        assertEquals(AppText.named("steward_publish_needs_answers"), ready.copy(textsFit = false).publishLine)
        // The club signs in from the note at the top; Submit waits for it.
        val signIn = ready.copy(needsClubSignIn = true)
        assertEquals(AppText.named("steward_publish_sign_in"), signIn.publishLine)
        assertFalse(signIn.canPublish)
    }

    @Test
    fun aReadyApplicationSaysWhatItAsksFor() {
        assertEquals(AppText.named("steward_publish_title"), ready.publishTitle)
        assertEquals(AppText.count("steward_publish_trails", 1), ready.publishLine)
        val withArea = ready.copy(area = ClubArea(minLat = 0, minLng = 0, maxLat = 1, maxLng = 1))
        assertEquals(AppText.dotted(AppText.count("steward_publish_trails", 1), AppText.named("steward_apply_area")), withArea.publishLine)
        assertEquals(
            AppText.named("steward_apply_area"),
            blank.copy(area = ClubArea(minLat = 0, minLng = 0, maxLat = 1, maxLng = 1), textsFit = true).publishLine,
        )
        assertTrue(ready.canPublish)
        assertTrue(ready.copy(submitting = true).publishing)
    }
}
