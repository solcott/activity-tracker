import SwiftUI

/// A typed swim's pool and lengths as a strip of the form (record/manual-entry; the shared `ActivityFormPoolStrip`): "64 × 25 yd" on its
/// line, opening to the pools as the system's inline choices with where a suggested one is from, another pool's length, the lengths and
/// what they come to. What each says, and what is wrong, is Kotlin's (`PoolTexts`).
struct ActivityFormPoolStrip: View {
    let field: PoolField
    @Binding var isOpen: Bool
    var enabled = true

    var body: some View {
        let texts = PoolTexts.shared
        DisclosureGroup(isExpanded: $isOpen) {
            Group {
                PoolChoiceRows(field: field)
                TypedFigureRow(
                    label: texts.lengths, spoken: texts.lengths, field: field.lengths, keyboard: .numberPad,
                    hint: EntryTexts.shared.optional)
                if let sum = texts.sum(field: field) {
                    Text(sum).font(.footnote).foregroundStyle(.secondary)
                }
                if field.canClear {
                    Button {
                        withAnimation { send(PoolEvent.ClearPool.shared) }
                    } label: {
                        Text(texts.clear)
                    }
                }
            }
            .disabled(!enabled)
        } label: {
            StripLabel(Text(texts.title), summary: Text(texts.summary(field: field)))
        }
    }

    private func send(_ event: any PoolEvent) {
        field.eventSink(event)
    }
}

/// The pools as the system's inline choices, with where a suggested one is from, and another pool's length: the Pool strip's, and the
/// Lengths strip's for a recorded swim.
struct PoolChoiceRows: View {
    let field: PoolField
    /// Say "Pool" over the choices, in a strip whose own line doesn't.
    var named = false

    var body: some View {
        let texts = PoolTexts.shared
        pools
        if field.needsPool {
            Text(texts.choosePool).font(.caption).foregroundStyle(.error)
        }
        if let source = texts.source(field: field) {
            Text(source).font(.footnote).foregroundStyle(.secondary)
        }
        if field.typesOther { other }
    }

    private var pools: some View {
        let choices = field.pools.elements(as: PoolChoice.self)
        let chosen = choices.firstIndex(where: \.selected)
        return Picker(selection: Binding(get: { chosen }, set: { if let index = $0 { send(choices[index].pick) } })) {
            ForEach(choices.indices, id: \.self) { index in
                Text(choices[index].name).accessibilityLabel(Text(choices[index].spokenName)).tag(Int?.some(index))
            }
        } label: {
            Text(PoolTexts.shared.title)
        }
        .pickerStyle(.inline)
        .labelsVisibility(named ? .visible : .hidden)
    }

    @ViewBuilder private var other: some View {
        let texts = PoolTexts.shared
        Picker(selection: Binding(get: { field.otherInYards }, set: { send(PoolEvent.OtherInYards(yards: $0)) })) {
            Text(texts.meters).tag(false)
            Text(texts.yards).tag(true)
        } label: {
            Text(texts.unit)
        }
        .segmentedChoice()
        TypedFigureRow(
            label: texts.otherLabel(field: field), spoken: texts.otherSpoken(field: field), field: field.other, keyboard: .decimalPad)
    }

    private func send(_ event: any PoolEvent) {
        field.eventSink(event)
    }
}

#if DEBUG
    #Preview("Pool strip") {
        if let field = Samples.poolStrips["yards"] {
            Form { ActivityFormPoolStrip(field: field, isOpen: .constant(true)) }
        }
    }
#endif
