import SwiftUI

// A profile's portrait (profile/profile-page, DESIGN.md "Profile portrait"): everywhere but the You tab, the athlete's photo heads the
// page with their name, handle and badges in white over a shade at its foot. Its form and sizes are Kotlin's (`ProfilePortrait`,
// `PortraitLayout`), shared with the Compose header: on a phone the photo runs from edge to edge under the status bar and the bar
// (`PortraitRow` over `PortraitBehind`), on a phone on its side and between a phone and a side pane it is a dusk band with the photo
// beside the words (`PortraitBand`), and in a side pane it is a card with rounded corners (`PortraitCard`). With no photo, or one that
// fails, the ground is the app's dusk with the name's initial, very large; while one loads it is dusk alone.

/// Whose portrait it is and how their photo shows.
struct PortraitSubject {
    let url: String?
    let name: String
    /// The athlete's handle, under a display name alone.
    let handle: String?
    /// Why the photo is blurred until revealed (moderation/labels); nil when it shows as it is.
    let blur: BlurReason?
    let reveal: () -> Void
}

extension PortraitSubject {
    /// Whether there is no photo to show: none, one that can't be asked for, or one that has `failed`.
    func lacksPhoto(failed: String?) -> Bool {
        guard let url else { return true }
        return failed == url || RemoteImages.request(for: url) == nil
    }
}

/// The photo cropped from its centre to fill its frame, over dusk; blurred under its label. With no photo the dusk holds the initial,
/// `letter` points high and cropped by the trailing edge, or nothing at all where `letter` is nil. Decoration: the name says who it is.
private struct PortraitPicture: View {
    let subject: PortraitSubject
    let letter: CGFloat?
    let maxSize: CGSize
    @Binding var failed: String?

    var body: some View {
        HeaderColors.ground
            .overlay {
                if subject.lacksPhoto(failed: failed) {
                    if let letter { PortraitLetter(name: subject.name, size: letter) }
                } else {
                    RemoteImage(subject.url, maxSize: maxSize, failed: { failed = subject.url }) { Color.clear }
                        // Past its edges, so the blur doesn't fade them to the ground.
                        .scaleEffect(subject.blur == nil ? 1 : 1.2)
                        .blur(radius: subject.blur == nil ? 0 : 28)
                }
            }
            .clipped()
            .accessibilityHidden(true)
    }
}

/// The very large initial where there's no photo, standing off the trailing edge. It keeps its size at every text size.
private struct PortraitLetter: View {
    let name: String
    let size: CGFloat

    var body: some View {
        Text(AppPackage.avatarInitial(name: name))
            .font(.system(size: size, weight: .bold))
            .foregroundStyle(HeaderColors.letter)
            .fixedSize()
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .trailing)
            .offset(x: size * 0.08, y: -size * 0.04)
            .accessibilityHidden(true)
    }
}

extension View {
    /// Names a button that reveals a blurred photo: its label's name and Show, with Show alone enough for Voice Control.
    func labelledShow(_ blur: BlurReason) -> some View {
        let label = Text(ModerationTexts.shared.show(reason: blur))
        return accessibilityLabel(label).accessibilityInputLabels([Text(.labelShow), label])
    }
}

/// What a blurred photo says, with Show: tapping it reveals the photo in the header.
private struct PortraitCover: View {
    let subject: PortraitSubject
    /// A band's small square has room for Show alone.
    var small = false

    var body: some View {
        if let blur = subject.blur, subject.url != nil {
            Button(action: subject.reveal) {
                VStack(spacing: 2) {
                    if !small { Text(ModerationTexts.shared.blur(reason: blur)).font(.subheadline.weight(.semibold)) }
                    Text(.labelShow).font(small ? .caption.weight(.semibold) : .footnote)
                }
                .multilineTextAlignment(.center)
                .foregroundStyle(HeaderColors.ink)
                .padding(.horizontal, small ? 10 : 16)
                .padding(.vertical, 8)
                .frame(minWidth: 44, minHeight: 44)
                .background(HeaderColors.overPhoto, in: RoundedRectangle(cornerRadius: CGFloat(ProfilePortrait.shared.CORNER)))
            }
            .buttonStyle(.borderless)
            .labelledShow(blur)
        }
    }
}

