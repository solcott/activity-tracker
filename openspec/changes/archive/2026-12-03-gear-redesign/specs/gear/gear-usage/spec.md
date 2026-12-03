## MODIFIED Requirements

### Requirement: The gear page is native on iOS
On iOS the gear page SHALL be drawn with the system's list and navigation bar, titled with the item's name: its photo and details, its main total leading its totals with any starting usage, its year bars and type rows, its components and mount history, the owner's collections and linked devices and profiles, then the activities counted for the viewer as native activity cards, newest first, page by page. The owner's page SHALL offer Edit in the bar.

#### Scenario: Owner's bike
- **WHEN** the athlete opens their gravel bike with 2,000 km of starting usage and two rides
- **THEN** the native page shows Edit, the bike's totals led by its distance with "Includes 2,000 km before tracking", a bar per year and a row per activity type, and the two rides as cards

#### Scenario: Follower's view
- **WHEN** a follower opens the athlete's Public bike
- **THEN** the native page shows no Edit, no visibility, no collections and nothing to manage, and the rides the follower may see

#### Scenario: Unlinking a device
- **WHEN** the athlete taps Unlink beside the SRAM power meter on the native page
- **THEN** the device is unlinked as from the shared page

## ADDED Requirements

### Requirement: The gear page leads with its main total
The gear page SHALL lead with the item's main total as its largest figure, with any starting usage named under it, then three more totals as figures and the rest as a table. The breakdown by year SHALL be a bar per year, shown when the item was used in two or more years, and the breakdown by activity type a row per type, shown when it was used for two or more.

#### Scenario: Bike's ledger
- **WHEN** the athlete opens a gravel bike with 2,000 km of starting usage and 1,200 km ridden over 2025 and 2026 on gravel and road rides
- **THEN** the page leads with 3,200 km, "includes 2,000 km before tracking" under it, a bar each for 2025 and 2026, and a row each for Gravel Ride and Road Ride

#### Scenario: Skis lead with vertical
- **WHEN** the athlete opens skis used on 14 days with 41,000 m of vertical
- **THEN** the page leads with 41,000 m and shows 14 days used among its figures

#### Scenario: One year, one sport
- **WHEN** the athlete opens shoes used only for runs in 2026
- **THEN** the page shows no by-year bars and no by-type rows


### Requirement: A year's share of the total
Selecting a year's bar on the gear page SHALL name that year's total against the whole under the leading figure, until the bar is selected again or another is. Each bar SHALL be read aloud with its year, total and activity count.

#### Scenario: Tapping 2025
- **WHEN** the athlete taps 2025's bar on a bike with 1,480 km that year of 3,200 km
- **THEN** the line under the leading figure reads "2025 · 1,480 km of 3,200 km"

#### Scenario: Tapping it again
- **WHEN** the athlete taps 2025's bar again
- **THEN** the line returns to naming the total and its starting usage
