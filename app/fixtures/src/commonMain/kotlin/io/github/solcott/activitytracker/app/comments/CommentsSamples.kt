package io.github.solcott.activitytracker.app.comments

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeComment
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.interactions.CommentThread
import io.github.solcott.activitytracker.app.interactions.CommentsPaging
import io.github.solcott.activitytracker.app.interactions.CommentsState
import io.github.solcott.activitytracker.app.interactions.RepliesState
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.mentions.MentionRow
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.mentions.MentionTexts
import io.github.solcott.activitytracker.app.mentions.MentionedPerson
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.feed.SentComment
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CommentViewerState
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.LoadStatus
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The Comments screen (feed/comments): Bob's ride as Alice sees it, with Carol's comment with Bob's reply, and her question. */
object CommentsSamples {
    // Liked by Alice and two others (feed/comment-likes); Bob's reply by one other; the question by no one.
    private val carols =
        fakeComment("3kc1", fakeProfileBasic(Fixed.CAROL), "Brutal climb up the ridge, and you still held that pace.")
            .copy(likeCount = 3, viewer = CommentViewerState(like = Fixed.uri(Fixed.ALICE, Nsid.FEED_LIKE, "3klike1")))
    private val bobs = fakeComment("3kc2", fakeProfileBasic(Fixed.BOB), "Legs were cooked by the top.").copy(likeCount = 1)
    // Written earlier today, so it reads how long ago ("25 minutes ago"), where the others read their day.
    private val question =
        fakeComment("3kc3", fakeProfileBasic(Fixed.CAROL), "Which way down did you take?", createdAt = Fixed.NOW - 25.minutes)

    /** The screen with two threads; a new draft each time. */
    val page: CommentsPage
        get() =
            CommentsPage(
                comments =
                    CommentsState(
                        paging =
                            CommentsPaging(
                                items =
                                    persistentListOf(
                                        CommentThread(carols.uri, carols, persistentListOf(bobs)),
                                        CommentThread(question.uri, question, persistentListOf()),
                                    ),
                                refresh = LoadStatus.Idle,
                                hasAnswer = true,
                                endReached = true,
                            ),
                        sent = persistentListOf(),
                        draft = textFieldStateOf(),
                        replyingTo = null,
                        viewerDid = Fixed.ALICE,
                        author = fakeProfileBasic(Fixed.BOB),
                        isOwn = false,
                        count = 3,
                    ),
                subtitle = AppText.written("Ridge loop"),
            )

    val all: Map<String, CommentsScreenState>
        get() = contentSamples<CommentsPage?, CommentsScreenState>(null, page) { CommentsScreenState(it) }

