# Proposal

## Why

On a phone, almost nothing an athlete reads can be selected, so a trail name, a handle or a line of a comment has to be typed again to search for it or send it on. Desktop and web let a mouse select most written text, but not a post's, a page's title or a handle.

## What Changes

- **Written text can be selected on every platform**, where it is read in full: an activity's description, a post on its own page, club threads, comments, bios, a club's About, a club event's description and trail report notes.
- **So can the title or name at the top of a page**, and the handle on a profile.
- **Part of a text can be selected** on Android, desktop, web, and iOS 27 and later. On iOS 18 to 26 a long press copies the whole text, which is all the system offers there (decided Dec 25, 2026).
- **What opens when pressed stays as it is**: feed cards, list and Inbox rows, quoted posts and comment previews. So do buttons, labels, section headings and figures.
- **Mentions still open** when tapped inside text that can be selected.
- **A post on its own page is no longer a button.** Pressing it there does nothing today, yet it is announced as something that opens.

## Capabilities

### New Capabilities
- `ui/text-selection`: which text can be selected and copied, how much of it on each platform, and what selection must not get in the way of.

### Modified Capabilities

None. `feed/mentions` already requires a mention to open where a text is shown whole, and that doesn't change.

## Impact

- **Compose:** the `PointerSelectable` wrapper in `:ui-designsystem`, `LinkedText` and `PostCard` in `:app-common-ui`, `PlaceSignView`, and the title blocks of the activity, club, thread, event, profile and gear pages.
- **iOS:** `MentionedText`, `PostCardView`, `PlaceSignView` and the same title blocks.
- **Nothing else:** no lexicon, AppView, permission, stored data or dependency changes.

## Later work (not in this change)

- Selecting part of a text on iOS 18 to 26.
- Selecting across several texts at once, such as a title and its description.
- Figures, splits and leaderboards.
- Club rules and moderation notes.
