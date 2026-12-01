import SwiftUI

/// One post as a card (feed/posts, ui/ios-design-system), for any native page that lists posts, drawn from Kotlin's choices for it
/// (`PostCardContent`, which the shared `PostCard` asks too): who reposted it, the author with its audience, the text, the embed (a
/// proposal with its place, name, status, totals and votes; a quote's quoted post one level deep, or "Post unavailable"; or the line for
/// an embed this version can't show), then Like and Repost on someone else's post, Quote on a listed one, and the counts.
///
/// It is a list row. Tapping it opens the post, which is also its VoiceOver action; the reposted-by and author lines, the place, the
/// quoted post and its link, the votes and the buttons take their own taps. What a tap does is the host's: the card sends the shared
/// `PostEvent`s. The menu offers Delete on the viewer's own quote, and Report on someone else's post when the page offers it
/// (`canReport`), which the host's `Reporting` turns into the native report sheet (`reporting(_:)`, ios-native-post-report).
struct PostCardView: View {
    let content: PostCardContent
    let send: (any PostEvent) -> Void
    /// Off on the post page, whose social section has the counts: the buttons stand alone there.
    var showsCounts = true
    /// A labeler is configured (`Reporting.available`), so someone else's post offers Report. Off where the caller doesn't say.
    var canReport = false

    private var post: PostView { content.post }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            repostedBy
            header
            if let text = content.text {
                Text(verbatim: text).font(.body)
            }
            proposal
            quoted
            if content.embedUnknown {
                Text(content.embedUnknownText()).font(.footnote).foregroundStyle(.secondary)
            }
            actions
        }
        .padding(.vertical, 4)
        .contentShape(Rectangle())
        .onTapGesture { send(PostEvent.OpenPost(post: post)) }
        .accessibilityElement(children: .contain)
        .accessibilityAction(named: Text(PostCardContent.Companion.shared.open())) { send(PostEvent.OpenPost(post: post)) }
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

    private var header: some View {
        HStack(spacing: 8) {
            // Plain, so the line keeps its colours rather than the accent's, and only it takes the tap.
            Button {
                send(PostEvent.OpenAuthor(post: post))
            } label: {
                CardAuthorLine(avatar: post.author.avatar, name: content.author()) {
                    Text(content.audience())
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            // Delete only on the viewer's own quote (feed/quote-posts), Report only on someone else's post.
            if content.offersMenu(reportAvailable: canReport) {
                Menu {
                    Button(role: content.offersDelete ? .destructive : nil) {
                        send(content.menuEvent())
                    } label: {
                        Text(content.menuItem())
                    }
                } label: {
                    AppIconLabel(.more)
                }
                .accessibilityLabel(Text(PostCardContent.Companion.shared.more()))
            }
        }
    }

    /// The proposal as a place card (feed/feed-cards), as the shared card draws it: the place's sport in a tile, the proposed name over the
    /// place (which opens it) and the status, and, when the viewer may vote, Vote for as the one prominent action beside Against, each
    /// saying so once it's theirs, a second tap taking it back.
    @ViewBuilder private var proposal: some View {
        if let proposes = content.proposes() {
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 12) {
                    if let type = content.placeType {
                        SportIcon(type)
                            .foregroundStyle(Color.accentColor)
                            .frame(width: 40, height: 40)
                            .background(Color.accentColor.opacity(0.14), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        Text(proposes).font(.headline)
                        if let place = content.place() {
                            Button {
                                send(PostEvent.Open(post: post))
                            } label: {
                                Text(place).font(.footnote).multilineTextAlignment(.leading)
                            }
                            .buttonStyle(.borderless)
                            .accessibilityHint(Text(PostCardContent.Companion.shared.openPlace()))
                        }
                    }
                }
                if let status = content.proposalStatus() {
                    Text(status).font(.footnote).foregroundStyle(.secondary)
                }
                if content.canVote {
                    HStack(spacing: 8) {
                        voteButton(up: true)
                        voteButton(up: false)
                    }
                }
            }
            .padding(12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
    }

    /// Vote for, prominent until it's the viewer's, or Against, plain; each named for VoiceOver with the proposed name.
    @ViewBuilder private func voteButton(up: Bool) -> some View {
        let label = Text(up ? content.voteForLabel() : content.voteAgainstLabel())
        let spoken = Text(up ? content.voteUp() : content.voteDown())
        let action = { send(content.vote(up: up)) }
        if up && !content.votedUp {
            Button(action: action) { label }
                .buttonStyle(.borderedProminent)
                .accessibilityLabel(spoken)
        } else if up {
            Button(action: action) {
                Label {
                    label
                } icon: {
                    Image(.check)
                }
            }
            .buttonStyle(.bordered)
            .accessibilityLabel(spoken)
            .accessibilityAddTraits(.isSelected)
        } else {
            Button(action: action) { label }
                .buttonStyle(.borderless)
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
                        Text(header).font(.footnote).foregroundStyle(.secondary)
                    }
                    if let text = quoted.text {
                        Text(verbatim: text).font(.subheadline).lineLimit(6).fixedSize(horizontal: false, vertical: true).foregroundStyle(
                            .primary)
                    }
                    if let proposes = content.quotedProposes() {
                        Text(proposes).font(.subheadline.weight(.semibold)).foregroundStyle(.primary)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(12)
                .quotedFrame()
            }
            .buttonStyle(.plain)
            .accessibilityHint(Text(content.quotedOpen()))
            if let link = content.quotedLink {
                Button {
                    send(PostEvent.OpenQuoted(uri: link))
                } label: {
                    Text(content.quotedLinkText()).font(.footnote)
                }
                .buttonStyle(.borderless)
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
        HStack(spacing: 0) {
            if content.offersLike {
                LikeButton(liked: content.liked, label: PostCardContent.Companion.shared.like()) {
                    send(PostEvent.Like(post: post))
                }
            }
            if content.offersRepost {
                AppIconButton(.repost, label: content.repostLabel(), filled: content.reposted) { send(PostEvent.Repost(post: post)) }
                    .likeTint(content.reposted, off: .accentColor)
            }
            if content.offersQuote {
                AppIconButton(.quote, label: PostCardContent.Companion.shared.quote()) { send(PostEvent.Quote(post: post)) }
            }
            if showsCounts {
                Text(content.counts()).font(.footnote)
            }
        }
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
