## 1. Reuse decisions

- [ ] 1.1 Add a "Reuse:" note to every `app.activitytracker` record lexicon's description, per the design's table; regenerate models
- [ ] 1.2 `LexiconReuseTest` in `:core-lexicon` jvmTest failing for a record lexicon without one
- [ ] 1.3 The decisions table and the revisit list (rating, reaction, story, meta.links, cross-posting as its own change) in `lexicons/README.md`

## 2. Sites

- [ ] 2.1 `feed.site#location` (ref to `community.lexicon.location.geo`) in JSON, Kotlin and overrides; `LexiconMirrorTest` passes
- [ ] 2.2 Write it from `SiteRepository` on create and edit (seven decimals from the integers); tests
- [ ] 2.3 Write it from the segment importer's site publish; tests
- [ ] 2.4 AppView: ignore a `location` farther than the radius from the centre; indexing test

## 3. Club event places

- [ ] 3.1 Show the first address or place name under the meeting point on the event page (Compose and iOS); samples, UI tests, screenshots and snapshots
- [ ] 3.2 Test that editing keeps non-geo locations

## 4. AI preference: data and AppView

- [ ] 4.1 Vendor `community.lexicon.preference.ai` through `upstream-lexicon-bump`, generated in `:core-lexicon-atproto`
- [ ] 4.2 Add `repo:community.lexicon.preference.ai` to the athlete permission set and `AppScopes`
- [ ] 4.3 `AiPreferenceRepository`: read, write per collection through the outbox, delete for No preference, never `self`; tests
- [ ] 4.4 AppView: `ai_preferences` table (migration), indexer from repos for known actors, `HELD_ROWS`, `effectiveAiPreference`; tests (collection beats self, none, deletes, account delete)
- [ ] 4.5 `privacy-model.md` and `appview.md` entries

## 5. AI use page

- [ ] 5.1 `AiUseScreen` contract, `AiUseTexts`, settings row summary, link route
- [ ] 5.2 Presenter: three choices, Advanced uses, Mixed, notice for `self`, single-flight writes; tests including a double tap
- [ ] 5.3 Compose UI with `AppChoiceList`, Advanced strip and `AppNotice`, as a `SettingsPage`; samples, UI test, screenshots
- [ ] 5.4 iOS `AiUseView`, registered, previews and snapshots
- [ ] 5.5 Strings and `SharedTextNamesTest`

## 6. Privacy page and wrap up

- [ ] 6.1 Add the AI preference section to the privacy text (flagged for approval)
- [ ] 6.2 Update DESIGN.md (AI use page)
- [ ] 6.3 `./gradlew check` and the iOS tests pass
