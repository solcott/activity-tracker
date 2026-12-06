# Proposal

## Why

A club's events are `community.lexicon.calendar.event` records so other atproto calendar apps can read them, but they sit in our own space type, `app.activitytracker.space.clubEvents`. A calendar app only knows to look in spaces of the community's type, so in practice no other app can find them. The Lexicon Community now has that type: `community.lexicon.calendar.collection` (tangled.org/lexicon.community/lexicons, `calendar/collection.json`, added 2026-11-16 as a draft, `key: any`, collections `calendar.event` and `calendar.rsvp`). Moving a club's events space to it would let a member's other calendar apps show their club's events and answer them.

Our own records come along. `club.eventDetails`, `club.rsvpDetails` and the club's `com.atproto.label.record` labels aren't among the collections the community type declares, but the protocol lets a space hold records of any type, and a declaration's collections are only the default for a grant that names none (design.md, Research and Spike findings). So the events space keeps all five collections, and only its type changes. We're pre-production, so existing local and test clubs' events are dropped rather than migrated.

## What Changes

- **BREAKING (records' location)** A club's events space becomes a `community.lexicon.calendar.collection` space, key `self`, created by the club with the same policy as today. It holds events, event details and labels in the club's copy, and RSVPs and RSVP details in members' copies, as today.
- `app.activitytracker.space.clubEvents` is retired: its lexicon and generated type go, and `Nsid.SPACE_CLUB_EVENTS` names the calendar type. The `club.eventDetails` and `club.rsvpDetails` records stay, keyed by their event or RSVP.
- OAuth grants for the events space name the calendar type and list every collection they write, for members and for the club's group session.
- The AppView syncs and indexes the events space under the calendar type, with the same collections and the same same-space label rule.
- No copy migration and no dual read. Old `clubEvents` spaces are ignored, and an AppView migration drops what was read from them. Local stacks reset, or turn events on again for existing test clubs.
- No stability gate. Resolution is proven in production and locally, and upstream churn costs only local data before launch. The question to the Lexicon Community is a courtesy that blocks nothing.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `clubs/club-events`: a club's events space is of the community calendar type, holding our detail records and labels beside the calendar's events and RSVPs, so other calendar apps can read the events there.
- `clubs/club-hosting`: a new club is created with an events space of that type.
- `clubs/club-records`: the AppView keeps the same records as today, from an events space of that type.

## Impact

- **Lexicons**: `lexicons/community/lexicon/calendar/collection.json` vendored and mirrored as `CalendarCollectionSpaceType` (done). Remove `lexicons/app/activitytracker/space/clubEvents.json` and point `Nsid.SPACE_CLUB_EVENTS` at the calendar type.
- **Client** (`core/data` clubs, `core/atproto` `AtprotoConfig` scopes and `SpaceScopes`, `ClubSpacePolicies`): the events space URI's type, grants naming all five collections, and sign in again for sessions from before the new grant.
- **AppView** (`index/ClubIndex.kt` `ClubSpaceTypes`, `sync/ClubSpaces.kt`, `index/ClubEventIndex.kt`): the events space's type. No table changes: rows are keyed by record URI and club, and the label rule is unchanged. One data migration (V98) deletes the event rows read from old `clubEvents` spaces, their labels and their sync rows, since the retired type is no club space and nothing else would drop them.
- **Local stack**: `docker/scripts/publish-lexicons.sh` already publishes the declaration from `lexicons.test`. Existing local clubs need a reset or "Turn on events".
- **Upstream**: ask the Lexicon Community, as a courtesy, whether sibling collections in `calendar.collection` spaces are welcome.
