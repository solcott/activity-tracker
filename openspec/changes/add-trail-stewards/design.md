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
- **UI: the Our trails board.** The decision round dealt three structures (seed:308ebd6eac2e4698fd108d97e89e682d):
  - **Our trails board:** steward clubs keep their trails on a view of the club page, and riders see the result in the Trail page's existing Conditions card.
  - **One timeline of updates:** the Trail page's conditions become steward updates and rider reports interleaved, posted from the trail.
  - **From the trail stewards card:** a card of its own above Conditions, with posting from the club to chosen trails.

  The athlete asked which fits the redesigns best; the board was recommended and taken. The places redesign keeps one summary of strips per page, and the Trail page already leads with one Conditions card: a second card about conditions would break that, and a timeline would replace the per-segment summary `segments/trail-reports` defines. The steward's work sits on the club page's view row beside Feed and Events, grouped by what needs attention as Manage club and the Inbox are. From the steward card it keeps the work day, as a strip in the Conditions card. Sketch `.impeccable/mocks/decision/stw-board.html`; surface brief `.impeccable/surfaces/t-activitytracker-app-club-ourtrailsui-kt-65b4d64d.md`.
- **Our trails.** A steward club's page gains an "Our trails" view in its view row, after Events, shown to everyone. It lists every trail and segment the club looks after:
  - **The groups:** "Closed (n)" first, then "Open (n)".
  - **Each row:** the trail's name over a muted line (its notice's first words, or the condition tags, then "updated 2d ago", or "No update in 30 days"), with its status as a small pill trailing: Closed filled in ink, Open outlined. Never trail-sign colours, violet or amber.
  - **Tapping a row** opens the trail. For members who may post (owners, admins, and a `steward` role), the pill opens the status sheet instead.
  - **For those members,** the view's heading has "Post to several" trailing, which opens the same sheet with a trail picker first.
- **The status sheet** (a bottom sheet; iOS `.sheet`) is headed Cancel, the trail's name and Post:
  - Open / Closed as a segmented control, the current one chosen.
  - With Closed, a Reopens date (optional).
  - A notice field (shown on the trail until it expires).
  - Condition tags as in the trail report sheet.
  - Up to 4 photos.
  - A muted line: "Posted as Draper Trail Alliance. Shows on the trail until May 3, or 90 days at most."

  Post writes one `club.trailUpdate` as the club and puts the row in its group at once.
- **The Trail and Segment pages.**
  - **The steward line:** under the name, "Looked after by Draper Trail Alliance" with the club's 24px avatar and the domain badge ("✓ drapertrails.org", a neutral small badge), opening the club.
  - **The Conditions card:** the status, then its source: "Closed until May 3", "Per Draper Trail Alliance · 2 days ago". It leads the card in the status component's existing treatment. Under it come the notice's text and photos as a strip, then the riders' summary as today.
  - **When a land manager and the steward disagree,** both lines show and the stricter leads ("Closed, per Draper City", "Open, per Draper Trail Alliance").
  - **The next `workday` event** on the trail is a strip in the card, "Work day · Sat, Apr 26, 8:00 AM", "Bridge approach · 9 going", with Help out (outlined) opening the event.
  - **A segment row** reads "Closed per Draper Trail Alliance" under its name.
- **Stewardship in Manage club.** For an organization club, Manage club's Club view gains a Stewardship section of strips:
  - **Your domain:** "Use your own domain" until verified, opening the setup; then the handle with "verified" and the badge.
  - **Trails you look after:** none, "Apply", "Applied Nov 10 · waiting", "Approved Nov 12 · 14 trails", or "Lapsed: domain not verifying".
  - **Who can post updates:** owners and admins, plus members with the `steward` role.

  Under it, a muted line says that what they post shows on those trails as the club, and that a land manager's closure still wins.
- **The application** is a form page: the area (drawn on a map) or trails (picked from browse), who they are, their relationship to the land manager, and a contact. Submit writes `club.stewardshipApplication` and returns to Stewardship showing it waiting.
- **Unapproved organizations.** The Our trails view is absent. Their updates are posted from the trail report sheet with "Post as Draper Trail Alliance (club)" and are listed among rider reports.
- **The admin site** lists applications in a review queue: the club and its domain, the area or trails on a map, the text, and Approve, Narrow (edit the trails) and Reject. It sits beside the segment pins in the same layout.
- **Platforms and texts.**
  - Compose builds from `ui/adaptive` and `:app-common-ui`.
  - iOS draws Our trails as a `List` section of the club page, the sheet as a `.sheet` form, and the Trail page's additions in its native Conditions card.
  - Texts with a rule are chosen in Kotlin (`TrailStewardTexts` in `feature/segment/api`, the club's in `feature/club/api`): the status and source lines, the row line, the disagreement order and the sheet's muted line.
  - The domain badge is one shared piece (`DomainBadge` in `:app-common-ui` and `iosApp/iosApp/Design`).
- **Accessibility.**
  - An Our trails row reads "Corner Canyon Trail, closed until May 3, updated 2 days ago". Its pill reads "Change status" for posters.
  - The steward line reads "Looked after by Draper Trail Alliance, verified domain drapertrails.org".

## Risks / Trade-offs

- [A steward posts a wrong closure] → It is attributed, and riders can still report. Operators can suspend a stewardship, and it expires with the update (90-day cap).
- [A domain lapses or is sold] → The handle stops verifying, the badge disappears, and authority lapses after 7 days.
- [The group host can't change a club's handle] → This is a check task. The fallback is to verify through a `/.well-known` file naming the club DID, kept as AppView state.

## Open Questions

- Whether approved stewards also get a say in trail detail suggestions (for example, their vote counts as N riders).
