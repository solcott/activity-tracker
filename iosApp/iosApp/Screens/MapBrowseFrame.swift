import SwiftUI

/// A map browse page's `MapBrowseLayout` with the parts segment and site browse share (segments/segment-browse, sites/site-browse):
/// `browse`'s search header labelled `searchLabel`, the page's `heading`, the pinned `selection` card, whose clear clears `browse`'s
/// selection and whose open runs `openSelected`, the map, kept in `memory`, and the page's `names` and `area` lists under its
/// `message`. It answers the location ask.
struct MapBrowseFrame<Heading: View, Names: View, Area: View>: View {
    let browse: MapBrowseState
    let query: TextFieldModel
    let memory: SegmentsMapMemory
    let searchLabel: any AppText
    let selection: BrowseSelection?
    let openSelected: () -> Void
    /// The page's text for what the list shows (`message(list:)` of its texts), or nil for none.
    let message: (BrowseList) -> (any AppText)?
    @ViewBuilder let heading: Heading
    @ViewBuilder let names: Names
    @ViewBuilder let area: Area

    @Environment(\.openURL) private var openURL

    var body: some View {
        MapBrowseLayout {
            MapBrowseHeader(browse: browse, query: query, searchLabel: searchLabel)
        } heading: {
            heading
        } selection: {
            // In its amenity form the card unpins the amenity and its action opens directions (places/amenities).
            MapBrowseSelection(
                selection: selection,
                clear: {
                    browse.eventSink(selection?.amenity != nil ? browse.selectAmenityEvent(id: nil) : browse.clearSelectionEvent)
                },
                open: {
                    if let amenity = selection?.amenity {
                        if let url = URL(string: amenity.directionsUrl) { openURL(url) }
                    } else {
                        openSelected()
                    }
                })
        } map: {
            MapBrowseMap(browse: browse, memory: memory)
        } list: {
            MapBrowseList(browse: browse, message: message) {
                names
            } area: {
                area
            }
        }
        .answersLocationAsk(browse)
    }
}
