# Design

## Context

See proposal.md for why, and the surface brief (`.impeccable/surfaces/ivitytracker-app-ui-activityformfields-kt-dfb29e1d.md`) for how it looks. What shapes the approach:

- `servedMentions` (`api/Mentions.kt`) already judges a batch of texts by any key, in a fixed number of queries. It is the one rule, and nothing in it is about comments.
- An activity's record is stored whole and served whole, as `activityView.record`. The client compares that record with the one it just wrote to know when the AppView has caught up (`LocalRewrites`), and Edit fills its form from it. Every other text here is a column served as a field of its view.
- Text is trimmed and cut on its way in: by the client (`publishedDescription`), and again by the AppView for posts, reports and descriptions. A facet counts bytes, so each of those can move it off its words.
- An Inbox row names a comment. `api/Inbox.kt` joins every candidate to `comments`, and `listNotifications#item` requires a `comment`.
- A post or an activity can move between the repo and a tier space under one URI. A comment never does.
- `getMentionSuggestions` requires a subject, and `rememberMentionComposer` starts with no mentions, since a comment is never edited.

## Goals / Non-Goals

**Goals:**
- One rule and one composer for every text. Nothing about who may be mentioned is written twice.
- An edit never loses a mention the athlete didn't touch, whether or not it is a link at that moment.
- No new collection, method or permission, so nobody signs in again.

**Non-Goals:**
- Mentions in clubs (`mentions-in-clubs`), and in gear notes, photo descriptions, goal and pause notes or an organization's about.
- Finding names in text nobody picked them in.
- Telling someone about a mention outside the app.

## Decisions

### D1. Facets beside each text, under Bluesky's names

| Record | Text | New optional field |
|---|---|---|
| `feed.activity` | `description` | `descriptionFacets` |
| `actor.profile` | `description` | `descriptionFacets` |
| `feed.post` | `text` | `facets` |
| `feed.trailReport`, `feed.siteReport` | `note` | `noteFacets` |

Each is an array of at most 20 `app.bsky.richtext.facet`, as on `feed.comment`. `descriptionFacets` is what Bluesky's own feed generators and lists call theirs. The views gain the same field under the same name. A text without mentions is written without it.

`descriptionFacets` joins `DetailCategory.CORE_RECORD_FIELDS`: it sits at the activity's own tier with the description, so it moves when the activity does and needs nothing of its own.

### D2. One function trims and cuts a text with its facets

It goes in `:core-lexicon`'s `app/Mentions.kt`, where both sides reach it: a text and its facets in, both trimmed and cut to a limit out, each facet moved with its words, and one the cut runs through left out. `publishedDescription` and the clients' other writes go through it. So do the AppView's indexers of descriptions, posts, notes and bios, in place of their own trimming.

*Alternative:* trim only the text and let the range check drop what no longer fits. A facet two bytes off is still a sound range, so it would link the wrong words.

### D3. The record as stored goes to its author; everyone draws the view's field

`activityView` gains `descriptionFacets`, judged by `servedMentions` for the reader, and every client draws that. Inside `record`, `descriptionFacets` stays as stored for the activity's author alone and is taken out for anyone else, so a whole record never carries a mention its reader isn't served.

The author needs the stored ones:

- Edit fills its form from the served record. A mention of Bob stays in the form while his setting refuses it, is saved again with the text, and is a link once he allows it.
- `LocalRewrites` compares the served record with the one just written. With filtered facets inside it the two would never match, and the overlay would hide later changes for the rest of the session.

