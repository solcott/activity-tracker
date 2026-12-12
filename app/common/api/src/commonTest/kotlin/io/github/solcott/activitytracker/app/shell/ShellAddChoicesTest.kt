package io.github.solcott.activitytracker.app.shell

import io.github.solcott.activitytracker.app.text.AppText
import kotlin.test.Test
import kotlin.test.assertEquals

/** Add's choices (ui/app-shell): Record only where the device can record, then a manual activity and an imported file. */
class ShellAddChoicesTest {
    @Test
    fun aDeviceThatRecordsOffersRecordFirst() {
        assertEquals(
            listOf(ShellAddKind.Record, ShellAddKind.Manual, ShellAddKind.Import),
            ShellAddChoices.choices(canRecord = true).map { it.kind },
        )
        assertEquals(AppText.named("feed_record"), ShellAddChoices.choices(canRecord = true).first().label)
    }

    @Test
    fun desktopAndTheWebHaveNoRecord() {
        assertEquals(listOf(ShellAddKind.Manual, ShellAddKind.Import), ShellAddChoices.choices(canRecord = false).map { it.kind })
        assertEquals(
            listOf(AppText.named("feed_add_manual"), AppText.named("feed_import")),
            ShellAddChoices.choices(canRecord = false).map { it.label },
        )
    }
}
