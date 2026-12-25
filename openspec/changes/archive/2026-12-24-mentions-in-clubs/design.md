# Design

## Context

See proposal.md for why, and the surface brief (`.impeccable/surfaces/vitytracker-app-club-clubdiscussionsui-kt-fb5a5604.md`) for how it looks. What shapes the approach:

- `servedMentions` and `MentionRule` (`api/Mentions.kt`) judge every text by its writer and whom it names. Neither knows where a text is, and nothing about a reader decides more than whether the account may be shown to them.
- A thread's record already has `facets`, which the AppView stores and serves as written (`ClubDiscussionViews.facetsWithin`). A comment on a thread stores its facets and serves none. No client writes or draws either.
- A club's description is in `org.atgrp.about`, in the group's `meta` space. It isn't ours to add to, any Atmosphere app may rewrite it, and it and our `club.profile` reach the AppView in either order. `ClubRepository.saveProfile` writes the profile first, then the about, and puts the profile back when the about is refused.
- `inbox_items` holds candidates by reader, and `api/Inbox.kt` asks `admitsMentionBy` of them before anything is joined. That rule sees the writer and not the club.
- Who is in a club is known to its members. To anyone else the AppView tells only of members who chose to be listed, while the club shows them.

## Goals / Non-Goals

**Goals:**
- One rule still decides every mention. Clubs add a reason to admit one, beside the policy, and not a second path.
- Nothing the app serves tells a non-member who is in a club.
- No new collection, method or permission, so nobody signs in again, as themselves or as a club.

**Non-Goals:**
- Mentions in club rules, events, trail updates and goals, mentioning everyone at once, and mentioning a club.
- Editing a thread, which the app doesn't offer.
- Hiding a club record's contents from someone who reads it at its host (see Risks).

## Decisions

### D1. The rule learns which club a text is in

`WrittenText` gains `club`, the club whose thread, comment or description it is, or null. `MentionRule.admits(writer, account, club)` is then, blocks first as today:

| Text | Admits |
|---|---|
| Anywhere else | the account's policy, as today |
| A thread, or a comment on one | both are confirmed members of `club`, or the account's policy |
| A club's description (`writer == club`) | the account is a confirmed member of `club`, or its policy is `public` |

Membership is `confirmedMember()`, the one rule for it, so a ban counts at once. It is read with one more query for a page, and only when a text on it has a club.

A club as writer is never admitted by `followers` or `mutuals`, even if its account follows someone. That way a link shown to a non-member (D3) can only mean Public or listed.

*Alternative:* a rule of its own for clubs. Blocks, unshown accounts and malformed ranges would then be decided twice.

### D2. A description's facets sit in the profile, with a hash of their words

`club.profile` gains two optional fields:

- `descriptionFacets`, at most 20 `app.bsky.richtext.facet`, named as in `mentions-in-posts-and-reports`.
- `descriptionSha256`, the SHA-256 of the description's UTF-8 bytes in lower-case hex, which `sha256Hex` in `:core-atproto` already makes on every target. Written only with facets.

A facet counts only while the hash matches the description as held. The AppView stores both fields on `clubs` and compares when it serves; Edit club compares when it opens. So the two records may arrive, or be left, in any order, and the worst that shows is names without links.

*Alternatives:*
- *Check that a facet covers `@` and a handle.* A place has no such sign, and a changed handle would look like a mismatch.
- *A strongRef to the about.* A new photo or name changes its CID, and the client would need the CID before it writes.
- *A copy of the words.* It works, and would keep words that another app had taken out of the description.

### D3. What a non-member is served

`clubView` gains `descriptionFacets`. For a confirmed member it is what D1 admits. For anyone else a person's mention is served only when:

- the account's policy is `public`, or it is an organization that never chose, or
- `showsListed(row, viewer)` holds, and the account is a confirmed member with a row in `ClubPrefsListed` for this club.

Both are asked in one place, next to `listedOnly`, so the description and the member list can't disagree. Neither answer says why a name is plain. A viewer who isn't shown the club at all is served no description, as today.

### D4. Threads and their comments

`threadViews` and `commentViews` go through `servedMentions` with the thread's club, in place of `facetsWithin` and of the empty map. The list's 280 graphemes are cut first, so a mention the cut runs through is left out by the range check. A thread the club took down serves no text and so no facets. Links and hashtags another app wrote in a thread, served today and drawn by nobody, are no longer served, as in every other text; the lexicon's description of `facets` says mentions from now on.

### D5. Suggestions in a club

`getMentionSuggestions` changes in ways that leave today's calls as they are:

- `subject` may be a `club.thread`, for a comment on it. It answers `NotFound` to anyone who may not read it, as if it didn't exist.
- `club` and `clubText` (`thread` or `description`) ask for a text that has no record yet. `thread` needs a club whose discussions the caller may read. `description` needs a club the caller owns or administers; without `club`, it is Create club's.
- `person` gains `notMember`, set on someone outside the club in a thread, and `role` gains `owner`, `admin`, `moderator` and `member`. The first that holds is given: author, commenter, then the role in the club. A group role the app doesn't know, or several, reads as the highest it knows.

`within` is left out for a club's texts, so the client has nothing to say about who won't see one. `refusedBy` is left out too: in a thread the only reason is `notMember`.

A letter searches with the prefix match in use now, over members, then over everyone else: at most 4 and 2 in a thread, and in a description 4 of members and then Public accounts together. Members are a subquery of the search and never read whole. Places are found by name alone, with no `onSubject` and no distance.

*Alternative:* pass the club as `subject`. It isn't an AT-URI of a record, and it couldn't say which of the two texts is written.

