---
version: 1
slug: "activitytracker-app-profile-organizationpage"
primary_target: "feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/ProfileUi.kt"
related_targets: ["feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/ProfileHeaderUi.kt", "iosApp/iosApp/Screens/ProfilePage.swift"]
---

# Organization page

Mode: Operate. Confirmed 2026-12-11 (shape, after the critique of add-organization-accounts' screens scored 25/40).

Audience: depends on the kind. For trail organizations and land managers, athletes checking whether an update is official and what the organization posts, deciding whether to follow. Later kinds bring their own visitors: shoppers (brands), racers (race organizers), team members (leagues).

## Brief

- **Its own page**, not the athlete profile with a badge. Order: name and handle; the badge and its kind; one grant line (a land manager's names the areas of its approved boundary, "Manages trails in Salt Lake County"; a trail organization's names the club it posts through, as a left-aligned row with the club's avatar); About; Contact as a mail link; Follow; then a tab row the kind picks.
- **Tabs by kind**, a per-kind list in Kotlin so a new kind changes no layout code: trail organizations and land managers show Updates, Posts (a land manager's Updates lead with official closures). Later changes add their kind's lead tab before Posts: Catalog (brands), Races (race organizers), Members (leagues).
- **Left off**, for visitors and the owner: activity counts, the Activities tab, sports, starred segments.
- **Owner's view**: the same page, plus Edit opening Settings → Organization; while the club hasn't named the organization back, a notice naming the club and linking to that setting, in place of the small waiting line.
- **States**: loading, failed, no updates yet, no posts yet, no club linked, the club still owing its side.
- **Constraints**: Compose (Android, desktop, web) and SwiftUI over one shared state; the header builds from the profile header's pieces, no new visual language; contact and grant line text chosen in Kotlin (`OrganizationTexts`).

## As built (2026-12-11)

- The grant line kept the approval's figures ("Manages trails in Salt Lake County · 212 trails"), and the club it posts through became a row of its own under the identity for both kinds, rather than part of a trail organization's grant line.
- Edit is an "Edit organization" entry beside Edit profile; the notice's action reads "Open settings".
- Copy uses "lists" for a club naming the organization on its page, and "page", never "profile", for the club's side.
- DESIGN.md "Organization page" holds the layout rules.
