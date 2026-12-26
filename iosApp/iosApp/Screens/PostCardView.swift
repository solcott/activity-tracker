import SwiftUI

/// Opens a post on a tap anywhere on its card, also a VoiceOver action; nothing for `open` nil, the post atop its own page.
private struct OpensPost: ViewModifier {
    let open: (() -> Void)?

    func body(content: Content) -> some View {
        if let open {
            content
                .contentShape(Rectangle())
                .onTapGesture(perform: open)
                .accessibilityAction(named: Text(PostCardContent.Companion.shared.open()), open)
        } else {
            content
        }
    }
}

/// One post as a card (feed/posts, feed/feed-cards, ui/ios-design-system), for any native page that lists posts, drawn from Kotlin's
/// choices for it (`PostCardContent`, which the shared `PostCard` asks too), compact and with no picture: who reposted it in a muted line,
/// the author with when it was written after the name and a non-public audience's badge beside it, the text, the embed as an inset tile (a proposal led by its place's sport icon, with the
/// place, the proposed name, its status and totals and the votes; a quote's quoted post one level deep in an outlined card, or "Post
/// unavailable"; or the line for an embed this version can't show), then one quiet action row: Like, the comment count (which opens the
/// Comments screen), Repost and Quote, each with its count, Like and Repost buttons only on someone else's post, amber once given, and a
/// trailing ⋯.
///
/// It is a list row. Tapping it opens the post, which is also its VoiceOver action; the reposted-by and author lines, the place, the
/// quoted post and its link, the votes and the actions take their own taps. What a tap does is the host's: the card sends the shared
/// `PostEvent`s. The ⋯ menu offers Delete on the viewer's own quote, and Report on someone else's post when the page offers it
/// (`canReport`), which the host's `Reporting` turns into the native report sheet (`reporting(_:)`, ios-native-post-report).
struct PostCardView: View {
    let content: PostCardContent
    let send: (any PostEvent) -> Void
    /// It is the post atop its own page: it opens nothing itself, its text can be selected (ui/text-selection), and the page's social
    /// section holds its action row.
    var onItsPage = false
    /// A labeler is configured (`Reporting.available`), so someone else's post offers Report. Off where the caller doesn't say.
    var canReport = false
    /// It sits under a heading that names its day (the feed's), so it says only the time.
    var underItsDay = false

    @Environment(\.clock) private var clock

