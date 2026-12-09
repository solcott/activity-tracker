import AppCommonApi
import SwiftUI

/// What the pages that list things beside a map share (segment browse, dive site browse and the Trail page), so they lay out and behave
/// alike: the layout, and for the two browse pages, which follow Kotlin's `MapBrowseState`, the header, the map, the list's states and the
/// row marks.

/// How the map pages lay out, as the shared pages do (DESIGN.md "Map browse"): side by side once a side pane fits (`SidePane`), the list
/// pane 400 wide; on a phone the map takes two fifths of the height under the header.
enum SegmentBrowseLayout {
    static let listWidth: CGFloat = SidePane.width
    static let mapShare: CGFloat = 0.4
}

/// A map page's layout: on a phone the header, then the map over the heading, the pinned selection and the list; on a wider window the
/// header, heading, selection and list in a pane beside the map. The selection sits outside the list's scroll, so it stays while the rows
/// scroll.
struct MapBrowseLayout<Header: View, Heading: View, Selection: View, Map: View, ListContent: View>: View {
    @ViewBuilder let header: Header
    @ViewBuilder let heading: Heading
    @ViewBuilder let selection: Selection
    @ViewBuilder let map: Map
    @ViewBuilder let list: ListContent
    @State private var wide = false

    var body: some View {
        Group {
            if wide {
                HStack(spacing: 0) {
                    VStack(spacing: 0) {
                        header
                        heading
                        selection
                        list
                    }
                    .frame(width: SegmentBrowseLayout.listWidth)
                    .frame(maxHeight: .infinity, alignment: .top)
                    Divider()
                    map.frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            } else {
                VStack(spacing: 0) {
                    header
                    GeometryReader { geometry in
                        VStack(spacing: 0) {
                            map.frame(height: geometry.size.height * SegmentBrowseLayout.mapShare)
                            heading
                            selection
                            list
                        }
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .onGeometryChange(for: Bool.self) {
            SidePane.fits($0.size)
        } action: {
            wide = $0
        }
    }
}

extension MapBrowseLayout where Heading == EmptyView, Selection == EmptyView {
    /// A page with no heading or selection over its list (the Trail page, whose list starts with its own).
    init(@ViewBuilder header: () -> Header, @ViewBuilder map: () -> Map, @ViewBuilder list: () -> ListContent) {
        self.init(header: header, heading: { EmptyView() }, selection: { EmptyView() }, map: map, list: list)
    }
}

/// A browse list's heading ("In this area · 12", "Results") with the page's filter chips trailing, wrapping under it when they don't fit.
struct MapBrowseHeading<Chips: View>: View {
    let heading: (any AppText)?
    @ViewBuilder let chips: Chips

    var body: some View {
        FlowRow(spacing: 8, lineSpacing: 6) {
            if let heading {
                Text(heading).font(.subheadline.weight(.semibold)).foregroundStyle(.secondary).accessibilityAddTraits(.isHeader)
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

/// A browse page's pinned selection: the card of the selected place, entering and leaving with the strip spring, or nothing.
struct MapBrowseSelection: View {
    let selection: BrowseSelection?
    let clear: () -> Void
    let open: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            if let selection {
                AppCard { BrowseSelectionCard(selection: selection, clear: clear, open: open) }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 4)
                    .transition(.opacity.combined(with: .move(edge: .top)))
            }
        }
        .frame(maxWidth: .infinity)
        .clipped()
        .background(Color(uiColor: .systemGroupedBackground))
        .stripMotion(selection.map { AppStrings.string($0.name) })
    }
}

extension MapBrowseLayout where Header == EmptyView, Heading == EmptyView, Selection == EmptyView {
    /// A page with no header over its list (the Trail page, whose list starts with its own).
    init(@ViewBuilder map: () -> Map, @ViewBuilder list: () -> ListContent) {
        self.init(header: { EmptyView() }, heading: { EmptyView() }, selection: { EmptyView() }, map: map, list: list)
    }
}

/// A browse page's header: the name search, This area and Everywhere while a name is searched over the map's area, then the page's own
/// choices (`extra`, segment browse's sport).
struct MapBrowseHeader<Extra: View>: View {
    let browse: MapBrowseState
    let query: TextFieldModel
    let searchLabel: any AppText
    @ViewBuilder let extra: Extra

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            AppTextField(
                label: searchLabel, model: query, state: browse.query,
                // A name is searched as typed, as the athlete search's field: no capitals or corrections put in.
                options: TextFieldOptions(capitalization: .never, autocorrection: false, submitLabel: .search))
            if browse.offersScope {
                Picker(selection: Binding(get: { browse.scope }, set: { browse.eventSink(MapBrowseEvent.ScopeChanged(scope: $0)) })) {
                    ForEach(NameScope.allCases, id: \.self) { scope in
                        Text(MapBrowseTexts.shared.scope(scope: scope)).tag(scope)
                    }
                } label: {
                    Text(searchLabel)
                }
                .pickerStyle(.segmented)
            }
            extra
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
    }
}

extension MapBrowseHeader where Extra == EmptyView {
    init(browse: MapBrowseState, query: TextFieldModel, searchLabel: any AppText) {
        self.init(browse: browse, query: query, searchLabel: searchLabel) { EmptyView() }
    }
}

/// A browse page's map: the lines Kotlin chose on the native map, the viewport and taps sent back to it, with no legend: each row's
/// swatch carries the level.
struct MapBrowseMap: View {
    let browse: MapBrowseState
    let memory: SegmentsMapMemory

    var body: some View {
        SegmentsMapView(
            map: browse.segmentsMap, camera: browse.camera, memory: memory,
            onViewport: { browse.eventSink(MapBrowseEvent.ViewportChanged(viewport: $0)) },
            onSelect: { browse.eventSink(browse.selectEvent(uri: $0)) }, legend: false, selectionHalo: true,
            onRecenter: browse.offersRecenter ? { browse.eventSink(MapBrowseEvent.Recenter.shared) } : nil,
            recenterLabel: MapBrowseTexts.shared.recenter)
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
                withAnimation { proxy.scrollTo(selected, anchor: .center) }
            }
        }
    }

    @ViewBuilder private func messageText(_ shows: BrowseList) -> some View {
        if let text = message(shows) {
            EmptyMessage(text)
        }
    }
}

/// A browse page's area list: its refresh status, why it lists only some (`capped`), the rows nearest first, or why it lists none.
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
                RefreshStatusView(state: area, errorKind: errorKind, retry: retry).listStatusRow()
                if let capped {
                    EmptyMessage(capped).listStatusRow()
                }
                if !items.isEmpty {
                    // One card of rows (Card rows), on the browse ground.
                    Section {
                        ForEach(items, id: id) { item in
                            row(item)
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
