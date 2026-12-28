# Proposal

## Why

Edit activity lets an athlete name the crag and routes of a climb, the venue of an indoor session and the site of a dive. Add activity offers none of them, so logging a climb by hand means saving it, reopening it and editing it.

## What Changes

- Add activity shows the strips Edit activity has, by the chosen sport and under the same rules: Crag and Routes for an outdoor climb, Venue for a sport some venue admits, and Dive site for a dive.
- They are saved with the activity in one go, each in its detail category: crag and venue with Map, routes with Ticks.
- With no track, nothing is suggested from one. The lists lead with the athlete's own places, then search, and the venue's one-time location ask works as in Edit.
- Changing the sport hides a strip that no longer applies and doesn't save it. Changing back before saving brings back what was picked.
- On every platform, with native strips on iOS.

Out of scope: these strips on Record and on import, and any new kind of place.

## To settle in the design

- Whether "nearby" should be offered for an entry dated in the past, when the athlete is probably somewhere else.
- Creating a route from Add activity, which leaves the form for another screen: what was typed must survive.
- The form's order, so a climb's strips don't push Save and the basic figures out of reach.

A UI design round is due when the design and specs are written.

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `record/manual-entry` (added by `edit-manual-entries`): the strips it offers by sport.
- `sites/crags`: the Crag strip on Add activity.
- `sites/venues`: the Venue strip on Add activity.
- `climbing/route-ticks`: the Routes strip on Add activity.
- `feed/activity-visibility`: the native manual entry form's strips.

## Impact

- **Needs:** `edit-manual-entries`, which edits the same form and adds the `record/manual-entry` spec.
- **Shared code:** the crag, venue and tick editors move from `feature/edit` to `app/common`, as the sets editor already is; `feature/record`; `core/data-activity`, whose draft gains the picks; `app/fixtures`.
- **iOS:** `ManualActivityView` and the shared form sections.
- **Lexicons and AppView:** none expected. The record already holds each pick.
