import SwiftUI

/// The lilac banner over a page of decisions (DESIGN.md "Decisions lead"): the number of people waiting at title size, then what they
/// wait for, read aloud as one phrase. The Inbox and Manage club's People both lead with it, as the shared `WaitingBanner` does.
struct WaitingBannerRow: View {
    let number: (any AppText)?
    let label: any AppText
    let spoken: any AppText

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            if let number {
                Text(number).font(.title2.weight(.semibold))
            }
            Text(label).font(.body)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(spoken))
        .listRowBackground(Color.accentColor.opacity(0.12))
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
