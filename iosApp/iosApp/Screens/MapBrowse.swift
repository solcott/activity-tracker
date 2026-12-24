import AppCommonApi
import SwiftUI

/// The parts of Explore (places/explore) that follow Kotlin's `MapBrowseState`: the list's heading, the name search's scope, the map and
/// the list's states and row marks.

/// A browse list's heading ("In this area · 12", "Results") with the page's filter chips trailing, wrapping under it when they don't fit.
struct MapBrowseHeading<Chips: View>: View {
    let heading: (any AppText)?
    /// Whether what it heads is loading again: a spinner follows its words, where it moves nothing.
    var refreshing = false
    @ViewBuilder let chips: Chips

    var body: some View {
        FlowRow(spacing: 8, lineSpacing: 6) {
            if let heading {
                HStack(spacing: 8) {
                    Text(heading).font(.subheadline.weight(.semibold)).foregroundStyle(.secondary).accessibilityAddTraits(.isHeader)
                    if refreshing { AppProgress(small: true) }
                }
            }
            chips
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 16)
        .padding(.top, 12)
        .padding(.bottom, 4)
        .background(Color(uiColor: .systemGroupedBackground))
    }
}

extension MapBrowseHeading where Chips == EmptyView {
    init(heading: (any AppText)?) {
        self.init(heading: heading) { EmptyView() }
    }
}

/// Whether a name search covers This area or Everywhere, offered while a name is searched over the map's area (places/explore).
struct NameScopePicker: View {
    let browse: MapBrowseState
    let label: any AppText

    var body: some View {
        Picker(selection: Binding(get: { browse.scope }, set: { browse.eventSink(MapBrowseEvent.ScopeChanged(scope: $0)) })) {
            ForEach(NameScope.allCases, id: \.self) { scope in
                Text(MapBrowseTexts.shared.scope(scope: scope)).tag(scope)
            }
        } label: {
            Text(label)
        }
        .pickerStyle(.segmented)
    }
}

/// Explore's map: the lines and place marks Kotlin chose on the native map, the viewport and taps sent back to it, with no legend: each
/// row's swatch carries the level. The area's amenities show as discs at street level, a tap on one showing the card's amenity form.
/// `browsed` is what hides its edges from the list's area, `covered` from what it frames, the two apart while a card is shown, and `placed`
/// whether they are measured yet.
struct MapBrowseMap: View {
    let browse: MapBrowseState
    let memory: SegmentsMapMemory
    let browsed: MapEdges
    let covered: MapEdges
    let placed: Bool

    var body: some View {
        SegmentsMapView(
            map: browse.segmentsMap, camera: browse.camera, memory: memory,
            onViewport: { browse.eventSink(MapBrowseEvent.ViewportChanged(viewport: $0)) },
            onSelect: { browse.eventSink(browse.selectEvent(uri: $0)) }, coveredTop: covered.top, coveredBottom: covered.bottom,
            coveredLeading: covered.leading, coveredTrailing: covered.trailing, legend: false, selectionHalo: true,
            onRecenter: browse.offersRecenter ? { browse.eventSink(MapBrowseEvent.Recenter.shared) } : nil,
            recenterLabel: MapBrowseTexts.shared.recenter, amenityMarks: browse.shownAmenityMarks,
            onAmenity: { browse.eventSink(browse.selectAmenityEvent(id: $0)) }, placeMarks: browse.shownPlaceMarks,
            chosenPlace: browse.selected?.value, browsed: browsed, placed: placed)
    }
}

/// A browse page's list: what Kotlin's `listShows` says it shows (the name results, the area's rows, or why there is nothing to list
/// yet, with a spinner while locating), scrolled to the row a tap on the map selects.
struct MapBrowseList<Names: View, Area: View>: View {
    let browse: MapBrowseState
    /// The page's text for what the list shows (`message(list:)` of its texts), or nil for none.
    let message: (BrowseList) -> (any AppText)?
    @ViewBuilder let names: Names
    @ViewBuilder let area: Area

