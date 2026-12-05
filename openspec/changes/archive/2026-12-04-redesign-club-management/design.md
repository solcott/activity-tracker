# Design

## Context

Manage club (`ClubSettingsUi` and `ClubSettingsParts`, iOS `ClubSettingsView`) is one long list of `ClubSection`s, in this order:
- Profile (inline name and about fields with their own Save, and a row to Edit profile)
- Access
- Join requests
- Members
- Rules (an inline editor)
- Hand over, and Delete club

What each role sees is settled by `clubs/club-page`: a moderator gets Join requests and Members; an admin gets everything but access, owners and deleting; an owner gets everything. Every change is saved to the club's host at once.

Other screens in this change:
- Create club and Edit club profile share `CreateClubUi` (iOS `CreateClubView`).
- Invite people (`ClubInvitePeopleUi`) is a search of people with an Invite action.
- Settings → Clubs (`ClubsSettingsUi`) is already strips (`clubs/club-feed`).

None of it changes what is saved or who may do what.

## Goals / Non-Goals

**Goals:**
- Manage club laid out as the decision round chose, on every platform.
- Create, Edit profile, Invite people and Settings → Clubs brought into the same vocabulary.

**Non-Goals:**
- Roles, permissions, handing over or deleting: their behaviour stays as specified.
- Moderation (reports, removal with a denylist): `add-club-moderation`.
- Data a request doesn't carry: a join request shows the person, not a message.

## Decisions

### D1. The layout: People | Club
The decision round dealt three structures (seed:e7d1ab23619264ff):
- two views, People | Club
- one page of summary strips
- a hub of rows opening sub-pages

The athlete chose **People | Club**. Strips made a big club's member list one very tall strip. The hub put every change two taps deep.

Manage club ("Manage Lone Peak Riders") switches two views with `AppSegmentedControl` (iOS a segmented `Picker`), following DESIGN.md's "A page's views":
- **People:** the requests and the members, which is the day-to-day work.
- **Club:** what the club is and who may find and join it.

It opens on People. A moderator, who may only manage people, gets People with no control.

*Alternative:* order the one long list by frequency of use. Rejected: it keeps owners scrolling past members to reach access, and moderators past nothing.

### D2. The People view
In order:
1. **Waiting.** While requests wait, a lilac banner with the count ("2 waiting to join"), as the Inbox's, then "Join requests (n)" over one decision card per request. A card holds the person row (`PersonRow`, with its relationship badge) and Decline (outlined) then Approve (filled), as the Inbox's cards. Approving moves the person to Members on the next load. With no requests there's no banner, only a muted line, "No one is waiting to join".
2. **Invites waiting (n).** Pending invites the club sent, each a person row with Revoke (`clubs/club-invites`). The heading carries "Invite people" as its trailing link, which opens Invite people. With no invites, the heading and its link stay, with a muted line.
3. **Members (n).** Person rows in one card, the viewer first ("You"), then owners, admins and moderators, then members by name. Each has its role as a neutral `MarkBadge` (none for a member) and a ⋯ menu holding only what the viewer may do to that member: Make moderator, Make admin, Make owner, Remove role, Remove from club. A large club pages like every list, with a filter field once it passes 20 members.

### D3. The Club view
Summary strips in cards (DESIGN.md's Strips), each saying its value:
- **Profile:** one row, "Lone Peak Riders · Mountain biking · Draper", opening Edit club profile (D5). The inline name and about fields go, so the profile is edited in one place.
- **Access** (owners): "Who can find it" (Public, Unlisted, Private), "Who can join" (Anyone, Approve requests, Invite only), "Show members to anyone" (a switch, offered for Public and Unlisted only), and "Show this club in Activity Tracker". Each choice list follows "Choices in a strip": rows with a radio and a one-line meaning.
- **Rules:** a strip summarising "4 rules · Shown when someone joins", opening to the rules as rows with Edit, reorder handles and Delete, and Add rule. Editing a rule opens a sheet with title and text, not inline fields.
- **Features:** Discussions and Events, each a switch strip saying whether it's on, for turning them on in an existing club (`clubs/club-discussions`, `clubs/club-events`).
- **Ownership** (owners): Hand over (a row opening its flow) and Delete club (a row in the error colour opening a confirmation that names the club).

An admin's Club view has Profile, Rules and Features only.

### D4. Saving
Every choice saves at once, as today. A failed save puts the earlier value back and says what failed under the strip. Strips never share a Save button: there are no unsaved edits on Manage club, so there is no Save and publish bar.

### D5. Create club and Edit profile
One form, built like Edit profile: a cover and avatar picker at the top, then summary strips (Name, Sports, Home place and area, About), then for Create the Access strips from D3. Create club ends with the Save and publish bar's single filled Create club, disabled until there is a name and a sport. Edit profile uses the same bar with Save. A failed create keeps everything and shows why in a banner above the bar.

### D6. Invite people
A search field, then people the athlete follows as person rows under DESIGN.md's relationship sections. Each row's action is an outlined Invite, becoming "Invited". People who can't be invited show why in place of the action ("Member", "No inbox", per `clubs/club-invites`). The bar names the club ("Invite to Lone Peak Riders").

### D7. Settings → Clubs
It is already strips. It gains the same `ClubRow` lead on each club's strip (from `redesign-clubs-home`), and `add-club-events`' calendar feed row inside each club's strip. Nothing else moves.

### D8. Platforms and accessibility
- **Platforms:** one readable column. On iOS, a grouped `List` with `SectionHeader`s, the segmented `Picker` under the title, decision cards as their own rows, and the ⋯ menu as a `Menu`.
- **Accessibility:**
  - A request card reads the person, then "Decline" and "Approve".
  - A member row reads the name and role, with the menu named "Actions for Kim Marsh".
  - Delete club announces that it can't be undone.

## Risks / Trade-offs

- [Owners reach access settings one tap away] → The Club view keeps its scroll position, and access changes are rare next to approving members.
- [Moving inline profile fields to Edit profile adds a tap for renaming] → Renaming is rare, and one form keeps create and edit the same.
- [Long member lists] → Paging plus a filter field from 20 members; the person row keeps each row short.
