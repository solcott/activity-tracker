# Proposal

## Why

Edit activity lets an athlete name the crag and routes of a climb, the venue of an indoor session and the site of a dive. Add activity offers none of them, so logging a climb by hand means saving it, reopening it and editing it.

## What Changes

- Add activity shows the strips Edit activity has, by the chosen sport and under the same rules: Crag for a climb, Routes for a climb that isn't indoors, Venue for a sport some venue admits, and Dive site for a dive.
- They sit in one card with Sport, directly under the figures. Photos, title, gear and audience follow.
- The Save step after a recording and a one-file import take the same order, since all three are one form. They gain no new strips. A dive's site gets its own strip there too, out of Title and description.
- Everything is saved with the activity, each part at its detail's visibility: crag and venue with Map, routes with Ticks, the dive site with the activity itself.
- With no track to suggest from, the lists lead with the athlete's own places, most visited first. **Your crags** is new, and Edit shows it too for a climb with no track.
- Changing the sport hides a strip that no longer applies and doesn't save it. Changing back before saving brings back what was picked.
- Adding a missing route from the form returns to it with everything typed still there.
- On every platform, with native strips on iOS.

Out of scope: these strips on Record and on import, and any new kind of place.

## Decided

Settled on December 28, 2026, with the "What and where" layout chosen from three:

- **Nearby venues** are offered whatever the entry's date. The location is used only when the athlete taps for it, and the row already says so.
- **None** picked in Add stores nothing, since there is no track for it to overrule.
- **A route added while offline** is saved with the activity, and its tick follows once the route has been sent.
- **Nobody has to sign in again.** The two private lists come from queries the app may already call.

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `record/manual-entry`: the strips it offers by sport, how they are saved, and what survives a trip to another page.
- `sites/crags`: the athlete's own crags, listed to them alone; the Crag strip on Add activity and for a climb with no track.
- `sites/venues`: the athlete's venues for an activity not saved yet; the Venue strip on Add activity.
- `climbing/route-ticks`: the Routes strip on Add activity, and a tick of a route not sent yet.
- `feed/activity-visibility`: the native manual entry form's strips.
- `ui/card-pages`: the order of the one activity form.

## Impact

- **Needs:** `edit-manual-entries` (built and archived).
- **Shared code:** the crag, venue and tick editors move from `feature/edit` to `app/common/presenter`, as the sets editor already is; `feature/record`; `core/data-activity`, whose draft gains the picks; `core/data-sites`; `app/common/ui`; `app/fixtures`; strings.
- **iOS:** `ManualActivityView` and the shared form sections.
- **Lexicons:** `feed.getActivityVenues` and `feed.getActivityCrags` make `activity` optional, and the second also returns the athlete's own crags. No record changes and no new permission.
- **AppView:** those two queries. No table or migration. It has to be deployed with the clients.
- **Existing data:** none rewritten.
