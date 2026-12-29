import SwiftUI

/// An error as every platform words it (ui/error-messages): what failed and, when the reason is one the athlete can act on or wait
/// out, why, in the error colour, with Retry when there is a way to try again. The wording is Kotlin's `ErrorTexts`. A form's red
/// footnote (a conflict, a refused value) is one too, `.row` in the `.footnote` font.
struct ErrorMessage: View {
    /// Where Retry goes: under the text for a failure that has the screen to itself, beside it for one above content.
    enum Layout {
        case stacked
        case row
    }

    private let text: Text
    /// What VoiceOver announces when the failure appears, so a save that fails is heard wherever focus is.
    private let spoken: String
    private let layout: Layout
    private let font: Font?
    private let retry: (() -> Void)?

    init(_ error: UiError, layout: Layout = .stacked, font: Font? = nil, retry: (() -> Void)? = nil) {
        self.init(text: AppStrings.string(ErrorTexts.shared.of(error: error)), layout: layout, font: font, retry: retry)
    }

    /// For a failure whose text the screen has already built.
    init(text: String, layout: Layout = .stacked, font: Font? = nil, retry: (() -> Void)? = nil) {
        self.init(message: Text(verbatim: text), spoken: text, layout: layout, font: font, retry: retry)
    }

    /// For a failure Kotlin words itself (a save that failed, an overlap).
    init(_ text: any AppText, layout: Layout = .stacked, font: Font? = nil, retry: (() -> Void)? = nil) {
        self.init(message: Text(text), spoken: AppStrings.string(text), layout: layout, font: font, retry: retry)
    }

    /// For a failure only the iOS app words (a limit reached).
    init(_ text: LocalizedStringResource, layout: Layout = .stacked, font: Font? = nil, retry: (() -> Void)? = nil) {
        self.init(message: Text(text), spoken: String(localized: text), layout: layout, font: font, retry: retry)
    }

    private init(message: Text, spoken: String, layout: Layout, font: Font?, retry: (() -> Void)?) {
        text = message
        self.spoken = spoken
        self.layout = layout
        self.font = font
        self.retry = retry
    }

    var body: some View {
        Group {
            switch layout {
            case .stacked:
                VStack(spacing: 8) {
                    message.multilineTextAlignment(.center)
                    retryButton
                }
            case .row:
                HStack(spacing: 8) {
                    message.frame(maxWidth: .infinity, alignment: .leading)
                    retryButton
                }
            }
        }
        .onAppear { AccessibilityNotification.Announcement(spoken).post() }
        .onChange(of: spoken) { _, now in AccessibilityNotification.Announcement(now).post() }
    }

    // Only a given font: `.font(nil)` would put back the default, not keep the one around the message.
    @ViewBuilder private var message: some View {
        if let font {
            text.font(font).foregroundStyle(.error)
        } else {
            text.foregroundStyle(.error)
        }
    }

    @ViewBuilder private var retryButton: some View {
        if let retry {
            AppTextButton(.actionRetry, action: retry)
        }
    }
}

/// What a list or page says when it has nothing to show, or what to do before it can (ui/ios-design-system): secondary text,
/// centred across the width it is given, beside `ErrorMessage` for when loading failed. A list's status row adds `listStatusRow()`.
/// `fillsPage` makes it a whole page's message in place of the page (a thread or post that isn't here, a form that can't open yet):
/// inset 24 points and at the top of the page, as a first load's failure is (`FirstLoadStatus`). `lines` aligns a message that wraps.
struct EmptyMessage: View {
    private let text: Text
    private let fillsPage: Bool
    private let lines: TextAlignment

    init(_ text: LocalizedStringResource, fillsPage: Bool = false, lines: TextAlignment = .center) {
        self.init(text: Text(text), fillsPage: fillsPage, lines: lines)
    }

    /// A message Kotlin chose (`FeedTexts.empty`).
    init(_ text: any AppText, fillsPage: Bool = false, lines: TextAlignment = .center) {
        self.init(text: Text(text), fillsPage: fillsPage, lines: lines)
    }

    private init(text: Text, fillsPage: Bool, lines: TextAlignment) {
        self.text = text
        self.fillsPage = fillsPage
        self.lines = lines
    }

    var body: some View {
        if fillsPage {
            message.padding(24).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        } else {
            message
        }
    }

    private var message: some View {
        text.foregroundStyle(.secondary).multilineTextAlignment(lines).frame(maxWidth: .infinity)
    }
}

/// A form's failure in a section of its own, as a row (`ErrorMessage`'s `.row` layout); nothing while there is none.
struct FormErrorSection: View {
    private let message: ErrorMessage?

    init(_ error: UiError?) {
        message = error.map { ErrorMessage($0, layout: .row) }
    }

    init(_ text: any AppText) {
        message = ErrorMessage(text, layout: .row)
    }

    init(_ text: LocalizedStringResource) {
        message = ErrorMessage(text, layout: .row)
    }

    @Environment(\.openEdges) private var edges

    var body: some View {
        if let message {
            if edges != nil {
                OpenGroup(top: 16) { message }
            } else {
                Section { message }
            }
        }
    }
}

/// A list's failure as a status row over its rows (`ErrorMessage`'s `.row` layout, `listStatusRow()`): why the last action or
/// refresh failed, over what stays. Nothing while there is none.
struct ListErrorRow: View {
    private let error: UiError?

    init(_ error: UiError?) {
        self.error = error
    }

    var body: some View {
        if let error {
            ErrorMessage(error, layout: .row).listStatusRow()
        }
    }
}
