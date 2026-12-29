import SwiftUI

/// Why the athlete is on this page (DESIGN.md "Notices"), as the shared `AppNotice`: a filled tile with a semibold title and one line in ink,
/// with More opening the rest in place (`Explanation`'s behaviour), and an optional action under it (Sign in again). It takes the place
/// of the page's intro, so the field and the main action never move. A notice is never in the error colour: a failure shows under what
/// failed, as `ErrorMessage`.
///
/// `framed` false draws it without its tile, for a row of a grouped form, whose row is a surface already.
struct NoticeCard<Action: View>: View {
    private let title: Text
    private let line: Text
    private let more: Text?
    private let framed: Bool
    private let action: Action

    /// A notice whose words Kotlin chose (sign-in's, Moderation's).
    init(
        title: any AppText, line: any AppText, more: (any AppText)? = nil, framed: Bool = true, @ViewBuilder action: () -> Action
    ) {
        self.init(title: Text(title), line: Text(line), more: more.map { Text($0) }, framed: framed, action: action)
    }

    /// A notice of the app's own words, or of text already made (an error's words under More).
    init(title: Text, line: Text, more: Text? = nil, framed: Bool = true, @ViewBuilder action: () -> Action) {
        self.title = title
        self.line = line
        self.more = more
        self.framed = framed
        self.action = action()
    }

    var body: some View {
        if framed {
            content.padding(16).background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
        } else {
            content
        }
    }

    private var content: some View {
        VStack(alignment: .leading, spacing: 8) {
            title
                .font(.headline)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
            Explanation(line: line, more: more, font: .subheadline, style: .primary)
            action
        }
        .multilineTextAlignment(.leading)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

extension NoticeCard where Action == EmptyView {
    /// A notice with no action (a moderator's look recorded, an expired session).
    init(title: any AppText, line: any AppText, more: (any AppText)? = nil, framed: Bool = true) {
        self.init(title: title, line: line, more: more, framed: framed) { EmptyView() }
    }
}

/// A numbered row's grey numeral disc (sign-in's promises, a sent report's next steps; DESIGN.md "Sign-in"), as the shared `AppNumeral`:
/// the number semibold on the system's fill, in ink, never the app's colour. It grows with the text beside it.
struct NumeralDisc: View {
    let number: Int
    @ScaledMetric(relativeTo: .subheadline) private var size: CGFloat = 28

    init(_ number: Int) {
        self.number = number
    }

    var body: some View {
        Text(verbatim: "\(number)")
            .font(.subheadline.weight(.semibold))
            .monospacedDigit()
            .foregroundStyle(.primary)
            .frame(width: size, height: size)
            .background(Color(.tertiarySystemFill), in: Circle())
    }
}

/// One numbered row: the disc, then its content leading beside it, as the promises and a sent report's steps lay out.
struct NumberedRow<Content: View>: View {
    let number: Int
    private let content: Content

    init(_ number: Int, @ViewBuilder content: () -> Content) {
        self.number = number
        self.content = content()
    }

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            NumeralDisc(number)
            content.frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}
