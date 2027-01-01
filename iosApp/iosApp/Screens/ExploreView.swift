import SwiftUI

/// Explore (places/explore), the Explore tab's root, drawn from the states `ExplorePresenter` publishes: every trail, road, dive site,
/// crag, summit, pass, water spot and venue around somewhere, on the native map filling the page (`SegmentsMapView`), with everything else
/// floating over it. On a phone the search field and the kind capsules lie along the top and the places ride in a sheet
/// (`MapSheetLayout`), which a chosen place's card takes the place of; with the phone on its side the places, or the card, stand down the
/// leading side instead; once a side pane fits (`SidePane`) they share a rounded panel there and the card floats in the map's trailing
/// corner. While a name is searched, This area and Everywhere are a segmented
/// choice over the results. What it lists and says is Kotlin's (`ExploreTexts`, `MapBrowseState.listShows`), shared with the Compose page.
/// It has no bar of its own.
struct ExploreView: View {
    let state: ExploreState
    /// Where the map was left, kept with the tab.
    @State private var memory = SegmentsMapMemory()
    @State private var query: TextFieldModel
    /// Where the sheet rests over the map on a phone.
    @State private var detent = MapSheetDetent.middle
    /// The search and the kinds floating over a phone's map, zero until they are measured.
    @State private var search: CGSize = .zero
    /// How much of the map's bottom the card hides, measured while it shows.
    @State private var cardHeight: CGFloat = 0
    @FocusState private var typing: Bool
    @Environment(\.stats) private var stats

    init(state: ExploreState) {
        self.state = state
        _query = State(initialValue: TextFieldModel(state.browse.query))
    }

