---
version: 1
slug: "olcott-activitytracker-app-gear-gearui-kt-ee105fbb"
primary_target: "feature/gear/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/gear/GearUi.kt"
related_targets: ["feature/gear/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/gear/GearListUi.kt","feature/gear/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/gear/EditGearUi.kt","feature/gear/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/gear/GearCollectionUi.kt","feature/gear/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/gear/EditGearCollectionUi.kt","feature/gear/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/gear/IgnoredSensorsUi.kt","iosApp/iosApp/Screens/GearItemView.swift","iosApp/iosApp/Screens/GearListView.swift","iosApp/iosApp/Screens/EditGearView.swift","iosApp/iosApp/Screens/GearCollectionView.swift","iosApp/iosApp/Screens/EditGearCollectionView.swift","iosApp/iosApp/Screens/IgnoredSensorsView.swift"]
---

# Gear list, item, editors, collections and ignored devices

Mode: Operate. Audience: an athlete keeping track of their bikes, shoes, skis and dive kit, on a phone after a ride or on a wide screen while tidying gear; followers who open an item from an activity. Job: see what each item has done (its main total, by year and by sport), what is on it now, which collections and devices it belongs with, and change any of it through one form with Save at thumb height. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; every behaviour in `gear/gear-items`, `gear/gear-usage`, `gear/gear-components`, `gear/gear-collections` and `gear/gear-sensors` stays; Edit gear and Edit collection reuse Edit activity's strips and save bar; OpenSpec change `gear-redesign`.

## Direction contract

THESIS: An item is what it has done: its page leads with its main total as a hero stat, then the year by year and sport by sport that make it, then what is on it now; it refuses the category's spec sheet of photo, fields and an even table of totals.

OWN-WORLD: The Trailhead Board: plain grey ground, white hairline cards at 16px, section headings in ink outside their cards, one Stat Block hero (value over label, tabular figures), year bars in the chart's violet with the year and total under each, item rows with a 44px thumbnail and the main total trailing as value over unit, audience marks ink muted, summary strips with one ink-muted chevron, violet only on Save, Add, links and the chart, error red only on a failure.

STORY: The athlete opens Gear, scans each type's card for the item's main total, opens the gravel bike, reads 3,200 km, how the years and sports made it and that Chain #4 is on it; they tap Edit, open one strip (Name and notes, Sports, Before tracking, Who sees it), see the save bar name the change, and save once.

FIRST VIEWPORT: Phone item: bar with back, the item's name and Edit; a 96px photo beside the name (22px semibold), "Rivendell Appaloosa · Gravel" and its audience mark; the hero "3,200 km" at 40px with "Distance · includes 2,000 km before tracking" under it; Activities, Moving time and Days used in thirds; By year heading over a card of bars labelled "2024 · 1,120 km"; By sport heading over a card of rows (type, distance over activity count); On it now over component rows with ⋯. Phone list: Collections card of rows with New collection; a heading and card per type of item rows (thumbnail, name, kind · audience, main total trailing); a More card with Retired (a strip naming them) and Ignored devices. Edit gear: Cancel and "Edit gear"; About it (Type with its icon, Name and notes, Brand and model, Photo), Its usage (Sports, Use by default for, Before tracking), Who sees it (Gear item with its mark, Collections), Its life (Mounted on, Retire, Delete); pinned save bar "1 change · Name and notes" with filled Save. Wide item: the hero, figures, year bars and activities in the content column; a 400dp pane with the photo, name, By sport, On it now, collections and devices.

FORM: The usage ledger, the dealt lead (card 6 of 7 on the ordered list; The rack beside the item and The build were the others), locked 2026-12-03. seed:377ccf8dca54f917

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: the hero and its year bars are one reading: tapping a year's bar names it in the hero's label line ("2025 · 1,480 km of 3,200 km") until tapped again; the save bar on both gear forms counts and names what changed as Edit activity's does. Motion grammar: the shared strip spring (`StripMotion`, iOS `stripMotion`) for every fold; the year selection changes in place with no animation of its own; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/ledger.html` (list, item, Edit gear on a phone) and `ledger-wide.html`; the other two directions in `beside*.html` and `build*.html`.
