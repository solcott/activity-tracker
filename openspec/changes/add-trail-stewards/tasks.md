## 1. Checks

- [ ] 1.1 Check that the group host can change a club's handle (`com.atproto.identity.updateHandle` as the club); if not, use the `/.well-known` fallback kept as AppView state (design: Risks)
- [ ] 1.2 Check that the relay crawls the group host, so `club.trailUpdate` reaches Jetstream (core task 1.3)

## 2. Lexicons

- [ ] 2.1 `club.trailUpdate` and `club.stewardshipApplication`, the `steward` role, and steward fields on segment and path views (`lexicon-change` skill)

## 3. AppView

- [ ] 3.1 Stewardship tables and audit trail (Flyway): applications indexed from club spaces, approvals set by operators, lapsing after 7 days of a failing domain with a day-1 warning
- [ ] 3.2 Index trail updates; apply status and notice only within the stewardship; count others as one report under the report rules
- [ ] 3.3 Status precedence (dataset, then steward; both served when they disagree, the stricter first), notice expiry and replacement, steward tags leading for 14 days
- [ ] 3.4 Work days: the next `workday` event naming a trail on its views
- [ ] 3.5 Admin routes for the review queue: approve, narrow, reject, suspend
- [ ] 3.6 Tests for each, including H2-portable SQL

## 4. Admin site

- [ ] 4.1 The stewardship review queue beside segment pins: the club, its domain, the trails on a map, the text, and the actions

## 5. Contracts and texts

- [ ] 5.1 `TrailStewardTexts` (status and source lines, disagreement order, row line, the sheet's posted-as line) and the club's texts, with unit tests
- [ ] 5.2 `DomainBadge` in `:app-common-ui` and `iosApp/iosApp/Design`
- [ ] 5.3 States: the club page's Our trails view, the status sheet, Manage club's Stewardship, the application form, and the Trail and Segment pages' steward parts

## 6. Presenters

- [ ] 6.1 Our trails: load, group closed then open, post from the sheet as the club and move the row, post to several trails
- [ ] 6.2 Stewardship: domain check and handle change through the group session, the application, its states
- [ ] 6.3 Trail and Segment pages: the steward line, status with source, notice, work day
- [ ] 6.4 The report sheet's "Post as <club> (club)" for organization admins without a stewardship
- [ ] 6.5 Presenter tests for each

## 7. Compose UI

- [ ] 7.1 Our trails in the club page's view row: Closed and Open cards of rows with status pills (Closed filled in ink, Open outlined), Post to several
- [ ] 7.2 The status sheet: Open / Closed, Reopens, Notice, tags, photos, posted-as line
- [ ] 7.3 The Trail and Segment pages: the steward line with `DomainBadge`, the Conditions card led by the status and source, the notice, the work day strip with Help out
- [ ] 7.4 Manage club's Stewardship section, the domain setup and the application form
- [ ] 7.5 Accessibility as the design describes; UI tests

## 8. iOS

- [ ] 8.1 Our trails as a `List` section of the club page and the status sheet as a `.sheet` form
- [ ] 8.2 The Trail and Segment pages' steward parts in the native Conditions card
- [ ] 8.3 Stewardship in Manage club, the domain setup and the application form

## 9. Samples, screenshots and snapshots

- [ ] 9.1 Samples in `:app-fixtures`: Our trails (poster and rider), the sheet, a stewarded trail closed and open, a disagreement, a work day, Stewardship in each state, an organization's community update
- [ ] 9.2 Android screenshots (phone and wide) and iOS snapshot tests on iOS 26.0

## 10. Finish

- [ ] 10.1 `./gradlew check` and the iOS build and tests pass; a live test on the local stack: verify a domain, apply, approve, post a closure, see it on the trail
- [ ] 10.2 Finish review against `stw-board.html` and the surface brief; fix what it finds; record the verdict in the brief and DESIGN.md
