package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Every string the combine picker's overlap words choose exists (dev/shared-display-text). */
class CombinePickerTextNamesTest {
    private fun at(start: String, minutes: Long) =
        ActivityView(
            uri = AtUri("at://did:plc:a/app.activitytracker.feed.activity/$start"),
            cid = Cid("bafy"),
            author = ProfileViewBasic(did = Did("did:plc:a"), handle = Handle("alice.test")),
            record =
                ActivityRecord(
                    Sport.RIDE,
                    startedAt = Instant.parse("2026-10-03T${start}:00Z"),
                    elapsedTime = minutes * 60,
                    createdAt = Instant.parse("2026-10-03T12:00:00Z"),
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.parse("2026-10-03T12:00:00Z"),
        )

    @Test
    fun everyNameTheOverlapChoosesHasItsString() {
        val own = ActivitySpan.of(at("07:00", 60).record)
        val texts =
            listOf(at("07:30", 60), at("09:00", 30), at("05:00", 30)).map { CombinePickerTexts.overlap(own, it) } +
                listOfNotNull(CombinePickerTexts.explanation.line, CombinePickerTexts.explanation.more, CombinePickerTexts.combine)
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
