# Proposal

## Why

Local trail organizations (mountain bike associations, nordic clubs, trail alliances, friends-of-the-park groups) know best whether a trail is open, rerouted, muddy or being worked on. Today the app hears from land managers through published datasets (`segments/official-trail-status`) and from riders through trail reports (`segments/trail-reports`), but has no channel for the organizations that build and look after the trails. Their community already runs on clubs (`add-clubs-core`), so a club of kind `organization` becomes that channel. This change comes last, after clubs, the feed, stats, discussions, events and moderation.

## What Changes

- **Identity by domain handle**, as Bluesky first verified accounts:
  - An organization's club sets its handle to a domain it controls (`@drapertrails.org`) with a `_atproto` DNS TXT record or `/.well-known/atproto-did`. Club settings walk the admin through it.
  - The AppView shows a domain handle only while it resolves back to the club's DID (`identity/handle-verification`). A verified domain handle is shown as the club's identity with a domain badge.
- **Stewardship, approved by an operator.** A domain proves who an organization is, not which trails it looks after:
  - From its settings, an organization club applies to steward an area or a list of trails, saying who it is and its relationship to the land manager.
  - An operator approves, narrows or rejects the application on the admin site, as segment pins work. Approved stewardship names paths and segments, or an area.
  - Stewardship lapses if the domain handle stops verifying.
- **Trail updates.** A steward club's admins and moderators (or a new `steward` role) post a `club.trailUpdate`, written as the club in its trails space (`app.activitytracker.space.clubTrails`, which anyone may read) and naming paths or segments it stewards. An update can:
  - **Set open or closed**, with an optional reopening date, shown as the trail's official status "Set by Draper Trail Alliance". A land manager's dataset wins when the two disagree, and both are shown.
  - **Pin a notice**: a dated note with up to 4 photos ("Lower loop reroute until May 3") at the top of the trail's conditions, until it expires.
  - **Lead the conditions**: its condition tags lead the trail's conditions summary for 14 days, over riders' tags, and are shown as the steward's.
  - **Announce work days**: a `workday` club event (`add-club-events`) on its trails shows on the Trail page as "Help out".
- **Community voice for unverified clubs.** An admin of an organization club that isn't an approved steward can post a trail report on the club's behalf: their own `feed.trailReport` naming the club. It appears among rider reports as the club's and weighs as one rider's report, under the same rule that its author has ridden there in the last 30 days.
- **Following a trail organization.** The Trail page links to the steward's club. Members and followers of the club see its updates in their club feed.

## Capabilities

### New Capabilities
- `clubs/trail-stewards`: domain-handle identity, stewardship applications and approval, lapsing, steward roles, and how updates are accepted.
- `segments/trail-updates`: trail update records, their effects (status, notice, conditions lead, work days), expiry and precedence over agency data and rider reports.

### Modified Capabilities
- `segments/official-trail-status`: a second source, an approved steward, with precedence and display rules.
- `segments/trail-reports`: the conditions summary gains the steward's lead and notice, and unverified organization updates count as reports.
- `segments/path-page` and `segments/segment-page`: the steward line, notice, status source and "Help out".
- `admin/segment-tools`: stewardship review on the admin site.
- `clubs/club-page`: the organization badge, the domain-handle setup and the trail updates list.

## Impact

- Lexicons: the `space.clubTrails` space type, `club.trailUpdate`, `club.stewardshipApplication`, a `club` field on `feed.trailReport`, and steward fields on segment and path views.
- AppView: stewardship tables, syncing clubs' trails spaces, and precedence in status and conditions.
- Admin site: a review queue.
- Clients: the club's domain-handle settings, a "Post trail update" sheet, and Trail and Segment page changes.
- Group host: changing a club's handle (its own `org.atgrp.internal.updateGroupHandle`, checked in task 1.1).
- Club sessions: the club scope widens for the trails space and the application, so admins of existing clubs sign in as the club again before they apply or post.
