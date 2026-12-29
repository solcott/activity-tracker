import SwiftUI

/// One activity as a card (feed/feed-cards, ui/ios-design-system), for any native page that lists activities, drawn from Kotlin's choices
/// for it (`ActivityCardContent`, which the shared `ActivityCard` asks too): the author line (avatar, name, then muted the start and whom it
/// was done with, and the badge of a non-public tier), the labels' notices, the sport's icon and title, a dive's site, two lines of
/// description, its picture (the route and photos as the activity page's mosaic, 200 points tall, 280 once it is 480 wide, or the effort
/// picture, or nothing), the figures, the owner's locks, the preview when the picture didn't take it, and one quiet action row: Like with
/// its count (amber once given) and the comment count, which opens the Comments screen.
///
/// It is the rows of an item (`OpenItem`) on an open page, or of a section in a grouped list, where it is a card: the words, the mosaic,
/// edge to edge on a phone and as wide as the column otherwise, and the rest; one row when it has no mosaic. Tapping any opens the activity, which is also its VoiceOver action; the author line (when the page isn't the athlete's
/// own), the actions and the photos are buttons of their own, which take their own taps. What a tap does is the host's: the card sends
/// the shared `ActivityListEvent`s and asks the host to reveal its photos.
struct ActivityCardView: View {
    let content: ActivityCardContent
    /// False where the page is the athlete's own, as on their profile or their import.
    var authorClickable = true
    /// The viewer revealed this card's blurred photos on this page.
    var revealed = false
    /// False where its actions don't apply (a dive site's dives, an import batch, a report's subject): no action row, so nothing looks
    /// tappable.
    var showsActions = true
    /// It sits under a heading that names its day (the feed's), so it says only the time.
    var underItsDay = false
    let send: (any ActivityListEvent) -> Void
    var reveal: () -> Void = {}

    @Environment(\.stats) private var stats
    @Environment(\.clock) private var clock
    @Environment(\.openEdges) private var edges
    @State private var wide = false

    var body: some View {
        if content.head == .Mosaic, let mosaic = content.mosaic {
            VStack(alignment: .leading, spacing: 8) { words }
                .cardRow(open: open, bottom: 12)
            picture(mosaic)
            VStack(alignment: .leading, spacing: 8) { details }
                .cardRow(open: open, top: 12)
        } else {
            VStack(alignment: .leading, spacing: 8) {
                words
                if content.head == .Chart, let picture = content.picture(units: stats.units) {
                    // On the item's own ground, its summary at its top.
                    EffortPictureView(picture: picture, height: wide ? 200 : 120)
                        .onGeometryChange(for: Bool.self) {
                            $0.size.width >= MediaMosaicLayout.wideCard
                        } action: {
                            wide = $0
                        }
                        .padding(.vertical, 4)
                }
                details
            }
            .cardRow(open: open)
        }
    }

    /// Who, what and where, over the picture.
    @ViewBuilder private var words: some View {
        author
        notices
        title
        if let site = content.diveSite() {
            // A small pin close to its words, as the shared card's, not a `Label`, which sets its icon in the list's icon column.
            HStack(spacing: 4) {
                Image(.place)
                Text(verbatim: site)
            }
            .font(.subheadline)
            .foregroundStyle(.secondary)
        }
        // The indoor venue it was at, in the dive site's place: its 16-point steel swatch and name (sites/venues).
        if let venue = content.venue() {
            HStack(spacing: 6) {
                SignSwatch(glyph: content.venueGlyph().drawable, style: .venue, size: 16)
                Text(verbatim: venue)
            }
            .font(.subheadline)
            .foregroundStyle(.secondary)
        }
        if let about = content.descriptionText() {
            CutMentionedText(text: about, lines: 2)
        }
    }

    /// The figures and what follows them, under the picture.
    @ViewBuilder private var details: some View {
        if content.figureStandsAlone(units: stats.units) {
            FigureRow(content.stats(units: stats.units), font: .title)
        } else {
            FigureRow.card(content.stats(units: stats.units))
        }
        if let line = content.highlights() {
            HighlightLineView(line: line)
        }
        if let met = content.goalsMet() {
            // The goals it met, in ink with the flag, never the like colour (goals/goal-met-marks).
            HStack(spacing: 6) {
                Image(.goalMet)
                Text(met)
            }
            .font(.footnote.weight(.medium))
            .foregroundStyle(Color(.label))
        }
        locks
        if content.previewBelow, let picture = content.picture(units: stats.units) {
            CardPreviewBody(content: content, picture: picture)
        }
        // Another app's shared activity has no likes or comments here, so it has no action row.
        if showsActions && content.offersComments {
            actions
        }
    }

    private func open() {
        send(ActivityListEvent.Open(activity: content.activity))
    }

