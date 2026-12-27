import SwiftUI

/// The rows the zones pages share (ui/settings-layout): a kind of zone's model and what it is based on, then its zones, or what the
/// model needs to work them out. What each says is Kotlin's (`ZoneTexts`), shared with the Compose pages.
enum ZoneRows {
    /// A computed zone: its palette colour as a swatch beside its label, its name, and its range trailing, on one line when they fit; otherwise the range goes
    /// under the name at the trailing edge, so neither a name nor a range breaks inside a word.
    struct ZoneRow: View {
        let zone: Zone
        let tone: ZoneTone
        let kind: ZoneKind
        let paceUnit: PaceUnit
        @Environment(\.colorScheme) private var scheme

        var body: some View {
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    label
                    name.fixedSize()
                    Spacer(minLength: 0)
                    range.fixedSize()
                }
                VStack(alignment: .trailing, spacing: 2) {
                    HStack(alignment: .firstTextBaseline, spacing: 12) {
                        label
                        name.frame(maxWidth: .infinity, alignment: .leading)
                    }
                    range
                }
            }
            .accessibilityElement(children: .combine)
        }

        /// The label in the plain text colour, its zone's colour as a swatch: a yellow label wouldn't read (DESIGN.md "The Zone Palette Rule").
        private var label: some View {
            HStack(spacing: 8) {
                Circle().fill(ZoneColors.color(tone)).overlay { Circle().strokeBorder(ZoneColors.edge(scheme), lineWidth: 0.5) }.frame(
                    width: 10, height: 10)
                Text(ZoneTexts.shared.label(zone: zone)).font(.subheadline.weight(.semibold))
            }
            .frame(minWidth: 56, alignment: .leading)
        }

        private var name: some View { Text(ZoneTexts.shared.name(zone: zone)) }

        private var range: some View {
            Text(ZoneTexts.shared.range(zone: zone, kind: kind, paceUnit: paceUnit)).monospacedDigit().multilineTextAlignment(.trailing)
        }
    }

    /// `zones` as rows, or, while the model can't work them out (nil), what it needs.
    @ViewBuilder static func zones(_ zones: [Zone]?, model: ZoneModel, kind: ZoneKind, paceUnit: PaceUnit) -> some View {
        if let zones {
            ForEach(Array(zones.enumerated()), id: \.element.label) { index, zone in
                ZoneRow(
                    zone: zone,
                    tone: ZoneBar.shared.tone(index: Int32(index), count: Int32(zones.count)),
                    kind: kind,
                    paceUnit: paceUnit
                )
            }
        } else {
            Text(ZoneTexts.shared.missing(basis: model.basis)).foregroundStyle(.secondary)
        }
    }

    /// A model's name with what it is based on under it, as a picker's label or a heading's line.
    static func basis(_ model: ZoneModel) -> some View {
        Text(ZoneTexts.shared.basis(basis: model.basis)).font(.footnote).foregroundStyle(.secondary)
    }

    /// `zones` as one bar, each segment as wide as Kotlin's `ZoneBar.weights` makes it and in its zone's palette colour (`ZoneBar.tone`).
    /// Only a picture of the rows under it, so VoiceOver skips it.
    struct ZoneBarView: View {
        let zones: [Zone]

        var body: some View {
            let weights = ZoneBar.shared.weights(zones: zones).map { CGFloat($0) }
            let total = max(weights.reduce(0, +), 1)
            GeometryReader { geometry in
                let gaps = CGFloat(max(weights.count - 1, 0)) * 2
                HStack(spacing: 2) {
                    ForEach(Array(weights.enumerated()), id: \.offset) { index, weight in
                        Rectangle()
                            .fill(ZoneColors.color(ZoneBar.shared.tone(index: Int32(index), count: Int32(weights.count))))
                            .frame(width: max((geometry.size.width - gaps) * weight / total, 0))
                    }
                }
            }
            .frame(height: 8)
            .clipShape(RoundedRectangle(cornerRadius: 4))
            .accessibilityHidden(true)
        }
    }

    /// One kind of zone folded to a row: its heading over its model in brief (and what it still needs). Open, its model picker, its bar
    /// and its zones follow as rows; choosing a model sends `onPick` with its token.
    struct KindGroup: View {
        let kind: ZoneKind
        let model: ZoneModel
        let models: [ZoneModel]
        let zones: [Zone]?
        let paceUnit: PaceUnit
        let enabled: Bool
        @Binding var isExpanded: Bool
        let onPick: (String) -> Void

        var body: some View {
            DisclosureGroup(isExpanded: $isExpanded) {
                ZoneRows.modelPicker(model: model, models: models, enabled: enabled, onPick: onPick)
                if let zones, !zones.isEmpty {
                    ZoneBarView(zones: zones).padding(.vertical, 4)
                }
                ZoneRows.zones(zones, model: model, kind: kind, paceUnit: paceUnit)
            } label: {
                StripLabel(
                    Text(ZoneTexts.shared.heading(kind: kind)),
                    summary: Text(ZoneTexts.shared.kindSummary(model: model, zones: zones, open: isExpanded)))
            }
        }
    }

    /// A choice of `models` for one kind of zone, by token, each named as Kotlin names it, with what the chosen one is based on under
    /// the label. Choosing sends `onPick` with the token.
    static func modelPicker(
        model: ZoneModel, models: [ZoneModel], enabled: Bool, onPick: @escaping (String) -> Void
    ) -> some View {
        AppPickerRow(
            name: String(localized: .zonesModel),
            selection: Binding(get: { model.token }, set: { onPick($0) }),
            options: models.map(\.token),
            optionLabel: { token in AppStrings.string(ZoneTexts.shared.modelChoice(token: token)) }
        ) {
            VStack(alignment: .leading, spacing: 2) {
                Text(.zonesModel)
                basis(model)
            }
        }
        .disabled(!enabled)
    }
}
