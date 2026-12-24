# Proposal

## Why

Athletes can name each other and the places they ride only as plain text: "@bob" in a comment links to nobody, and a trail's name links to nothing. This is the first of four changes that add mentions (`inbox-mentions-and-replies`, `mentions-in-posts-and-reports` and `mentions-in-clubs` follow). It starts with comments, the smallest place to prove the picker, the saved form and the rule for who may be mentioned.

## What Changes

- **@ in a comment opens a picker.** Typing @ in a comment or reply on an activity or a post offers matching people, trails, segments and sites of every kind. Picking one puts its name in the text as a mention; editing the text around it keeps the mention on its own words, and editing the mention itself drops it.
- **Mentions are links.** A mentioned person opens their profile and a mentioned place its page, on every platform. The text stays as it was written; the link follows the account or the place, so a new handle or a renamed trail doesn't break it. A place that no longer exists reads as plain text.
- **Saved as rich text the network knows.** A comment gains optional facets: Bluesky's own mention for a person (by DID), and a feature of ours for a place, naming its record. No web address is saved for a place, since the app's domain isn't settled. A comment without facets reads as it does today.
- **Athletes choose who can mention them:** Public, Followers or Mutuals, Mutuals by default (decided Dec 23, 2026). Followers means people whose follow of them counts, with the usual note while they don't approve followers. An organization account's default is Public.
- **A mention that isn't allowed is plain text.** The AppView decides when the comment is read, from the setting, the follows and the blocks as they are then, so changing the setting changes older mentions too. The rule is about the author and the person mentioned, whoever is reading.
- **A mention never widens anything.** It gives the person mentioned no access to the comment, the activity or the post. A block between a viewer and the person mentioned, or an account the viewer may not be shown, leaves plain text for that viewer, signed out included.

A comment on a club discussion thread is the same record, but the picker isn't offered there and its mentions stay plain text until `mentions-in-clubs`, which adds the rule for clubmates.

## Design round

Held Dec 23, 2026 (Impeccable); the brief is the comments surface brief in `.impeccable/surfaces/`. Chosen:

- **The picker is one list** right above the field, on every platform: people first, then places, without headings or tabs. On desktop and web Up and Down move, Enter or Tab picks, and Escape closes it; Enter sends only while it is closed.
- **Right after @** it suggests the athlete, the people commenting, and the trails and segments of this activity, as far as the viewer may see them.
- **People who can't be mentioned** are listed after the people who can, dimmed, with the reason ("Only mutuals can mention Dan"), two at most and only once something is typed. Someone in a block with the viewer is never listed.
- **Someone who can't see the comment** can still be mentioned; a line above the field says they won't see it. It comes from the audience and the follows alone, so it never gives away a block.
- **In text** a person reads as `@handle` and a place as its plain name, both as links. A screen reader reads the comment as one passage with each mention a link in it.
- **The setting** is "Who can mention you", under Privacy & sharing after the signed-out switch, opening in place.

## Capabilities

### New Capabilities
- `feed/mentions`: what may be mentioned, how a mention is saved, picked, edited, drawn and opened, and when it reads as plain text.
- `graph/mention-policy`: the athlete's choice of who can mention them, its default, where it is kept and how it is applied.

### Modified Capabilities
- `feed/comments`: a comment or reply may carry mentions, shown at once when sent.
- `ui/settings-layout`: Privacy & sharing gains the setting.
- `dev/ios-swift-interop`: a text field's cursor reaches its presenter, on iOS too.

`feed/posts` is unchanged here: comments on posts follow `feed/comments`.

## Impact

- **Lexicons:** optional `facets` on `feed.comment` and its view; a place feature for facets, in our own namespace; the policy on `actor.profile`, public like `followPolicy`. All are optional fields on records clients already write, so no one has to sign in again (design D4).
- **AppView:** facets stored with comments and filtered when served (allowed, not blocked, inside the text as served); the policy indexed from the profile; a query, `feed.getMentionSuggestions`, behind the picker; `privacy-model.md`.
- **Clients:** the picker, the comment field, and linked text in Compose and SwiftUI. The shared text field state holds only the text on iOS, so the cursor's place has to reach the presenter: spike this first.
- **Public data:** a mention in a Public comment is in a public record. The setting governs this app; another app reading the record may still show the mention.

## Later work (not in this change)

- Mentioning clubs, events, activities or gear.
- Mentioning someone who doesn't use the app.
- A list on a trail's or site's page of where it was mentioned.
- Drawing web links and hashtags.
