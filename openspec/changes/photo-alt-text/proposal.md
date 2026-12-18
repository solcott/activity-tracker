# Proposal

## Why

The guidelines ask apps to let people describe their images and to show those descriptions to people using screen readers. Our lexicon already has the field (`feed.activity#image.alt`, up to 300 graphemes), trail reports and club thread images already ask for it, and the gallery already reads it. But the activity photo flow never asks: `ActivityPhotos.upload()` builds `ActivityMedia.Image` with no `alt`, so every activity photo (and every gear photo, which uses the same image def) is published without a description, and a screen reader says only "photo".

## What Changes

- **Add a description to each photo.** Wherever an athlete adds photos to an activity or gear item (the edit screen, the post-recording save, import saves), each photo gets an "Add description" action opening a text field with the lexicon's 300-grapheme limit and a live count. Descriptions can be added or changed later from the edit screen.
- **A gentle prompt, never a block.** When photos without descriptions are about to be published, the save shows one dismissible reminder ("2 photos have no description"), with a setting to stop showing it. Saving without descriptions is always allowed.
- **Descriptions go everywhere the photo does.** The `alt` is written in the activity record (or the tier space's copy) through the outbox, the AppView serves it in views, and every place that draws the photo uses it as the accessibility label: feed card mosaics, the activity page, the gallery, gear pages, on all four clients. A photo without one is labelled by its position ("Photo 2 of 4 of Morning ride").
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
- `gear/gear-items`: gear photos take descriptions like activity photos.
- `data/upload-queue`: a queued photo carries its description to the record.

## Impact

- **Lexicons:** none (`alt` exists); confirm gear photos reuse `feed.activity#image`.
- **Client:** `ActivityPhotos` in `:core-data-base`, the edit and save presenters and UIs, the media gallery, card mosaics, gear editor, iOS screens and Swift labels, strings and the iOS catalog, screenshot references.
- **AppView:** confirm views pass `alt` through for activities and gear (it does for trail reports).
- **App behaviour:** photos become describable and announced.