    /// The route and photos, a row of their own: from edge to edge of a phone's list or of a grouped list's card, else the column's width.
    private func picture(_ mosaic: MediaMosaic) -> some View {
        let flush = edges?.bleeds ?? true
        return MediaMosaicView(
            mosaic: mosaic, content: content, revealed: revealed, reveal: reveal,
            open: { send(ActivityListEvent.OpenMedia(activity: content.activity, index: $0)) },
            height: wide ? MediaMosaicLayout.wideCardHeight : MediaMosaicLayout.cardHeight,
            corner: 0, gap: MediaMosaicLayout.cardGap, effort: content.picture(units: stats.units)
        ) {
            CardRouteTile(content: content)
        }
        .clipShape(RoundedRectangle(cornerRadius: flush ? 0 : MediaMosaicLayout.cardCorner, style: .continuous))
        .onGeometryChange(for: Bool.self) {
            $0.size.width >= MediaMosaicLayout.wideCard
        } action: {
            wide = $0
        }
        .contentShape(Rectangle())
        .onTapGesture(perform: open)
        .listRowInsets(EdgeInsets(top: 0, leading: flush ? 0 : edges?.leading ?? 0, bottom: 0, trailing: flush ? 0 : edges?.trailing ?? 0))
        .listRowSeparator(.hidden)
    }

    @ViewBuilder private var author: some View {
        let line = CardAuthorHeader(
            avatar: content.activity.author.avatar, name: content.author(), blurred: content.avatarBlur != nil,
            detail: clock.text(
                underItsDay
                    ? content.authorDetailUnderItsDay(now: clock.now, zone: clock.kotlinZone)
                    : content.authorDetail(now: clock.now, zone: clock.kotlinZone))
        ) {
            MarkBadge(text: content.badge(), description: content.badgeDescription())
        }
        if authorClickable {
            // Plain, so the line keeps its colours rather than the accent's, and only it takes the tap, not the whole row.
            Button {
                send(ActivityListEvent.OpenAuthor(activity: content.activity))
            } label: {
                line
            }
            .buttonStyle(.plain)
        } else {
            line
        }
    }

    @ViewBuilder private var notices: some View {
        let notices = content.notices()
        if !notices.isEmpty {
            // One under another, each wrapping: a takedown's notice is a sentence, longer than a phone is wide.
            VStack(alignment: .leading, spacing: 8) {
                NoticeChips(notices: notices)
            }
        }
    }

    private var title: some View {
        HStack(spacing: 8) {
            if let type = content.typeDescription() {
                // An untitled card already reads its type as its title, so only a titled one names the icon.
                SportIcon(content.type).accessibilityHidden(false).accessibilityLabel(Text(type))
            } else {
                SportIcon(content.type)
            }
            Text(content.title()).font(.title3.weight(.semibold))
        }
    }

    @ViewBuilder private var locks: some View {
        let locks = content.locks()
        if !locks.isEmpty {
            FlowRow(spacing: 12, lineSpacing: 4) {
                ForEach(Array(locks.enumerated()), id: \.offset) { _, lock in
                    LockLabel(lock).font(.caption2).foregroundStyle(.secondary)
                }
            }
        }
    }

    /// Like on someone else's activity, its count alone otherwise, and the comment count opening the comments (DESIGN.md "Action row").
    private var actions: some View {
        CardActionRow(
            like: .like(
                count: content.likes(), label: PostCardContent.Companion.shared.like(), liked: content.liked,
                toggle: content.offersLike ? { send(ActivityListEvent.ToggleLike(activity: content.activity)) } : nil),
            comment: CardAction(
                icon: .comment, count: content.comments(), label: content.openComments(),
                action: { send(ActivityListEvent.OpenComments(activity: content.activity)) })
        )
    }
}

extension View {
    /// A card's row that opens what it shows when tapped anywhere its controls don't take, and for VoiceOver.
    fileprivate func cardRow(open: @escaping () -> Void, top: CGFloat = 0, bottom: CGFloat = 0) -> some View {
        frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
            .onTapGesture(perform: open)
            .accessibilityElement(children: .contain)
            .accessibilityAction(.default, open)
            .openInsets(top: top, bottom: bottom)
            .listRowSeparator(.hidden)
    }
}

/// What the activity was to its athlete (feed/feed-cards), as the shared card draws it: a record's solid badge and trophy, then its words,
/// or a first visit's summit icon and words, then how many more, muted. The parts wrap when they don't fit; VoiceOver reads one phrase.
struct HighlightLineView: View {
    let line: HighlightLine

    var body: some View {
        FlowRow(spacing: 8, lineSpacing: 4) {
            if let badge = line.badge {
                MarkBadge(text: badge, icon: .trophy, solid: true)
            }
            if let words = line.words {
                HStack(spacing: 6) {
                    if line.badge == nil { SummitIcon() }
                    Text(words)
                }
                .foregroundStyle(Color(.label))
            }
            if let more = line.more {
                Text(more).foregroundStyle(.secondary)
            }
        }
        .font(.footnote.weight(.medium))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(line.spoken))
    }
}

