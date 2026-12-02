---
version: 1
slug: "ctivitytracker-app-settings-settingsui-kt-419f0561"
primary_target: "feature/settings/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/settings/SettingsUi.kt"
related_targets: ["iosApp/iosApp/Screens/SettingsView.swift","iosApp/iosApp/Screens/ActivityDefaultsView.swift","iosApp/iosApp/Screens/PrivacyZonesView.swift","iosApp/iosApp/Screens/SegmentsAndGroupsView.swift","iosApp/iosApp/Screens/AccountView.swift"]
---

# Settings and account

Mode: Operate. Audience: an athlete adjusting who sees what, their zones and their account, on a phone now and then and on a wide screen beside the list (ui/settings-layout); about twenty settings in all. Job: see at a glance how each setting stands, find one fast, change it, and understand what a privacy choice shares before turning it on. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; the settings split stays as `ui/settings-layout` has it; every behaviour of `auth/account-page`, `auth/leaving`, `profile/privacy-zones` and the segment and grouping consents stays; OpenSpec change `settings-account-redesign`.

## Direction contract

THESIS: Settings speaks the card-page vocabulary the zone pages proved: cards of rows under plain headings, every page a card of summary strips that open in place, and one search that finds any setting and draws it as its own strip; it refuses the category's wall of dropdowns and paragraphs of consent text.

OWN-WORLD: The Trailhead Board: plain grey ground, white hairline cards at 16px, rows with a one-line summary of their value in ink muted, the chevron-down strips of DESIGN.md, Ridgeline Violet only on the selected choice, toggles, More and actions, privacy zones as dashed ink circles on a plain grey basemap, never violet; explanations one line with More that opens the full text in place.

STORY: The athlete opens Settings and reads each page's state in its row's summary; types "heart" and changes Heart rate to Only me in the search results; opens Activity defaults, sees each detail's audience in its strip and opens one to a list of four choices that each say who that is; opens Privacy zones and sees Home and Work as circles on a map over their strips; turns on segment matching after reading its one line and, if they want, More.

FIRST VIEWPORT: Phone, Settings: bar titled Settings; a Search settings field; an account card (avatar, name, handle); Privacy & sharing (Activity defaults, Privacy zones, Segments & groups, each with a summary); Training (Training zones, Gear); General (Units with a Metric / Imperial switch). Searching: matches grouped under their page's name, each the setting's own strip or row. Wide: the list beside its page, as today.

FORM: Cards of strips with search, card 2 of 3 in the roll (Search first led; Audience ladder was the third), steered 2026-12-01: the lead's search added; choices with three or more options or long labels open as a list of choices in their strip, each with a line, and a segmented control only for two short choices. seed:5be065343f7b5bbc

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: a search match opens in place in the results and is changed there, with no trip to its page. Motion grammar: the shared strip motion (`StripMotion`; iOS `stripMotion`) and nothing else.

Mockups (working material, not committed): `.impeccable/mocks/decision/set-strips-v2.html`, `set-strips.html`.
