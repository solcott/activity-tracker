# Proposal

## Why

The zone pages and threshold history inside Settings were redesigned, but the Settings list and its other pages weren't:
- **Activity defaults** is eight dropdowns, each repeating the same help paragraph.
- **Privacy zones** names a zone and its radius but never shows where it is.
- **Account and Segments & groups** are mostly paragraphs of consent text.
- **Settings** itself is a bare list with nothing to find a setting by.

## What Changes

The direction is chosen: cards of strips with search. It applies on Compose (Android, desktop, web) and SwiftUI.

- **Settings** (`SettingsScreen`, iOS `SettingsView`): a Search settings field over:
  - an account card (avatar, name, handle);
  - cards of rows under plain headings (Privacy & sharing, Training, General), each row summarising its page's state on one line;
  - Units as a two-way Metric / Imperial switch.
- **Search**: finds any setting on any page by its name or what it controls. Results are grouped under their page's name. Each match is drawn as the setting's own strip or row and can be changed right there, or opens its page when it is one.
- **Activity defaults** (`ActivityDefaultsScreen`, iOS `ActivityDefaultsView`):
  - a New activities strip, then one strip per detail, each summarising its audience;
  - a detail opens to a list of choices (Public, Followers, Mutuals, Only me), each with a line saying who that is;
  - the repeated help becomes one line with More.
- **Privacy zones** (`PrivacyZonesScreen`, iOS `PrivacyZonesView`):
  - a map card showing every zone as a dashed circle at its stored, offset centre (the area actually hidden), labelled with its name;
  - a strip per zone (name, radius) and a Hide start and end strip.
  - Adding a zone keeps today's ways (from an activity, or the current location on a phone).
- **Segments & groups** (`SegmentsAndGroupsScreen`, iOS `SegmentsAndGroupsView`):
  - each consent is a toggle row with a one-line explanation and More, which opens the full text in place;
  - grouping is a strip whose choices (Off, People I follow, Anyone) each say what they mean.
- **Account, Leave and Left elsewhere** (`AccountScreen`, `LeaveScreen`, `LeftElsewhereScreen`; iOS `AccountView`, `LeaveView`, `LeftElsewhereView`):
  - cards of rows (handle, DID with Copy, server, sign-in state, export, sign out);
  - explanations as one line with More;
  - Leave keeps its typed confirmation.
- **DESIGN.md** gains three rules:
  - a choice of three or more options, or one with long labels, opens as a list of choices in its strip, and a segmented control is only for two short choices;
  - explanations are one line with More;
  - settings search draws its matches as the settings themselves.

## Capabilities

### New Capabilities
- `ui/settings-search`: what search finds, how matches are grouped and drawn, and that they can be changed in place.

### Modified Capabilities
- `ui/settings-layout`: the Settings list gains the search field and an account card, Activity defaults and Segments & groups become strips with choice lists, and Privacy zones gains a map of its stored circles. The section order and the split stay.
- `auth/account-page`: the page's explanations fold to one line with More.
- `ui/card-pages`: choices in a strip as a list of described choices; explanations as one line with More, never for a destructive action's consequences.

## Impact

- **UI:** `feature/settings/ui` (`SettingsUi`, `ActivityDefaultsUi`, `PrivacyZonesUi`, `SegmentsAndGroupsUi`, `AccountUi`, `LeaveUi`, `LeftElsewhereUi`), and the matching iOS views.
- **Contracts:** `feature/settings/api` and its presenters for search (a query field, the index of settings and their texts, chosen in Kotlin so both UIs match).
- **Map:** the shared map in `app/common/ui` and the iOS map, for drawing zone circles.
- **Shared parts:** a choice-list part for strips in `ui/adaptive` and `iosApp/iosApp/Design`.
- **Tests:** `:app-fixtures` samples, Android screenshots and iOS snapshots.

Mockups (not committed): `.impeccable/mocks/decision/set-strips-v2.html`.
