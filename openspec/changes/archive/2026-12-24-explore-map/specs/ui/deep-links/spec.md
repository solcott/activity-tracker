# ui/deep-links Specification

## MODIFIED Requirements

### Requirement: A link opens on the tab it belongs to
The app SHALL open the viewer's own profile on the You tab with nothing above it. Pages under the viewer's profile and Settings (Settings and its pages, follow requests, invites, starred segments, edit profile) SHALL also open on the You tab. `/` SHALL open the Feed tab and `/explore` the Explore tab. Any other link, `/search` (Find athletes) included, SHALL open on the tab being shown, or on Feed when the app is starting.

#### Scenario: Own settings page
- **WHEN** an athlete on the Explore tab opens `/settings/training-zones/history`
- **THEN** the You tab shows their profile, Settings, Training zones and History, with History on top

#### Scenario: Someone else's activity at start
- **WHEN** the app starts from a link to another athlete's activity
- **THEN** the Feed tab shows the feed with the activity on top

#### Scenario: Own profile
- **WHEN** an athlete opens a link to their own profile
- **THEN** the You tab shows its first screen alone
