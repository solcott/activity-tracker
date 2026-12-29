import SwiftUI

/// The lilac banner over a page of decisions (DESIGN.md "Decisions lead"): the number of people waiting at title size, then what they
/// wait for, read aloud as one phrase. The Inbox and Manage club's People both lead with it, as the shared `WaitingBanner` does. `action`
/// puts a button at its trailing end (the reports banner's Review), reachable on its own.
struct WaitingBannerRow: View {
    /// A count of the banner: the number at title size, then its label; the label alone with no number.
    struct Figure {
        let number: (any AppText)?
        let label: any AppText
    }

    /// The counts, side by side while they fit ("3 waiting", "2 new"), read aloud as the one phrase `spoken`.
    let figures: [Figure]
    let spoken: any AppText
    var action: (any AppText)?
    var onAction: () -> Void = {}
    @Environment(\.openEdges) private var edges

    init(figures: [Figure], spoken: any AppText) {
        self.figures = figures
        self.spoken = spoken
    }

    init(
        number: (any AppText)?, label: any AppText, spoken: any AppText, action: (any AppText)? = nil,
        onAction: @escaping () -> Void = {}
    ) {
        figures = [Figure(number: number, label: label)]
        self.spoken = spoken
        self.action = action
        self.onAction = onAction
    }

    var body: some View {
        let tint = Color.accentColor.opacity(0.12)
        if edges != nil {
            // A tile of its own, where a grouped list tints the row.
            banner.frame(maxWidth: .infinity, alignment: .leading)
                .padding(12)
                .background(tint, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                .openRow(top: 12)
        } else {
            banner.listRowBackground(tint)
        }
    }

    private var banner: some View {
        HStack(spacing: 8) {
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .firstTextBaseline, spacing: 24) { counts }
                VStack(alignment: .leading, spacing: 4) { counts }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(spoken))
            if let action {
                Spacer(minLength: 8)
                AppSecondaryButton(action, small: true, action: onAction)
            }
        }
    }

    private var counts: some View {
        ForEach(Array(figures.enumerated()), id: \.offset) { _, figure in
            HStack(alignment: .firstTextBaseline, spacing: 8) {
                if let number = figure.number {
                    Text(number).font(.title2.weight(.semibold))
                }
                Text(figure.label).font(.body)
            }
        }
    }
}

/// A decision card's answers at its trailing end (the shared `DecisionCard`): Decline bordered, left out when `decline` is nil, and the
/// card's one prominent action, left out when `primary` is nil.
struct DecisionAnswers: View {
    let enabled: Bool
    let decline: (any AppText)?
    let primary: (any AppText)?
    let onDecline: () -> Void
    let onPrimary: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            Spacer()
            if let decline {
                AppSecondaryButton(decline, small: true, action: onDecline)
            }
            if let primary {
                AppButton(primary, small: true, action: onPrimary)
            }
        }
        .disabled(!enabled)
    }
}

/// A decision card's body, a run of rows in its own section (the shared `DecisionCard`): `lead` (the person or club asking), what they
/// ask, then the answers at the trailing end; on an open page one item, close together with no hairlines between them. The Inbox's cards and Manage club's join requests are all this.
struct DecisionCard<Lead: View, Asks: View>: View {
    let enabled: Bool
    let decline: (any AppText)?
    let primary: (any AppText)?
    let onDecline: () -> Void
    let onPrimary: () -> Void
    private let lead: Lead
    private let asks: Asks

    init(
        enabled: Bool, decline: (any AppText)?, primary: (any AppText)?, onDecline: @escaping () -> Void,
        onPrimary: @escaping () -> Void, @ViewBuilder lead: () -> Lead, @ViewBuilder asks: () -> Asks
    ) {
        self.enabled = enabled
        self.decline = decline
        self.primary = primary
        self.onDecline = onDecline
        self.onPrimary = onPrimary
        self.lead = lead()
        self.asks = asks()
    }

    var body: some View {
        // Its hairline from the picture's edge, where the system would start it at the initial inside it.
        lead.alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }.openInsets(top: 12, bottom: 4).openQuiet()
        asks.openInsets(vertical: 4).openQuiet()
        DecisionAnswers(enabled: enabled, decline: decline, primary: primary, onDecline: onDecline, onPrimary: onPrimary)
            .openInsets(top: 4, bottom: 12)
            .openQuiet()
    }
}

extension DecisionCard where Asks == Text {
    /// A card whose ask is one line of Kotlin's.
    init(
        enabled: Bool, decline: (any AppText)?, primary: (any AppText)?, asks: any AppText, onDecline: @escaping () -> Void,
        onPrimary: @escaping () -> Void, @ViewBuilder lead: () -> Lead
    ) {
        self.init(
            enabled: enabled, decline: decline, primary: primary, onDecline: onDecline, onPrimary: onPrimary, lead: lead,
            asks: { Text(asks) })
    }
}