    var body: some View {
        let shows = browse.listShows()
        ScrollViewReader { proxy in
            Group {
                switch shows {
                case .Names: names
                case .Area: area
                case .Locating:
                    VStack(spacing: 12) {
                        AppProgress()
                        messageText(shows)
                    }
                    .padding(24)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                default:
                    messageText(shows).padding(24).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                }
            }
            // The browse ground: the pinned card and the card of rows sit on it (DESIGN.md "Map browse").
            .background(Color(uiColor: .systemGroupedBackground))
            .onChange(of: browse.selected?.value) { _, selected in
                guard let selected else { return }
                withMotion { proxy.scrollTo(selected, anchor: .center) }
            }
        }
    }

    @ViewBuilder private func messageText(_ shows: BrowseList) -> some View {
        if let text = message(shows) {
            EmptyMessage(text)
        }
    }
}

/// A browse page's area list: why its last refresh failed, why it lists only some (`capped`), the rows nearest first, or why it lists
/// none. A refresh's progress is the heading's, so the rows don't move each time the map does.
struct MapBrowseAreaList<Item, ID: Hashable, Row: View>: View {
    let area: KotlinContentState
    let errorKind: UiError.Kind
    let items: [Item]
    let id: KeyPath<Item, ID>
    /// What it says while it lists only the nearest, or nil while it lists them all.
    let capped: (any AppText)?
    let none: any AppText
    let retry: () -> Void
    @ViewBuilder let row: (Item) -> Row

    var body: some View {
        ContentStateView(area, errorKind: errorKind, retry: retry) {
            List {
                RefreshStatusView(state: area, errorKind: errorKind, showsProgress: false, retry: retry).listStatusRow()
                if !items.isEmpty {
                    // One card of rows (Card rows), on the browse ground.
                    Section {
                        ForEach(items, id: id) { item in
                            row(item)
                        }
                    } header: {
                        // Close over the card, at the page's margin as its heading is.
                        if let capped {
                            Text(capped).font(.footnote).foregroundStyle(Color(.secondaryLabel)).textCase(nil)
                                .accessibilityRemoveTraits(.isHeader)
                                .listRowInsets(EdgeInsets(top: 4, leading: 0, bottom: 8, trailing: 0))
                        }
                    }
                } else {
                    EmptyMessage(none).listStatusRow()
                }
            }
            .listStyle(.insetGrouped)
            .listSectionSpacing(.compact)
            // Close under the heading or the pinned card, as the card sits under the heading.
            .contentMargins(.top, 4, for: .scrollContent)
        }
    }
}

/// A browse page's name results, page by page, or what a search that found nothing says (`MapBrowseNoResults`).
struct MapBrowseNames<Item, Row: View>: View {
    let browse: MapBrowseState
    let results: KotlinPagedState
    let errorKind: UiError.Kind
    let id: (Item) -> String
    let noResults: any AppText
    let retry: () -> Void
    let loadMore: () -> Void
    @ViewBuilder let row: (Item) -> Row

    var body: some View {
        PagedList(results, of: Item.self, errorKind: errorKind, id: id, retry: retry, loadMore: loadMore) {
        } row: { item in
            row(item)
        } empty: {
            MapBrowseNoResults(browse: browse, text: noResults)
        }
        .listStyle(.insetGrouped)
        .contentMargins(.top, 4, for: .scrollContent)
    }
}

/// What a name search that found nothing says, with Search everywhere while it searched only the map's area.
struct MapBrowseNoResults: View {
    let browse: MapBrowseState
    let text: any AppText

    var body: some View {
        VStack(spacing: 8) {
            EmptyMessage(text)
            if browse.offersSearchEverywhere {
                AppTextButton(.segmentBrowseSearchEverywhere) { browse.eventSink(MapBrowseEvent.SearchEverywhere.shared) }
            }
        }
        .frame(maxWidth: .infinity)
    }
}

extension View {
    /// Marks a browse row as the selected one, which a tap opens and any other tap selects (Kotlin decides which).
    func mapBrowseRow(selected: Bool) -> some View {
        listRowBackground(selected ? Color.selectedRow : nil)
            .accessibilityAddTraits(selected ? .isSelected : [])
            .accessibilityHint(Text(MapBrowseTexts.shared.rowAction(selected: selected, touch: true)))
    }

    /// Answers a browse page's location question at once: in the iOS app the location tracker asks the system itself.
    func answersLocationAsk(_ browse: MapBrowseState) -> some View {
        task(id: browse.askLocation) {
            if browse.askLocation { browse.eventSink(MapBrowseEvent.PermissionResult(granted: true)) }
        }
    }
}
