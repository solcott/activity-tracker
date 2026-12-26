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

## What the first tests found

Tested Dec 25, 2026 with a small SwiftUI app drawing mentions as `MentionedText` does, in and out of a `List`.

| | iOS 18.4 | iOS 26.0 | iOS 27.1 |
|---|---|---|---|
| Tap on a mention | opens it | opens it | opens it |
| Long press on a mention | offers Copy, opens nothing | offers Copy, opens nothing | selects a word of it, opens nothing |
| Long press on other words, in a `List` | offers Copy | offers Copy | selects a word, with handles |
| Copy | clipboard is left empty | whole text | not tried in the small app |

On the 18.4 simulator the system fails to save what SwiftUI copies ("Cannot load representation of type com.apple.uikit.attributedstring"), for plain text without a mention too, while a string the app puts there itself is kept. Whether an iPhone on iOS 18 does the same isn't known: there was none to try.

## Migration Plan

Client only, with nothing stored. Reverting the commits undoes it.

### Android (task 1.2)

Tested Dec 25, 2026 on an Android emulator (API 37) with the comments, activity, post and route pages drawn from sample data by a temporary debug activity.

| | Before | After |
|---|---|---|
| Tap on a mention | opens it | opens it |
| Long press on a mention | opens it when the finger lifts | opens nothing, selects nothing |
| Tap or long press on words beside a mention that wraps onto a second line | opens the mention | the words' own: a long press selects the word |
| Long press on a word | selects it, with Copy | the same |
| Drag from inside a long description | scrolls the page | the same |

Compose caused both faults, and `LinkedText` holds both remedies, so written text with mentions must be drawn with it:

- Compose's links have no long press, so the click fires however long the finger was down. `LinkedText` watches for a held touch and ignores the open that ends it. A mouse is left alone.
- Compose widens a link's touch area by its bounding box, which for a wrapped link covers other words (b/522377028, off by default behind `isLinkMinimumTouchTargetSizeZeroEnabled`). `LinkedText` gives its links no extra touch area.

### Screenshots (task 3.4)

18 Compose references of the post page changed, only in the card's four rounded corners: a card that opens clips them twice, and the post is no longer one. On desktop and web an activity's description sits 4dp higher, as it already did on a phone.

### By hand (tasks 6.1 and 6.2)

Finished Dec 26, 2026, on the local stack.

- iOS 26 on the local stack, signed in: a handle, a comment with mentions, a trail's name and a post each copied exactly, and the post pasted into Explore's search. A wrapped mention opened its trail.
- iOS 27.1 on the local stack, signed in: part of a post, an activity's title and a handle copied exactly; a trail's name copied and pasted into Explore's search; a comment's selection dragged across two mentions copied as "noa.test try Willow Creek". A long press on a mention selected it, and a tap opened its profile.
- iOS 27.1 found a bug: under a `safeAreaBar` no text in a `List` can be selected (shown with a list of plain selectable texts in an app of its own), so comments weren't, and a long press between mentions opened one. The composer's bar is now `pageBar(overSelectable: true)`: the bar material in a `safeAreaInset` on iOS 27, as before iOS 26. Club threads use the same composer; they weren't opened by hand.
- Android on the local stack, signed in: a comment's selection across two mentions, part of a post, a trail's name and a handle each copied and pasted into the comment field, nothing opened. A long press on a handle selects it without its @.
- Web in Chrome, signed in: part of a comment across two mentions, a trail's name and a handle each copied and pasted into the comment field; a click on the trail's mention opened it. Signed out: a whole post copied and pasted into the sign-in field.
- Desktop (macOS), signed in: a handle, part of a comment across two mentions, a trail's name and a post each copied with the keyboard and pasted into a field. A click on a mention opened its trail, one on a post's author opened their profile, and one on a feed card's text opened the post.
- TalkBack: a comment read as one item with its links; an activity's title once, as "Ride, Heading"; a post's text on its page with no offer to open it.
- VoiceOver on iOS 27.1, read from its caption panel: a comment as one item with its links; an activity's title once, as "Ride, Heading"; a post's text on its page with no "Button" and no offer to open it. The simulator has VoiceOver, though its settings don't turn it on: `_AXSVoiceOverTouchSetEnabled` in `libAccessibility`, called through `simctl spawn`, does.
- Not by hand: VoiceOver on iOS 26, where only the elements it is given were checked; pasting every text on iOS, where one was pasted on each version and the others' copies were read from the clipboard; and club threads on iOS 27.