It tells the author nothing they can't read in their own PDS. Only `hydrate` serves an activity's record (a combined activity's members and import cards serve none), so the rule sits there, in `ActivityRecord.servedTo`. A moderator reads as anyone else does: which names are links is left out of what makes a Public activity need a report. A test walks every query that serves a record and checks for a facet the reader isn't served.

While a rewrite is laid over a view, the view's field comes from the rewritten record. A profile is served field by field: its last sent save keeps the AppView's facets once the text matches, so the overlay can go there too.

*Alternatives:* filter inside the record, which breaks both cases above. Serve the stored ones in `viewer`: one more field that says the same thing.

### D4. Where the AppView keeps them, with no backfill

`V142` adds `facets` to `posts`, `trail_reports` and `site_reports`, `description_facets` to `actors`, and D5's columns. The facets are nullable. An activity's are in its stored record. No text written before this holds a mention of ours, so there is nothing to fill in.

A profile's facets are written and cleared with its description in `writeProfile`. A shared activity from another app (`space.for-my.activity`) has no such field and gets none.

### D5. Inbox rows for texts

`inbox_items` gains `text_kind` (`comment` by default, else `activity`, `post`, `trailReport`, `siteReport`, `bio`). For a text, `uri` is the record's own and `mentions` is the one flag set. The indexer writes the rows with the text, for each account it names except its writer.

**Place.** An account already listed for that text keeps its `sort_at`. One that is new to a text the AppView already held gets the time of the edit. When the text itself is new to the AppView, it is the comments' rule: now, or when it was written if that is over 7 days ago. A name taken out and put back later is a new mention.

**Moving between tiers.** The rows belong to the URI and not to one copy of the record. They go only when the last copy does, and a waiting copy that takes over (`takeShadow`) finds them there. So a visibility change announces nobody twice.

**Combined activities.** A new combined activity takes a member's description, mentions included, under a new URI. An account already listed for one of its members takes that member's place, the latest when several name them. Only what feeds show is listed (`shownInFeeds`), so the member's own item gives way to the combined one.

**Reading.** `Listing` keeps its bounded candidates and judges comments with the statement it has. The other texts are read from the same 300, then 2,000 newest rows, and judged with one statement for each kind among them (`readableTexts`), so merging the two by place and taking a page repeats and skips nothing. An Inbox that holds none of them pays for the one read that says so. Who may read each text is the rule its own page uses:

| Text | Rule |
|---|---|
| Description | `feedRows` |
| Post | `postRows` |
| Reports | `reportsListedTo` and `siteReportsListedTo`, with the place served |
| Bio | `recordListedTo` on the profile record, so a label on it counts too |

Each also leaves out writers the athlete mutes, and the mention has to be admitted now (`admitsMentionBy`, unchanged).

*Alternative:* one statement over comments and five more tables. Its plan already takes 115 ms to make, and every reader would pay for joins that few of them need.

### D6. The Inbox item, and apps that don't know it

`listNotifications#item` gains `text`: the writer, the words, their served facets and the labels on the text's record. `comment` becomes optional, and an item has exactly one of the two. `subject` says where the text is: `activitySubject` and `postSubject` as they are, `reportSubject` (the report, its place and the place's name) and `profileSubject` (whose bio).

An app that requires `comment` would fail to read the whole page. So these items are listed and counted only for a client that sends the feature `text-mentions` in `Activitytracker-Features`, the way shared activities are. The list and the count read the same header, so they still agree.

The whole text is served, as a comment's is. The words around the name are cut in shared Kotlin (`MentionText.around`), so both UIs show the same ones: from about 40 characters before the athlete's own first mention, back to the start of a word, with an ellipsis if that isn't the start of the text. A start of 12 characters or fewer stays: an ellipsis would save nothing.

### D7. Suggestions without a conversation

`getMentionSuggestions` changes in three ways, all of which leave today's calls as they are:

- **`subject` is optional.** Without one there is no conversation, no `onSubject` and no distance. `within` is then judged against the caller, who is the author. Asked with neither a subject nor `q`, it answers with nothing. A form never sends a position.
- **`mentioned`**, up to 20 DIDs, asks for those accounts alone, each with its `within`. It is how a form opened on saved text knows who won't see it. An account the caller isn't shown is absent.
- **The role `partner`**, for someone paired with an activity of the caller's own, as `partnersOf` shows them to the caller. On their own activity it applies in the description and in comments alike, before the commenters. The words are "Rode with you", in the sport's own verb.

