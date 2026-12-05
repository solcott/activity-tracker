# Proposal

## Why

Creating and running a club happens on stock forms: Create club, Manage club, Edit club profile and Invite people, plus the Clubs page in Settings. The app's other redesigned forms (Edit activity, Edit gear, Settings, the create forms in Places) share strips, a save or publish bar, and notices (DESIGN.md). The club forms should match them. This is group 12 of the redesign tracker (`.impeccable/redesign-status.md`).

## What Changes

- Redesign these screens on Compose and SwiftUI, in the direction this change's Impeccable decision round chooses:
  - Create club (`CreateClubScreen`) and Edit club profile (`EditClubProfileScreen`), both iOS `CreateClubView`.
  - Manage club (`ClubSettingsScreen`, iOS `ClubSettingsView`): join requests, members and roles, rules, access, and handing over.
  - Invite people (`ClubInvitePeopleScreen`, iOS `ClubInvitePeopleView`).
  - Settings → Clubs (`ClubsSettingsScreen`, iOS `ClubsSettingsView`), which `add-club-events` also extends with each club's calendar feed.
- The look may change, so long as it stays consistent with the app's other redesigns and DESIGN.md.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `clubs/club-page`: Manage club's People and Club views, join requests on decision cards, and members with their role and menu. Create club, Edit profile, Invite people and Settings → Clubs change only in layout (design D5–D7), so their requirements stand.

## Impact

`feature/club` UIs (`CreateClubUi`, `ClubSettingsUi`, `ClubSettingsParts`, `ClubInvitePeopleUi`), the Settings → Clubs page, the matching iOS screens, fixtures, screenshots and snapshots. Behaviour (roles, what each role may assign, handing over) is unchanged.
