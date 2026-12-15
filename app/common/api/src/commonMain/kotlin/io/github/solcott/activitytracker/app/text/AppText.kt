package io.github.solcott.activitytracker.app.text

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.data.units.formatWhole
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Text for a UI to show, as a choice rather than a string: which shared string, with what in its placeholders. Code that every client runs
 * makes the choice, where its rule is written once (a quantity with its unit, a label looked up by a token, a failure with its reason), and
 * each UI only resolves it to the string its platform holds: Compose resources in the shared UI, the String Catalog in the native iOS one
 * (dev/shared-display-text).
 */
@Immutable
sealed interface AppText {
    /**
     * The shared string named [name] (a `<string>` of `strings.xml`) with [args] in its placeholders, in order. Where no string has that
     * name, as for a token from an open set that the app doesn't name, it reads as [fallback], and without one as the name itself.
     */
    @Immutable
    data class Named(val name: String, val args: ImmutableList<AppText> = persistentListOf(), val fallback: AppText? = null) : AppText

    /** The shared plural named [name] in the form [quantity] selects, with [args] in its placeholders. */
    @Immutable data class Plural(val name: String, val quantity: Int, val args: ImmutableList<AppText> = persistentListOf()) : AppText

    /** [text] as it is: a formatted number, a handle, something an athlete wrote. */
    @Immutable data class Written(val text: String) : AppText

    /**
     * The moment [epochSeconds] as a time of day on the device's 12- or 24-hour clock ("7:05 AM", "19:05"): in the UTC offset
     * [utcOffsetMinutes] when given (an activity's own clock, feed/activity-start-time), else in the device's time zone. Each UI formats
     * it, since the clock is the device's setting.
     */
    @Immutable data class Time(val epochSeconds: Long, val utcOffsetMinutes: Int? = null) : AppText

    /**
     * The time zone [zoneId] (an IANA name) as the device's locale names it at the moment [epochSeconds], so daylight time reads as such:
     * its short name ("MST", "GMT+1") or, when [long], its full one ("Mountain Standard Time"). Each UI names it, since the names are the
     * platform's; one it doesn't know reads as [zoneId].
     */
    @Immutable data class Zone(val zoneId: String, val epochSeconds: Long, val long: Boolean = false) : AppText

