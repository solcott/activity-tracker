package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText

/**
 * What the Create segment and Create dive site forms both say (dev/shared-display-text): their Name and Who sees it strips' titles, the
 * name's summary, the publish bar's button and its line once today's allowance is used.
 */
object CreatePlaceTexts {
    /** The Name strip's title. */
    val nameTitle: AppText = AppText.named("segment_create_name")

    /** The Name strip's summary: the name as typed, trimmed, or "Not named yet". */
    fun nameSummary(name: String): AppText = name.trim().takeIf { it.isNotEmpty() }?.let(AppText::written) ?: unnamed

    /** A form's name strip with nothing typed. */
    val unnamed: AppText = AppText.named("create_place_unnamed")

    /** The Who sees it strip's title. */
    val visibilityTitle: AppText = AppText.named("activity_form_visibility")

    /** Publish, or "Publishing…" while it runs. */
    fun publish(publishing: Boolean): AppText = AppText.named(if (publishing) "action_publishing" else "segment_create_publish")

    /** The publish bar's second line once today's allowance of new places is used. */
    val limitLine: AppText = AppText.named("create_place_bar_limit")
}
