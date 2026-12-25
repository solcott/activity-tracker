package io.github.solcott.activitytracker.app.mentions

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.placeMention
import io.github.solcott.activitytracker.lexicon.app.placeOrNull
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * A text and the mentions in it (feed/mentions), as both UIs draw it: [links] are its mentions, in order and apart from each other. Their
 * ranges are in UTF-16 units, as Kotlin and `NSRange` count; the UTF-8 bytes a record holds are counted only here ([of], [facets]).
 */
@Immutable
data class MentionText(val text: String, val links: ImmutableList<MentionLink> = persistentListOf()) {
    /** This text without the blanks around it, its mentions still on their words: what is saved. */
    fun trimmed(): MentionText {
        val start = text.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
        val kept = text.trim()
        return MentionText(
            kept,
            links
                .map { it.copy(start = it.start - start, end = it.end - start) }
                .filter { it.start >= 0 && it.end <= kept.length }
                .toImmutableList(),
        )
    }

    /**
     * What is saved over [saved], the text its field was filled from: exactly that when nothing in it changed, else this text with its
     * mentions.
     */
    fun savedOver(saved: FacetedText?): FacetedText = if (saved != null && this == of(saved)) saved else FacetedText(text, facets())

    /** The mentions as a record keeps them beside its text; null for none, which it leaves out. */
    fun facets(): List<RichTextFacet>? {
        val bytes = byteOffsets(text)
        return links
            .map { link ->
                val feature = if (link.isPlace) placeMention(AtUri(link.target)) else FacetFeature.Mention(Did(link.target))
                RichTextFacet(RichTextFacet.ByteSlice(byteStart = bytes[link.start], byteEnd = bytes[link.end]), listOf(feature))
            }
            .ifEmpty { null }
    }

    /**
     * The mentions still standing once the text has become [edited] with its cursor at [cursor], each on its own words: a change before one
     * moves it, and a change inside one, or that takes part of it, leaves its words as plain text. What changed is what differs between the
     * two, from both ends; where a repeated character leaves that open ("oo" typed into "foo"), it is what ends at the cursor.
     */
    fun editedTo(edited: String, cursor: Int?): MentionText {
        if (edited == text) return this
        val shorter = minOf(text.length, edited.length)
        val same = text.commonPrefixWith(edited).length
        val sameAfter = text.commonSuffixWith(edited).length
        val after =
            if (same + sameAfter <= shorter) sameAfter else (edited.length - (cursor ?: edited.length)).coerceIn(shorter - same, sameAfter)
        val before = minOf(same, shorter - after)
        return MentionText(edited, links.movedBy(before, text.length - after, edited.length - text.length))
    }

    /** This text with the words from [start] to [end] become the mention [words] of [target], and [then] after it. */
    fun withMention(start: Int, end: Int, words: String, target: String, then: String = ""): MentionText {
        val put = words + then
        val moved = links.movedBy(start, end, put.length - (end - start))
        return MentionText(
            text.replaceRange(start, end, put),
            (moved + MentionLink(start, start + words.length, target)).sortedBy { it.start }.toImmutableList(),
        )
    }

    /**
     * This text on one line from shortly before the first mention of [target], for a row with room for two: from the start of a word, after
     * an ellipsis when that isn't the text's own start, which it is when all that is left out is a word or two. No mention is cut into.
     */
    fun around(target: String): MentionText {
        val oneLine = copy(text = text.replace('\n', ' ').replace('\r', ' '))
        val at = links.firstOrNull { it.target == target }?.start ?: 0
        val from = if (at <= LEAD) 0 else (at - LEAD..at).firstOrNull { oneLine.startsWord(it) } ?: at
        if (from <= SHORT) return oneLine
        val moved = links.filter { it.start >= from }.map { it.copy(start = it.start - from + 1, end = it.end - from + 1) }
        return MentionText(ELLIPSIS + oneLine.text.substring(from), moved.toImmutableList())
    }

    /** This text's mentions where [line], which has it after other words, holds it. */
    fun within(line: String): MentionText {
        val at = line.lastIndexOf(text)
        return MentionText(line, if (at < 0) persistentListOf() else links.movedBy(0, 0, at))
    }

    /** This text with the mention that a cut after [end] characters runs through left as plain words; a whole one keeps its place. */
    fun withoutCutMention(end: Int): MentionText = copy(links = links.filterNot { it.start < end && end < it.end }.toImmutableList())

