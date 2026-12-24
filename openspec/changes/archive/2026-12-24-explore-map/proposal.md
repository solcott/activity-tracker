# Proposal

## Why

The Search tab holds three searches behind a segmented control: athletes, trails and roads, and dive sites. Finding people and finding places are different jobs, a place's kind shouldn't pick the screen, and the map gets two fifths of a phone. The AppView already serves crags, summits, passes, surf and swim spots and venues around a place, but no screen browses them.

## What Changes

- The Search tab becomes **Explore**: one map that fills the page, with every kind of place on it.
  - Trails and roads, dive sites, crags, summits and passes, surf and swim spots and venues in one list, nearest first, and in one name search.
  - Kind chips (All, Trails & roads, Dive sites, Crags, Summits, Water, Venues) replace the mode switch. Sport and Surface or Snow type show under Trails & roads.
  - On a phone the results ride in a sheet over the map; in an expanded window they float in a panel over it. A chosen place's card takes the sheet, or floats beside the panel.
  - Sites are drawn as their kind's small sign, so they show at any zoom.
- **Find athletes** becomes a page of its own, opened from the feed's and the athlete's own profile's bars, the feed's Find athletes card and empty feed, and desktop's toolbar field. Recent searches and Bluesky suggestions stay on it.
- No segmented control on Android, desktop or web. iOS keeps one for This area and Everywhere.
- Android's floating Add steps aside on Explore, whose sheet holds the foot of the page.
- This replaces the December map browse decision against a sheet (`2026-12-03-map-browse-redesign`).

## Capabilities

### New Capabilities
- `places/explore`: the combined map, list, filters and name search.

### Modified Capabilities
- `segments/segment-browse`, `sites/site-browse`: their screen and layout requirements move to `places/explore`.
- `sites/site-kinds`, `ui/app-shell`, `ui/ios-native-shell`, `ui/deep-links`, `ui/desktop-window`, `feed/feed-cards`, `graph/people-lists`, `dev/shared-display-text`.

## Impact

- **New:** `feature/explore/{api,presenter,ui}`, iOS `ExploreView`.
- **Removed:** `SegmentBrowseScreen`, `SiteBrowseScreen`, their presenters, UIs and iOS views, and `AthleteSearchScreen`'s modes.
- **Shared:** `MapBrowse`, `SegmentsMap` (place marks, and the part of the map left uncovered), `SiteRepository` (asks for the kinds it is given), links (`/explore`), fixtures, screenshots and snapshots.
- No server or lexicon change.
