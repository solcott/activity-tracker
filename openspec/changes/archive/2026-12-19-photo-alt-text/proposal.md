# Proposal

## Why

The guidelines ask apps to let people describe their images and to show those descriptions to people using screen readers. Our lexicons already have the field (`feed.activity#image.alt`, up to 300 graphemes, and the same field on trail report, site report and club thread images), and the gallery already reads it. But no photo flow in the app ever asks for one: `ActivityPhotos.upload()` builds `ActivityMedia.Image` with no `alt`, so every activity photo (and every gear photo, which uses the same image def) is published without a description, and trail reports, site reports and club threads only pass on a description a shared ride photo already had. A screen reader says only "photo".

## What Changes

- **Add a description to each photo.** Every photo strip in the app (the activity forms: Edit, Add activity, the save after recording and a single import; the gear editor; trail and site reports; club threads and stewards' trail updates) gives each photo an ALT chip opening a sheet with the photo and a text field with the lexicon's 300-grapheme limit and a live count. Descriptions of an activity's or gear item's photos can be added or changed later from its edit screen.
- **A gentle prompt, never a block.** While photos without descriptions are about to be published, the form shows one quiet note ("2 photos have no description") with Describe and Don't remind me, and a setting turns it back on. Saving without descriptions is always allowed.
- **Descriptions go everywhere the photo does.** The `alt` is written in the activity record (or the tier space's copy) through the outbox, the AppView serves it in views, and every place that draws the photo uses it as the accessibility label: feed card mosaics, the activity page, the gallery, gear pages, trail and site report photos and club thread photos, on all four clients. A photo without one is labelled by its position ("Photo 2 of 4 of Morning ride").
- **A badge shows it.** Photos with a description show a small "ALT" badge in the gallery; tapping it shows the text, for sighted people too.
- **Checks keep it.** `atproto-guidelines-enforcement`'s lexicon check fails when an image def in our lexicons lacks an `alt`; here, a test fails when a code path uploads a photo into a record without passing its description through.

Out of scope: generating descriptions automatically; avatars and club banners (decorative, labelled by the account's name); route maps (labelled by their summary already).

## Design round

Yes: the description action and editor on each photo, the save reminder, the ALT badge, on Android, desktop, web and iOS. Run the Impeccable round when design and specs are written.

## Capabilities

### New Capabilities
- `feed/photo-descriptions`: adding and editing a photo's description, the save reminder and its setting, how descriptions are announced and shown, the fallback label.

### Modified Capabilities
- `feed/feed-cards`: card photos carry their description as the accessibility label.
- `gear/gear-items`: gear photos take descriptions like activity photos, and the gear view serves them.

## Impact

- **Lexicons:** records need nothing (`alt` exists, and gear photos reuse `feed.activity#image`); `gear.defs#gearView` gains `photoAlt`, since the view serves the photo as a bare URL.
- **Client:** `ActivityPhotos` in `:core-data-base`, `GearRepository`, the edit and save presenters and UIs, the trail and site report and club thread composers, the media gallery, card mosaics, gear editor, iOS screens and Swift labels, strings and the iOS catalog, screenshot references.
- **AppView:** activity views already pass `alt` through; gear needs a column, a Flyway migration and the view field.
- **App behaviour:** photos become describable and announced.
