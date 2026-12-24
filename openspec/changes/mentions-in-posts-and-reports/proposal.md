# Proposal

## Why

Once comments can mention people and places and the Inbox says so, the longer texts are where mentions are missed most: "Great lap with @bob on Wiggly Woods" belongs in the activity itself. This change carries mentions to everything else an athlete writes outside clubs.

Depends on `mentions-in-comments` and `inbox-mentions-and-replies`.

## What Changes

- **Mentions in more texts:** an activity's description, a post's text (a name proposal's or a quote's), the bio, and the note on a trail report and on a crag or water spot report. The picker, the links and the rule for who may be mentioned are those of `feed/mentions`.
- **A description follows its activity.** Its mentions are stored with it at the activity's own visibility and move with it when that changes. They reach only people who may see the activity.
- **Trail, crag and water spot reports are public**, so their mentions are too. A note alone still isn't a report: it needs a tag or a photo as today.
- **Links where text is whole, colour where it is cut.** A mention is a link on an activity's page, in a post, a bio and an open report. In a feed card's two lines it is only coloured, so the card stays one target, and one cut in half reads as plain text.
- **They reach the Inbox** as mentions in comments do, showing the words around the athlete's name rather than the start of a long text. A mention added by an edit counts from when it was added, and editing the rest of a text doesn't announce anyone twice.
- **A crag's or water spot's reports get their list**, opened from the Conditions card, a link and the Inbox, with their photos full screen. `sites/crags` promised it and no page showed it (added Dec 24, 2026).
- **Older and other apps' text is untouched.** Text imported from a file or another service is never searched for names to link.

Crag and water spot reports are included with trail reports (decided Dec 23, 2026), since they share the same note.

## Design round

Held Dec 23, 2026. All recommended options were chosen: names in a feed card are coloured and not links (1A), the list opens just above the keyboard in every form (2A), someone who won't see a mention is named under the description and again where the audience is chosen (3B), right after @ only what belongs to a saved activity is suggested (4A), and the Inbox shows the words around the athlete's name (5A). The brief is `.impeccable/surfaces/ivitytracker-app-ui-activityformfields-kt-dfb29e1d.md`.

The specs, design and tasks are written once `inbox-mentions-and-replies` is archived, since they change its specs.

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `feed/mentions`: the texts that may hold mentions, shortened text, and mentions added by an edit.
- `feed/activity-text`: an activity's description may carry mentions, kept within its limit when it is cut.
- `feed/posts` and `feed/quote-posts`: a post's text may carry mentions.
- `profile/profile-page`: the bio may carry mentions.
- `segments/trail-reports`, `sites/crags` and `sites/water-spots`: a report's note may carry mentions.
- `feed/feed-cards`: a description's mentions are coloured on the card.
- `feed/activity-visibility`: choosing who sees an activity says who of those mentioned won't.
- `graph/inbox-updates`: mentions in these texts are listed, with the words around the name, each opening where it was written.

## Impact

- **Lexicons:** optional facets beside each of these texts on `feed.activity`, `feed.post`, `actor.profile`, `feed.trailReport` and `feed.siteReport`, and their views. No new collection, so no new sign-in.
- **AppView:** the indexer keeps each text's mentions; views that serve a whole record must filter its facets too, so a mention that isn't allowed isn't served as one.
- **Suggestions:** an activity that isn't saved yet has no trails or people to suggest, and its position is never sent to look for them.
- **Clients:** the shared activity form fields, the post and report composers and Edit profile, in Compose and SwiftUI. A form that rewrites a record must keep the mentions it didn't touch, offline edits in the outbox included.
- **Not copied elsewhere:** the design checks that the shared `space.for-my.activity` copy and a Bluesky post of an activity take the text alone.

## Later work (not in this change)

- Gear notes, photo descriptions, goal and pause notes, and an organization's about.