/// What a card with a route shows under its figures (`ActivityCardContent.previewBelow`), as the shared card draws it, set apart by a
/// hairline: a ski day's first runs by name, or the effort picture, lower than one that is a card's picture.
struct CardPreviewBody: View {
    let content: ActivityCardContent
    let picture: EffortPicture
    @Environment(\.stats) private var stats

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Divider().padding(.top, 4)
            if content.listsRuns {
                Text(picture.title).font(.subheadline.weight(.semibold)).accessibilityAddTraits(.isHeader)
                runs
            } else {
                EffortPictureView(picture: picture, height: 80)
            }
        }
    }

    @ViewBuilder private var runs: some View {
        let rows = content.runRows(units: stats.units)
        if !rows.isEmpty {
            VStack(alignment: .leading, spacing: 0) {
                ForEach(Array(rows.enumerated()), id: \.offset) { index, run in
                    if index > 0 { Divider() }
                    HStack {
                        Text(run.label)
                        Spacer(minLength: 12)
                        Text(run.value).foregroundStyle(.secondary).monospacedDigit()
                    }
                    .font(.subheadline)
                    .padding(.vertical, 8)
                    .accessibilityElement(children: .combine)
                }
                if let more = content.moreRuns() {
                    Text(more).font(.footnote).foregroundStyle(.secondary)
                }
            }
        }
    }
}

#if DEBUG
    #Preview("Activity cards") {
        List {
            ForEach(Samples.activityCards.sorted { $0.key < $1.key }, id: \.key) { name, activity in
                OpenGroup(top: PageRhythm.sectionGap) {
                    ActivityCardView(content: ActivityCardContent.Companion.shared.of(activity: activity, viewerDid: Samples.cardViewer)) {
                        _ in
                    }
                } heading: {
                    SectionHeader(Text(verbatim: name))
                }
            }
        }
        .openPage()
        .environment(\.clock, Samples.clock)
    }
#endif

extension ActivityCardView {
    /// The card for `activity` as `viewerDid` sees it, its photos revealed by and revealing through the page's `revealed`.
    init(
        activity: ActivityView, viewerDid: String, revealed: Revealed, authorClickable: Bool = true, showsActions: Bool = true,
        underItsDay: Bool = false, send: @escaping (any ActivityListEvent) -> Void
    ) {
        let uri = activity.uri.value
        self.init(
            content: ActivityCardContent.Companion.shared.of(activity: activity, viewerDid: viewerDid),
            authorClickable: authorClickable,
            revealed: revealed.contains(key: uri),
            showsActions: showsActions,
            underItsDay: underItsDay,
            send: send,
            reveal: { revealed.eventSink(uri) }
        )
    }
}

/// A card's author line as the shared `AuthorHeader` draws it with a detail (an activity's, a post's): the avatar (blurred while a label
/// hides it), the name, then on the same line, muted and smaller, what the card says after it (`detail`, already starting with "· ": the
/// start and whom it was done with, a post's audience), wrapping under the name when it doesn't fit, and `badge` beside it (a non-public
/// tier's).
struct CardAuthorHeader<Badge: View>: View {
    let avatar: String?
    let name: any AppText
    var blurred = false
    let detail: Text?
    var avatarSize: CGFloat = 32
    @ViewBuilder let badge: () -> Badge

    var body: some View {
        HStack(spacing: 8) {
            Avatar(url: avatar, name: AppStrings.string(name), size: avatarSize, blurred: blurred)
            HStack(spacing: 8) {
                line.layoutPriority(1)
                // Whole on one line: the name and detail wrap instead, never the badge's word letter by letter.
                badge().fixedSize()
            }
        }
    }

    private var line: Text {
        let named = Text(name).font(.subheadline.weight(.semibold)).foregroundStyle(.primary)
        guard let detail else { return named }
        return named + Text(verbatim: " ") + detail.font(.footnote).foregroundStyle(.secondary)
    }
}

extension CardAuthorHeader where Badge == EmptyView {
    /// An author line with nothing beside it.
    init(avatar: String?, name: any AppText, blurred: Bool = false, detail: Text?, avatarSize: CGFloat = 32) {
        self.init(avatar: avatar, name: name, blurred: blurred, detail: detail, avatarSize: avatarSize, badge: { EmptyView() })
    }
}

/// A card's author line (an activity's, a post's, an import's): the avatar (blurred while a label hides it), the name with what the card
/// adds beside it (`badge`: a non-public tier's), and the card's `lines` under it in small secondary text (when, with whom, for whom).
struct CardAuthorLine<Badge: View, Lines: View>: View {
    let avatar: String?
    let name: any AppText
    var blurred = false
    @ViewBuilder let badge: () -> Badge
    @ViewBuilder let lines: () -> Lines

    var body: some View {
        HStack(spacing: 8) {
            Avatar(url: avatar, name: AppStrings.string(name), size: 32, blurred: blurred)
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 8) {
                    Text(name).font(.subheadline.weight(.semibold))
                    badge()
                }
                lines().font(.footnote).foregroundStyle(.secondary)
            }
        }
    }
}

extension CardAuthorLine where Badge == EmptyView {
    /// An author line with nothing beside the name.
    init(avatar: String?, name: any AppText, blurred: Bool = false, @ViewBuilder lines: @escaping () -> Lines) {
        self.init(avatar: avatar, name: name, blurred: blurred, badge: { EmptyView() }, lines: lines)
    }
}