    @Suppress("TooManyFunctions") // One builder per kind of text, so both UIs resolve the same choices.
    companion object {
        /** The shared string named [name] with [args] in its placeholders. */
        fun named(name: String, vararg args: AppText): AppText = Named(name, args.toList().toImmutableList())

        /** [text] as it is. */
        fun written(text: String): AppText = Written(text)

        /** [value] as a whole number, grouped as the device groups thousands ([formatWhole]): a count or figure shown on its own. */
        fun whole(value: Int): AppText = written(formatWhole(value))

        /** [value] as a whole number, grouped as the device groups thousands ([formatWhole]). */
        fun whole(value: Long): AppText = written(formatWhole(value))

        /** The shared plural [name] for [count], with [count] grouped ([whole]) in its placeholder: "1 like", "1,204 efforts". */
        fun count(name: String, count: Int): AppText = Plural(name, count, persistentListOf(whole(count)))

        /**
         * The shared plural [name] for [count], with [count] grouped ([whole]) in its placeholder. The plural's form is chosen by [count]
         * held to an [Int] ([plural]), so a count past it reads as "many" rather than whatever its low bits make.
         */
        fun count(name: String, count: Long): AppText = Plural(name, pluralQuantity(count), persistentListOf(whole(count)))

        /** The shared plural [name] with no placeholder, its form chosen by [quantity] held to an [Int] (a unit or label: "dives"). */
        fun plural(name: String, quantity: Long): AppText = Plural(name, pluralQuantity(quantity))

        /** [quantity] of the plural [name] ([count]) while there are any; null for none, so a line about nothing isn't shown. */
        fun countOrNull(name: String, quantity: Int): AppText? = if (quantity > 0) count(name, quantity) else null

        /** [texts] as a list, each next one joined on by `text_list_pair` ("Ride, Run, Swim"); null for none. */
        fun joined(texts: List<AppText>): AppText? = texts.reduceOrNull { list, next -> named("text_list_pair", list, next) }

        /**
         * [texts] as a list inside a sentence ("leagues", "leagues and teams", "leagues, teams and race organizers"): each next one joined
         * on by `text_list_pair`, the last by `text_and_pair`; null for none.
         */
        fun prose(texts: List<AppText>): AppText? =
            if (texts.size < 2) texts.firstOrNull() else named("text_and_pair", joined(texts.dropLast(1)) ?: texts.first(), texts.last())

        /** [texts] on one line, each next one joined on by `text_dot_pair` ("Ride · 12 km · Draper"); null for none. */
        fun dotted(texts: List<AppText>): AppText? = texts.reduceOrNull { line, next -> named(DOT_PAIR, line, next) }

        /** [first] and each of [next] on one line, joined by `text_dot_pair` ("Ride · 12 km"). */
        fun dotted(first: AppText, vararg next: AppText): AppText = next.fold(first) { line, text -> named(DOT_PAIR, line, text) }

        /** From [start] to [end], joined by `text_range_pair` ("Mar 1 – 15", "9:00 AM – 11:00 AM"): a range of dates, months or times. */
        fun range(start: AppText, end: AppText): AppText = named("text_range_pair", start, end)

        /** [texts] as sentences of one paragraph, each next one joined on by `text_sentence_pair` (a space); null for none. */
        fun sentences(texts: List<AppText>): AppText? = texts.reduceOrNull { first, next -> named("text_sentence_pair", first, next) }

        /** [texts] as paragraphs, each next one joined on by `text_paragraph_pair` (a blank line); null for none. */
        fun paragraphs(texts: List<AppText>): AppText? = texts.reduceOrNull { first, next -> named("text_paragraph_pair", first, next) }
    }
}

/**
 * A platform's strings, for [resolve]: what turns a name and finished arguments into text. The shared UI has its own resolver, which must
 * run in composition; this is for a UI that reads its strings outside one, as the native iOS UI does.
 */
interface TextSource {
    /** The string named [name] with [args] in its placeholders, or null when no string has that name. */
    fun string(name: String, args: List<String>): String?

    /** The plural named [name] in the form [quantity] selects, with [args] in its placeholders, or null when no plural has that name. */
    fun plural(name: String, quantity: Int, args: List<String>): String?

    /**
     * The moment [epochSeconds] as a time of day on the device's 12- or 24-hour clock, in the UTC offset [utcOffsetMinutes] when given,
     * else in the device's time zone.
     */
    fun time(epochSeconds: Long, utcOffsetMinutes: Int?): String

    /** The zone [zoneId] named at [epochSeconds], short or [long] ([AppText.Zone]); [zoneId] itself when the platform doesn't know it. */
    fun zone(zoneId: String, epochSeconds: Long, long: Boolean): String
}

/** This text as [source]'s strings read it. A name [source] doesn't have reads as its fallback, or as the name. */
fun AppText.resolve(source: TextSource): String =
    when (this) {
        is AppText.Written -> text
        is AppText.Named -> source.string(name, args.map { it.resolve(source) }) ?: fallback?.resolve(source) ?: name
        is AppText.Plural -> source.plural(name, quantity, args.map { it.resolve(source) }) ?: name
        is AppText.Time -> source.time(epochSeconds, utcOffsetMinutes)
        is AppText.Zone -> source.zone(zoneId, epochSeconds, long)
    }

/** The string [AppText.dotted] joins with: "%1$s · %2$s". */
private const val DOT_PAIR = "text_dot_pair"

/** A plural's form for a [Long] count, held to an [Int]. */
private fun pluralQuantity(quantity: Long): Int = quantity.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
