# Proposal

## Why

A club's events are `community.lexicon.calendar.event` records so other atproto calendar apps can read them, but they sit in our own space type, `app.activitytracker.space.clubEvents`. A calendar app only knows to look in spaces of the community's type, so in practice no other app can find them. The Lexicon Community now has that type: `community.lexicon.calendar.collection` (tangled.org/lexicon.community/lexicons, `calendar/collection.json`, added 2026-11-16 as a draft, `key: any`, collections `calendar.event` and `calendar.rsvp`). Moving events and RSVPs into it would let a member's other calendar apps show their club's events and answer them.

The catch is our extension records. `club.eventDetails`, `club.rsvpDetails` and the club's `com.atproto.label.record` labels aren't among the collections the community type declares, and its README forbids extending its records. The PDS wouldn't stop them going in, since it checks only the session's scope (design.md, Spike findings). But putting them in would break the type's contract with the other calendar apps that read these spaces, and a later PDS may enforce declarations. This change decides where they go, and when the move is safe to make.

## What Changes

- **BREAKING (records' location)** A club's events and members' RSVPs move to a `community.lexicon.calendar.collection` space, key `self`, created by the club with the same policy as today's events space.
- `app.activitytracker.space.clubEvents` stays, as the space for what the community type doesn't declare: event details, RSVP details and the club's labels about events and RSVPs. It keeps its NSID and key, and its collections drop `calendar.event` and `calendar.rsvp`. Each detail record keeps its event's or RSVP's key, so the two spaces join by key as today.
- Clubs are created with both spaces. "Turn on events" creates whichever is missing.
- Clients write and read the event in the calendar space and its details in the details space. Member clients write their RSVP and its pace group to their copies of both. OAuth asks for `space:community.lexicon.calendar.collection` with the two calendar collections, and keeps today's `clubEvents` grant for the details.
- The AppView syncs both spaces, indexes events and RSVPs only from the calendar space, and details and labels only from the details space. Labels about a calendar-space record are honoured from the club's own copy of the details space.
- Existing clubs' events and RSVPs are copied once into the new space: the club's events by an organiser's client, each member's RSVPs by their own client. The old records are deleted only after the AppView lists the copies.
- The move is gated. It doesn't ship until a PDS resolves the `calendar.collection` space declaration from the Lexicon Community's lexicon authority, and the community marks the type stable or confirms no breaking change is planned. Until then only the vendoring and the spike tasks land.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `clubs/club-events`: events and RSVPs live in a community calendar space, with details beside them in the club events space, and other calendar apps can read them there.
- `clubs/club-hosting`: a new club is created with both spaces.
- `clubs/club-records`: the AppView syncs both spaces and keeps the same records as today, read from the space each now lives in.

## Impact

- **Lexicons**: vendor `lexicons/community/lexicon/calendar/collection.json`, mirror it as a generated space-type object, and change `app.activitytracker.space.clubEvents`'s description and collections. A new `Nsid.SPACE_CALENDAR_COLLECTION`.
- **Client** (`core/data` clubs, `core/atproto` `AtprotoConfig` scopes, `ClubSpacePolicies`): two space URIs per club, scope checks for both, the copy-and-delete migration, and sign in again for sessions from before the new grant.
- **AppView** (`index/ClubIndex.kt` `ClubSpaceTypes`, `sync/ClubSpaces.kt`, `index/ClubEventIndex.kt`, `api/ClubLabelViews.kt`): a second club space type to sync, events and RSVPs keyed by the calendar space, and the label rule across the two spaces. No table changes: rows are keyed by record URI and club.
- **Local stack**: the local PDS must resolve `community.lexicon.calendar.collection`. `docker/scripts/publish-lexicons.sh` publishes only our own lexicons today.
- **Upstream**: ask the Lexicon Community whether `calendar.collection` will allow app extension collections. If it will, the details space isn't needed.
