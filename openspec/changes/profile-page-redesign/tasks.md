# Tasks

## 1. Lexicon and AppView
- [x] 1.1 `profileView.sports` and `createdAt` in `actor/defs.json` and `ProfileView`
- [x] 1.2 `V84__profile_sports_created.sql`, `Actors.sports`/`profileCreatedAt`, `writeProfile`, `ProfileSportRules.encodeSports`
- [x] 1.3 `getProfile` serves both; `ProfileDetailsTest` covers clamping, a future date and deletion

## 2. Data
- [x] 2.1 `OwnProfile.sports`, `ProfileEdit.sports`, `ProfileSports`; `save` writes them, the pending override shows them
- [x] 2.2 `ProfileRepositoryTest` covers saving, cleaning and keeping them

## 3. Profile page
- [x] 3.1 `ProfileState.ownVisibility`, `aboutRows`, `followsYou`, `approvesFollowers`, `sports`, `counts`; `ProfileTexts` rows, training, member since
- [x] 3.2 Presenter reads the owner's visibilities on their own profile only; `ProfilePresenterTest`
- [x] 3.3 Compose header, counts, About card and the 400dp pane
- [x] 3.4 iOS `ProfilePage` header, counts, About section and the 840pt pane

## 4. Edit profile
- [x] 4.1 `EditProfileState.sports`, `ToggleSport`, the sports sheet in Compose and iOS

## 5. Verify
- [x] 5.1 `./gradlew check`, Android screenshot references, iOS snapshots on iOS 26.0
- [x] 5.2 Local stack: a non-follower, a one-way follower, a mutual and the owner see what their tiers allow
