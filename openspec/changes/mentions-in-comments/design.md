# Design

## Context

See proposal.md for why, and the comments surface brief (`.impeccable/surfaces/itytracker-app-interactions-commentsui-kt-fbb439f1.md`) for how it looks. What shapes the approach:

- `app.bsky.richtext.facet` is modelled in `:core-lexicon-atproto` (`RichTextFacet`, the open union `FacetFeature`). That module may not name `app.activitytracker` (dev/module-boundaries), so a feature of ours reads there as `FacetFeature.Unknown`. Only `club.thread` has a `facets` field, served through `facetsWithin`; no client writes or draws one.
- A comment is a `feed.comment` in the commenter's repo, or in their `interactions` space when its audience isn't public. The AppView keeps one `comments` row each and builds every view in `commentViews`. Comments can't be edited.
- Follows are judged by `effectiveFollow()`, blocks by `blocked()`, and whether an account is shown by `accountShownTo()`. The app's own blocks are private: they live in the `interactions` space.
- `CommentActions.send` clears the draft and puts it back if the send is refused; `ActivityRepository.comment` trims the text; `LocalComments` shows a sent comment until the AppView lists it.
- The shared `TextFieldState` is Compose's own on Android, desktop and web. On iOS it holds text alone, and Swift's `TextFieldModel` writes it.
- `rememberSignedOutSetting` is the nearest setting: a public field of `actor.profile`, read from the athlete's own record and saved through the outbox with a one-field change.

## Goals / Non-Goals

**Goals:**
- One rule for who may be mentioned, in one place in the AppView, that the later mention changes extend.
- A composer and a drawn text that later forms (descriptions, posts, bios) reuse without knowing about comments.
- No sign-in prompt for anyone, and no change for a comment without mentions.

**Non-Goals:**
- Turning a handle typed by hand into a mention. Only a picked suggestion is one.
- Drawing or serving web link and hashtag facets on comments.
- Rich text editing: a mention is a range over plain text.
- Colouring a mention inside the iOS field while it is being written (D7).

## Decisions

### D1. Saved form: Bluesky's facets, and one feature of ours for a place

`feed.comment` and `feed.defs#commentView` gain an optional `facets`: an array of `app.bsky.richtext.facet`, at most 20. A person is `app.bsky.richtext.facet#mention`. A place is `app.activitytracker.richtext.facet#place`, a new lexicon file with one def holding `uri` (at-uri) of a `feed.path`, `feed.segment` or `feed.site`.

The generated `richtext` namespace goes in `core/lexicon`. A hand-written `app/Mentions.kt` beside it reads and writes the place feature through `FacetFeature.Unknown`, so the upstream module stays free of our names.

*Alternatives:* a `#link` feature with a web address: other apps could open it, but the app's domain isn't settled and every saved comment would carry the wrong one. A field of our own beside `facets`: two range formats for one text. A strong ref for a place: a CID would tie the mention to one version of a record that is edited.

### D2. `actor.profile#mentionPolicy`, public

An optional open enum: `public`, `followers`, `mutuals`. It is public like `followPolicy`, since any reader of a comment has to be able to apply it.

- Absent means Mutuals, or Public for an account with an organization declaration.
- An unknown value reads as Mutuals, for organizations too: the narrowest choice is the safe reading of one we don't understand.
- Choosing any of the three writes it, Mutuals included, so an organization can choose Mutuals and a choice never moves with a later change of default.

`actors.mention_policy` stores the three known values, and `mutuals` for an unknown one; null means absent. The default is worked out when read, so declaring or ending an organization needs no reindex.

*Alternative:* the private `self` space. The AppView could still apply it, but it would need every athlete to sign in again and would hide a rule that others can see the effect of anyway.

### D3. The rule is applied when a comment is read

`api/Mentions.kt` holds it. For a page of comments it gathers every (commenter, mentioned account) pair and every place, answers each kind in a fixed number of queries, and gives back the facets to serve. A person mention is served when all of these hold:

1. The mentioned account is indexed and `accountShownTo(viewer)`.
2. The commenter and the mentioned account are in no block, or are the same account.
3. The policy admits the commenter: `public`; or the commenter effectively follows the account (`followers`); or each effectively follows the other (`mutuals`).

A place mention is served when the record is indexed, `servedTo(viewer)` (`pathServed()` for a path) and not hidden by a `!hide` label. That is when lists show it, which is narrower than its page, since that still opens by its address.

