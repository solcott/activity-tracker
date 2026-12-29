# Proposal

## Why

Every group of content in the app sits in its own outlined card. An activity page draws eight boxes to say what one page could, and the outlines compete with the maps, charts and figures the athlete came for. The user chose a new direction from four mocked options on December 28, 2026: the **open page** everywhere, with a **violet header** on the activity page alone (`.impeccable/mocks/decision/open-page.html`, from `cardless-options.html`).

## What Changes

- **Content sits on the page.** Outlined cards go away on Android, desktop and web, and raised sections go away on iOS's content pages. A larger section heading, space above it and hairlines between rows do the grouping.
- **A short list of things keeps a surface:** what floats over a map, tiles in a row that scrolls sideways, an item quoted or embedded in another, and notices. They are filled one tonal step from the page and never outlined.
- **The feed is an open list.** An item leads with its author and title, then its picture edge to edge, then its figures, with one hairline between items. Today the picture leads.
- **The activity page opens on the app's dusk violet.** The header holds the mosaic or effort picture, title, author, figures and story in place of the logbook panel. In a wide window it spans the page, with the charts under it and the likes, comments, training load and All data in a trailing column.
- **On the web the activity's header is the site's sky,** taking the place of the mountain ranges on that page.
- **iOS keeps the system's grouped lists for Settings and forms,** which are what an iPhone athlete expects there and were never outlined.
- **The outlined two-part control goes.** On Android, desktop and web, a page's views become tabs on a hairline, a short choice of values becomes radio buttons in a row, and a choice that narrows a list becomes filter chips. iOS keeps the system's segmented control, held to a sensible width and scrolling when it holds many views (`.impeccable/mocks/decision/switch-picked.html`).
- Every screen moves over, group by group, and the outlined card component is deleted at the end.

Out of scope: colours other than where dusk appears, type families, navigation, what any screen shows or offers, the admin site, and the AppView.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `ui/card-pages`: groups are drawn on the page rather than in cards; the spacing rhythm changes; what may keep a surface is listed; how views switch and short values are chosen is set per platform.
- `feed/activity-page-layout`: the logbook panel becomes the violet header; the layouts from 600dp and 840dp and the native surfaces change.
- `feed/feed-cards`: an item leads with its author and title, runs its picture to the edges, and is split from the next by a hairline.
- `clubs/club-page`: Clubs and Manage club switch views the shared way.
- `sites/venues`: a venue's sport choice is filter chips off iOS.
- `ui/web-shell`: an activity's sky holds its header instead of ranges.

## Impact

- **Design system:** `AppCard`, `AppStripCard`, `AppCardColors`, `AppSectionHeader`, the highlight's `Fill` placement, `AppNotice`, `AppSegmentedControl` and `AppViewRow` in `:ui-designsystem`; `AppCard.swift`, `CardSpacing.swift`, `SectionHeader.swift` and `NoticeCard.swift` on iOS; DESIGN.md and its sidecar.
- **Screens:** about 100 Compose files across `:app-common-ui` and 20 feature UI modules, and about 75 Swift files.
- **References:** most of the 3,089 Android screenshots and 3,790 iOS snapshots are re-recorded, one group at a time.
- **Not touched:** presenters (beyond the wide layout's side column), lexicons, the AppView, stored data, privacy rules.
