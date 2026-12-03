import SwiftUI

/// Picking another of the athlete's activities to combine with this one (feed/combined-activities), drawn from the states
/// `CombinePickerPresenter` publishes: the explanation, then each candidate with its type's icon, title, start, length and device, its
/// lanes beside this one's and how it overlaps in words, and Combine, a spinner in its place on that row while the others wait; why
/// combining failed; and a message when there is none. Every word is Kotlin's (`CombinePickerTexts`), as the shared picker's are.
struct CombinePickerView: View {
    let state: CombinePickerState

    @Environment(\.clock) private var clock

    var body: some View {
        let texts = CombinePickerTexts.shared
        ContentStateView(state.content, errorKind: .LoadCombineCandidates, retry: retry) {
            List {
                Explanation(texts.explanation).listStatusRow()
                RefreshStatusView(state: state.content, errorKind: .LoadCombineCandidates, retry: retry).listStatusRow()
                if let error = state.error {
                    ErrorMessage(error, layout: .row)
                }
                let candidates = state.candidates.elements(as: ActivityView.self)
                Section {
                    if candidates.isEmpty {
                        EmptyMessage(texts.none).padding(.vertical, 24)
                    } else {
                        ForEach(candidates, id: \.uri.value) { activity in candidate(activity) }
                    }
                }
            }
            .listStyle(.insetGrouped)
        }
        .pageTitle(Text(texts.title))
    }

    private func candidate(_ activity: ActivityView) -> some View {
        let texts = CombinePickerTexts.shared
        let combining = texts.isCombining(state: state, activity: activity)
        return HStack(spacing: 12) {
            SportIcon(texts.type(activity: activity)).foregroundStyle(.secondary)
            VStack(alignment: .leading, spacing: 4) {
                Text(texts.heading(activity: activity)).font(.subheadline.weight(.semibold))
                clock.text(texts.detail(activity: activity, now: clock.now, zone: clock.kotlinZone))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                if let device = texts.device(activity: activity) {
                    Text(device).font(.footnote).foregroundStyle(.secondary)
                }
                if let lanes = texts.lanes(state: state, activity: activity) {
                    CombineLanesView(lanes: lanes)
                }
                if let overlap = texts.overlap(state: state, activity: activity) {
                    clock.text(overlap).font(.footnote)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
            ZStack {
                AppSecondaryButton(texts.combine, small: true) { state.eventSink(texts.pick(activity: activity)) }
                    .opacity(combining ? 0 : 1)
                    .disabled(!texts.picks(state: state))
                if combining {
                    AppProgress(small: true)
                }
            }
        }
        .padding(.vertical, 4)
    }

    private func retry() {
        state.eventSink(CombinePickerEvent.Retry.shared)
    }
}

/// This activity and a candidate on one axis (`CombineLane`), as two thin tonal tracks: this one in muted ink, the candidate in the
/// accent, the athlete's choice. Hidden from accessibility: the words under it say the same.
private struct CombineLanesView: View {
    let lanes: CombineLane

    private static let lane: CGFloat = 5
    private static let gap: CGFloat = 4

    var body: some View {
        Canvas { context, size in
            func bar(top: CGFloat, from: Double, to: Double, color: Color) {
                let track = Path(
                    roundedRect: CGRect(x: 0, y: top, width: size.width, height: Self.lane), cornerRadius: Self.lane / 2)
                context.fill(track, with: .color(Color(.tertiarySystemFill)))
                let width = max((to - from) * size.width, Self.lane)
                let filled = Path(
                    roundedRect: CGRect(x: from * size.width, y: top, width: width, height: Self.lane), cornerRadius: Self.lane / 2)
                context.fill(filled, with: .color(color))
            }
            bar(top: 0, from: lanes.ownStart, to: lanes.ownEnd, color: .secondary)
            bar(top: Self.lane + Self.gap, from: lanes.otherStart, to: lanes.otherEnd, color: .accentColor)
        }
        .frame(height: Self.lane * 2 + Self.gap)
        .accessibilityHidden(true)
    }
}

#if DEBUG
    #Preview("Combine with") {
        SamplePages(Samples.combinePicker) { state in NavigationStack { CombinePickerView(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif
