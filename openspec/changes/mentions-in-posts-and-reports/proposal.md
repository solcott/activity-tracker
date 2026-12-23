# Proposal

## Why

Once comments can mention people and places and the Inbox says so, the longer texts are where mentions are missed most: "Great lap with @bob on Wiggly Woods" belongs in the activity itself. This change carries mentions to everything else an athlete writes outside clubs.

Depends on `mentions-in-comments` and `inbox-mentions-and-replies`.

## What Changes

- **Mentions in more texts:** an activity's description, a post's text (a name proposal's or a quote's), the bio, and the note on a trail report and on a crag or water spot report. The picker, the links and the rule for who may be mentioned are those of `feed/mentions`.
- **A description follows its activity.** Its mentions are stored with it at the activity's own visibility and move with it when that changes. They reach only people who may see the activity.
- **Trail, crag and water spot reports are public**, so their mentions are too. A note alone still isn't a report: it needs a tag or a photo as today.
- **Shortened text keeps its links.** Where a card shows only the start of a text, a mention cut in half reads as plain text.
- **They reach the Inbox** as mentions in comments do. A mention added by an edit counts from when it was added, and editing the rest of a text doesn't announce anyone twice.
- **Older and other apps' text is untouched.** Text imported from a file or another service is never searched for names to link.

Crag and water spot reports are included because they share the trail report's note; only trail reports were asked for.

## Design round

A small one, due when this change is proposed in full, before its specs are written (Impeccable). It settles:

- mentions in a feed card's shortened description, where the whole card already opens the activity
- the picker inside long forms (edit, manual entry, import, Record's finish) and folded strips
- links in the bio on a profile, signed out included

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `feed/mentions`: the texts that may hold mentions, shortened text, and mentions added by an edit.
- `feed/activity-text`: an activity's description may carry mentions, kept within its limit when it is cut.
- `feed/posts` and `feed/quote-posts`: a post's text may carry mentions.
- `profile/profile-page`: the bio may carry mentions.
- `segments/trail-reports`, `sites/crags` and `sites/water-spots`: a report's note may carry mentions.
- `graph/inbox-updates`: mentions in these texts are listed, each opening where it was written.

## Impact

- **Lexicons:** optional facets beside each of these texts on `feed.activity`, `feed.post`, `actor.profile`, `feed.trailReport` and `feed.siteReport`, and their views. No new collection, so no new sign-in.
- **AppView:** the indexer keeps each text's mentions; views that serve a whole record must filter its facets too, so a mention that isn't allowed isn't served as one.
- **Clients:** the shared activity form fields, the post and report composers and Edit profile, in Compose and SwiftUI. A form that rewrites a record must keep the mentions it didn't touch, offline edits in the outbox included.
- **Not copied elsewhere:** the design checks that the shared `space.for-my.activity` copy and a Bluesky post of an activity take the text alone.

## Later work (not in this change)

- Gear notes, photo descriptions, goal and pause notes, and an organization's about.
