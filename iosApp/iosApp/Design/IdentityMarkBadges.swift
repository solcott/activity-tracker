import SwiftUI

/// The header's identity chips (identity/outside-verifications, identity/reserved-names), placed in its badge row after the domain badge:
/// "✓ Verified by Bluesky", or, on the subject's own page while nothing counts, "Bluesky's verification paused", then "Name reserved".
/// Each is a neutral `MarkBadge` that opens a short sheet: the verifiers with their dates, the pause and how it ends, or why the page
/// shows its handle. `name` is the name the header shows, which the verified sheet's rows name; `club` picks the club's wording of the
/// reserved sheet. A vouch's row (clubs/delegated-verification) says how the page belongs and who verifies its verifier, and offers
/// `onOpen` on whoever wrote it: its DID, and whether it is a club. Draws nothing when `marks` has no chip, as the shared
/// `IdentityMarkBadges` does.
struct IdentityMarkBadges: View {
    let marks: IdentityMarks
    let name: String
    var club = false
    var onOpen: ((String, Bool) -> Void)?
    /// Opens profile editing from the paused sheet, where the header can; nil leaves the sheet's text alone.
    var onEditProfile: (() -> Void)?

    var body: some View {
        if let verifier = marks.verifier {
            IdentityChip(text: VerificationTexts.shared.chip(verification: verifier), icon: .check) {
                IdentityMarkSheet(sheet: .verified, marks: marks, name: name, club: club, onOpen: onOpen)
            }
        }
        if let paused = marks.pausedVerification {
            IdentityChip(text: VerificationTexts.shared.pausedChip(paused: paused), icon: nil) {
                IdentityMarkSheet(sheet: .paused, marks: marks, name: name, club: club, onEditProfile: onEditProfile)
            }
        }
        if marks.nameReserved != nil {
            IdentityChip(text: VerificationTexts.shared.nameReservedChip, icon: nil) {
                IdentityMarkSheet(sheet: .reserved, marks: marks, name: name, club: club)
            }
        }
    }
}

/// One chip and the sheet it opens. The sheet hangs off the chip's own button, a view that is drawn, so it presents wherever the badge
/// row lays the chip out (a `FlowRow` places each child apart). The hit shape reaches 11 points past the chip on every side, so the
/// 22-point chip takes a 44-point tap without the row growing.
private struct IdentityChip<SheetBody: View>: View {
    let text: any AppText
    let icon: AppIcon?
    @ViewBuilder let sheet: () -> SheetBody

    @State private var open = false
    @Environment(\.schemeUnderHeader) private var pageScheme

    var body: some View {
        Button {
            open = true
        } label: {
            MarkBadge(text: text, icon: icon)
                .contentShape(Rectangle().inset(by: -11))
        }
        .buttonStyle(.plain)
        .sheet(isPresented: $open) {
            page
                .presentationDetents([.medium])
                .presentationDragIndicator(.visible)
        }
    }

    /// The sheet over the page, in the page's own colours though its chip is on a header.
    @ViewBuilder private var page: some View {
        if let pageScheme { sheet().offHeader(pageScheme).tint(Color(.accent)) } else { sheet() }
    }
}

/// The body of an identity chip's sheet: the verifiers with the name and date each verified, then what a verification is; the pause and
/// how it ends; or why the page shows its handle, never naming who reserved the name.
struct IdentityMarkSheet: View {
    enum Kind { case verified, paused, reserved }

    let sheet: Kind
    let marks: IdentityMarks
    let name: String
    var club = false
    var onOpen: ((String, Bool) -> Void)?
    var onEditProfile: (() -> Void)?
    @Environment(\.clock) private var clock
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                switch sheet {
                case .verified:
                    title(VerificationTexts.shared.sheetTitle)
                    ForEach(Array(marks.verifiedBy.elements(as: OutsideVerification.self).enumerated()), id: \.offset) { _, verification in
                        row(verification)
                    }
                    Text(VerificationTexts.shared.sheetNote).font(.subheadline).foregroundStyle(.secondary)
                case .paused:
                    if let paused = marks.pausedVerification {
                        title(VerificationTexts.shared.pausedChip(paused: paused))
                        Text(VerificationTexts.shared.pausedBody(paused: paused))
                        if let onEditProfile {
                            AppTextButton(VerificationTexts.shared.editProfile) {
                                dismiss()
                                onEditProfile()
                            }
                        }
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

    /// One source: its line, then for a vouch who verifies its verifier and Open on whoever wrote it.
    private func row(_ verification: OutsideVerification) -> some View {
        let texts = VerificationTexts.shared
        return VStack(alignment: .leading, spacing: 4) {
            Text(texts.row(verification: verification, name: name, zone: clock.kotlinZone))
            if let root = texts.rootLine(verification: verification) {
                Text(root).font(.subheadline).foregroundStyle(.secondary)
            }
            if let open = texts.openWriter(verification: verification), let onOpen {
                AppTextButton(open) {
                    dismiss()
                    onOpen(texts.writerOf(verification: verification).value, texts.writerIsClub(verification: verification))
                }
            }
        }
    }

    private func title(_ text: any AppText) -> some View {
        Text(text).font(.title3.weight(.semibold)).accessibilityAddTraits(.isHeader)
    }
}
