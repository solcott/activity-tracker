import SwiftUI

/// Who may see a detail, as the athlete's own views mark it: a globe and "Public", or a lock and "Followers", "Mutuals" or "Only me".
/// The word sits in a stack as wide as the widest mark's, so the icons line up. The description ("Visible to: Followers") stands for the
/// visible word, so VoiceOver reads it once.
struct AudienceMark: View {
    let audience: any AppText
    let description: (any AppText)?
    let isPublic: Bool

    var body: some View {
        HStack(spacing: 3) {
            Image(isPublic ? AppIcon.public : AppIcon.lock).imageScale(.small)
            // As wide as the widest mark's word, so down a list the icons line up in one column and the words start at the same edge.
            ZStack(alignment: .leading) {
                ForEach(Array(VisibilityTexts.shared.marks.enumerated()), id: \.offset) { _, mark in
                    Text(mark).hidden()
                }
                Text(audience)
            }
        }
        .font(.caption)
        .foregroundStyle(.secondary)
        .fixedSize()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(description.map { Text($0) } ?? Text(audience))
    }
}
