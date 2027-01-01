package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.known

/**
 * What the shared activity form (DESIGN.md "Activity form"; ui/card-pages) says on its strips, one line each: the same for Save after a
 * recording, Manual activity, a single-file import and Edit, on both UIs.
 */
object ActivityFormTexts {
    /** The strips' titles, in the form's order. */
    val sportTitle: AppText = AppText.named("activity_form_sport")
    val titleTitle: AppText = AppText.named("activity_form_title")

    /** The title strip's name on a form with a title alone (Join activity's copy). */
    val titleOnlyTitle: AppText = AppText.named("field_title")
    val gearTitle: AppText = AppText.named("activity_form_gear")
    val visibilityTitle: AppText = AppText.named("activity_form_visibility")
    val photosTitle: AppText = AppText.named("details_photos_heading")

    /**
     * The title strip's line: the title, or [placeholder] (what a blank one saves as) when there is none yet, then the description's first
     * line after a dot, or "No description".
     */
    fun titleSummary(title: String, placeholder: AppText?, description: String): AppText {
        val shownTitle =
            title.trim().takeIf { it.isNotEmpty() }?.let(AppText::written) ?: placeholder ?: AppText.named("activity_form_untitled")
        val about = description.trim().lineSequence().firstOrNull { it.isNotBlank() }?.trim()
        val aboutText = about?.let(AppText::written) ?: AppText.named("activity_form_no_description")
        return AppText.dotted(shownTitle, aboutText)
    }

    /** The title strip's line for a form with a title alone (Join activity's copy): the [title] typed so far, or [placeholder]. */
    fun titleSummary(title: String, placeholder: AppText?): AppText =
        title.trim().takeIf { it.isNotEmpty() }?.let(AppText::written) ?: placeholder ?: AppText.named("activity_form_untitled")

    /** The title strip's line for [fields], with the [title] typed so far. */
    fun titleSummary(title: String, placeholder: AppText?, fields: ActivityDetailsFields): AppText =
        titleSummary(title, placeholder, fields.description.text.toString())

    /**
     * Who sees it, in a line: the activity's audience, then how many of its details are narrower ("Followers · 2 details narrower"), or the
     * audience alone when none are.
     */
    fun visibilitySummary(fields: VisibilityFields): AppText {
        val audience = VisibilityTexts.audience(fields)
        val narrower = fields.categories.count { Visibility.known(it.visibility) != Visibility.known(fields.activity) }
        val line = if (narrower == 0) audience else AppText.dotted(audience, AppText.count("activity_form_narrower", narrower))
        // Kept off club feeds (clubs/club-feed): said last, since it changes no one's view of the activity.
        return if (fields.clubsShown == false) AppText.dotted(line, AppText.named("activity_form_not_in_clubs")) else line
    }

    /** The Show in club feeds switch's title and the line under it (clubs/club-feed). */
    val clubsShownTitle: AppText = AppText.named("activity_form_clubs_shown")
    val clubsShownHelp: AppText = AppText.named("activity_form_clubs_shown_help")

    /** The Photos card's count, "2 of 10 photos". */
    fun photosSummary(fields: ActivityDetailsFields): AppText = DetailsFormTexts.photosCount(fields)

    /** The Dive site strip's line: the site, or "Not named" while it's blank. */
    fun diveSiteSummary(site: String): AppText =
        site.trim().takeIf { it.isNotEmpty() }?.let(AppText::written) ?: AppText.named("activity_form_no_dive_site")

    /** The form's bar (DESIGN.md "Save bar", a create form): its first line, the same for every sport. */
    val publishTitle: AppText = AppText.named("activity_form_publish_title")

    /** [publishTitle], or "Can't save yet" while the athlete has yet to choose who sees the activity. */
    fun publishTitle(audience: VisibilityFields): AppText = if (audience.mustChoose) EntryTexts.cantSave else publishTitle

    /** [publishLine], or what to do first while the athlete has yet to choose who sees the activity. */
    fun publishLine(type: ActivityType, audience: VisibilityFields, photos: Int): AppText =
        if (audience.mustChoose) chooseAudience else publishLine(type, audience.activity, photos)

    /** Why Save waits: nobody is chosen to see the activity. */
    val chooseAudience: AppText = AppText.named("activity_form_choose_audience")

    /** The bar's second line: the sport, who sees it and, when there are any, how many photos ("Ride · Followers · 2 photos"). */
    fun publishLine(type: ActivityType, activityVisibility: String, photos: Int): AppText =
        checkNotNull(
            AppText.dotted(
                listOfNotNull(
                    LabelText.activityType(type),
                    LabelText.visibility(activityVisibility),
                    AppText.countOrNull("activity_form_publish_photos", photos),
                ),
            ),
        )
}