    var body: some View {
        let browse = state.browse
        let selection = state.selection(units: stats.units)
        GeometryReader { geometry in
            Group {
                if SidePane.fits(geometry.size) {
                    panelOverMap(selection, geometry)
                } else if SidePane.listFits(geometry.size) {
                    sideOverMap(selection, geometry)
                } else {
                    sheetOverMap(selection, geometry)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        // The map keeps its size, and so the area it lists, under the keyboard; scrolling the results puts it away.
        .ignoresSafeArea(.keyboard)
        .follows(query, state: browse.query)
        // Named for the back button of what it opens; its own bar is hidden, the map reaching the top.
        .navigationTitle(Text(TopLevelDestination.Explore.title))
        .toolbar(.hidden, for: .navigationBar)
        .answersLocationAsk(browse)
        // The keyboard would cover a middle sheet's results.
        .onChange(of: browse.searchingNames) { _, searching in
            withMotion(.snappy) { detent = searching ? .full : .middle }
        }
        // A chosen place answers the search, so the keyboard makes way for its card.
        .onChange(of: selection != nil) { _, chosen in
            if chosen { typing = false }
        }
    }

    // MARK: The layouts

    private func sheetOverMap(_ selection: BrowseSelection?, _ geometry: GeometryProxy) -> some View {
        ZStack(alignment: .bottom) {
            MapSheetLayout(detent: $detent, under: search.height, away: selection != nil) { top, bottom in
                MapBrowseMap(
                    browse: state.browse, memory: memory, browsed: MapEdges(top: top, bottom: bottom),
                    covered: MapEdges(top: top, bottom: selection == nil ? bottom : cardHeight),
                    placed: searchMeasured(across: geometry.size.width) && measured(selection))
            } sheet: {
                places
            }
            cardSheet(selection)
        }
        .overlay(alignment: .top) { floatingSearch }
        // The keyboard covers the list's end, which a scroll brings back by closing it, rather than moving the map and its area.
        .ignoresSafeArea(.keyboard)
    }

    /// A phone on its side, too short for a sheet: the places down the leading side, or the chosen one's card in their place, and the
    /// search and kinds over the map beside them, which keeps the screen's whole height.
    private func sideOverMap(_ selection: BrowseSelection?, _ geometry: GeometryProxy) -> some View {
        let safe = geometry.safeAreaInsets
        let width = SidePane.listWidth(geometry.size)
        let beside = width + ExploreStyle.sideMargin
        let edges = MapEdges(
            top: safe.top + search.height, bottom: safe.bottom, leading: safe.leading + beside, trailing: safe.trailing)
        return ZStack(alignment: .topLeading) {
            MapBrowseMap(
                browse: state.browse, memory: memory, browsed: edges, covered: edges,
                placed: searchMeasured(across: geometry.size.width - beside)
            )
            .ignoresSafeArea()
            floatingSearch.padding(.leading, beside)
            ZStack(alignment: .bottom) {
                if let selection {
                    // Large text can make it taller than the screen.
                    ViewThatFits(in: .vertical) {
                        card(selection).padding(16)
                        ScrollView { card(selection).padding(16) }
                    }
                    .frame(maxWidth: .infinity)
                    .floatingPanel(MapSheetStyle.background)
                    .transition(.opacity)
                } else {
                    places
                        .padding(.top, 10)
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                        .floatingPanel(MapSheetStyle.background)
                        .transition(.opacity)
                }
            }
            .stripMotion(selection.map { AppStrings.string($0.name) })
            .frame(width: width)
            .frame(maxHeight: .infinity, alignment: .bottom)
            .padding(.leading, ExploreStyle.sideMargin)
            .padding(.vertical, ExploreStyle.sideMargin)
        }
    }

    private func panelOverMap(_ selection: BrowseSelection?, _ geometry: GeometryProxy) -> some View {
        let safe = geometry.safeAreaInsets
        let browsed = MapEdges(
            top: safe.top, bottom: safe.bottom, leading: safe.leading + ExploreStyle.margin + ExploreStyle.panelWidth)
        return ZStack(alignment: .topLeading) {
            MapBrowseMap(
                browse: state.browse, memory: memory, browsed: browsed,
                covered: MapEdges(
                    top: browsed.top, bottom: selection == nil ? browsed.bottom : cardHeight, leading: browsed.leading),
                placed: measured(selection)
            )
            .ignoresSafeArea()
            VStack(spacing: 0) {
                ExploreSearchField(browse: state.browse, query: query, typing: $typing, floating: false)
                    .padding(.horizontal, 16)
                    .padding(.top, 16)
                    .padding(.bottom, 10)
                ExploreKinds(state: state, floating: false)
                places.padding(.top, 8)
            }
            .frame(width: ExploreStyle.panelWidth)
            .frame(maxHeight: .infinity, alignment: .top)
            .floatingPanel(MapSheetStyle.background)
            .padding(ExploreStyle.margin)
            cornerCard(selection)
        }
    }

    /// The search field and the kinds along the top of a phone's map.
    private var floatingSearch: some View {
        VStack(spacing: 8) {
            ExploreSearchField(browse: state.browse, query: query, typing: $typing, floating: true).padding(.horizontal, 16)
            ExploreKinds(state: state, floating: true)
        }
        .padding(.vertical, 8)
        .onGeometryChange(for: CGSize.self) {
            $0.size
        } action: {
            search = $0
        }
    }

    /// Whether the search has been measured as wide as it is laid out now. A width it had for a moment, before the page took its size,
    /// makes it taller, and the map would be framed under that.
    private func searchMeasured(across width: CGFloat) -> Bool { search.height > 0 && abs(search.width - width) < 1 }

    /// Whether a chosen place's card has been measured, so the map frames the place clear of it.
    private func measured(_ selection: BrowseSelection?) -> Bool { selection == nil || cardHeight > 0 }

    // MARK: The list

    /// The list's heading, its filters or a name search's scope, and what it lists.
    private var places: some View {
        VStack(spacing: 0) {
            MapBrowseHeading(heading: state.heading, refreshing: state.areaRefreshing) {
                ForEach(Array(state.filterMenus.enumerated()), id: \.offset) { _, menu in filterMenu(menu) }
            }
            if state.browse.offersScope {
                NameScopePicker(browse: state.browse, label: ExploreTexts.shared.searchLabel)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 6)
            }
            MapBrowseList(browse: state.browse, message: { ExploreTexts.shared.message(list: $0) }) {
                MapBrowseNames(
                    browse: state.browse, results: state.results, errorKind: .SearchPlaces,
                    id: { (place: any ExplorePlace) in place.key.value },
                    noResults: ExploreTexts.shared.noResults(state: state), retry: retry, loadMore: { send(ExploreEvent.LoadMore.shared) }
                ) { place in
                    row(place, metersAway: nil)
                }
            } area: {
                MapBrowseAreaList(
                    area: state.area, errorKind: .LoadAreaPlaces, items: state.areaPlaces, id: \.place.key.value,
                    capped: state.areaCapped ? ExploreTexts.shared.capped : nil, none: ExploreTexts.shared.noneHere(kind: state.kind),
                    retry: retry
                ) { found in
                    row(found.place, metersAway: found.metersAway)
                }
            }
            .scrollDismissesKeyboard(.immediately)
        }
    }

    /// The Sport chip, or its Surface or Snow type: a menu saying the filter's name at its first choice and the choice after, filled while
    /// it narrows the list.
    private func filterMenu(_ menu: ExploreMenu) -> some View {
        let choices = menu.shownChoices
        return AppMenuChip(
            AppStrings.string(menu.spoken), shown: AppStrings.string(menu.label), filled: menu.narrows,
            selection: .chosenIndex(in: choices, isChosen: { state.isChosen(chip: $0) }) { send($0.event) },
            options: Array(choices.indices), optionLabel: { AppStrings.string(choices[$0].label) })
    }

    /// A place's row: its mark, name, what it is and how far away an area's is. A tap chooses it, showing it on the map with its card,
    /// and a tap on the chosen one opens it (Kotlin decides which).
    private func row(_ place: any ExplorePlace, metersAway: Int32?) -> some View {
        let texts = ExploreTexts.shared
        return PlaceRow(
            mark: PlaceMark(texts.mark(place: place)), name: Text(texts.name(place: place)),
            line: Text(texts.line(place: place, units: stats.units)).ending(texts.lineEnd(place: place)),
            value: texts.value(place: place, metersAway: metersAway, units: stats.units),
            opens: { send(state.tapRowEvent(place: place)) }
        )
        .amongSites()
        .mapBrowseRow(selected: state.isSelected(place: place))
    }

    // MARK: The card

    /// The chosen place's card in the sheet's place, drawn as the sheet is; a pull down closes it as its button does.
    private func cardSheet(_ selection: BrowseSelection?) -> some View {
        VStack(spacing: 0) {
            if let selection {
                card(selection)
                    .padding(.horizontal, 20)
                    .padding(.top, 22)
                    .padding(.bottom, 12)
                    .frame(maxWidth: .infinity)
                    .overlay(alignment: .top) { SheetGrabber().padding(.top, MapSheetStyle.headGrabberTop).accessibilityHidden(true) }
                    .mapSheetBackground(MapSheetStyle.background)
                    .measuresCard($cardHeight)
                    .gesture(DragGesture(minimumDistance: 12).onEnded { if $0.translation.height > 60 { close() } })
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .frame(maxWidth: .infinity)
        .stripMotion(selection.map { AppStrings.string($0.name) })
    }

    /// The chosen place's card in the map's trailing corner, beside the panel.
    private func cornerCard(_ selection: BrowseSelection?) -> some View {
        VStack(spacing: 0) {
            if let selection {
                card(selection)
                    .padding(16)
                    .frame(width: ExploreStyle.cardWidth)
                    .floatingPanel(MapSheetStyle.background)
                    .padding(ExploreStyle.margin)
                    .measuresCard($cardHeight)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .stripMotion(selection.map { AppStrings.string($0.name) })
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
    }

    /// The card, whose action opens the place; an amenity has no page, only the way there, which the card opens (places/amenities).
    private func card(_ selection: BrowseSelection) -> some View {
        BrowseSelectionCard(selection: selection, clear: close) {
            if let open = state.openSelectedEvent { send(open) }
        }
    }

    /// Closes the card, a place's or an amenity's.
    private func close() {
        state.browse.eventSink(state.browse.clearSelectionEvent)
    }

    private func retry() {
        send(ExploreEvent.Retry.shared)
    }

    private func send(_ event: any ExploreEvent) {
        state.eventSink(event)
    }
}

/// How Explore's panel and card float over a wide window's map (DESIGN.md "Map browse").
private enum ExploreStyle {
    static let panelWidth: CGFloat = SidePane.width
    static let cardWidth: CGFloat = 360
    static let margin: CGFloat = 16
    /// The side list's, on a phone on its side.
    static let sideMargin: CGFloat = 12
    static let corner: CGFloat = 20
}

/// Explore's search: a capsule with the glass, the place's name as typed and a clear button, floating over a phone's map or filled in the
/// panel.
private struct ExploreSearchField: View {
    let browse: MapBrowseState
    let query: TextFieldModel
    let typing: FocusState<Bool>.Binding
    let floating: Bool

    var body: some View {
        let label = Text(ExploreTexts.shared.searchLabel)
        let field = HStack(spacing: 8) {
            Image(.search).foregroundStyle(.secondary).accessibilityHidden(true)
            // A name is searched as typed: no capitals or corrections put in.
            TextField(text: query.binding, prompt: label.foregroundStyle(Color(.secondaryLabel))) { label }
                .accessibilityLabel(label)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .submitLabel(.search)
                .focused(typing)
            if browse.searchingNames {
                ClearButton(label: Text(.searchClear)) { query.edit("") }.padding(.trailing, -12)
            }
        }
        .padding(.horizontal, 14)
        .frame(minHeight: 46)
        .contentShape(Capsule())
        .onTapGesture { typing.wrappedValue = true }
        if floating {
            field.floatingControl(in: Capsule())
        } else {
            field.background(Color(.tertiarySystemFill), in: Capsule())
        }
    }
}

/// The kinds of place as one row of capsules that scrolls sideways, the chosen one filled, after a menu of them all, since the later ones
/// start off the screen.
private struct ExploreKinds: View {
    let state: ExploreState
    let floating: Bool

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                menu
                ForEach(Array(state.kindChips.enumerated()), id: \.offset) { _, chip in
                    let chosen = state.isChosen(chip: chip)
                    Button {
                        state.eventSink(chip.event)
                    } label: {
                        Text(chip.label)
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(chosen ? AnyShapeStyle(Color(.onAccent)) : AnyShapeStyle(.primary))
                            .padding(.horizontal, 14)
                            .frame(minHeight: 34)
                            .kindCapsule(chosen: chosen, floating: floating)
                            // A finger's height, whatever the capsule's.
                            .padding(.vertical, 5)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(chosen ? .isSelected : [])
                }
            }
            .padding(.horizontal, 16)
        }
        // Room for a floating capsule's shadow.
        .scrollClipDisabled(floating)
    }

    /// Every kind, the chosen one checked; its own capsule is the filled one.
    private var menu: some View {
        let chips = state.kindChips
        return Menu {
            Picker(selection: .chosenIndex(in: chips, isChosen: { state.isChosen(chip: $0) }) { state.eventSink($0.event) }) {
                ForEach(Array(chips.enumerated()), id: \.offset) { index, chip in Text(chip.label).tag(index) }
            } label: {
                Text(ExploreTexts.shared.kindMenu)
            }
            .pickerStyle(.inline)
            .labelsHidden()
        } label: {
            HStack(spacing: 4) {
                Text(ExploreTexts.shared.kindMenu)
                AppMenuChipChevron()
            }
            .font(.subheadline.weight(.medium))
            .foregroundStyle(.primary)
            .padding(.horizontal, 14)
            .frame(minHeight: 34)
            .kindCapsule(chosen: false, floating: floating)
            .padding(.vertical, 5)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

extension View {
    /// A kind's capsule: filled in the app's colour while chosen, else floating over the map or tinted in the panel.
    @ViewBuilder fileprivate func kindCapsule(chosen: Bool, floating: Bool) -> some View {
        if chosen {
            background(Color.accentColor, in: Capsule())
        } else if floating {
            floatingControl(in: Capsule())
        } else {
            background(Color(.tertiarySystemFill), in: Capsule())
        }
    }

    /// A rounded surface floating over the map.
    fileprivate func floatingPanel(_ color: Color) -> some View {
        let shape = RoundedRectangle(cornerRadius: ExploreStyle.corner, style: .continuous)
        return clipShape(shape).background { shape.fill(color).shadow(color: .black.opacity(0.18), radius: 10, y: 2) }
    }

    /// Reports how far this card reaches up from the screen's bottom, what lies under it included.
    fileprivate func measuresCard(_ height: Binding<CGFloat>) -> some View {
        onGeometryChange(for: CGFloat.self) {
            $0.size.height + $0.safeAreaInsets.bottom
        } action: {
            height.wrappedValue = $0
        }
    }
}

#if DEBUG
    #Preview("Explore") {
        SamplePages(Samples.explore) { state in NavigationStack { ExploreView(state: state) } }
    }

    #Preview("Explore on an iPad", traits: .landscapeLeft) {
        if let explore = Samples.explore["selectedSite"] {
            NavigationStack { ExploreView(state: explore) }
        }
    }
#endif
