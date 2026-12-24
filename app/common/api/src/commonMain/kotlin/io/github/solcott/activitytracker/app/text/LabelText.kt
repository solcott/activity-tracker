package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.data.profile.DetailGroup
import io.github.solcott.activitytracker.data.sport.SportCategory
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Gender
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.known

/**
 * The names of things the app shows by a token or a kind. Several come from open sets (a sport another client added, a sensor kind the app
 * doesn't know), so each says what to show when the app has no string for one, the same in every UI (dev/shared-display-text).
 */
@Suppress("TooManyFunctions") // One per kind of label.
object LabelText {
    /** A sport's name. The lexicon's sport is an open enum, so an unknown token shows capitalized as it is. */
    fun sport(sport: String): AppText = AppText.Named("sport_$sport", fallback = AppText.written(sport.replaceFirstChar { it.uppercase() }))

    /** The [sports]' names joined ("Ride, Run"), or [none] when there are none. */
    fun sports(sports: List<String>, none: AppText): AppText = AppText.joined(sports.map(::sport)) ?: none

    /** The sub-sport's own name ("Mountain Bike Ride"), or the sport's when the type is generic or its sub-sport is unknown. */
    fun activityType(type: ActivityType): AppText =
        type.subSport?.let { AppText.Named("sub_sport_${type.sport}_$it", fallback = sport(type.sport)) } ?: sport(type.sport)

    /** A dive computer's alert ("No-deco limit reached"), by its `DiveAlertKind` token; one the app doesn't name reads as its token. */
    fun diveAlert(kind: String): AppText = AppText.Named("dive_alert_$kind", fallback = AppText.written(kind))

    /** What a sensor is ("Power meter"), by its lexicon kind; an open enum, so an unknown kind is just a sensor. */
    fun sensorType(kind: String): AppText = AppText.Named("sensor_$kind", fallback = AppText.named("sensor_other"))

    /** "Power meter · SRAM", "Heart rate monitor · Garmin HRM 200": what a sensor is, then its make and model where known. */
    fun sensor(kind: String, manufacturer: String?, model: String?): AppText {
        val name = listOfNotNull(manufacturer, model).joinToString(" ").ifEmpty { null }
        return name?.let { AppText.dotted(sensorType(kind), AppText.written(it)) } ?: sensorType(kind)
    }

    /** The name of a sport picker group. */
    fun sportCategory(category: SportCategory): AppText = AppText.named("sport_category_${category.name}")

    /** The mark before each line of a bulleted list ("•"), which each UI draws with the line hanging beside it. */
    val bullet: AppText = AppText.named("text_bullet")

    /** What a photo is read out as: its alt text, or "Photo" when it has none. Every photo view, gallery and tile, says the same. */
    fun photoDescription(alt: String?): AppText = PhotoLabels.of(alt)

    /**
     * What an account is called when there is nothing to call it by: no display name, and no handle that resolves back to it. Never its
     * DID, nor the placeholder handle (dev/atproto-guidelines).
     */
    val unknownAccount: AppText = AppText.named("unknown_account")

    /** An account handle with its `@` prefix, or [unknownAccount] for the placeholder of a handle that doesn't resolve. */
    fun handle(handle: String): AppText = handleLine(handle) ?: unknownAccount

    /** The handle line under a name, with its `@`; null for a handle that doesn't resolve, which has no line. */
    fun handleLine(handle: String): AppText? =
        if (handle == Handle.INVALID.value) null else AppText.named("handle_format", AppText.written(handle))

    /** [name], an account's `shownName`, as text: [unknownAccount] when all it has is the placeholder handle. */
    fun name(name: String): AppText = if (name == Handle.INVALID.value) unknownAccount else AppText.written(name)

    /** The name an athlete is shown by above their own handle line: their display name, or their handle without its `@`. */
    fun name(account: ProfileViewBasic): AppText = name(account.shownName)

    /** The name an athlete is shown by above their own handle line: their display name, or their handle without its `@`. */
    fun name(account: ProfileView): AppText = name(account.shownName)

    /**
     * Whom a line names on its own (a report, a block, a moderated comment): the athlete's display name, or their handle with its `@` when
     * they have none. [name], which drops the `@`, is for a name shown above its own handle line.
     */
    fun shownName(account: ProfileViewBasic): AppText = shownName(account.displayName, account.handle.value)

    /** Whom a line names on its own: the athlete's display name, or their handle with its `@` when they have none. */
    fun shownName(account: ProfileView): AppText = shownName(account.displayName, account.handle.value)

    /** Whom a line names on its own, from a [displayName] they may not have and their [handle]. */
    fun shownName(displayName: String?, handle: String): AppText =
        displayName?.takeIf { it.isNotBlank() }?.let(AppText::written) ?: handle(handle)

    /** A disclosure's state as spoken: Expanded, or Collapsed. */
    fun expanded(expanded: Boolean): AppText = AppText.named(if (expanded) "detail_section_expanded" else "detail_section_collapsed")

    /** A form's Save, which reads Saving… while its save runs. */
    fun save(saving: Boolean): AppText = AppText.named(if (saving) "action_saving" else "action_save")

    /** A known [Gender] value's label, or the athlete's own description as written. */
    fun gender(gender: String): AppText =
        when (gender) {
            Gender.FEMALE -> AppText.named("gender_female")
            Gender.MALE -> AppText.named("gender_male")
            Gender.NON_BINARY -> AppText.named("gender_non_binary")
            else -> AppText.written(gender)
        }

    /** A [Visibility] value's name, as pickers and summaries show it. A value the app doesn't know reads as Only me, the narrowest. */
    fun visibility(visibility: String): AppText =
        AppText.named(
            when (Visibility.known(visibility)) {
                Visibility.PUBLIC -> "visibility_public"
                Visibility.FOLLOWERS -> "visibility_followers"
                Visibility.MUTUALS -> "visibility_mutuals"
                else -> "visibility_self"
            },
        )

    /**
     * A detail category's name, by its `DetailCategory` token. The set is open, so a token the app doesn't know shows as it is, and only a
     * known token is looked up: a lookup with a fallback could pick up another string whose name happened to end in the token.
     */
    fun detailCategory(category: String): AppText =
        if (category in DetailCategory.all) AppText.named("detail_category_$category") else AppText.written(category)

    /** The name of a profile detail group. */
    fun detailGroup(group: DetailGroup): AppText =
        AppText.named(
            when (group) {
                DetailGroup.Location -> "detail_location"
                DetailGroup.BirthDate -> "detail_birth_date"
                DetailGroup.Gender -> "detail_gender"
                DetailGroup.Body -> "detail_body"
                DetailGroup.Training -> "detail_training"
            },
        )

    /** What a profile detail group's visibility covers, as the heading of its picker: every field in the group. */
    fun visibilityScope(group: DetailGroup): AppText =
        AppText.named(
            when (group) {
                DetailGroup.Location -> "visibility_scope_location"
                DetailGroup.BirthDate -> "visibility_scope_birth_date"
                DetailGroup.Gender -> "visibility_scope_gender"
                DetailGroup.Body -> "visibility_scope_body"
                DetailGroup.Training -> "zones_visibility_heading"
            },
        )
}
