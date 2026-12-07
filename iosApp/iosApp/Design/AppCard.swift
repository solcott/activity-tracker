import SwiftUI

/// A group of content that belongs together, like a metric with its chart: an inset section on the grouped background, as the shared
/// UI's card is on iOS. `padding` is how far its content sits from its edges.
struct AppCard<Content: View>: View {
    private let padding: CGFloat
    private let content: Content

    init(padding: CGFloat = 16, @ViewBuilder content: () -> Content) {
        self.padding = padding
        self.content = content()
    }

    var body: some View {
        content
            .padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .appCardBackground()
    }
}

extension View {
    /// A card's ground behind this view (`AppCard`'s): the raised grouped colour in a rounded box, for content laid out as a card that
    /// sets its own size, such as one whose map runs to its edges (clip it with `appCardShape`).
    func appCardBackground() -> some View {
        background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    /// Clips this view to a card's rounded box, so a map or picture at its edge follows the card's corners.
    func appCardShape() -> some View {
        clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}

/// Work in progress with no known end: the system's spinner, small where it sits over content that is already there.
///
/// Where spinners are still (`\.liveSpinners`, which snapshots turn off) it keeps the spinner's frame but draws the system's stopped
/// indicator in it: on iOS 26 the spinner steps on a clock of its own that a stopped layer time doesn't hold, so a snapshot caught it
/// with a spoke a shade apart depending on what the run drew before it (dev/ios-snapshot-tests).
struct AppProgress: View {
    var small = false
    @Environment(\.liveSpinners) private var live

    var body: some View {
        let spinner = ProgressView().controlSize(small ? .small : .regular)
        if live {
            spinner
        } else {
            spinner.hidden().overlay { GeometryReader { StillSpinner(size: $0.size) } }
        }
    }
}

/// The system's activity indicator, stopped and shown, scaled to `size`: the same spokes the spinner draws, at one fixed step.
private struct StillSpinner: UIViewRepresentable {
    let size: CGSize

    func makeUIView(context: Context) -> UIActivityIndicatorView {
        let view = UIActivityIndicatorView(style: .medium)
        view.hidesWhenStopped = false
        return view
    }

    func updateUIView(_ view: UIActivityIndicatorView, context: Context) {
        let natural = view.intrinsicContentSize.width
        let scale = natural > 0 ? min(size.width, size.height) / natural : 1
        view.transform = CGAffineTransform(scaleX: scale, y: scale)
    }

    func sizeThatFits(_ proposal: ProposedViewSize, uiView: UIActivityIndicatorView, context: Context) -> CGSize? { size }
}

extension EnvironmentValues {
    /// Whether `AppProgress` draws the system's animating spinner: everywhere but snapshots, which draw it still so it is the same on
    /// every run.
    @Entry var liveSpinners = true

    /// Whether a bar's items sit on the system's shared glass (`appToolbar`): everywhere but snapshots, where the glass's backdrop, which the render
    /// server captures apart from the draw, came out a few levels apart from run to run (dev/ios-snapshot-tests).
    @Entry var liveGlass = true
}

extension View {
    /// A tile inset in a card or row (a post's name proposal, a threshold's overview): the content across the width on the fill a field
    /// uses, in a rounded box, `vertical` points from its top and bottom.
    func insetTile(vertical: CGFloat = 12) -> some View {
        frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 12)
            .padding(.vertical, vertical)
            .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}

/// Work in progress said in a line: the spinner (`small` beside a row's smaller text) and, after it, what is happening ("Looking for
/// sensors…", "Reading 3 of 12 files…"). A caller styles the line by handing a styled `Text`.
struct ProgressLine: View {
    private let text: Text
    private let small: Bool

    init(_ text: Text, small: Bool = false) {
        self.text = text
        self.small = small
    }

    init(_ text: any AppText, small: Bool = false) {
        self.init(Text(text), small: small)
    }

    var body: some View {
        HStack(spacing: 12) {
            AppProgress(small: small)
            text
        }
    }
}

/// A form's work in progress, a section of its own holding the spinner across the row (a save, a file being read).
struct FormProgressSection: View {
    var body: some View {
        Section { AppProgress().frame(maxWidth: .infinity) }
    }
}
