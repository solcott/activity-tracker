# Proposal

## Why

Clubs are where people most need to call on each other ("@bob, can you lead Saturday?"), but clubmates often don't follow each other, so the default of Mutuals would leave most of those mentions as plain text. `add-club-discussions` left mentions to later work. This change adds them with a rule that fits clubs.

Builds on `mentions-in-comments`, `inbox-mentions-and-replies` and `mentions-in-posts-and-reports`, all archived.

## What Changes

- **Mentions in club threads, their comments and the club's description**, with the picker, links and Inbox items of the earlier changes. In a thread the picker offers the club's members first, then says of anyone else that they aren't in the club; they can't be picked, since they could never read it.
- **Clubmates can mention each other inside their club** (decided Dec 23, 2026). A confirmed member may be mentioned by another confirmed member in that club's threads and comments, and by the club in its description, whatever they chose for who can mention them. Outside the club their choice applies as usual. Blocks and mutes apply everywhere. When either leaves or is banned, the athlete's own choice decides again.
- **A description never reveals a member.** A club's description may be read by people who can't see who its members are. For a viewer who isn't a confirmed member, a person mentioned there is a link only if they allow mentions from Public, or if the club shows its members and they chose to be listed. Otherwise it is plain text, with nothing to tell the two apart.
- **A manager isn't told either.** Whether a member lets non-members see them is private (`clubs/club-membership`), so what a manager reads while writing the description is the same for every member: that anyone can read the names in it.
- **Only members hear.** A mention in a thread or its comments reaches the Inbox only while the person mentioned may read that club's discussions.
- **The club speaks for itself.** A mention in the description comes from the club, not from the manager who wrote it. Besides its members, a club may mention accounts that let everyone mention them, such as a trail organization it works with.

## Design round

Held Dec 23, 2026. All recommended options were chosen: in a thread, people outside the club are listed last, dimmed and with why (1A), right after @ in a new thread the people who run the club are suggested (2A), one line under the club's description says anyone can read the names in it (3A), the Inbox names the thread and the club (4A), and the list of threads colours names without linking them (5A). A club's description may mention its members and accounts that let everyone mention them. The brief is `.impeccable/surfaces/vitytracker-app-club-clubdiscussionsui-kt-fb5a5604.md`.

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `feed/mentions`: club threads, their comments and club descriptions may hold mentions.
- `graph/mention-policy`: confirmed clubmates, and the club itself, may mention a member inside that club.
- `feed/comments`: a comment on a club thread takes mentions.
- `clubs/club-discussions`: threads and their comments carry mentions, in the compose sheet, the list and the thread page.
- `clubs/club-page`: the description's mentions on the page, where it shows whole, and in Create club and Edit club.
- `clubs/club-records`: where a description's mentions are kept.
- `graph/inbox-updates`: mentions in a club are listed, only to those who may read them.

## Impact

- **Lexicons:** `club.thread` already has facets, which no client writes or draws yet; its description names links and tags only. The suggestions query learns about clubs, and the Inbox gains an item for a club. The club's description is in `org.atgrp.about`, to which the app may add no field (`clubs/club-records`), so its mentions go in our `club.profile` beside it, with a hash of the words they belong to. If another app then changes the description, its names read as plain text.
- **Two records, one save:** a club's settings already save the description and the rest in separate records; when only one is written, the names read as plain text until the save is finished.
- **Public data:** a Public club's profile can be read by anyone, so a member's DID in a description's mention can be too, as their name in the text would be. Hiding the link governs this app only, which is why the line under the description is there. The design's risks say what else such a record can tell.
- **AppView:** a migration (`V143`), the clubmates rule read from `club_members` when served, and the description's mentions filtered per viewer; `privacy-model.md`.
- **Clients:** the thread compose sheet, thread and comment text, and the club's page and settings, the Inbox, and one line in "Who can mention you", in Compose and SwiftUI.

## Later work (not in this change)

- Mentioning everyone in a club at once, or its organizers.
- Club rules, events and trail updates.
- Mentioning a club itself.
