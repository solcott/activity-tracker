## MODIFIED Requirements

### Requirement: The batch screen is native on iOS
On iOS the batch screen SHALL be drawn with the system's list and navigation bar, titled as the shared one, listing the batch's activities as native activity cards under a heading per month in the viewer's time zone, newest started first, page by page. A failed like SHALL show at the top, and its loading, empty and error states SHALL follow `ui/content-loading`.

#### Scenario: Two months
- **WHEN** the viewer opens Bob's batch holding a ride from November 2025 and a run from October 2025
- **THEN** the native page is titled "Bob's imported activities" and lists "Nov 2025" over the ride's card and "Oct 2025" over the run's

#### Scenario: Opening an activity
- **WHEN** the viewer taps a card on the native batch page
- **THEN** that activity's page opens, as from the shared one

#### Scenario: Empty batch
- **WHEN** the batch holds no activity the viewer may see
- **THEN** the native page says so in the shared page's words

### Requirement: The import card is native on iOS
On iOS the feed's import card SHALL be a native card saying what the shared one says: the author with the months of the first and last start in the viewer's time zone, how many activities, each sport's count and the total distance in the viewer's units, and up to four of the routes as line sketches. A tap SHALL open the batch.

#### Scenario: Bob's import
- **WHEN** the native feed lists Bob's import of 312 activities
- **THEN** its card reads "Imported 312 activities" with his sports' counts and distance, and a tap opens "Bob's imported activities"
