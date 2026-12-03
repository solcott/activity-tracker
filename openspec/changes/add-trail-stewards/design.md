# Design

## Context

- **What the AppView has today.**
  - `HandleVerifier` serves a handle only once it resolves back to the account's DID, else `handle.invalid`.
  - Official trail status comes only from mapped land-manager datasets, polled live and dropped when stale.
  - Trail reports come from riders with an effort in the last 30 days, are summarised over 14 days, and the newest report naming Closed leads.
  - Operators pin segment statuses and names on the admin site (`segments/segment-pins`).
  - Clubs carry `kind: organization` in their profile from `add-clubs-core`.

## Goals / Non-Goals

**Goals:**
- An organization can prove who it is without asking us.
- Only an organization we approved can change a trail's status.
- Riders always see who said what.

**Non-Goals:**
- Land managers' own accounts. Their datasets already cover them.
- Paid verification.
- Stewards editing trail geometry or ratings (trail detail suggestions remain the community path).

## Decisions

- **Two-layer trust.**
  1. *Identity* is a domain handle that verifies, which is automatic and rechecked whenever the AppView refreshes handles.
  2. *Authority* over trails is an operator-approved stewardship.

  A badge needs (1). Status and notices need (1) and (2).

  *Alternatives:*
  - Operator-only verification: it scales poorly, and the operator has to vouch for identity.
  - Domain only: any domain owner could close any trail.
  - The app's labeler issuing a "verified-org" label: possible later, as a portable signal other apps can read.
- **Stewardship records.** The application is `club.stewardshipApplication` in the club's `app.activitytracker.space.club` space (the host lets a club write only `about` and `config` in `meta`): area or path list, contact, relationship text. The approval is AppView state set by an operator, like pins, with an audit trail, and is shown publicly on the club page as "Steward of 14 trails". Approval is revoked automatically after 7 days of a failing domain handle, with a warning to admins on day 1.
- **Trail updates are public records in the club's repo** (`club.trailUpdate`: subjects, status, reopensAt, notice text, photos, tags, expiresAt ≤ 90 days). They are public because trail conditions are for everyone choosing where to go, and they are indexed from Jetstream like other public records. The relay must crawl our group host, as checked in core task 1.3. The AppView accepts an update's status and notice only for subjects within the club's approved stewardship. Otherwise it is treated as a community report (below).
- **Precedence:**
  - **Status:** a land manager's dataset first, then an approved steward. When they disagree, both are shown ("Closed, per Draper City · Open, per Draper Trail Alliance") and the stricter state leads.
  - **Conditions:** a steward's tags lead for 14 days. A newer rider report of Closed still shows beside them as the newest report.
  - **Notices** sit above conditions until they expire. At most one notice per steward per trail.
- **Community path.** An unapproved organization's update counts as one trail report from the club. It is accepted only when the posting admin has an effort there in the last 30 days, so the existing report rules and caps apply. It reads "from Draper Trail Alliance (club)".
- **Domain handle setup.** Club settings show a "Use your own domain" strip: the TXT record to add, a Check button, then the handle change through the group session. It mirrors Bluesky's domain-handle flow.
- **UI.**
  - The steward line on Trail and Segment pages ("Looked after by @drapertrails.org") is an `AppListRow` opening the club.
  - Official status keeps its existing component, with the source name.
  - The notice is a card under a "From the trail stewards" heading.
  - The domain badge is a small badge, never violet or amber.
  - Trail-sign colours stay reserved for ratings, and open/closed keep the status component's existing treatment.

## Risks / Trade-offs

- [A steward posts a wrong closure] → It is attributed, and riders can still report. Operators can suspend a stewardship, and it expires with the update (90-day cap).
- [A domain lapses or is sold] → The handle stops verifying, the badge disappears, and authority lapses after 7 days.
- [The group host can't change a club's handle] → This is a check task. The fallback is to verify through a `/.well-known` file naming the club DID, kept as AppView state.

## Open Questions

- Whether approved stewards also get a say in trail detail suggestions (for example, their vote counts as N riders).
