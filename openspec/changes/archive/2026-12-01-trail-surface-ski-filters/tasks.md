# Tasks

## 1. Lexicon and mapping
- [x] 1.1 Add `nordic` to every sport-group known value and `sports` to the three search queries
- [x] 1.2 `SegmentSportGroup.NORDIC`, `snow`, its speed cap; cross-country skiing maps to `nordic`

## 2. AppView
- [x] 2.1 Filter segment, segment-name and path-name search by `sports`, falling back to `sport`

## 3. Importer
- [x] 3.1 Map nordic tags and agency uses to `nordic`, `skitour` to `ski`
- [x] 3.2 Keep nordic ids; `refine` moves a published segment's sport group

## 4. Clients
- [x] 4.1 Browse contract: `BrowseSport`, `SnowKind`, `SurfaceClass`, `BrowseChip`
- [x] 4.2 Presenter: groups to the server, surface filtered on the device, Trail page sport
- [x] 4.3 Compose and iOS chip rows, strings, samples and screenshots

## 5. Rollout
- [x] 5.1 Run `refine` for each imported region to move nordic pistes to `nordic`