### D6. In a description, only those who can be named

A person who can't be mentioned is listed dimmed elsewhere. In a club's description they aren't listed, as the brief has it: a manager can see who the members are, so there is nothing to explain that the member list doesn't. The order puts members first, but the rows look the same whatever a member chose about being listed, since that is theirs to tell.

### D7. Inbox rows know their club

`inbox_items` gains `club_did`, null outside clubs, and `text_kind` gains `thread` and `clubAbout`. `V143` adds the column and fills it for the rows of comments on threads there already. It also adds `clubs.profile_created_at`, filled with `created_at` for the clubs held by then: null means the AppView holds no profile of the club's, which is how a club it has just found is told from an edit.

- **Admitting.** `admitsMentionBy` also admits a row whose `club_did` is one of the reader's clubs and whose writer is that club or a confirmed member of it. It stays a condition on `inbox_items` alone with a subquery, so the candidates are still bounded before any join.
- **Threads.** Rows are written with the thread and go with it. A thread is read by `threadsShownTo`, and only while the club hasn't taken it down.
- **Comments on threads.** Their rows are written today. The list passes over their mentions (`offClubs`); that condition goes for mentions and stays for `own`, since a thread's author has the club's own count.
- **Descriptions.** One text, `at://<club>/app.activitytracker.club.profile/self`, whose writer is the club. Rows are written when either record arrives. While the hash doesn't match, the rows that exist are left alone and none are added: a save changes the two records one after the other, and taking rows out between them would announce everyone again. The list leaves them out for that moment because nothing is served then. A name newly added to a club the AppView already held is placed at the time it arrives. A club first held now places its mentions by the 7-day rule, from the profile's `createdAt`.
- **Reading a description.** The reader is served the club (`shownClubRow`, `seesClub`), hasn't muted its account, and D1 admits the mention.

### D8. The Inbox item, and apps that don't know it

A thread's mention is a `text` with the `discussionSubject` that comments there have. A description's is a `text` whose `author` is the club's account and whose subject is a new `clubSubject` (the club's DID and name).

An app from `mentions-in-posts-and-reports` reads `text` but would open neither. Both are listed and counted only for a client that sends the new feature `club-mentions`, as `text-mentions` works today. A mention in a comment on a thread is an item every app can show, so it needs no feature.

`ClubScreen` gains the tab to open on, and its link gains `/about`. It is used when a member opens the club from the Inbox, since a member's club page opens on Feed.

### D9. Saving

- **A thread:** `postThread` takes the text with its facets through `publishedText`, which moves them when it trims. The pending view holds them, so the thread shows its links at once. The sheet's composer is the one other forms use, over a `suggest` of its own, and keeps its mentions when the post is refused.
- **A comment on a thread:** `CommentActions` gets the composer that activities and posts have. `ActivityRepository.comment` already takes facets for any subject.
- **Edit club:** the form fills the description with the profile's facets when the hash matches. `editedRecords` puts facets and hash in the profile, so `saveProfile`, its undo and its "changed or not" comparison cover them with no new code. Other writes of the profile copy the record held and keep both fields.
- **Create club:** the facets go in the draft's profile, with the hash of the draft's description. The about is written whole right after the host makes the group. A retry of a creation that failed partway writes it again; today it does so only when there is a photo, which loses an edit made in between and would leave the hash not matching.

### D10. The line under the description

It is state the presenter works out from two things: whether the text mentions a person, and the visibility, which in Create club is the form's own and in Edit club the club's. It asks the server nothing about the person, so it can't tell anything about them.

### D11. The setting says so

"Who can mention you" gets a second line, "People in your clubs can always mention you there." Without it the setting would promise something clubs don't keep. It isn't in the brief, and goes in the existing line's style.

### D12. The Inbox row's parts

The row's muted line becomes parts (where, club, time) in place of one text for a discussion, so each UI can cut the title first and keep the rest whole, and can wrap at large text sizes. The words come from `InboxTexts` in both UIs. A screen reader still hears one phrase.

## Risks / Trade-offs

- [A Public or Unlisted club's profile can be read at its host by anyone, without our app] → A mention there names an account. Since the app lets a club mention only members and Public accounts, someone who reads the record and also knows that an account isn't Public can conclude that it was a member when it was written. The app itself never shows this (D3), and the line under the field tells the writer that anyone can read the names. Accepted in the design round for the names; this inference is why it is written out here.
- [A failed save puts back a profile whose names were taken out in the meantime] → If the AppView saw the profile without its mentions before it was put back, those people are told again. It takes a refused write between two records. Accepted.
- [An older build of ours edits a club] → It drops both fields, and the names become plain. No build is released.
- [A member who set Mutuals gets mentions from strangers in a large open club] → That is the decision of Dec 23, 2026. They can mute or block a person, or leave, and the setting now says so (D11).
- [The rule reads memberships for every page of a thread] → One query for each page, over `club_members`' primary key. Measured with the Inbox (task 4.6).

## Migration Plan

1. Deploy the AppView with `V143`, the new fields and the wider query. Older clients see no change, except that a mention in a comment on a thread, which no client writes yet, would show.
2. Publish the changed lexicons.
3. Release the clients.

To roll back, release clients without the fields. An AppView from before this can run on `V143`: it ignores the column, and passes over the two new kinds of text as it does any kind it doesn't know. That is checked in task 4.5.

## Open Questions

None that change what is built. Decided here and worth a look when reviewing:

- Someone a club can't name isn't listed while its description is written, not even dimmed (D6).
- The setting gains a line about clubs (D11).
- What a stranger could conclude from a club's record at its host (the first risk).
