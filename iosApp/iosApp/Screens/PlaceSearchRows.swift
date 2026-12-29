import IosShell
import SwiftUI

/// A place search's rows in a form (a club's home, an event's meeting point): its box, then each place found drawn by `row`, which is
/// handed what choosing it does.
struct PlaceSearchRows<Row: View>: View {
    let search: PlaceSearchFields
    let label: LocalizedStringResource
    let model: TextFieldModel
    @ViewBuilder let row: (PlaceView, @escaping () -> Void) -> Row

    var body: some View {
        AppTextField(
            label: label, model: model, state: search.query, layout: .row,
            options: TextFieldOptions(autocorrection: false, submitLabel: .search))
        ForEach(Array(search.places.elements(as: PlaceView.self).enumerated()), id: \.offset) { index, place in
            row(place) { search.eventSink(PlaceSearchEvent.Choose(index: Int32(index))) }
        }
    }
}