/// The portrait's words: the name as the page's headline, smaller once it takes more than one line and never cut off, the handle and
/// the badges, in white on the shade.
private struct PortraitWords<Badges: View>: View {
    let subject: PortraitSubject
    @ViewBuilder let badges: Badges
    @ScaledMetric(relativeTo: .largeTitle) private var nameSize = CGFloat(ProfilePortrait.shared.NAME_SIZE)
    @ScaledMetric(relativeTo: .largeTitle) private var wrappedSize = CGFloat(ProfilePortrait.shared.NAME_SIZE_WRAPPED)

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            ViewThatFits(in: .horizontal) {
                Text(verbatim: subject.name).font(.system(size: nameSize, weight: .bold)).lineLimit(1)
                Text(verbatim: subject.name).font(.system(size: wrappedSize, weight: .bold))
                    .fixedSize(horizontal: false, vertical: true)
            }
            .accessibilityAddTraits(.isHeader)
            .selectable()
            if let handle = subject.handle {
                Text(verbatim: handle).font(.subheadline).foregroundStyle(.muted).selectable()
            }
            badges.padding(.top, 4)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// The shade under the words, `words` points high, easing to nothing above them.
private struct PortraitShade: View {
    let words: CGFloat

    var body: some View {
        VStack(spacing: 0) {
            LinearGradient(colors: [HeaderColors.blackViolet.opacity(0), HeaderColors.shade], startPoint: .top, endPoint: .bottom)
                .frame(height: CGFloat(ProfilePortrait.shared.SHADE_EASE))
            HeaderColors.shade.frame(height: words)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// What a phone's portrait measures for the picture behind it: its row's height and its words'.
struct PortraitMeasure: Equatable {
    var row: CGFloat = 0
    var words: CGFloat = 0
}

/// A phone's portrait, from the screen's top to the foot of its row: behind the list, so it runs under the status bar and the bar, goes
/// up with the list and stretches under a pull. A shade over its top keeps the status bar and Back clear of a bright photo. Its own
/// view, so a scroll redraws this alone.
struct PortraitBehind: View {
    let subject: PortraitSubject
    /// The square's side, and the least its header is.
    let side: CGFloat
    let topInset: CGFloat
    let measure: PortraitMeasure
    let header: ListHeadline
    @Binding var failed: String?

    private static let topShade: CGFloat = 110
    private static let topShadeEase: CGFloat = 64
    /// The stack's bar, under the status bar in `topInset`.
    private static let bar: CGFloat = 44

    var body: some View {
        let height = max(side, measure.row + topInset)
        let status = max(0, topInset - Self.bar)
        GeometryReader { geometry in
            PortraitPicture(
                subject: subject, letter: CGFloat(ProfilePortrait.shared.LETTER_SIZE),
                maxSize: CGSize(width: geometry.size.width, height: geometry.size.width), failed: $failed
            )
            .overlay(alignment: .top) {
                // Whole behind the status bar, whose text has no ground of its own, then easing out.
                VStack(spacing: 0) {
                    Color.black.opacity(0.55).frame(height: status)
                    LinearGradient(colors: [.black.opacity(0.55), .black.opacity(0)], startPoint: .top, endPoint: .bottom)
                        .frame(height: max(Self.topShade - status, Self.topShadeEase))
                }
            }
            .overlay(alignment: .bottom) { PortraitShade(words: measure.words) }
            .frame(height: height + max(0, -header.scrolled))
            .clipped()
            .offset(y: -max(0, header.scrolled))
        }
        .accessibilityHidden(true)
    }
}

/// A phone's portrait in the list: clear over `PortraitBehind`, with the words at its foot. It grows when they need more room.
struct PortraitRow<Badges: View>: View {
    let subject: PortraitSubject
    let side: CGFloat
    let topInset: CGFloat
    @Binding var measure: PortraitMeasure
    let failed: String?
    /// Where the words start on screen, and where the header ends.
    var wordsPlaced: (CGFloat) -> Void
    var placed: (CGFloat) -> Void
    @ViewBuilder let badges: Badges

    /// The least room over the words for a blurred photo's Show.
    private static var coverRoom: CGFloat { 72 }

    var body: some View {
        let covered = subject.blur != nil && !subject.lacksPhoto(failed: failed)
        VStack(spacing: 0) {
            if covered {
                PortraitCover(subject: subject).frame(maxHeight: .infinity).frame(minHeight: Self.coverRoom)
            }
            PortraitWords(subject: subject) { badges }
                .padding(CGFloat(ProfilePortrait.shared.WORDS_INSET))
                .onGeometryChange(for: CGFloat.self) {
                    $0.size.height
                } action: {
                    measure.words = $0
                }
                .onGeometryChange(for: CGFloat.self) {
                    $0.frame(in: .global).minY
                } action: {
                    wordsPlaced($0)
                }
        }
        .frame(maxWidth: .infinity, minHeight: max(0, side - topInset), alignment: .bottom)
        .onHeader()
        .onGeometryChange(for: CGFloat.self) {
            $0.size.height
        } action: {
            measure.row = $0
        }
        .onGeometryChange(for: CGFloat.self) {
            $0.frame(in: .global).maxY
        } action: {
            placed($0)
        }
        .listRowInsets(EdgeInsets())
        .listRowBackground(Color.clear)
        .listRowSeparator(.hidden)
    }
}

/// The dusk band of a phone on its side and of a window between a phone and a side pane: the photo square beside the words.
struct PortraitBand<Badges: View>: View {
    let subject: PortraitSubject
    let side: CGFloat
    var placed: (CGFloat) -> Void
    @ViewBuilder let badges: Badges

    @State private var failed: String?
    @Environment(\.openEdges) private var edges

    var body: some View {
        let edges = edges ?? OpenEdges()
        let lacks = subject.lacksPhoto(failed: failed)
        HStack(alignment: .center, spacing: CGFloat(ProfilePortrait.shared.WORDS_INSET)) {
            if !lacks {
                PortraitPicture(subject: subject, letter: nil, maxSize: CGSize(width: side, height: side), failed: $failed)
                    .frame(width: side, height: side)
                    .clipShape(RoundedRectangle(cornerRadius: CGFloat(ProfilePortrait.shared.CORNER), style: .continuous))
                    .overlay { PortraitCover(subject: subject, small: true) }
            }
            PortraitWords(subject: subject) { badges }
        }
        .padding(.leading, edges.leading)
        .padding(.trailing, edges.trailing)
        .padding(.vertical, CGFloat(ProfilePortrait.shared.WORDS_INSET))
        .frame(maxWidth: .infinity, minHeight: side + 2 * CGFloat(ProfilePortrait.shared.WORDS_INSET), alignment: .leading)
        .onHeader()
        .onGeometryChange(for: CGFloat.self) {
            $0.frame(in: .global).maxY
        } action: {
            // The ground behind the list stops a point short of what it is told, which would show beside a band that ends the header.
            placed($0 + 1)
        }
        .listRowInsets(EdgeInsets())
        // The row's background runs under the safe area at the sides, so the initial is cut by the screen's edge.
        .listRowBackground(
            HeaderColors.ground.overlay {
                if lacks {
                    PortraitLetter(name: subject.name, size: side * 2)
                }
            }
            .clipped()
            .ignoresSafeArea(.container, edges: .horizontal)
        )
        .listRowSeparator(.hidden)
    }
}

/// The portrait at the head of a side pane: the photo as tall as it is wide, with rounded corners and the words over its foot.
struct PortraitCard<Badges: View>: View {
    let subject: PortraitSubject
    @ViewBuilder let badges: Badges

    @State private var failed: String?
    @State private var width: CGFloat = 0
    @State private var words: CGFloat = 0

    var body: some View {
        VStack(spacing: 0) {
            if subject.blur != nil && !subject.lacksPhoto(failed: failed) {
                PortraitCover(subject: subject).frame(maxHeight: .infinity)
            }
            PortraitWords(subject: subject) { badges }
                .padding(CGFloat(ProfilePortrait.shared.WORDS_INSET))
                .onGeometryChange(for: CGFloat.self) {
                    $0.size.height
                } action: {
                    words = $0
                }
        }
        .frame(maxWidth: .infinity, minHeight: width, alignment: .bottom)
        .background {
            PortraitPicture(
                subject: subject, letter: width, maxSize: CGSize(width: width, height: width), failed: $failed
            )
            .overlay(alignment: .bottom) { PortraitShade(words: words) }
        }
        .clipShape(RoundedRectangle(cornerRadius: CGFloat(ProfilePortrait.shared.CORNER), style: .continuous))
        .onHeader()
        .onGeometryChange(for: CGFloat.self) {
            $0.size.width
        } action: {
            width = $0
        }
    }
}
