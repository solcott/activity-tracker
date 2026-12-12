import SwiftUI

/// The header's identity chips (identity/outside-verifications, identity/reserved-names), placed in its badge row after the domain badge:
/// "✓ Verified by Bluesky", or, on the subject's own page while nothing counts, "Bluesky's verification paused", then "Name reserved".
/// Each is a neutral `MarkBadge` that opens a short sheet: the verifiers with their dates, the pause and how it ends, or why the page
/// shows its handle. `name` is the name the header shows, which the verified sheet's rows name; `club` picks the club's wording of the
/// reserved sheet. Draws nothing when `marks` has no chip, as the shared `IdentityMarkBadges` does.
struct IdentityMarkBadges: View {
    let marks: IdentityMarks
    let name: String
    var club = false

    private enum Sheet: Int, Identifiable {
        case verified, paused, reserved
        var id: Int { rawValue }
    }

    @State private var open: Sheet?

    var body: some View {
        if let verifier = marks.verifier {
            chip(VerificationTexts.shared.chip(verification: verifier), icon: .check) { open = .verified }
        }
        if let paused = marks.pausedVerification {
            chip(VerificationTexts.shared.pausedChip(paused: paused), icon: nil) { open = .paused }
        }
        if marks.nameReserved != nil {
            chip(VerificationTexts.shared.nameReservedChip, icon: nil) { open = .reserved }
        }
        EmptyView()
            .sheet(item: $open) { sheet in
                sheetBody(sheet)
                    .presentationDetents([.medium])
                    .presentationDragIndicator(.visible)
            }
    }

    private func chip(_ text: any AppText, icon: AppIcon?, action: @escaping () -> Void) -> some View {
        Button(action: action) { MarkBadge(text: text, icon: icon) }
            .buttonStyle(.plain)
            .accessibilityAddTraits(.isButton)
    }

    @ViewBuilder private func sheetBody(_ sheet: Sheet) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                switch sheet {
                case .verified:
                    title(VerificationTexts.shared.sheetTitle)
                    ForEach(Array(marks.verifiedBy.elements(as: OutsideVerification.self).enumerated()), id: \.offset) { _, verification in
                        Text(VerificationTexts.shared.row(verification: verification, name: name))
                    }
                    Text(VerificationTexts.shared.sheetNote).font(.subheadline).foregroundStyle(.secondary)
                case .paused:
                    if let paused = marks.pausedVerification {
                        title(VerificationTexts.shared.pausedChip(paused: paused))
                        Text(VerificationTexts.shared.pausedBody(paused: paused))
                    }
                case .reserved:
                    title(VerificationTexts.shared.nameReservedChip)
                    Text(VerificationTexts.shared.nameReservedBody(kind: marks.nameReserved ?? .Name, club: club))
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(24)
        }
    }

    private func title(_ text: any AppText) -> some View {
        Text(text).font(.title3.weight(.semibold)).accessibilityAddTraits(.isHeader)
    }
}
