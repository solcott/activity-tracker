# Design

## Context

Dive sites are `feed.site` records of kind `dive` (archived `generic-sites`). The record keeps per-kind details as flat optional fields: `elevation` came with `peaks-and-passes` and is read only on summits and passes. The AppView serves the record whole inside `siteView`, so clients read any record field without an index column. Today a wreck, reef or wall shapes only an extracted site's radius (`DiveSiteRadius` in `OsmData.kt`); nothing records it.

The site page is `SiteUi.kt` over `PlacePageLayout`, headed by `PlaceSignView` (`:app-common-ui`), with `PlaceSignLook`/`PlaceSignColors` per look. iOS draws it as `SitePage` with `PlaceSignView.swift` and `PlaceSignStyle`. Place rows use `PlaceRow` + `PlaceMark(BrowseMark)`: `BrowseMark.Site` is the violet ring. The sheet keeps the sign at its head at every height.

The design round chose the following (`.impeccable/mocks/decision/cave-dive-sites-details.html`, `-mark.html`):
- a band at the foot of the sign;
- two types with their own sentences;
- the "Cave · Dive site" kicker;
- the line arrow inside the ring;
- an Access line from the import.

## Goals / Non-Goals

**Goals:**
- A cave or cavern site reads as overhead wherever it appears: the page, rows and maps.
- The importer finds diving springs, cave entrances and sinkholes and types them.
- The warning can't be scrolled or collapsed away.

**Non-Goals:**
- Choosing a type in Create dive site, and editing it. That's a later change.
- Penetration distance. No dive file the app reads records it.
- Cave survey maps, line maps or any routing inside a cave.
- A wreck or reef type on the record. The enum stays open for them, and `noaa-wrecks` may add `wreck` later.

## Decisions

### `diveType` as an open enum on the record, with no stored overhead flag
An optional string with knownValues `cave` and `cavern`, like `siteKind`. Overhead is derived from the type (`DiveType.isOverhead`), so the two can never disagree.
- *Alternative considered:* the proposal's separate `overhead` boolean. Rejected, because it could contradict the type, and every overhead site is a cave or cavern.
- Clients ignore the field on other kinds, as the AppView ignores `elevation` on dive sites.

### `access` as a structured `#siteAccess`, not free text
`fee` (boolean), `permit` (boolean) and `operator` (string, at most 100 graphemes), all optional. Clients build the line from shared texts ("Entry fee", "Permit required", then the operator), so it localises.
- About shows it only when the site's `source` is `osm` or `agency`. An athlete could write `access` into their own record, but a stranger's word on entry rules isn't shown.
- OSM tags mapped: `fee=yes` or an amount gives a fee. `access` of `permit`, `private` or `customers` gives a permit. `operator` gives the operator.
- *Alternative considered:* a free-text note. Rejected, because it's unlocalised and invites misuse.

### No AppView column or migration
`siteView.record` already carries both fields. The AppView changes:
- the lexicon mirror, through `feed`'s generated namespace;
- `LexiconMirrorTest`;
- a serialization test;
- the privacy inventory entry (both fields public, like the rest of the record).

If browse's map tiles or search turn out to be built from indexed columns rather than the record, the implementer stops and reports before adding a migration. Search by kind is unchanged.

### Extraction
`OsmData`'s site filter gains a second entry path: a named `natural=spring|cave_entrance|sinkhole` with a diving signal (`sport=scuba_diving|free_diving`, or any `scuba_diving:*` key). The facility exclusions still apply.
- The type rule is `scuba_diving:type`, then `cave_entrance` means cave, then `cave=yes` means cave, else none.
- *Trade-off:* a spring basin that hides a cave but isn't tagged gets no warning. Guessing "cave" for every spring would put a warning on open-water basins (Blue Spring's swim area), which teaches divers to ignore it. Tags are the signal, and the missed case is noted in the segment-import skill as something to fix in OSM.
- Cave and cavern nodes take 100 m in `DiveSiteRadius`, as a wreck does: the entry is compact.

### Florida springs
The first task checks the licence on Florida DEP's springs layer. With an open licence it gets a `segment-datasets` mapping (springs marked for diving), and is published through `importer.checkSites` like GNIS. Without one, the README records why and nothing is mapped.

### The band lives in the sign
`PlaceSign` gains `warning: PlaceSignWarning?` (title and line as `TextResource`s), set by `signOf` for an overhead dive site. `PlaceSignView` draws it under the figures:
- full width, on the dive navy darkened (`PlaceSignColors.Dive.band`, about `#10275F`), with a 1dp top hairline in white at 14%;
- the warning triangle icon in the sign's ink;
- the semibold title over the body line in the muted-light ink.

Screen readers get one merged node: "Overhead environment. Cave training required. Stay at the entry without it." Because the sign heads `MapSheetLayout` at every height, the band is visible at the lowest detent with no extra code. iOS: `PlaceSignView.swift` gets the same band from the exported state.
- *Colour check:* the line in `#E3E9F8` on `#10275F`, and the title in white, both above 7:1. This is checked in `PlaceSignColorsTest`.

### The kicker and the row's line
`kickerOf(site)` and `SiteBrowseTexts`' row line use one shared text: "Cave · Dive site" or "Cavern · Dive site", else "Dive site". This makes the sign and the row agree.

### The line arrow
- **The mark:** `BrowseMark.Site` gains `overhead: Boolean`. `PlaceMark` draws the ring and, when it's set, the arrow at 60% of the ring's inner size, in `colorScheme.primary`.
- **The drawing:** a single vector, `ic_line_arrow` in `:ui-resources`, traced from the sketch's final path. It's a straight-backed triangle pointing right, with a top slot (wide mouth, slit, round hole) and a bottom slot mirrored about the centre.
- **iOS:** `generateIosResources` gives iOS the same image, and `PlaceRow.swift`/`PlaceMark` draw it.
- **Maps:** the site page map and the browse map add the arrow at the centre of an overhead site's circle, as a map symbol or overlay in whichever way that map draws site circles today.
- *Alternatives considered:* the cookie (at 22px its slits close into a dot) and the reaper (unreadable small, and grim on every row).

### Strings
New strings go in `:ui-resources` `strings.xml` (the kickers, band title and lines, the Access line pieces), then `generateIosResources`.

## Risks / Trade-offs

- **[Missed caves]** Untagged caves get no warning. *Mitigation:* the cave-entrance rule, `cave=yes`, and a note in the `segment-import` skill to check a region's springs by hand before publishing.
- **[Athlete sites untyped]** Athletes' cave sites look like any dive site until Create dive site offers a type. *Mitigation:* it's a named follow-up.
- **[Arrow legibility at 22px]** The slots blur at row size. *Mitigation:* the line names the type; the mark is only a cue.
- **[Lexicon change]** Both fields are optional, so older clients ignore them. Older AppViews ignore unknown record fields when validating.

## Migration Plan

- No database migration.
- After deploying the AppView, re-run `extract-sites` and `publish-sites` for regions with springs. Existing published sites aren't changed (`publish-sites` never rewrites), so a cave site that was already published from a `scuba_diving:type=cave` tag stays untyped. Typing those needs a backfill, which is a follow-up; the `segment-import` skill lists it.
