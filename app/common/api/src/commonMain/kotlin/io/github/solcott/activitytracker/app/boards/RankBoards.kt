package io.github.solcott.activitytracker.app.boards

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic

/** What every rank board (a segment's leaderboard and Mayors, a dive site's Regulars) decides alike about its entries. */
object RankBoards {
    /**
     * Whether an entry by [athlete] is the viewer's own, marked as theirs wherever it shows: [viewer] is the athlete of the viewer's own
     * entry, the loaded page's when it has one, else the one pinned apart; null when they aren't on the board.
     */
    fun isOwn(viewer: ProfileViewBasic?, athlete: ProfileViewBasic): Boolean = viewer?.did == athlete.did

    /**
     * Whether [entry], an entry's athlete, is the viewer's own: [metaViewer] is the athlete of the loaded page's own entry, [viewerEntry]
     * the one pinned apart, the first that is set deciding; both null when they aren't on the board.
     */
    fun isOwn(metaViewer: ProfileViewBasic?, viewerEntry: ProfileViewBasic?, entry: ProfileViewBasic): Boolean =
        isOwn(metaViewer ?: viewerEntry, entry)

    /**
     * Whether the pinned own entry, at [ownRank], shows how far it is from the board's first entry, at [firstRank]: when it isn't first.
     */
    fun showsGap(ownRank: Int, firstRank: Int): Boolean = ownRank != 1 && firstRank == 1
}

/** How far a listed row is behind the board's first: as written under its time ("+0:15") and as a screen reader says it. */
@Immutable data class RowGap(val short: AppText, val spoken: AppText)

/**
 * What the winner's band says of a board's first entry (segments/segment-leaderboards): the athlete, their [name], the entry's [day] line
 * (none while the board says the day above), its time or count as the [figure] with a count's [unit] after it, whether a [crowned] Mayor's
 * crown leads it, whether it is the viewer's [own], a [mark] after the day (a race effort's), and the [spoken] line a screen reader reads
 * as one.
 */
@Immutable
data class BoardLeader(
    val athlete: ProfileViewBasic,
    val name: AppText,
    val day: AppText?,
    val figure: AppText,
    val unit: AppText?,
    val crowned: Boolean,
    val own: Boolean,
    val mark: AppText?,
    val spoken: AppText,
) {
    companion object {
        /**
         * The band of an entry ranked [rank] by [athlete]. [value] is the whole of what it ranks by ("3:50", "14 efforts"), said by a
         * screen reader; [figure] and [unit] are its parts as drawn.
         */
        @Suppress("LongParameterList") // A band's parts, most of them defaulted.
        fun of(
            rank: Int,
            athlete: ProfileViewBasic,
            day: AppText?,
            value: AppText,
            own: Boolean,
            figure: AppText = value,
            unit: AppText? = null,
            crowned: Boolean = false,
            mark: AppText? = null,
        ): BoardLeader {
            val name = LabelText.name(athlete)
            val said = listOfNotNull(AppText.named("board_rank_spoken", RankBoardTexts.rank(rank)), name, RankBoardTexts.you.takeIf { own })
            return BoardLeader(
                athlete,
                name,
                day,
                figure,
                unit,
                crowned,
                own,
                mark,
                checkNotNull(AppText.joined(said + listOfNotNull(value, day, mark))),
            )
        }
    }
}
