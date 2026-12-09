# Proposal

## Why

DESIGN.md's Save bar puts Save at thumb height and names what changed, and it says the other edit forms "take it when they're redesigned". The 2026-12-08 UI critique and the audit behind this change found that this hasn't happened yet. Ten forms still commit from a top-bar Save, an inline button after the form, or a hand-built copy of the bar. Sheets do agree with each other, but DESIGN.md never says how they commit.

An athlete learns one place to save, then has to hunt on the next form. On a phone the top bar is also the hardest place to reach.

## What Changes

**Edit forms move onto the save bar,** naming their changes, and ask before Back drops them:
- the default zones;
- a sport's zones;
- Edit profile.

**Create forms take the bar's publish form,** saying what they make or why they can't yet:
- Record's Save step, Add activity, and a one-file import, all through the activity form's one bar;
- a batch import, its counts line added on Compose;
- Join activity, with Decline moving beside the inviter's row;
- the stewardship application.

**The two hand-built bar copies** (the event form, the import) go, in favour of the shared bar.

**A new `PublishesNew` contract** in `:app-common-api` sits beside `SavesChanges`, so both UIs draw a create form's bar from Kotlin's lines.

**DESIGN.md:**
- lists the bar's users;
- writes down the sheet header rule (Cancel leading, confirm trailing) that Report, Propose a name and the other sheets already follow;
- adds the matching Don't.

**Guard:** a detekt rule, `NoSaveInTopBar`, flags a save, submit or publish action in a Compose top bar.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/card-pages`: forms commit from one bar, sheets from their header, the activity form's bar lines, and edit forms ask before dropping changes.
- `ui/settings-layout`: the zone forms save from the save bar on every platform.
- `profile/profile-page`: Edit profile's save bar.
- `feed/activity-invites`: Join in the bar, Decline beside the inviter.
- `clubs/trail-stewards`: the application's bar.

## Impact

- **Compose:**
  - UIs: `ZonesUi`, `SportZonesUi`, `EditProfileUi`, `RecordUi`, `ManualActivityUi`, `ImportActivityUi`, `ImportBatchParts`, `ClubEventEditUi`, `StewardshipApplicationUi`, `AcceptInviteUi`.
  - Their presenters and `-api` states.
  - Shared parts: `:app-common-api` (`PublishesNew`, `ActivityFormTexts.publishLine`), `:app-common-ui` (bar overloads) and `:detekt-rules`.
- **iOS:**
  - Views: `ZonesView`, `SportZonesView`, `EditProfileView`, `RecordView`, `ManualActivityView`, `ImportActivityView`, `ImportBatchSections`, `AcceptInviteView`, `ClubStewardshipViews`.
  - `Design/SaveBar.swift`.
- **Also:** fixtures, screenshot references, iOS snapshots and DESIGN.md.

Behaviour is unchanged apart from where commit actions sit, what the bar says, and the discard question on three edit forms. This is the first change in the critique's "patterns first" plan.
