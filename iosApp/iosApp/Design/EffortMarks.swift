import SwiftUI

/// An effort's marks under its name (segments/segment-efforts), wrapping when they don't fit, as the shared `EffortMarks`: a PR's badge,
/// then the time gained and the leaderboard place as words, a top 3 place after an amber medal. VoiceOver reads each by its spoken words.
/// Which marks, and their words, are Kotlin's (`EffortTexts`). Nothing for none.
struct EffortMarks: View {
    let marks: [EffortMark]

    var body: some View {
        if !marks.isEmpty {
            FlowRow(spacing: 10, lineSpacing: 4) {
                ForEach(Array(marks.enumerated()), id: \.offset) { _, mark in view(mark) }
            }
            .padding(.top, 2)
        }
    }

    @ViewBuilder private func view(_ mark: EffortMark) -> some View {
        switch mark.kind {
        case .Solid: MarkBadge(text: mark.text, description: mark.spoken, icon: .trophy, solid: true)
        case .Quiet: MarkBadge(text: mark.text, description: mark.spoken, icon: .trophy)
        case .Place, .Podium:
            HStack(spacing: 4) {
                if mark.kind == .Podium { Image(.medal).imageScale(.small).foregroundStyle(Color(.like)) }
                Text(mark.text)
            }
            .font(.footnote.weight(.medium))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(mark.spoken))
        default:
            Text(mark.text).font(.footnote).foregroundStyle(.secondary).accessibilityLabel(Text(mark.spoken))
        }
    }
}
