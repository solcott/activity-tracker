# Tasks

## 1. Contracts and presenter

- [x] 1.1 `feature/explore/{api,presenter,ui}`: `ExploreScreen`, `ExploreKind`, `ExplorePlace`, `ExploreState`, `ExploreEvent`, `ExploreTexts`. Verify: `ExploreTextNamesTest`.
- [x] 1.2 `SiteRepository` reads the kinds it is asked for. Verify: `DiveSiteBrowseReadsTest`.
- [x] 1.3 `MapInsets` and place marks in `:app-common-api`. Verify: `MapInsetsTest`.
- [x] 1.4 `ExplorePresenter`: merged area, merged name pages, filters, the kept choice, amenities by kind. Verify: `ExploreTrailsTest` and `ExplorePlacesTest`, taking over the segment and site browse presenter tests.

## 2. Android, desktop and web

- [x] 2.1 `SegmentsMap` takes insets and place marks.
- [x] 2.2 `ExploreUi`: sheet, floating search and chips, floating panel and card. Verify: `ExploreUiTest`.
- [x] 2.3 The Explore tab, icon and link; Add steps aside. Verify: shell, link and host tests.
- [x] 2.4 Find athletes on its own page and its entries. Verify: `AthleteSearchPresenterTest`, `FeedPresenterTest`, `DesktopShellTest`.

## 3. iOS

- [x] 3.1 `ExploreView` over `MapSheetLayout`, a side list on a phone on its side, the Explore tab, Find athletes as a pushed page. Verify: build, `ExploreSnapshotTests`, `ExploreTextTests`.

## 4. Records and checks

- [x] 4.1 Delete the old browse screens and `HostRecord.embed`; update DESIGN.md "Map browse", the surface brief and the area rules.
- [x] 4.2 Screenshots and snapshots re-recorded and checked by eye; the live maps checked with sample places on desktop, iPhone and iPad.
- [ ] 4.2a Explore used signed in, with real places, on Android, desktop, web and iOS.
- [x] 4.3 `./gradlew check` and the iOS tests.
