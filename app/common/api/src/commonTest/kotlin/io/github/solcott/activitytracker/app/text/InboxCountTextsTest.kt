package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.data.inbox.InboxCounts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InboxCountTextsTest {
    @Test
    fun theCountIsWordedTheSameEverywhereAndLeftOutWhenNothingWaits() {
        assertNull(InboxCountTexts.text(InboxCounts()))
        assertEquals(AppText.whole(3), InboxCountTexts.text(InboxCounts(new = 3)))
        assertEquals(AppText.named("inbox_more_than", AppText.whole(100)), InboxCountTexts.text(InboxCounts(new = 100, moreNew = true)))
    }
}