A facet is also dropped when its range is empty, runs past the text as served, splits a UTF-8 character or overlaps an earlier one, or when it holds no feature we serve. The view then has no `facets` rather than an empty list. A refused mention leaves no trace in the view: serving it with a reason would tell a viewer about a private block.

Facets on a club thread's comments are stored and not served until `mentions-in-clubs`.

*Alternative:* deciding at index time and storing the answer. A block, an unfollow or a changed setting would each need every affected comment found and rewritten, and the viewer's half of the rule can't be stored at all.

### D4. One query for the picker

`app.activitytracker.feed.getMentionSuggestions` (`subject`: the activity or post; `q`: optional) returns `people` and `places`, each in display order. `NotFound` when the viewer may not see the subject, like `getComments`.

- **People** (`profileViewBasic`): at most 4 who admit the viewer, then at most 2 who don't, each of those with `refusedBy`, the policy that refuses. `role` is `author` or `commenter` when they are in the conversation.
- **`within`** on a person: the narrowest audience of the subject's author that includes them (`public`, `followers`, `mutuals`). The client compares it with the comment's audience, which it already works out (`commentAudience`), so changing what is being answered needs no new request.
- **Places**: at most 4, each exactly one of `path`, `segment` and `site` in the views the app's place rows draw, with `onSubject` when the activity covered it and `distanceMeters` otherwise when there is something to measure from.

With no `q`, it returns the athlete, the commenters the viewer is shown, and the activity's places. With one character it searches people by prefix and narrows the activity's places; from two characters it also searches places, by reusing the queries behind `searchActors`, `searchPathNames` and `searchSiteNames`. Matches order by how well the name matches, then the conversation or the activity first, then mutuals and follows for people and nearness for places. The viewer, and any account whose handle can't be verified, is left out.

**`within` never speaks of a block.** It is worked out from follow records and approvals alone (`acceptedFollow`), as if no one had blocked anyone. The author's own app block of someone is private, so neither "won't see this" about a visible follower nor a missing `within` may give it away: a person blocked by the author answers exactly as before the block.

**Nearness never speaks of a hidden location.** Distance is measured only from places on the activity that the viewer is shown (`activitySegments`, `usesVisibleTo`). When none is, places order by name and carry no distance.

*Alternatives:* three existing searches from the client, merged there: three requests for each pause in typing, and none can say who refuses the viewer or who can see the comment. Fields on `searchActors`: it would need to know about subjects, and every other caller would pay for it.

The method joins the athlete permission set and `ATHLETE_APPVIEW_METHODS`. A session with `transition:generic` already covers it. One granted an older copy of the set may be refused until its PDS reads the set again or the athlete next signs in; the picker treats that as D5's failure and asks nobody to sign in.

### D5. A mention composer in shared code

`:app-common-presenter` gains `rememberMentionComposer(field, suggest)`, which owns the mentions of one text field. `:app-common-api` holds what it publishes (`MentionPickerState`, its rows and events), and `CommentsState.mentions` carries it, null on a club thread.

- **Mentions are ranges** in UTF-16 units, kept beside the text and moved as it changes: a change is found by comparing the old and new text from both ends, using the cursor to settle a repeated character. A change that touches a mention's inside, or removes part of it, drops that mention and leaves its text. They are saved and restored with the field.
- **What opens the list:** an @ at the start of the text or after a space, a line break or an opening bracket, outside any mention, with the cursor after it on the same line and at most 64 characters between. Spaces are allowed, since places have them. Once text with a space in it has matched nothing, longer text doesn't ask again.
- **Asking:** 200 ms after the last keystroke, latest wins, earlier rows kept while the next load. A failure, offline included, closes the list and says nothing: the comment can still be written.
- **Picking** replaces the @ and what follows it with `@handle` or the place's name, adds a space unless one follows, and records the range.
- **Sending** turns ranges into facets after the text is trimmed, so the byte offsets are those of the text saved. A refused send puts back the text and its mentions. At 20 mentions the list no longer opens.

*Alternative:* finding mentions by parsing the text when it's sent. A place's name has no mark in the text, and two places can share one.

### D6. One text type for drawing

