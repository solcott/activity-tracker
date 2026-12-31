import SwiftUI

/// Who may see a detail, as the athlete's own views mark it: its tier's icon (`VisibilityTexts.markIcon`: a globe, two people, two people
/// linked, or a lock) and "Public", "Followers", "Mutuals" or "Only me".
/// The word sits in a stack as wide as the widest mark's, so the icons line up. The description ("Visible to: Followers") stands for the
/// visible word, so VoiceOver reads it once. With `columned` false (a goal's, a gear page's, with no others under it) it takes its own width,
/// so its icon starts where the text over it does.
struct AudienceMark: View {
    let audience: any AppText
    let description: (any AppText)?
    let icon: AudienceIcon
    var columned = true
    /// Its colour where the muted one wouldn't read, as on a goal's panel; nil for the muted one.
    var color: Color?

    var body: some View {
        HStack(spacing: 3) {
            // As wide as the widest tier's icon, as the word is as wide as the widest word, so the words start at one edge.
            ZStack {
                if columned { ForEach(AudienceIcon.allCases, id: \.self) { Image($0.appIcon).imageScale(.small).hidden() } }
                Image(icon.appIcon).imageScale(.small)
            }
            // As wide as the widest mark's word, so down a list the icons line up in one column and the words start at the same edge.
            ZStack(alignment: .leading) {
                if columned {
                    ForEach(Array(VisibilityTexts.shared.marks.enumerated()), id: \.offset) { _, mark in
                        Text(mark).hidden()
                    }
                }
                Text(audience)
            }
        }
        .font(.caption)
        .foregroundStyle(color.map { AnyShapeStyle($0) } ?? AnyShapeStyle(.secondary))
        .fixedSize()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(description.map { Text($0) } ?? Text(audience))
    }
}

extension AudienceMark {
    /// The mark of a stored [visibility] ("public", "followers"…), its word, description and icon as `VisibilityTexts` gives them.
    init(visibility: String, columned: Bool = true, color: Color? = nil) {
        let texts = VisibilityTexts.shared
        self.init(
            audience: texts.mark(visibility: visibility), description: texts.markDescription(visibility: visibility),
            icon: texts.markIcon(visibility: visibility), columned: columned, color: color)
    }
}

extension AudienceIcon {
    /// The app's icon for this tier's mark. SF Symbols has no two people trading arrows, so Mutuals links the two people instead.
    var appIcon: AppIcon {
        switch self {
        case .Public: .public
        case .Followers: .people
        case .Mutuals: .mutuals
        case .OnlyMe: .lock
        }
    }
}