    private var post: PostView { content.post }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            repostedBy
            header
            if let text = content.text {
                MentionedText(text: text, selectable: onItsPage) { send(PostEvent.OpenMention(target: $0)) }
            }
            proposal
            quoted
            if content.embedUnknown {
                Text(content.embedUnknownText()).font(.footnote).foregroundStyle(.secondary)
            }
            if !onItsPage {
                actions
            }
        }
        .padding(.vertical, 4)
        .accessibilityElement(children: .contain)
        .modifier(OpensPost(open: onItsPage ? nil : { send(PostEvent.OpenPost(post: post)) }))
    }

    @ViewBuilder private var repostedBy: some View {
        if let line = content.repostedBy(), let reposter = content.reposter {
            Button {
                send(PostEvent.OpenReposter(reposter: reposter))
            } label: {
                Label {
                    Text(line)
                } icon: {
                    Image(.repost)
                }
                .font(.footnote)
                .foregroundStyle(.secondary)
            }
            .buttonStyle(.plain)
            .accessibilityHint(Text(PostCardContent.Companion.shared.openReposter()))
        }
    }

    /// The author line, which opens the author: their name with when it was written after it ("· Today at 7:12 AM"), and a non-public
    /// audience's badge beside it, as an activity card's.
    private var header: some View {
        // Plain, so the line keeps its colours rather than the accent's, and only it takes the tap.
        Button {
            send(PostEvent.OpenAuthor(post: post))
        } label: {
            CardAuthorHeader(
                avatar: post.author.avatar, name: content.author(),
                blurred: ModerationTexts.shared.avatarBlurred(account: post.author),
                detail: clock.text(
                    underItsDay ? content.authorDetailUnderItsDay() : content.authorDetail(now: clock.now, zone: clock.kotlinZone))
            ) {
                MarkBadge(text: content.badge(), description: content.badgeDescription())
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    /// The proposal as an inset tonal tile (feed/feed-cards), as the shared card draws it: led by its place's sport icon in a square,
    /// "Name for segment Dog Hill" (which opens the place), the proposed name at title size and the status and totals; when the viewer may
    /// vote, Vote for outlined beside Against, each saying so once it's theirs, a second tap taking it back.
    @ViewBuilder private var proposal: some View {
        if let proposal = content.proposal {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 12) {
                    if let type = content.placeType {
                        SportIcon(type)
                            .foregroundStyle(.secondary)
                            .frame(width: 40, height: 40)
                            .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        if let place = content.place() {
                            Button {
                                send(PostEvent.Open(post: post))
                            } label: {
                                Text(place).font(.footnote.weight(.medium)).multilineTextAlignment(.leading)
                            }
                            .buttonStyle(.borderless)
                            .accessibilityHint(Text(PostCardContent.Companion.shared.openPlace()))
                        }
                        Text(verbatim: proposal.name).font(.headline)
                        if let status = content.proposalStatus() {
                            Text(status).font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                if content.canVote {
                    HStack(spacing: 8) {
                        voteButton(up: true)
                        voteButton(up: false)
                    }
                }
            }
            .insetTile()
        }
    }

    /// Vote for, outlined in every state (no action on a card is a filled button), with a check once it's the viewer's, or Against,
    /// plain; each named for VoiceOver with the proposed name.
    @ViewBuilder private func voteButton(up: Bool) -> some View {
        let spoken = Text(up ? content.voteUp() : content.voteDown())
        let action = { send(content.vote(up: up)) }
        if up && !content.votedUp {
            AppButton(content.voteForLabel(), filled: false, action: action)
                .accessibilityLabel(spoken)
        } else if up {
            AppButton(content.voteForLabel(), filled: false, icon: .check, action: action)
                .accessibilityLabel(spoken)
                .accessibilityAddTraits(.isSelected)
        } else {
            AppTextButton(content.voteAgainstLabel(), action: action)
                .accessibilityLabel(spoken)
                .accessibilityAddTraits(content.votedDown ? .isSelected : [])
        }
    }

    @ViewBuilder private var quoted: some View {
        if let quoted = content.quoted {
            Button {
                send(PostEvent.OpenQuoted(uri: quoted.uri))
            } label: {
                VStack(alignment: .leading, spacing: 4) {
                    if let header = content.quotedHeader() {
                        HStack(spacing: 8) {
                            QuotedAvatar(author: quoted.author)
                            Text(header).font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                    if let text = content.quotedText {
                        CutMentionedText(text: text, lines: 6).fixedSize(horizontal: false, vertical: true).foregroundStyle(.primary)
                    }
                    if let proposes = content.quotedProposes() {
                        Text(proposes).font(.subheadline.weight(.semibold)).fixedSize(horizontal: false, vertical: true)
                            .foregroundStyle(.primary)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(12)
                .quotedFrame()
            }
            .buttonStyle(.plain)
            .accessibilityHint(Text(content.quotedOpen()))
            if let link = content.quotedLink {
                AppTextButton(content.quotedLinkText()) { send(PostEvent.OpenQuoted(uri: link)) }
                    .font(.footnote)
                    .accessibilityHint(Text(content.quotedOpen()))
            }
        } else if content.quotedUnavailable {
            Text(content.quotedUnavailableText())
                .font(.footnote)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(12)
                .quotedFrame()
        }
    }

    private var actions: some View {
        PostActionRow(content: content, send: send, canReport: canReport)
    }
}

/// A post's action row (DESIGN.md "Action row"), on its card and, with `taps`, in its page's social section, where each count opens its
/// list: Like, the comment count, Repost and Quote, each with its count (none at zero); a button only where it's offered (Like and Repost
/// on someone else's post, Quote once the post is listed), its count alone otherwise; then ⋯ with Report or Delete.
struct PostActionRow: View {
    let content: PostCardContent
    let send: (any PostEvent) -> Void
    var canReport = false
    var likes: CountTap?
    var comments: CountTap?
    var reposts: CountTap?
    var quotes: CountTap?

    private var post: PostView { content.post }

    var body: some View {
        let shared = PostCardContent.Companion.shared
        CardActionRow(
            like: .like(
                count: content.likes(), label: shared.like(), liked: content.liked, countTap: likes,
                toggle: content.offersLike ? { send(PostEvent.Like(post: post)) } : nil),
            comment: CardAction(
                icon: .comment, count: content.comments(), label: shared.openComments(), countTap: comments,
                action: { send(PostEvent.OpenComments(post: post)) }),
            repost: CardAction(
                icon: .repost, count: content.reposts(), label: content.repostLabel(), given: content.reposted, countTap: reposts,
                action: content.offersRepost ? { send(PostEvent.Repost(post: post)) } : nil),
            quote: CardAction(
                icon: .quote, count: content.quotes(), label: shared.quote(), countTap: quotes,
                action: content.offersQuote ? { send(PostEvent.Quote(post: post)) } : nil)
        ) {
            // Delete only on the viewer's own quote (feed/quote-posts), Report only on someone else's post.
            if content.offersMenu(reportAvailable: canReport) {
                // No taller than the actions beside it, so the row stays quiet.
                CardActionMenu(label: shared.more(), size: 40) {
                    Button(role: content.offersDelete ? .destructive : nil) {
                        send(content.menuEvent())
                    } label: {
                        Text(content.menuItem())
                    }
                }
            }
        }
    }
}

/// The quoted post's author's avatar, small, blurred under their media labels as everywhere it shows.
private struct QuotedAvatar: View {
    let author: ProfileViewBasic

    var body: some View {
        Avatar(account: author, name: AppStrings.string(LabelText.shared.shownName(account: author)), size: 24)
    }
}

extension View {
    /// The rounded outline a quoted post sits in.
    fileprivate func quotedFrame() -> some View {
        overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(Color(.separator)))
    }
}

#if DEBUG
    #Preview("Post cards") {
        List {
            ForEach(Samples.postCards.sorted { $0.key < $1.key }, id: \.key) { name, post in
                Section(name) {
                    PostCardView(content: PostCardContent.Companion.shared.of(post: post, viewerDid: Samples.postViewer, reason: nil)) {
                        _ in
                    }
                }
            }
        }
        .listStyle(.insetGrouped)
    }
#endif
