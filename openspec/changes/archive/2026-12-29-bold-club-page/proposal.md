# Bold club page

## Why

A member opening their club sees a small avatar, a line of grey text and a plain list. The cover photo, the club's sports and its name at a readable size are kept for visitors and About. A small club with no photo looks like an unfinished settings page. Every club looks the same, though a club is where the app most needs a sense of place and company.

## What Changes

- Every viewer sees one full header on every view of the club page: the avatar, the name in a headline, the sports, place and member count, all in white on the club's own colour. The one-line identity row for members goes.
- The club's colour is a deep step of the quiet tone its avatar already has (sage, sand, slate or clay).
- A club with no cover photo gets a ridge at the header's foot: three sharp, broken mountain ranges in its colour, in a skyline of its own that never changes. No two clubs need look alike, and none needs a photo.
- On a day with one of the club's events, a member sees the sun over that ridge.
- A club with a cover photo shows the photo alone, with **no artwork**: edge to edge above the words on a phone, framed beside them in a wider window. Nothing is drawn over it but the page's own buttons, on a backing that reads over any picture.
- This week's members, activities and distance become large figures in the header for members. The next event, the week's strip and the club goals follow under the header.
- The Member menu moves to the page's bar, where it stays in reach. A visitor's Join or Request to join is a white button in the header.
- The home-area map moves from the header to About, under its own heading.

Out of scope: letting a club choose its colour or skyline, new cover photo rules, the club event page's header, and the goal page.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `clubs/club-page`: the header, its colour, ridge, sun and cover photo; where the home-area map and the week's figures show
- `clubs/club-feed`: one header on every tab, and the wide layout under it
- `ui/phone-sky`: a club's page no longer opens on a plain bar
- `ui/web-shell`: a club's header under the site's bar

## Impact

- **Shared:** `ClubRowTexts` tones gain header steps; a new `ClubRidge` (skyline from the club's DID) and `ClubHeader` texts; `ClubMosaic` splits into the cover and the home area.
- **Compose:** `ClubUi`, `ClubWeekUi`, `HeaderColors` (a ground other than violet), `ClubIdentityRow` removed.
- **iOS:** `ClubPage`, `HeaderColors`, `ClubIdentityRow` removed.
- **Design:** a "Club header" section in place of "Club identity row", and a named exception to violet being the only ground.
- No lexicon, AppView, database or permission change. Cover photos can already be added in Create club and Edit club.