    /**
     * What [all]'s content-loading states don't show: no comments yet, a comment Alice hid on her own ride, a reply in progress with sent
     * comments, a thread with more replies and one whose replies failed, a failed comments page and a failed send, a labeler configured, so
     * others' comments offer Report, one opened at Bob's reply and one at a comment that's gone, and the [mentions].
     */
    val variants: Map<String, CommentsScreenState>
        get() {
            fun loaded(page: CommentsPage, reporting: Reporting = Reporting()) =
                CommentsScreenState(ContentStates.loaded(page), reporting = reporting)
            val base = page
            val hidden = fakeComment("3kc4", fakeProfileBasic(Fixed.BOB), "This route is silly.").copy(hidden = true)
            val sent =
                SentComment(AtUri.of(Fixed.ALICE, Nsid.FEED_COMMENT, "3ksent"), fakeProfileBasic(Fixed.ALICE), "Thanks all!", Fixed.NOW)
            val reply =
                SentComment(
                    AtUri.of(Fixed.ALICE, Nsid.FEED_COMMENT, "3ksentreply"),
                    sent.author,
                    "Down the creek.",
                    Fixed.NOW,
                    root = question.uri,
                )
            val comments = base.comments
            return mapOf(
                "empty" to
                    loaded(base.copy(comments = comments.copy(paging = comments.paging.copy(items = persistentListOf()), count = 0))),
                "ownHidden" to
                    loaded(
                        base.copy(
                            comments =
                                comments.copy(
                                    paging =
                                        comments.paging.copy(
                                            items = persistentListOf(CommentThread(hidden.uri, hidden, persistentListOf())),
                                        ),
                                    author = fakeProfileBasic(Fixed.ALICE),
                                    isOwn = true,
                                    count = 0,
                                ),
                        ),
                    ),
                "replying" to
                    loaded(
                        base.copy(
                            comments =
                                comments.copy(
                                    paging =
                                        comments.paging.copy(
                                            items =
                                                persistentListOf(
                                                    comments.paging.items.first(),
                                                    comments.paging.items.last().copy(sentReplies = persistentListOf(reply)),
                                                ),
                                        ),
                                    sent = persistentListOf(sent),
                                    draft = textFieldStateOf("See you out there"),
                                    replyingTo = question,
                                    count = 5,
                                ),
                        ),
                    ),
                "moreReplies" to
                    loaded(
                        base.copy(
                            comments =
                                comments.copy(
                                    paging =
                                        comments.paging.copy(
                                            items =
                                                persistentListOf(
                                                    comments.paging.items.first().copy(moreReplies = 3),
                                                    CommentThread(
                                                        AtUri.of(Fixed.BOB, Nsid.FEED_COMMENT, "3kgone"),
                                                        null,
                                                        persistentListOf(fakeComment("3kc5", fakeProfileBasic(Fixed.CAROL), "Still true.")),
                                                        moreReplies = 2,
                                                        repliesState = RepliesState.Failed(UiError(UiError.Kind.LoadComments)),
                                                    ),
                                                ),
                                        ),
                                ),
                        ),
                    ),
                "commentsFailed" to
                    loaded(
                        base.copy(comments = comments.copy(paging = comments.paging.copy(append = LoadStatus.Failed(DataError.Network)))),
                    ),
                "sendFailed" to
                    loaded(
                        base.copy(comments = comments.copy(draft = textFieldStateOf("Nice"), error = UiError(UiError.Kind.SignInAgain))),
                    ),
                "reportable" to loaded(base, Reporting(available = true)),
                "landing" to loaded(base.copy(comments = comments.copy(landOn = bobs.uri))),
                "notThere" to loaded(base.copy(comments = comments.copy(notThere = true))),
            ) + mentions
        }

    private val dan = fakeProfileBasic(Did("did:plc:dan"), handle = "dan.test", displayName = "Dan Reyes")
    private val dana = fakeProfileBasic(Did("did:plc:dana"), handle = "dana.test", displayName = "Dana")
    private val winnie = fakeProfileBasic(Did("did:plc:winnie"), handle = "winnie.test", displayName = "Winnie")
    private val woods =
        place(placeUri(Nsid.FEED_PATH, "woods"), BrowseMark.Line(TrailRating.INTERMEDIATE), "Wiggly Woods", "Trail · Ride, Run, Hike", null)

    private fun placeUri(collection: String, rkey: String) = Fixed.uri(Did("did:plc:importer"), collection, rkey)

    private fun place(uri: AtUri, mark: BrowseMark, name: String, what: String, away: Long?) =
        MentionRow.Place(
            key = uri.value,
            mark = mark,
            name = AppText.written(name),
            line =
                AppText.dotted(
                    listOf(
                        AppText.written(what),
                        away?.let { MentionTexts.away(it, Sport.RIDE, UnitSystem.Imperial) } ?: MentionTexts.onActivity(Sport.RIDE),
                    ),
                ),
        )

    private fun person(account: ProfileViewBasic, why: AppText? = null) =
        MentionRow.Person(
            account,
            name = LabelText.name(account),
            line = AppText.dotted(listOfNotNull(LabelText.handleLine(account.handle.value), why)),
        )

