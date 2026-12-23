# Proposal

## Why

Clubs are where people most need to call on each other ("@bob, can you lead Saturday?"), but clubmates often don't follow each other, so the default of Mutuals would leave most of those mentions as plain text. `add-club-discussions` left mentions to later work. This change adds them with a rule that fits clubs.

Depends on `mentions-in-comments` and `inbox-mentions-and-replies`.

## What Changes

- **Mentions in club threads, their comments and the club's description**, with the picker, links and Inbox items of the earlier changes. In a club, the picker offers its members first.
- **Clubmates can mention each other inside their club** (decided Dec 23, 2026). A confirmed member may be mentioned by another confirmed member in that club's threads and comments, and by the club in its description, whatever they chose for who can mention them. Outside the club their choice applies as usual. Blocks and mutes apply everywhere. When either leaves or is banned, the athlete's own choice decides again.
- **A description never reveals a member.** A club's description may be read by people who can't see who its members are. For a viewer who isn't a confirmed member, a person mentioned there is a link only if they allow mentions from Public, or if the club shows its members and they chose to be listed. Otherwise it is plain text, with nothing to tell the two apart.
- **Only members hear.** A mention in a thread or its comments reaches the Inbox only while the person mentioned may read that club's discussions.
- **The club speaks for itself.** A mention in the description comes from the club, not from the manager who wrote it.

## Design round

A small one, due when this change is proposed in full, before its specs are written (Impeccable). It settles:

- the picker's order in a club, and how it says someone isn't a member
- the Inbox row for a mention made by a club, and for one in a thread
- mentions in the club header's shortened description
- what a manager is told, when mentioning a member in a description others can read

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `feed/mentions`: club threads, their comments and club descriptions may hold mentions.
- `graph/mention-policy`: confirmed clubmates, and the club itself, may mention a member inside that club.
- `clubs/club-discussions`: threads and their comments carry mentions, in the compose sheet, the list and the thread page.
- `clubs/club-page`: the description's mentions, in the header and in the club's settings.
- `clubs/club-records`: where a description's mentions are kept.
- `graph/inbox-updates`: mentions in a club are listed, only to those who may read them.

## Impact

- **Lexicons:** `club.thread` already has facets, which no client writes or draws yet; its description names links and tags only. The club's description is in `org.atgrp.about`, to which the app may add no field (`clubs/club-records`), so its mentions go in our `club.profile` beside it. If another app then changes the description, a mention that no longer matches its words reads as plain text.
- **Two records, one save:** a club's settings already save the description and the rest in separate records; the design says what shows when only one is written.
- **Public data:** a Public club's profile can be read by anyone, so a member's DID in a description's mention can be too, as their name in the text would be. Hiding the link governs this app only; the design round decides what the manager is told.
- **AppView:** the clubmates rule read from `club_members` when served, and the description's mentions filtered per viewer; `privacy-model.md`.
- **Clients:** the thread compose sheet, thread and comment text, and the club's page and settings, in Compose and SwiftUI.

## Later work (not in this change)

- Mentioning everyone in a club at once, or its organizers.
- Club rules, events and trail updates.
- Mentioning a club itself.
