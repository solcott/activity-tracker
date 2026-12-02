package io.github.solcott.activitytracker.app.moderation

import io.github.solcott.activitytracker.app.text.AppText
import kotlin.test.Test
import kotlin.test.assertEquals

class BlockTextsTest {
    @Test
    fun theConfirmationNamesWhoIsBlocked() {
        assertEquals(AppText.named("block_confirm_title", AppText.written("Bob")), BlockTexts.confirmTitle(AppText.written("Bob")))
    }

    @Test
    fun theConfirmationSaysWhatBlockingDoesAndOffersBlock() {
        assertEquals(AppText.named("block_confirm_message"), BlockTexts.confirmMessage)
        assertEquals(AppText.named("action_block"), BlockTexts.confirmAction)
    }
}
