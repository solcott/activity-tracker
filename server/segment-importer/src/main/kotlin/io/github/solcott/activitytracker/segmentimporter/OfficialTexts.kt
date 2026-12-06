package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.OfficialText
import java.text.BreakIterator
import java.util.Locale
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.select.NodeVisitor

/**
 * A mapped dataset's description as a path's plain text (segments/path-media): HTML tags removed and entities decoded, each line break (a
 * `br`, a block element, a newline) a paragraph break, runs of spaces joined, at most [OfficialText.MAX_TEXT_GRAPHEMES] graphemes.
 */
internal object OfficialTexts {
    /** The elements that end a paragraph. */
    private val BLOCKS = setOf("p", "div", "li", "ul", "ol", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "tr", "table")

    private val SPACES = Regex("[\\s\\u00A0]+")

    /** [raw] as plain text, cut to fit; null when nothing is left. */
    @Suppress("ReturnCount") // Nothing given, and nothing left once cleaned.
    fun clean(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val out = StringBuilder()
        Jsoup.parseBodyFragment(raw)
            .body()
            .traverse(
                object : NodeVisitor {
                    override fun head(node: Node, depth: Int) {
                        when {
                            node is TextNode -> out.append(node.wholeText)
                            node is Element && node.normalName() == "br" -> out.append('\n')
                            node is Element && node.normalName() in BLOCKS -> out.append('\n')
                        }
                    }

                    override fun tail(node: Node, depth: Int) {
                        if (node is Element && node.normalName() in BLOCKS) out.append('\n')
                    }
                },
            )
        val text =
            out.lineSequence()
                .map { it.replace(SPACES, " ").trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n\n")
                .ifEmpty {
                    return null
                }
        return cut(text, OfficialText.MAX_TEXT_GRAPHEMES)
    }

    /**
     * [text] whole when it has at most [max] graphemes; else cut at its last sentence end within [max] - 1 graphemes, or at a word end when
     * no sentence ends past halfway, followed by an ellipsis.
     */
    @Suppress("ReturnCount") // Text that fits, whether it ends inside the limit or at it.
    fun cut(text: String, max: Int): String {
        val characters = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(text) }
        var end = 0
        repeat(max) {
            val next = characters.next()
            if (next == BreakIterator.DONE) return text.take(OfficialText.MAX_TEXT_LENGTH)
            end = next
        }
        if (characters.next() == BreakIterator.DONE) return text
        val within = characters.preceding(end).let { if (it == BreakIterator.DONE) 0 else it }
        val head = text.substring(0, within)
        val sentences = BreakIterator.getSentenceInstance(Locale.ROOT).apply { setText(head) }
        val sentenceEnd =
            sentences.last().let { last -> if (last == head.length) sentences.previous() else last }.takeIf { it > head.length / 2 }
        val wordEnd = head.indexOfLast { it.isWhitespace() }.takeIf { it > 0 }
        val stop = sentenceEnd ?: wordEnd ?: head.length
        return head.substring(0, stop).trimEnd() + ELLIPSIS
    }

    private const val ELLIPSIS = "…"
}
