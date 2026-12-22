# Tasks

## 1. Lexicons and scope

- [ ] 1.1 Vendor `app.bsky.feed.post`, `app.bsky.embed.external` and `app.bsky.embed.defs` with `./gradlew :tools-lexicon:updateUpstream -Psource=bsky` (adding them to the `bsky` entry's `vendor` list); `checkUpstreamPins` and `lintLexicons` pass, any lint exclusion carrying its reason
- [ ] 1.2 Hand-write `BlueskyPostRecord` and `ExternalEmbed` in `:core-lexicon-atproto`, with `AtprotoNsid` constants and overrides for the open unions; `:core-lexicon-atproto:jvmTest` (LexiconMirrorTest) passes
- [ ] 1.3 Add optional `blueskyPost` (strongRef) to `feed.activity` with its description, confirm the record keeps unknown fields so older clients don't drop it, regenerate, and update `generated-lexicon.yml`; `:core-lexicon:jvmTest` and `checkGeneratedLexiconTypes` pass
- [ ] 1.4 Add `repo:app.bsky.feed.post?action=create&action=delete` to `ATHLETE_SEPARATE_SCOPES` with its KDoc line; the scope test asserts it

## 2. Card from the preview

- [ ] 2.1 Add a link-card reader (`:core-data-activity`) that GETs a canonical link, reads `og:title`, `og:description` and `og:image` and fetches the image, falling back to no image; tested over a `MockEngine` answering `PreviewPage`'s markup, the site's card and a failure
- [ ] 2.2 Make the AppView's preview paths answer CORS like the XRPC routes, if they don't already; `CrossOriginTest` covers an activity's preview path

## 3. Posting through the outbox

- [ ] 3.1 Build the post (`BlueskyPosts`): text, UTF-8 byte-offset link facets over every occurrence of the canonical link, `createdAt`, device language, external embed; unit tests cover emoji before the link, a removed link and two occurrences
- [ ] 3.2 Add the `bluesky-post` outbox operation (upload the thumb, `putRecord` the post at its TID rkey, write the activity's `blueskyPost`) and `bluesky-post-delete` (delete the post, clear the field), each idempotent on retry; repository tests over `FakeAthletePds` assert the records and a replay after each step
- [ ] 3.3 Keep `blueskyPost` through every activity edit and visibility move (`ActivityLayout`); a test edits and narrows a posted activity and finds the ref kept

## 4. Composer screen

- [ ] 4.1 Scaffold `BlueskyComposeScreen` in `feature/detail` (Screen, State, Event, presenter, UI, link excluded from deep links, samples: loaded, no image, over limit, posting, failed, sign in again); presenter tests cover the seeded text, `canPost`, a double Post writing once, and the sign-in-again state keeping the text
- [ ] 4.2 Compose UI as a sheet: header Cancel and Post, the text field, the grapheme count (error colour past 300), the card preview, the replies note; UI test and Android screenshots
- [ ] 4.3 Native iOS `BlueskyComposeView` as a sheet with its registry entry, aliases, previews and snapshot tests (light and dark) on the iOS 26.0 simulator

## 5. Share menu and posted state

- [ ] 5.1 Add `blueskyPost` (Offer, Pending, Posted) to `ActivityDetailPage` for the owner of a Public activity, and the menu form of `ShareLinkAction` (share row, then Post to Bluesky or Posted to Bluesky); UI tests for owner, viewer and posted; Android screenshots updated
- [ ] 5.2 Add Post to Bluesky to the owner's activity card menu (`ActivityListEvent.PostToBluesky`) on both UIs; presenter test that it opens the composer
- [ ] 5.3 iOS: Share as a `Menu` on the bar button with `ShareLink` first, the posted row opening the post; snapshots updated

## 6. Delete offer

- [ ] 6.1 Ask "Also delete the Bluesky post?" when narrowing a posted activity from Public in Edit and when deleting it, Keep as default; presenter tests for both answers
- [ ] 6.2 Show the owner the "Still posted to Bluesky" notice with Delete post and Open on a posted non-Public activity, both UIs; UI tests, screenshots and snapshots

## 7. Docs and checks

- [ ] 7.1 Note the first `app.bsky.*` write in `privacy-model.md` (what the post holds, from the signed-out preview, public by nature) and DESIGN.md's Share menu and composer; add the strings to `strings.xml` and regenerate iOS resources
- [ ] 7.2 Run `./gradlew check` and `scripts/ios-test.sh`; both pass
- [ ] 7.3 Post a run end to end on the local stack (alice.test) and confirm the post record, its blob and the activity's ref with `com.atproto.repo.getRecord`
