# Proposal

## Why

Governing bodies already know who belongs to them. NICA knows its leagues and teams, USA Cycling its clubs, IMBA its chapters, and a Forest Service region its ranger districts. An operator reviewing each team by hand doesn't scale, and a team rarely owns a domain that would verify it. Atproto's own pattern fits: a trusted account writes a public record vouching for another, and the AppView honours vouches only from verifiers it trusts. This change lets operators trust a few governing bodies, and lets those bodies verify their members. Verifying an organization gives it a badge and nothing else.

## What Changes

- **Two new organization kinds:**
  - `league`, a governing body or league (NICA, a state NICA league, USA Cycling, IMBA);
  - `team`, a team or chapter.
- **Operators trust verifiers on the admin site.** A trust names the verifier's DID, the kinds it may vouch for, an optional region it may vouch within, and how many levels down its vouches may delegate (0 or 1). The admin site records who set each trust and when. A verifier must itself be a verified organization.
- **Vouches are public records in the verifier's repo.** A new `actor.vouch` record names the subject's DID, the handle and name the subject had when vouched, its kind and a relation (member, chapter, team or district). It may also say the subject may vouch in turn, one level only, for kinds within the verifier's own.
- **A vouch counts only while it still describes the subject.** That means the verifier is still trusted, the subject still has the vouched handle and name, and the subject's kind is one the verifier may vouch for. A change to the subject's handle or name voids the vouch until the verifier writes a new one. Deleting the record ends it.
- **One level of delegation.** If NICA's trust allows delegation, NICA can vouch for the Utah League as able to vouch for teams, and the Utah League's vouches for its teams then count. A vouch two levels below the operator's trust never counts.
- **What a vouch shows.** The subject's badge reads "Verified by NICA" (or "Verified by Utah League · NICA"), the same chip as an outside verification. The chip's sheet says how the subject belongs ("Team in Utah League") and opens the verifier's page. A league's page lists the organizations it vouches for in a tab, as "Teams" or "Chapters".
- **Vouches grant nothing.** A vouch never grants stewardship, land-manager jurisdiction or course grants. It may be shown as evidence on the admin site's review queue.
- **Vouches cover only organizations.** A vouch whose subject isn't a declared organization is ignored, and no view lists one. A team's athletes, many of them minors, are never vouched for or listed through this change.

Out of scope: honouring Bluesky's `app.bsky.graph.verification` (in `add-outside-verifications-and-reserved-names`), roster or membership lists of athletes, and delegation deeper than one level.

## Capabilities

### New Capabilities
- `clubs/delegated-verification`: trusted verifiers and their scope, vouch records, when a vouch counts, one level of delegation, and how vouches are shown.

### Modified Capabilities
- `clubs/organization-accounts`: the `league` and `team` kinds, and a badge that shows a counted vouch as a source of verification beside a domain.
- `admin/account-tools`: the trusted verifiers' vouch scope, a verifier's vouches, vouches on the account page, and verifiers as reservation owners.
- `admin/segment-tools`: showing counted vouches on the organization review queue.

## Impact

- **Lexicons:**
  - The `league` and `team` values on `actor.organization#kind` and `club.profile#kind`.
  - A new public `actor.vouch` record, keyed by the subject's DID so there is one per pair.
  - Vouch fields on the organization view (`verifiedBy`, `memberOf`).
  - A `getVouched` query for a league's member list.
- **AppView:**
  - Index `actor.vouch` from Jetstream and add it to `Nsid.indexedCollections`.
  - Store verifier trusts as operator data, via a Flyway migration.
  - Decide whether a vouch counts when it is read, so a handle or name change or a trust change applies at once.
  - Update `privacy-model.md`: vouches are public and name only organizations.
- **Admin site:** trusted verifiers (add, scope, remove), with an audit trail.
- **Clients:**
  - Vouching for an organization from a league's organization settings: search, then vouch, then revoke.
  - The badge's "Verified by" source.
  - How the subject belongs, in the badge's sheet, and the members tab on a league's page.
  - The verifier's list flags a vouch that stopped matching, and the subject sees it paused.
- **Design round:** done 2026-12-12 (`.impeccable/surfaces/acker-app-profile-organizationheaderui-kt-6f2f5ec2.md`): the recommended picks, except that "Member of" lives in the badge's sheet rather than a header line.
- **Depends on** `add-outside-verifications-and-reserved-names` (its trusted-verifier table, Verified by chip, paused chip, admin pages and reservations), which must merge first.
