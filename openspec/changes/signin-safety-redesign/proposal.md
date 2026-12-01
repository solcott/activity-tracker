# Proposal

## Why

Sign-in is the first screen anyone sees, and reporting is where trust matters most. Both, and the moderation notice, are stock screens that don't follow the Trailhead Board.

## What Changes

- Redesign these screens on Compose and SwiftUI, in the direction chosen in this change's impeccable decision round:
  - Login (`LoginScreen`, iOS `LoginView`, `SignInAgainNoticeRow`).
  - Report (`ReportScreen`, iOS `ReportSheet`).
  - Moderation (`ModerationScreen`, iOS `ModerationView`).

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `auth/oauth-session`: the sign-in screen's presentation.
- `moderation/reports`, `moderation/account-status`, `moderation/labels`: the report sheet and the moderation notice.

## Impact

`feature/login`, `feature/report`, `feature/moderation` UIs, the matching iOS screens, fixtures, screenshots and snapshots.
