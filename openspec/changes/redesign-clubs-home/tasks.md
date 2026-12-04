# Tasks

## 1. Contracts and shared pieces

- [ ] 1.1 Add `ClubTexts.rowLine` (and the invite row's text) in `feature/club/api`, as `AppText`, covering a member's club, a request, and a search result with and without distance and a join policy other than open (design D2, D3). Unit-test each case.
- [ ] 1.2 Add a `view` (Your clubs / Discover) to `ClubsHomeState` with a `ViewChosen` event and a `Search` event that switches to Discover and asks the field for focus. Drop `nearby` from `ClubsHomeContent` and its load (D1, D5).
- [ ] 1.3 Build `ClubRow` in `feature/club/ui` and iOS `ClubRow` in `iosApp/iosApp/Design`: 40px avatar with 12px corners and an initial fallback, semibold name, the muted line, a trailing `MarkBadge` for role or Pending. Use it in every club list, including the club settings' and invite lists that draw a club. Add it to DESIGN.md's Components.

## 2. Discover as a sub-screen

- [ ] 2.1 Move club search's presenter to a SubCircuit sub-screen, `ClubDiscoverSubScreen`, keeping its state and events, with Near me on by default when the app knows where the athlete goes (D5). `ClubSearchScreen` draws the same sub-UI under a back bar.
- [ ] 2.2 Head the results "Near you (n)" or "Clubs (n)", draw them as `ClubRow`s in a card, and end the list with Create club. Move `ClubSearchPresenterTest` and the search fixtures with it, and add tests for the heading and the default Near me.

## 3. Clubs home on Compose

- [ ] 3.1 Redraw `ClubsHomeUi`: the large title with the search action, `AppSegmentedControl`, and each view's list (D1). Your clubs: the invite row, the Coming up slot (empty until `add-club-events`), "Your clubs (n)" over one card of rows with requests last, Create club as an outlined button.
- [ ] 3.2 Build the invite row in the Inbox's tint with its one filled View, for one and several invites, opening the Inbox (D3).
- [ ] 3.3 Open on Your clubs or Discover per D1, keep the choice while the session lasts, and show the new athlete's notice (D6). Cover these in `ClubsHomePresenterTest`.
- [ ] 3.4 Keep loading, failure and refresh per view (`ui/content-loading`), and the sign-in notice in place of the intro (D7).

## 4. iOS

- [ ] 4.1 Redraw `ClubsHomeView` as a grouped `List` with a segmented `Picker`, a search toolbar item, the invite row as its own section and `SectionHeader`s (D8). Discover draws the shared search view, which `ClubSearchView` also uses.
- [ ] 4.2 Update the previews and snapshot suites for both views, one and several invites, a new athlete and a failure.

## 5. Samples, tests and screenshots

- [ ] 5.1 Update `ClubSamples` for both views, one and three invites, requests, a new athlete, and Discover with and without a query; keep `ContentLoadingConformanceTest` passing.
- [ ] 5.2 Update `ClubsHomeUiTest` and the search UI test for the view switch, the invite row and the row lines; add accessibility assertions from D9.
- [ ] 5.3 Rewrite the Clubs home and club search screenshot references and look at each before keeping them.

## 6. Finish

- [ ] 6.1 Run `./gradlew check` and the iOS build and tests, and set group 10 to done in `.impeccable/redesign-status.md`.
