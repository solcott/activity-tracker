# Design

## Context

See proposal.md for why. What shapes the approach:

- `PointerSelectable` (`:ui-designsystem`) wraps text in Compose's `SelectionContainer` on desktop and web only. Its comment says a long press on a phone belongs to a row's own menu. No Compose code handles a long press today, and a comment's menu opens from its own button.
- `LinkedText` (`:app-common-ui`) draws most written text through that wrapper. The activity page's `LogbookPanel` uses the wrapper directly. `PostCard` uses neither.
- On iOS, `MentionedText` draws written text in full and `CutMentionedText` draws it cut short. `MentionedText` is also used on cards that open as a whole.
- `PostCard` and `PostCardView` are shared by the feed, profiles, a post's quotes and the post's own page. The whole card is tappable everywhere, though on its own page the presenter ignores `OpenPost`.
- The iOS app supports iOS 18 and later. Local builds and CI use Xcode 27.1.

## Goals / Non-Goals

**Goals:**
- One rule for what can be selected, applied by the shared text components rather than by each screen.
- The system's own selection on each platform, with its own menu and handles.

**Non-Goals:**
- Our own selection menu, or a Copy button beside each text.
- A lint rule that finds text left out.

## Decisions

### D1. The Compose wrapper selects on every platform

`PointerSelectable` becomes `SelectableText`, always a `SelectionContainer`, and its comment gives the new rule: text read in full, never text inside something that opens. `LinkedText` and `LogbookPanel` keep using it, so Android gains selection without a change to each screen.

*Alternative: a `SelectionContainer` around each page.* It would also select labels and button text, and every clickable part would need opting out.

### D2. iOS uses `.textSelection(.enabled)`

[Apple documents](https://developer.apple.com/documentation/swiftui/view/textselection(_:).md) that a long press selects a range on iOS 27 and later, and acts on the whole text on iOS 26 and earlier. The app takes both as they come, with no version check.

*Alternative: our own `UITextView`.* It would select a range on every version, but we would own its links, Dynamic Type, VoiceOver and height for a gap that closes as people update. It stays the fallback if task 1.1 finds that mention links stop opening.

### D3. The caller says when written text is selectable on iOS

`MentionedText` gains `selectable`, off by default. Pages turn it on; cards don't. Tying it to `open` would be wrong, since a feed card's post has links that open but must not select.

### D4. The post card knows when it is on its own page

`PostCard` and `PostCardView` take one flag for it. With it on, the text can be selected and the card isn't tappable and has no "open" action. The author, place, quote and mentions still open. The flag replaces the post card's `showActions` / `showsActions`, which only the post page turns off (activity cards have their own).

*Alternative: keep the card tappable.* A long press would work, but the card would still be announced as a button that does nothing, and a tap meant to clear a selection would land on it.

### D5. Titles are wrapped where each page draws them

Each title is wrapped on its own at its own call site, inside its heading semantics. `PlaceSignView` covers segments, trails and sites at once, because only place pages draw it. A name drawn only in the system's title bar isn't covered.

## Risks / Trade-offs

- **[Mention links stop opening inside selectable text on iOS]** → Tested first, on iOS 18, 26 and 27 (task 1.1). If they do, stop and bring the `UITextView` choice back to the user, since it changes the size of the work.
- **[A long press on a mention opens it, or starts no selection]** → Tested on both phones. Selecting from the words beside it is acceptable; opening on a long press isn't.
- **[Selection gets in the way of scrolling or the back swipe]** → Checked by hand on both phones, in a long comment thread.
- **[Screen readers read a text differently]** → TalkBack and VoiceOver are checked for the text, its links and the heading role before and after.
- **[A place's name cut to its line limit]** → Copying may give the whole name or only what shows. Either is accepted.
- **[Pages with many comments]** → Each comment gets its own `SelectionContainer` on Android, as on desktop and web today. Scrolling is compared before and after.

## Migration Plan

Client only, with nothing stored. Reverting the commits undoes it.
