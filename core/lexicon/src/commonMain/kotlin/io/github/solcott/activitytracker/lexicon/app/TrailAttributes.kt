package io.github.solcott.activitytracker.lexicon.app

// What the generated `app.activitytracker.feed.defs#trailAttributes` can't state: whether it says anything, and the forms of its dates and
// website, which the importer, the AppView and both clients all ask.

/** Whether it says nothing at all. */
val TrailAttributes.isEmpty: Boolean
    get() = copy(sources = null) == TrailAttributes()

/** `MM-DD`, as [TrailAttributes.openFrom] and [TrailAttributes.openUntil] hold; [isMonthDay] also checks the day is in its month. */
val TrailAttributes.Companion.MONTH_DAY: Regex
    get() = MONTH_DAY_FORM

private val MONTH_DAY_FORM = Regex("""(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])""")

/** Each month's days, February's 29 so a leap day is allowed. */
private val MONTH_DAYS = intArrayOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

/** Whether [text] is a day of the year as `MM-DD`: [MONTH_DAY]'s form, on a day its month has. */
fun TrailAttributes.Companion.isMonthDay(text: String): Boolean =
    MONTH_DAY_FORM.matches(text) && text.takeLast(2).toInt() <= MONTH_DAYS[text.take(2).toInt() - 1]

/**
 * An absolute http or https URL: a host of letters, digits, hyphens and dots, an optional port, then only URL characters. No user info,
 * spaces or control characters; an international host must be written in punycode.
 */
private val WEBSITE =
    Regex(
        """https?://(?:[a-z0-9-]+\.)*[a-z0-9-]+(?::\d{1,5})?(?:[/?#][a-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]*)?""",
        RegexOption.IGNORE_CASE,
    )

/**
 * Whether [text] may be a [TrailAttributes.website]: [WEBSITE]'s form and at most [TrailAttributes.MAX_WEBSITE_LENGTH] characters. The
 * importer, the AppView and both clients ask this one rule, so none keeps a value another drops.
 */
fun TrailAttributes.Companion.isWebsite(text: String): Boolean = text.length <= TrailAttributes.MAX_WEBSITE_LENGTH && WEBSITE.matches(text)