Edit passes its activity. An activity still waiting to upload answers `NotFound`, and the composer then asks without a subject.

*Alternative:* a query of its own for `mentioned`. A new method isn't in the permission set older sessions hold, so everyone would sign in again.

### D8. The composer, started from saved text

`rememberMentionComposer` takes the text's saved mentions once, when the form is filled, through `restore`. After that it is the comments' composer: it moves mentions with the text and drops one whose letters change. Every write takes `written()`, trimmed, as text and facets together:

- **Activities:** `ActivityDraft` and `ActivityEdit` carry facets beside the description. Whatever copies the description copies both or neither (`ActivityCombiner`, `keptFrom`).
- **Profile:** the save sends `description` and `descriptionFacets` as a pair when either changed, so a merge onto a record another device changed can't join one's text to the other's ranges.
- **Posts:** `PostShare` and `QuotePosts` carry facets. Changing who sees a post reads the record, so it keeps them.
- **Reports:** removing a photo already copies the record.

A pick counts as typing. All these fields take text past their limit, show the counter in the error colour and hold Save back (`feed/activity-text`), so a pick that goes past the limit does that too. The brief says "refused like any other typing", and no field here refuses typing; its line is corrected.

A save that changes the text and who sees it is two steps: the rewrite, then the move. The move showed the activity as it was before the rewrite, so the old words stayed on screen and the next edit started from them. It now starts from the record as last rewritten (`LocalRewrites.current`).

### D9. The list in a form

**Phones.** The page or sheet hosts the list, not the field. The host sits at the foot of the page's content, over the save bar and above the keyboard, as wide as the form's cards. The field asks to be brought into view with the list's height below the cursor's line, so the form scrolls and nothing in it changes size. `UnderMentionList` keeps the comments' bar as it is. Both draw the same card.

**Desktop and web.** The list hangs from the field, below it, or above it when there is no room below, with the comments' keys (`MentionKeys`).

**iOS.** The fields become `CursorTextField`, as the comments' is, and the form takes `mentionList` at its foot. Proved on Dec 24, 2026 in a page and a sheet, upright and on their side, on an iPhone SE with iOS 18.4 and an iPhone 17 with iOS 26.0:

- The field needs a form of its own: from 3 to 12 lines, and Return makes a new line instead of closing the keyboard.
- While the list is open, the form's foot gets clear room as tall as the list less the save bar, so its last rows can scroll above the list. The bar stays where it is, under the list.
- SwiftUI doesn't follow the cursor of a text view inside a `Form`. The field scrolls the form itself when the text, the cursor, the list's top or its own inner scrolling changes: until the line is 8 points clear of the list, and never so far that the line goes under the title bar.
- With too little height for four and a half rows, the list is as many whole rows as fit, and one on an iPhone SE on its side.

A page's column scrolls under its save bar and the keyboard, so the scroller took a field hidden there for a visible one, and an @ could be typed without being seen. `ReadableScrollColumn` now asks for what is written in with as much around it as its bars hide (`staysClearOfBars`), in every form, whether or not it takes mentions.

### D10. Links, colour and cuts

`mentionString` and `MentionedText` draw both forms already. New is leaving a mention plain when the cut runs through it. In Compose the text's layout says where the last visible line ends, and a mention past that loses its colour. SwiftUI says so too, since iOS 18: each mention is marked with a `TextAttribute`, and `Text.LayoutKey` gives the runs as they were laid out, the ellipsis as the last one, at the first character left out. The cut runs through a mention on the last line when the ellipsis comes fewer characters after the mention's start than the mention is long. Positions start again at each line break in the text, so they are only compared within the mention's own paragraph.