    /** The field holding [text], where its [links] are mentions, with the list [rows] open and [unseen] over it. */
    private fun writing(
        text: String,
        rows: List<MentionRow> = emptyList(),
        links: List<ProfileViewBasic> = emptyList(),
        audience: String = Visibility.PUBLIC,
    ): CommentsScreenState {
        val draft =
            links.fold(MentionText(text)) { written, account ->
                val words = "@${account.handle.value}"
                val at = text.indexOf(words)
                written.withMention(at, at + words.length, words, target = account.did.value)
            }
        val mentions =
            MentionPickerState(
                draft = draft,
                rows = rows.toImmutableList(),
                unseen =
                    MentionTexts.unseen(
                        links.map { MentionedPerson(LabelText.shownName(it), within = Visibility.PUBLIC) },
                        author = fakeProfileBasic(Fixed.BOB),
                        audience = audience,
                        isOwn = false,
                    ),
            )
        val base = page
        return CommentsScreenState(
            ContentStates.loaded(base.copy(comments = base.comments.copy(draft = textFieldStateOf(text), mentions = mentions))),
        )
    }

    /**
     * Mentions (feed/mentions): the list right after an @, while a name is typed and with someone who doesn't take the viewer's; a draft
     * naming one or two people who won't see it; and comments with a person and a trail mentioned.
     */
    val mentions: Map<String, CommentsScreenState>
        get() =
            mapOf(
                "mentionList" to
                    writing(
                        "Next time try @",
                        listOf(
                            person(fakeProfileBasic(Fixed.BOB), MentionTexts.author(Sport.RIDE)),
                            person(fakeProfileBasic(Fixed.CAROL), MentionTexts.commented),
                            woods,
                            place(placeUri(Nsid.FEED_SEGMENT, "climb"), BrowseMark.Line(null), "Ridge climb", "Segment · Ride", null),
                        ),
                    ),
                "mentionSearch" to
                    writing(
                        "Next time try @wi",
                        listOf(
                            person(winnie),
                            person(fakeProfileBasic(Did("did:plc:will"), handle = "will.test", displayName = "Will")),
                            woods,
                            place(
                                placeUri(Nsid.FEED_PATH, "loop"),
                                BrowseMark.Line(TrailRating.EASY),
                                "Wildcat Loop",
                                "Trail · Ride, Run, Hike, Ski",
                                away = 1_900,
                            ),
                            place(placeUri(Nsid.FEED_SITE, "peak"), BrowseMark.Summit(pass = false), "Wind Peak", "Summit", away = 6_400),
                            place(placeUri(Nsid.FEED_SITE, "reef"), BrowseMark.Site(), "Windward Reef", "Dive site", away = 21_000),
                        ),
                    ),
                "mentionRefused" to
                    writing(
                        "Ask @dan",
                        listOf(
                            person(dana),
                            MentionRow.Person(
                                dan,
                                name = LabelText.name(dan),
                                line = MentionTexts.refusal(dan, MentionPolicy.MUTUALS),
                                available = false,
                            ),
                        ),
                    ),
                "mentionUnseen" to writing("@dana.test you'd love this one", links = listOf(dana), audience = Visibility.FOLLOWERS),
                "mentionUnseenTwo" to
                    writing("@dana.test @winnie.test next week?", links = listOf(dana, winnie), audience = Visibility.FOLLOWERS),
                "mentioned" to mentioned,
            )

    private val mentioned: CommentsScreenState
        get() {
            val base = page
            val text = "@winnie.test you should take Wiggly Woods down, it's dry again."
            val written =
                MentionText(text).withMention(0, "@winnie.test".length, "@winnie.test", target = winnie.did.value).let {
                    it.withMention(text.indexOf(WOODS), text.indexOf(WOODS) + WOODS.length, WOODS, target = woods.key)
                }
            val comment = fakeComment("3kc6", fakeProfileBasic(Fixed.CAROL), text).copy(facets = written.facets())
            val threads = persistentListOf(CommentThread(comment.uri, comment, persistentListOf(bobs)))
            return CommentsScreenState(
                ContentStates.loaded(
                    base.copy(comments = base.comments.copy(paging = base.comments.paging.copy(items = threads), count = 2)),
                ),
            )
        }

    private const val WOODS = "Wiggly Woods"
}
