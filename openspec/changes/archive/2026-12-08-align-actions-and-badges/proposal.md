# Proposal

## Why

The 2026-12-08 UI critique found three kinds of control that each redesign placed and styled its own way. DESIGN.md has no rule for any of them.

**Create actions** come in five forms:
- An extended FAB: Record on Feed.
- A "+" in the top bar: Gear, Feed's post.
- A filled pill at the top of the content: New event, New thread.
- An outlined button after the list: Create club.
- A text row with "+": New collection, Add a sport, Add items, Mount a component.

**Per-row secondary actions** come in three forms:
- A violet text button: Sensors' Forget, Uploads' Cancel and Send again.
- An outlined pill: Unblock, Remove, Revoke, Invite, Un-ignore.
- A violet link beside a section heading: Invite people, Post to several.

**Badges** mix two meanings in one look:
- **Roles:** Owner, Admin, Moderator, Mutual.
- **States:** Pending, Cancelled, Full, Time changed, Retired.

Both share one grey small badge, so a state doesn't read as a state. Our trails also marks Closed with a solid black pill, against the Sign Colours Mean Difficulty rule.

There is also one main-action miss: Import activity's whole purpose, Choose files, is a small outlined button under a paragraph.

## What Changes

**Create actions** follow one rule, added to DESIGN.md, then applied:
- At most one FAB, for the app's main act: Record.
- A page whose main act is making something leads with one filled button.
- A list that grows inside a card takes the "+" text row.
- A top-bar "+" is used only where the platform expects it.

Planning settles the exact rule against Android and iOS conventions.

**Row actions:** one rule for a row's own action.
- An outlined pill for a reversible action on a person or thing (Unblock, Remove, Invite).
- A text button only inside dense status rows.
- A section-level action as a text button in the section heading's trailing slot.

**Badges** split into two components on both platforms:
- `RoleBadge`: the existing quiet small badge.
- `StatusBadge`: a state that needs noticing, with a notice tint, and the error colour only for a failure.

Our trails' Open and Closed use `StatusBadge`, never trail-sign black.

**Import activity:** Choose files becomes the screen's one filled action, and the formats list becomes the explanation under it.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `ui/card-pages`: create-action and row-action placement, and the badge kinds.
- `clubs/club-page`: Our trails' status marks, and Create club in the Clubs bar.
- `feed/batch-import`: Import activity's main action.
- `clubs/club-events`: event state badges.

## Impact

- **Compose:** `ui/adaptive` (a new `StatusBadge`).
- **iOS:** `Design/` (`MarkBadge` split).
- **Screens:**
  - The UIs listed above: Feed, Gear list, Clubs home, club events and discussions, Sensors, Uploads, Blocked accounts, Add people, Ignored devices, Our trails and Import activity.
  - Their iOS counterparts.
- **Also:** DESIGN.md, fixtures, screenshots and snapshots.

This is the third change in the critique's "patterns first" plan.