Proved on Dec 24, 2026 on iOS 18.4 and 26.0 over 11 texts, five text sizes and four widths, with emoji, accents, blank lines, Japanese and Arabic. *TextKit*, the first plan, put the cut elsewhere than SwiftUI drew it in 25 of the 220.

A plain mention is narrower than a semibold one, so deciding from the text as shown could go back and forth. The decision is made on a hidden copy with every mention styled, laid out in the same space.

The newest note on a Conditions card is coloured and not linked, whole or not: the card opens the reports list. A quoted post's text is the same, since its tile opens the post.

### D11. Who won't see it, in two places

`MentionTexts.unseen` gives the line under the field, with the audience the form has chosen now. A second text, for under the choices of who sees the activity, says it from there: "You mention Dana, who won't see it." Both come from the picked or looked-up people's `within`, never from a block, and both are state the presenter works out once. Posts' and quotes' sheets have the line under the field alone. A quote says nothing about who can't see the post it quotes. Bios and reports have neither.

When the lookup in D7 fails or the device is offline, nothing is said.

### D12. Opening a text from the Inbox

A description opens its activity, a post its page and a bio its profile. A report opens the list it is in, with that report open: `TrailReportsScreen` and `SiteReportsScreen` take an optional report, which their links carry. The presenter reads pages until it is listed. If it isn't there, the page opens as usual.

`SiteReportsScreen` is new. `sites/crags` already promised a crag's list of reports, and `feed.getSiteReports` and `SiteReports.reportsPaged` served it, but no page showed it (found while building this change; decided Dec 24, 2026 to build it here). It is the trail reports page over another source: the same state, rows, sections, menu and UI on every platform, with a crag's or spot's own tags and a spot's water temperature among them. Its link is the site's with `/reports`, as a segment's is. The card's title opens it once there is a report to list.

Its photos open full screen in the trail photo viewer's page, over a presenter that reads them from the same list (`SiteReportPhotosScreen`), so the card's photos and See all, which did nothing until now, open there too. The viewer offers See report, and no See segment. A site report's photos can't be removed one at a time, so the viewer's own offers no menu.

### D13. Copies take the words alone

`FormyProjection` writes a `space.for-my.activity` from the description's text, and a Bluesky post takes its card from the link preview, which is text. Neither has a place for our facets, and a mention in either would name someone to another app's readers under rules that aren't ours. No code changes; a test for each holds it.

## Risks / Trade-offs

- [A whole record leaks a mention its reader isn't served] → One function builds activities from records, and a test covers every query that serves one (D3).
- [Another app, or an older build of ours, rewrites a text and leaves its facets as they were] → The facets could then cover other words. Ranges that don't fit are left out, but one that fits can't be told from a sound one. The app isn't released, so only other apps and our own old builds can do it. Accepted.
- [A move's delete reaches the AppView before its write does] → The rows go and come back, and for an activity under 7 days old the mention could be new again. Clients write the new copy first, so it takes two streams arriving out of order. Accepted.
- [The Inbox's read gets heavier] → A second bounded statement, run only when there is something for it. Measured on Postgres like the first, for 50,000 rows of both kinds.
- [Everyone in a long group description gets an Inbox item] → That is the point, twenty at most, and each can narrow who may mention them.
- [`UITextView` inside a SwiftUI `Form`] → Proved before anything was built on it (D9).

## Migration Plan

1. Deploy the AppView with `V142`, the new fields, the wider suggestions query and the Inbox's texts. Older clients see no change: they send no feature and ignore the new fields.
2. Publish the changed lexicons.
3. Release the clients.

To roll back, release clients without the fields. Facets already in records stay and are ignored. An AppView from before this can run on `V142`: its list joins every row to a comment, so it passes over those of texts.

## Open Questions

None. Decided here and worth a look when reviewing:

- On the athlete's own activity, right after @ also suggests the people on it in comments, not only in the description (D7).
- The newest note on a Conditions card is coloured, not linked (D10).
- A pick can take a text past its limit, as typing can (D8).