`MentionText` (`:app-common-api`) is a text and its links, each a UTF-16 range and a target (a DID or a place's URI). It is built from the served text and facets, once, in shared code. `CommentView`, `SentComment` and `CommentPreviewRow` give one. Compose draws it as an `AnnotatedString` with link annotations, Swift as an `AttributedString` whose links are caught by an `OpenURLAction`, so neither side touches byte offsets. A shared function turns a target into its screen: `ProfileScreen`, `PathScreen`, `SegmentScreen` or `SiteScreen`.

In the two-line preview the links are coloured and not tappable, since the whole row opens Comments.

### D7. The iOS field reports its cursor, from a `UITextView`

iOS's `TextFieldState` gains the cursor's offset in UTF-16 units, and `:core-textfield` a common way to read it and to replace a range and place the cursor. On iOS a field that asks for its cursor is a `UITextView` behind the same `TextFieldModel`; every other field stays SwiftUI's.

SwiftUI's `TextField(text:selection:)` was tried first (Dec 23, 2026), on iOS 18.4 (the oldest runtime at hand; 18.0 wasn't installed), 26.0 and 27.1, against 27 checks of typing at five speeds, deleting, composing (marked) text, one long insert, moving the cursor and a presenter's replacements, with emoji and accents:

| | 18.4 | 26.0 | 27.1 |
|---|---|---|---|
| SwiftUI, growing | passes | crashes | crashes |
| SwiftUI, one line | 3 wrong | 7 wrong | 9 wrong |
| `UITextView` | passes | passes | passes |

SwiftUI hands over the selection as string indices before the text they belong to, and in that text's own encoding. Reading one against another text is a fatal error in Swift, with no way to ask first. `UITextView` gives a plain UTF-16 range with its text.

The view owns what SwiftUI's field gave for nothing: growing to five lines and then scrolling, focus, the hint, Dynamic Type and Return sending. A comment's text on iOS therefore wraps, as on Android, where it scrolled sideways on one line.

A mention takes its colour on iOS once sent. The `UITextView` could colour it while writing; that waits until the field has proved itself. Compose's field colours it while writing, through an output transformation over the same ranges.

### D8. The setting

`rememberMentionSetting` follows `rememberSignedOutSetting`: read from the athlete's own record with what's queued laid over it, plus whether they have an organization declaration for the default, and saved with a one-field change through the outbox. The row shows once both are known. It is a summary strip with an `AppChoiceList` (iOS `ChoiceList`), and it joins the settings search index.

## Risks / Trade-offs

- [A record can say `@alice.test` and point at someone else] → The link opens a profile page that shows whose it is, and only an account that admits the commenter links at all. Bluesky has the same gap. Comparing the text with the handle would break every mention after a handle change.
- [Mutuals by default means a commenter often finds they can't mention someone] → The list shows the person with the reason rather than nothing.
- [What's typed after @ goes to the AppView] → It is our own AppView, only after an @, and the call log keeps the method alone. `privacy-model.md` says so.
- [A page of comments costs more to serve] → The rule runs only for comments with facets, in a fixed number of queries a page; the read-path test counts them.
- [One-character searches over many names] → Prefix only for people, on the index the sign-in typeahead uses; places wait for two characters.
- [Our own iOS field drifts from the system's] → Only the comment field uses it, behind `AppTextField`, and its look is held by snapshots.
- [A public account's missing link can only mean a block] → When someone takes mentions from everyone and is shown to the reader, a mention of them left as plain text says the writer and they are in a block, one way or the other. The alternative, linking someone who blocked the writer, is worse. A policy narrower than Public hides it.
- [A place on a ride can be named to more people than see the map] → The list offers a commenter what they are shown of the ride, so on a Public ride with a Followers map, a follower can put its trail in a public comment. They could type the name by hand, but the list makes it easier. Open question for the user.
- [Another app reading the public record shows a mention the setting refuses] → Unavoidable for public records; the setting's explanation speaks of this app only.

## Migration Plan

1. The AppView first: a migration adds `comments.facets` and `actors.mention_policy`, both nullable, with no backfill, since no record holds either field yet. Older clients ignore the new view field.
2. Publish the changed lexicons and permission set where the namespace resolves (locally, `publish-lexicons.sh`).
3. Then the clients. A client that is ahead of its AppView gets a failed suggestions call and shows no list.

Rolling back the AppView leaves records with facets it ignores. A comment first indexed while it's rolled back stays without them after it comes forward again, even through a reindex, which skips a comment whose CID hasn't changed; its text still reads right, and editing or resyncing it isn't worth a tool. A profile's policy does come back, since a reindex always writes the profile. Rolling back a client leaves plain text.
