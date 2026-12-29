import SwiftUI

/// Picking another of the athlete's activities to combine with this one (feed/combined-activities), drawn from the states
/// `CombinePickerPresenter` publishes: the explanation, then each candidate with its type's icon, title, start, length and device, its
/// lanes beside this one's and how it overlaps in words, and Combine, a spinner in its place on that row while the others wait; why
/// combining failed; and a message when there is none. Every word is Kotlin's (`CombinePickerTexts`), as the shared picker's are.
struct CombinePickerView: View {
    let state: CombinePickerState

    @Environment(\.clock) private var clock
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let texts = CombinePickerTexts.shared
        ContentStateView(state.content, errorKind: .LoadCombineCandidates, retry: retry) {
            List {
                Explanation(texts.explanation).listStatusRow()
                RefreshStatusView(state: state.content, errorKind: .LoadCombineCandidates, retry: retry).listStatusRow()
                ListErrorRow(state.error)
                let candidates = state.candidates.elements(as: ActivityView.self)
                OpenGroup(top: 0) {
                    if candidates.isEmpty {
                        EmptyMessage(texts.none).openRow(top: 24)
                    } else {
                        ForEach(candidates, id: \.uri.value) { activity in candidate(activity) }
                    }
                }
            }
            .openPage()
        }
        .pageTitle(Text(texts.title))
    }

    private func candidate(_ activity: ActivityView) -> some View {
        let texts = CombinePickerTexts.shared
        let combining = texts.isCombining(state: state, activity: activity)
        // Combine goes under the words where large text leaves them no room beside it.
        let layout =
            typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 12)) : AnyLayout(HStackLayout(spacing: 12))
        return layout {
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
    }

    private func retry() {
        state.eventSink(CombinePickerEvent.Retry.shared)
    }
}

#if DEBUG
    #Preview("Combine with") {
        SamplePages(Samples.combinePicker) { state in NavigationStack { CombinePickerView(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif
