# Design

## Context

- **Gear today** (`feature/gear/ui`, iOS `Screens/Gear*`):
  - **Gear list** (`GearListUi`, `GearListView`): a Collections header with New collection as a text link, rows of collections, then a plain row per item under a type heading, the main total trailing as one line. Ignored devices hides in the bar's ⋮ menu.
  - **Gear item** (`GearUi`, `GearItemView`, `GearItemSheets`): photo, name, kind, maker and its visibility in amber ("Public", a breach of The Amber Is Kudos Rule); Collections as chips with "Add to a collection"; Components with a text "Mount a component"; a Totals card as an even label-and-value table; By activity type and By year as bare rows; then activity cards.
  - **Edit gear** (`EditGearUi`, `EditGearView`, `GearEditorSheets`): a wall of outlined fields (Name, Type, Kind, Brand, Model, Sports, Use by default for, Collections chips, Weight, Acquired, Starting distance and time, Photo, Notes, visibility), with Save at the end of the scroll (Compose) or in the bar (iOS).
  - **Gear collection and Edit collection** (`GearCollectionUi`, `EditGearCollectionUi`, `GearCollectionView`, `EditGearCollectionView`, `GearCollectionsSection`): a plain member list; a form of Name, Notes and reorderable members with Save in the bar.
  - **Ignored devices** (`IgnoredSensorsUi`, `IgnoredSensorsView`): a paragraph over rows with Un-ignore.
- **Rules already in Kotlin** (`feature/gear/api`): `GearListTexts` (row detail, section, main total), `GearPageTexts` (maker, notes, `figures`, `starting`, `bySport`, `byYear`, component and mount lines), `EditGearTexts`, `LinkedSensorTexts`, and the state getters (`showsComponents`, `managesComponents`, `kindOptions`, `sportsLabel`, `defaultForLabel`, `followersNote`, `mountedOnLabel`, `retiredOnLabel`).
- **Direction:**
  - Locked 2026-12-03: the usage ledger. It was chosen over the rack beside the item and the build.
  - The contract is in `.impeccable/surfaces/olcott-activitytracker-app-gear-gearui-kt-ee105fbb.md`.
  - The sketches are `.impeccable/mocks/decision/ledger.html` and `ledger-wide.html` (working material, not committed).
- **Earlier groups this builds on:**
  - Edit activity: headed cards of folded strips, the Sport strip with its icon, `AppSaveBar` / `SaveBar` naming what changed, Add outlined like Remove;
  - settings: summary strips, choices in a strip, explanations with More, cards of rows;
  - the activity page: the Stat Block hero, figure tables, the 400dp pane;
  - people: rows with one quiet trailing action;
  - the feed card for listed activities.

## Goals / Non-Goals

**Goals:**
- The item page leads with what the item has done: its main total as the hero, the figures that matter for its type, the year and sport breakdowns, then what is on it now.
- Every gear list draws items one way: thumbnail, name, kind and audience mark, the main total trailing as a stat.
- Edit gear and Edit collection are headed cards of folded strips with the save bar, as Edit activity is.
- Every rule both UIs follow chosen once in Kotlin.

**Non-Goals:**
- **New gear data:** no service intervals, wear limits or replace-at figures. The ledger shows only what `gear/gear-usage` already serves.
- **Mount mechanics:** the mount picker, unmount date and replace flow keep their behaviour; only their entry points move into the page's rows.
- **Import's gear offers:** the new-device offers on import (`gear/gear-sensors`) stay with the import screens.
- **The gear picker** on activity forms (`gear/activity-gear`) is untouched.

## Decisions

**1. The item's hero is its main total.**
- **The rule:** `GearLedger` (`:feature-gear-api`) takes a `GearPage` and the athlete's units and gives:
  - `hero`: the item's main total (`GearType.mainTotal`) as a value and label: distance for bikes, components, shoes, wheelchairs, strollers and skates; vertical (elevation loss) for skis, snowboards, cross-country skis and their boots; dives for dive gear; moving time for the rest;
  - `heroNote`: the label line, "Distance · includes 2,000 km before tracking" (from `GearPageTexts.starting`), or the label alone;
  - `figures`: three more in a fixed order per main total, leaving out the hero's own: Activities, Moving time and Days used for distance gear; Days used, Activities and Moving time for snow gear; Days used, Moving time and Distance for dive gear; Activities, Days used and Distance for gear led by moving time; a figure that is zero for the item (no distance on a helmet) gives its place to the next total;
  - `table`: the remaining totals (Elevation gain, Distance or Vertical when not the hero) as label-and-value rows, the Stat Block's table exception.
- **Drawing:** `AppStat` / `StatBlock` at display size for the hero, title size for the three figures in thirds, label-and-value rows for the table, all in one card with no heading.
- *Alternative:* keep the even totals table. Rejected: it is the spec sheet the direction refuses, and the main total is already what the list shows.

**2. By year is a card of bars, By sport a card of rows.**
- **By year:** shown only when the item was used in two or more years (as `GearPageTexts.byYear` decides today). One bar per year in the year's order, its height the year's share of the busiest year in the hero's measure (`GearLedger.years`: year, value text, fraction). Bars are the chart's main colour (violet); the year and its total sit under each in ink muted. At most the last six years show, the rest folded into "Earlier" as the leftmost bar.
- **Selecting a year:** tapping a bar marks it (Dusk Slate Container behind its label) and the hero's note reads "2025 · 1,480 km of 3,200 km" (`GearLedger.yearNote`) until it is tapped again or another is. Selection is UI state, not saved. The bars are one accessible control each, read as "2025, 1,480 km, 42 activities".
- **By sport:** shown only with two or more activity types. A card of rows: the type's name, then its main total over its activity count, trailing, as value over label.
- *Alternative:* a line chart. Rejected: years are few and discrete, and bars read at a glance on a phone.

**3. What is on it now.**
- **On it now** (the Components section renamed for the page): each mounted item as a row with its kind, main total and since date (`GearPageTexts.componentLine`, `componentDates`), opening its page; on the owner's page a trailing ⋯ menu with Replace and Unmount (`GearPageTexts.componentActions` read aloud), and an outlined "Mount a component" row at the card's end.
- **Previous:** a summary strip at the card's end ("2 earlier · Chain #3, Chain #2"), opening to rows with their mount dates.
- **Mounted on** (a component's own page): a row naming the parent and since when, opening it, above the ledger's breakdowns.
- **Mount errors** stay under this card (`componentsError`).

**4. Collections and devices are strips, owner only.**
- **Collections:** a strip summarising the item's collections ("Race kit", or "In no collection"), opening in place to the athlete's collections as checked rows (`ToggleCollection`, saving at once as today). Replaces the chips.
- **Linked devices and profiles:** one strip ("Garmin Edge 840 ··4821, MOUNTAIN"), opening to rows with Unlink as a quiet trailing action (`LinkedSensorTexts`).
- Both sit under a "Yours only" heading with the footer "Only you see these.", since links and collections are private.

**5. The page's order and its wide layout.**
- **Phone:** identity (96dp photo, name, maker · kind, the owner's audience mark, Retired as a small badge), the ledger card, By year, By sport, On it now (or Mounted on), Yours only, then Activities as feed cards, paged.
- **Wide (Expanded):** the content column holds the ledger card, By year and Activities; the 400dp pane holds the photo at full pane width, the identity lines, By sport, On it now and Yours only. Per Wide windows, the pane decides after loads end; an item with no usage and nothing mounted lays out as one column.
- **Audience mark:** the item's visibility is an `AudienceMark` (owner only), ending the amber "Public".
- **Not found** keeps its words with no Retry.

**6. The gear list.**
- **Order:** Collections (a card of rows, each with its item count and a chevron, then "New collection" as a row with a plus, in violet as an action), then a heading and card per type in picker order, then a More card: Retired as a strip naming the retired items ("Old road bike, Race flats") that opens to their rows, and Ignored devices as a row with its count, opening the page. The bar keeps Add; the ⋮ menu goes.
- **The item row:** `GearItemRow` in `:app-common-ui` and `GearItemRow` in `iosApp/iosApp/Design`, since the list, a collection's page and Edit collection all draw it: a 44dp thumbnail (the type's icon on a tonal tile without a photo), the name, "Gravel · Public" with the audience mark's icon, and the main total trailing as value over unit (`GearListTexts.total`, split into value and unit by a new `GearListTexts.totalParts`), nothing while unknown.
- **Empty:** the no-gear line and Add as an outlined action, as today's wording.
- **Wide:** a list page stays one readable 720dp column.

**7. Edit gear: four headed cards and the save bar.**
- **About it:** Type (a strip with the type's icon trailing, opening to the types as a choice list and, for a type with kinds, its kinds), Name and notes (opening to the two fields), Brand, model and weight, Photo (the thumbnail trailing, opening to Add/Change and Remove).
- **Its usage:** Sports, Use by default for (each opening its existing sheet, as Gear opens on Edit activity), Before tracking (acquired date, starting distance and time, with the help as the strip's line).
- **Who sees it:** Gear item (the four choices as rows with the Followers note), Collections (checked rows, "Only you see your collections." under it).
- **Its life** (a saved item only): Mounted on (a row opening the parent), then Retire or Un-retire outlined and Delete as `AppDestructiveButton`, the delete confirmation still offering Retire. Retire saves at once, as today.
- **Strip summaries** are chosen in `EditGearTexts` (`typeSummary`, `nameSummary`, `makerSummary` "Rivendell Appaloosa · 11.2 kg", `photoSummary`, `startingSummary` "2,000 km · acquired Mar 2, 2024").
- **The save bar:** `EditGearState.changes: ImmutableList<GearChange>` (a contract class whose `part` names a strip: Type, Name and notes, Brand and model, Photo, Sports, Defaults, Before tracking, Who sees it, Collections), compared with the seed in the presenter; `EditGearTexts.changesTitle` and `changesLine` reuse Edit activity's plural and join. A new item's bar reads "New item" over "Name it to save" until it has a name. Save leaves the scroll's end (Compose) and the bar (iOS); Cancel keeps the leading slot and asks before dropping changes.
- **Strips open by need:** a new item opens Name and notes first; a refused save opens the strip that failed (`nameMissing`).
- **Shared pieces:** `AppSaveBar` / `SaveBar` as built for Edit activity; the strips are `AppSummaryStrip` / `StripLabel`. Nothing new in `ui/adaptive` beyond the item row.

**8. Collections.**
- **Gear collection page:** the name as the title, notes as a footer-style line under an "Items" heading, then a card of `GearItemRow`s in the athlete's order, retired ones with a small Retired badge; Edit in the bar, "Delete collection" as a destructive outlined action at the end, its confirmation saying the items stay.
- **Edit collection:** About it (Name and notes, one strip, open on a new collection), then Items: a card of member rows with their move and remove controls as today (Compose drag handle and Remove; iOS a `Form` in edit mode), then "Add items" as an outlined row while there's room, or "This collection is full" in its place. The save bar names Name and notes and Items (`EditGearCollectionTexts.changes*`).

**9. Ignored devices.**
- One line with More (`AppExplanation` / `Explanation`): "Imports won't offer these as gear." with the rest of today's help under More.
- A card of rows: maker and model, "··4821" or "Matched by model only" for a weak key, and Un-ignore outlined, trailing. Empty: today's line.

## Risks / Trade-offs

- **[A thin ledger]** → An item used in one year and one sport has no By year or By sport card; the hero and figures carry the page alone, which is the honest reading.
- **[Snow and dive heroes]** → Vertical or dives as the hero may surprise someone expecting distance; it is the same total the list shows, so list and page agree.
- **[Year bars hide below the fold on small phones]** → The hero and figures sit in the first viewport, and the bars follow straight after (checked at 390 × 844 in the sketch).
- **[Edit gear gets a second level]** → Every field is one tap deeper. Each strip's summary shows its value, so reading needs no taps, and the save bar keeps changes visible.
- **[Retire on Edit saves at once while other changes wait]** → Retire stays disabled while `changes` isn't empty, with "Save your changes first", as Edit activity locks its recording rows.

## Migration Plan

- Client-only: no lexicon, AppView or migration change.
- Older clients keep working against the same records.
- Rollback is reverting the client change.
