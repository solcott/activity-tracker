# Proposal

## Why

Many tracked sports happen indoors with no GPS track: gym climbing and bouldering, pool swims, ice skating, curling, indoor track and gym sessions. These activities have no place, so there's no "who swims at this pool" and no regulars at a climbing gym. OpenStreetMap maps these venues as sports centres, pools and rinks.

## What Changes

- **Import.** Named venues become `venue` sites, with the sports each supports in its details:
  - `leisure=sports_centre` / `fitness_centre` with `sport=climbing` (climbing gym)
  - `leisure=swimming_pool` where access isn't private (pool)
  - `leisure=ice_rink`
  - `leisure=track` with `indoor=yes`
  
  Private pools (`access=private`, residential) are never imported.
- **Picking a venue.** An activity without a usable track can be linked to a venue by the athlete. The picker offers venues near the device's location when the athlete opens it, or by name search. The device location isn't stored. An activity with a track whose start lies inside a venue's radius may be suggested the venue, never linked automatically (open question 1).
- **Privacy.** A venue link says where the athlete was, so it is a Map-category detail: visible only at the narrowest of the activity's visibility and its Map category's, stored in that tier's space, never in a public record.
- **Venue pages** show the venue's sports, its regulars and its activities the viewer may see. There are no leaderboards.
- **Not in this change:** gym route setting or gym-route ticks (`climbing-route-ticks`, open question 3), and pool length detection from the venue.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/indoor-venues-*.html`; they're working material and aren't committed.

- **Surfaces:** the venue page (its sports, Regulars and activities) and the venue picker in Edit activity, with its one-time location ask and name search, on Compose and iOS.
- **Builds on** `SiteScreen` (`feature/site/ui/.../SiteUi.kt`, iOS `SitePage`) and Edit activity's cards (`EditActivityUi.kt`, iOS `EditActivityView`). The sign is one of the place-sign family the trailhead place pages started (park brown for a trail, navy with the diver-down flag for a dive site): the first site-kind round to run settles how a kind's sign differs, and later site-kind changes extend it rather than start again. The picker is the first that may ask for the location once: the round settles how that ask reads.
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting `SiteUi.kt` and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- `sites/venues`: venue sites, their import and sports, the athlete's venue pick, and the venue page.

### Modified Capabilities
- `feed/detail-visibility`: the venue link is part of the Map category.
- `feed/activity-page-layout`: an activity shows its venue.
- `sites/site-import`: extraction gains the venue rules.

## Impact

- **Importer:** venue rules, and a private-pool exclusion.
- **AppView:** the venue link through spaces at the Map category's tier, plus venue regulars.
- **Lexicons:** the venue details and the link detail.
- **Clients:** a venue picker on the activity editor (Compose and SwiftUI), the venue page, and fixtures. This is the first place-picker that may use the device's location once without recording it.
- **Depends on** `generic-sites`.
- **Open questions:**
  1. Should a track that starts in a venue suggest it, or should matching stay manual only?
  2. Should athletes be able to create venues (their home gym), and should those need activation by distinct athletes?
  3. Should gym climbing routes be modelled at all, given they reset every few weeks?