    /** Whether a word starts [at], outside every mention but its own. */
    private fun startsWord(at: Int): Boolean =
        text[at - 1].isWhitespace() && !text[at].isWhitespace() && links.none { at > it.start && at < it.end }

    companion object {
        /** The most characters [around] leaves before the mention. */
        private const val LEAD = 40

        /** The most characters it isn't worth leaving out for an ellipsis. */
        private const val SHORT = 12
        private const val ELLIPSIS = "…"

        /** The most mentions one text holds. */
        const val MAX_LINKS: Int = 20

        /** [saved] with its mentions, or an empty text for null. */
        fun of(saved: FacetedText?): MentionText = of(saved?.text.orEmpty(), saved?.facets)

        /**
         * [text] with those of its [facets] that mention a person or a place. One whose range is empty, runs past the text, splits a
         * character or overlaps an earlier one is left out, as is every other kind of facet.
         */
        fun of(text: String, facets: List<RichTextFacet>?): MentionText {
            val mentions = facets.orEmpty().mapNotNull { facet -> targetOf(facet)?.let { facet.index to it } }
            if (mentions.isEmpty()) return MentionText(text)
            val bytes = byteOffsets(text)
            val links = mutableListOf<MentionLink>()
            for ((slice, target) in mentions.sortedBy { (slice, _) -> slice.byteStart }) {
                val range = bytes.charsOf(slice)
                if (range != null && range.first >= (links.lastOrNull()?.end ?: 0)) {
                    links += MentionLink(range.first, range.last + 1, target)
                }
            }
            return MentionText(text, links.toImmutableList())
        }

        private fun targetOf(facet: RichTextFacet): String? =
            facet.features.firstNotNullOfOrNull { feature ->
                (feature as? FacetFeature.Mention)?.did?.value ?: feature.placeOrNull()?.value
            }
    }
}

/** A mention in a [MentionText], from [start] up to [end], of [target]: a person's DID or a place's URI, which its page opens by. */
@Immutable
data class MentionLink(val start: Int, val end: Int, val target: String) {
    /** Whether it's a trail, segment or site rather than a person. */
    val isPlace: Boolean
        get() = target.startsWith("at://")
}

/** These mentions once the text from [start] to [end] was replaced by one [by] longer: those past it moved, those it reached into gone. */
private fun List<MentionLink>.movedBy(start: Int, end: Int, by: Int): ImmutableList<MentionLink> = mapNotNull {
    when {
        it.start >= end -> it.copy(start = it.start + by, end = it.end + by)
        it.end <= start -> it
        else -> null
    }
}
    .toImmutableList()

/** Where each UTF-16 unit of [text], and its end, starts in its UTF-8 bytes; -1 for a unit that is the second half of a character. */
private fun byteOffsets(text: String): IntArray {
    val offsets = IntArray(text.length + 1)
    var bytes = 0
    var i = 0
    while (i < text.length) {
        offsets[i] = bytes
        if (text[i].isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) {
            offsets[++i] = SPLIT
            bytes += PAIR_BYTES
        } else {
            bytes += bytesOf(text[i])
        }
        i++
    }
    offsets[text.length] = bytes
    return offsets
}

/** The UTF-16 unit byte [byte] starts; null inside a character or past the text. */
private fun IntArray.charAt(byte: Int): Int? = if (byte < 0) null else indexOf(byte).takeIf { it >= 0 }

/** The UTF-16 units [slice] covers; null when it's empty, runs past the text or splits a character. */
private fun IntArray.charsOf(slice: RichTextFacet.ByteSlice): IntRange? {
    val start = charAt(slice.byteStart)
    val end = charAt(slice.byteEnd)
    return if (start == null || end == null || end <= start) null else start..<end
}

private fun bytesOf(char: Char): Int =
    when {
        char.code < TWO_BYTES_FROM -> 1
        char.code < THREE_BYTES_FROM -> 2
        else -> MOST_BYTES
    }

private const val SPLIT = -1

/** The UTF-8 bytes of a surrogate pair, and the most of a single unit. */
private const val PAIR_BYTES = 4
private const val MOST_BYTES = 3

private const val TWO_BYTES_FROM = 0x80
private const val THREE_BYTES_FROM = 0x800
