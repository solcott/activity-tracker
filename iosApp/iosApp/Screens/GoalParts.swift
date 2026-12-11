import SwiftUI

/// A goal card's kicker: small capitals in the muted colour ("THIS WEEK · DEC 7–13"), as the shared `GoalKicker`.
struct GoalKicker: View {
    let text: any AppText

    var body: some View {
        Text(text).textCase(.uppercase).font(.caption.weight(.semibold)).foregroundStyle(.secondary)
    }
}

/// An event's date block: the month over the day on a tile, as the shared `GoalDateBlock`.
struct GoalDateBlock: View {
    let month: (any AppText)?
    let day: (any AppText)?

    var body: some View {
        VStack(spacing: 0) {
            if let month { Text(month).textCase(.uppercase).font(.caption2.weight(.semibold)).foregroundStyle(.secondary) }
            if let day { Text(day).font(.title2.weight(.semibold)) }
        }
        .frame(minWidth: 48)
        .padding(.vertical, 6)
        .padding(.horizontal, 8)
        .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
    }
}

/// Who may see a goal, as the athlete's own pages mark it ("Only me"); a goal with no stored audience is Only me.
struct GoalAudience: View {
    let visibility: String?

    var body: some View {
        AudienceMark(visibility: visibility ?? "self")
    }
}
