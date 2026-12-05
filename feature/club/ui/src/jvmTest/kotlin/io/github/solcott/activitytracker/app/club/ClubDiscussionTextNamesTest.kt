package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbedView
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.datetime.TimeZone

/** Every string the discussion texts choose exists (dev/shared-display-text): `SharedTextNamesTest` can't see a feature's contracts. */
class ClubDiscussionTextNamesTest {
    @Test
    fun everyNameTheDiscussionTextsChooseHasItsString() {
        val thread = ClubDiscussionSamples.threads.first()
        val draft = ClubDiscussionSamples.draft(title = "x".repeat(119), text = "y".repeat(2_990))
        val texts =
            listOfNotNull(
                ClubPageTexts.tab(ClubTab.Discussions),
                ClubPageTexts.tab(ClubTab.Discussions, 2),
                ClubDiscussionTexts.byline(thread, Fixed.NOW, TimeZone.UTC),
                ClubDiscussionTexts.posted(thread, Fixed.NOW, TimeZone.UTC),
                ClubDiscussionTexts.replies(thread),
                ClubDiscussionTexts.meta(thread, Fixed.NOW, TimeZone.UTC),
                ClubDiscussionTexts.badge(thread),
                ClubDiscussionTexts.pinned,
                ClubDiscussionTexts.newMark,
                ClubDiscussionTexts.empty,
                ClubDiscussionTexts.off,
                ClubDiscussionTexts.turnOnNote,
                ClubDiscussionTexts.turnOn,
                ClubDiscussionTexts.newThread,
                ClubDiscussionTexts.embed(ClubThreadEmbedView.Unavailable()),
                ClubDiscussionTexts.titleCounter(draft),
                ClubDiscussionTexts.textCounter(draft),
                ClubDiscussionTexts.photosSummary(draft),
                ClubDiscussionTexts.photosSummary(draft.copy(photos = kotlinx.collections.immutable.persistentListOf())),
                ClubDiscussionTexts.embedSummary(draft.copy(embed = null)),
                ClubDiscussionTexts.likes(thread),
                ClubDiscussionTexts.likeLabel(liked = false),
                ClubDiscussionTexts.likeLabel(liked = true),
            ) +
                ClubThreadSamples.thread.embed?.let { listOfNotNull(ClubDiscussionTexts.embedKind(it)) }.orEmpty() +
                ClubThreadMenuItem.entries.map(ClubDiscussionTexts::menuLabel) +
                ClubDiscussionTexts.embedGroups(draft, Fixed.NOW, TimeZone.UTC).flatMap { group ->
                    listOfNotNull(group.title) + group.options.flatMap { listOfNotNull(it.title, it.line) }
                }
        val known = Res.allStringResources.keys + Res.allPluralStringResources.keys
        val missing = texts.flatMap(::names).distinct().filterNot { it in known }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
