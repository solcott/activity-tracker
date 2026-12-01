# Design

## Context

Draper City's trail layer has a `Description` (text, sometimes holding HTML) and a `Photo` (a URL on `gisdata.draper.ut.us`) for each feature, under CC BY 4.0. This change carries them onto the trail's `feed.path`. Several pieces already exist:
- Mapped datasets (`DatasetMapping`, `MappedRules`) read feature properties by lower-cased field name.
- `AgencyReader` sees every feature once.
- Paths are built in `TrailPaths`, then folded: an agency path that an OSM path covers is dropped into it.
- `publish-paths` compares each path against the record the repo holds and rewrites it only when it differs.
- Trail-report photos are indexed into `trail_report_blobs` and served through `/img/media/<did>/<cid>` (`BlobRedirects`, `isServedTrailReportPhoto`).

## Goals / Non-Goals

**Goals**
- Get the description and photo from feature to path to record to view to Trail page, credited to their own source on both shells.
- Clean the text and re-host the photo, with no hot-links and no metadata.
- Leave paths without media exactly as they are now.

**Non-Goals**
- Media from Forest Service, Park Service or BLM datasets.
- More than one photo per path.
- Media on segments.
- Translating descriptions.

## Decisions

### Mapping: `media`, `description`, `photo`

`DatasetMapping` gains three fields:
- `media: Boolean = false`
- `description: String?`, a field name
- `photo: String?`, a field name

`MappedRules.mediaOf(properties)` returns `FeatureMedia(description, photoUrl)`, but only when `media` is true. A mapping that sets `media` without naming either field is refused, the same way the other malformed mappings are. Draper's mapping turns media on and names `Description` and `Photo`.

### Extract: media per feature, then per path

- **Reading features.** `AgencyReader` collects `media: Map<String, FeatureMedia>`, keyed by `<kind>:<key>`. The description is cleaned as it's read (`OfficialText.clean`). A photo URL is kept only when it is http(s).
- **Picking media for a path.** `TrailPaths.entry` measures how much of the path each agency feature covers (its way keys, without the `#part`), and goes through the features from longest to shortest:
  - The description is the longest feature's description. The spec's "longest feature" means the feature with the most length on the path, so the choice doesn't depend on input order.
  - The photo is the longest feature's photo, among the features that have one.
- **Paths file.** `PathEntry` gains:
  - `description: OfficialText?` holding text, attribution and license
  - `photo: PhotoSource?` holding url, alt, attribution and license

  The paths file stays local, so holding the URL there is fine; a record never holds it. `PATHS_VERSION` goes to 8.
- **Folding into OSM.** In `folded`, an OSM path that absorbs agency paths takes the description and the photo of the first absorbed path that has each, in the absorbed paths' id order. Each keeps its own credit, and the OSM line keeps OSM's credit.

### Cleaning text with jsoup

The server has a library rule, so HTML goes through **jsoup** (`org.jsoup:jsoup`, MIT, no dependencies):
- Parse the HTML as a body fragment.
- Walk the nodes, turning `br` into a line break and `p`, `div` and `li` into paragraph breaks. Entities are decoded by the parse.
- Join runs of spaces, and keep a blank line between paragraphs.

Lengths are counted in graphemes with `java.text.BreakIterator` character instances (extended grapheme clusters as of JDK 20). An over-long text is cut at the last sentence end within 2,999 graphemes (`BreakIterator.getSentenceInstance(Locale.ROOT)`), or at the last word end when no sentence end falls past the halfway point, and then "…" is added.

### Photo: fetched and encoded in `publish-paths`

The photo is fetched at publish time, not extract time. Extract runs offline from files, and publish is the step that writes blobs.

`PathPhotos` does the work:
1. **Download.** GET with the importer's `HttpClient`, with a 20 s timeout, at most 20 MB, and redirects followed only to http(s).
2. **Decode.** `ImageIO.read`. When the bytes don't decode as an image (an HTML page, a 404 body), the path gets no photo and the run reports it.
3. **Orientation.** The EXIF orientation is applied first, using **metadata-extractor** (`com.drewnoakes:metadata-extractor`, Apache 2.0). Otherwise a phone photo whose metadata we strip would show sideways.
4. **Scale.** Scale to at most 2000 px on the long side, with bicubic interpolation.
5. **Encode.** Encode a fresh RGB `BufferedImage` as JPEG with ImageIO, at quality 0.85, stepping down to 0.6 until it fits 2,000,000 bytes (activity images' `maxSize`). ImageIO writes no EXIF, GPS or ICC from a fresh image, so no metadata survives.
6. **Upload.** Upload with `com.atproto.repo.uploadBlob` and get a `BlobRef`.

Encoding is deterministic for the same source bytes, so `publish-paths` can tell when the photo hasn't changed: it computes the encoded bytes' CID (raw codec, sha2-256, using the CID helper in `core/atproto`) and compares it with the held record's `photo.image.ref`.
- **Same CID:** nothing is uploaded, and the held blob ref is reused.
- **Different CID:** the new bytes are uploaded and the path is rewritten.
- **Path already has a photo but the download fails:** the run keeps the held photo and reports the failure, so a city server that's down for a while doesn't wipe photos. The photo is removed only when the paths file's path has no photo URL.

Fetches are cached by URL for the length of a run, so a feature on several paths is fetched once.

### Lexicon

`feed.path` gains:
- `description`: `#officialText` with:
  - `text`: maxGraphemes 3000
  - `attribution`
  - `license`
- `photo`: `#officialPhoto` with:
  - `image`: a blob, `image/jpeg`, maxSize 2000000
  - `alt`
  - `aspectRatio`
  - `attribution`
  - `license`

`feed.defs#pathView` gains:
- `description`: `#officialTextView`, with the same fields as `#officialText`
- `photo`: `#officialPhotoView`, holding `image` (an `#imageView`, linked through `/img`), `attribution` and `license`

**getTrailPhotos.** `trailPhotoView` requires `report`, `cid`, `position`, `segment` and `author`. An official photo has none of these, and relaxing required fields would break clients already shipped. So `getTrailPhotos` output gains a separate optional `official: #officialPhotoView`, set only for a `path` query and only on the first page (no cursor). Clients list it first. This deliberately departs from the proposal's "items gaining `official` and `credit`"; the spec's behaviour (first, credited, counted, never for a segment) still holds.

The trail's photo count, the `photoCount` of the path conditions roll-up, counts it.

### AppView

- **Table.** Migration `V82__path_media.sql` adds nullable columns to `paths`:
  - `description`, `description_attribution`, `description_license`
  - `photo_cid`, `photo_alt`, `photo_width`, `photo_height`, `photo_attribution`, `photo_license`
- **Indexing.** `upsertPath` fills the columns from the record:
  - Blank text, or a blob that isn't JPEG, is dropped.
  - Only the blob ref is stored, never the bytes.
  - Paths are indexed only from the importer's repo already, so no other account's media is ever stored.
- **`/img`.** `BlobRedirects.isPublicActivityMedia` also accepts `isServedPathPhoto(did, cid)`: a `paths` row whose author is `did` and whose `photo_cid` is `cid`.
- **Views and photos.** Every `PathView` builder fills `description` and `photo`. `getTrailPhotos` on a path fills `official`.

### UI

The design comes first: an `impeccable` pass against `DESIGN.md`, recorded below before any UI code. The direction:
The impeccable pass below settles the layout.

### Impeccable design pass

The mode is **Operate**: someone deciding whether to ride a trail, often on a phone over the map. The photo and description help them recognise the trail and know what it's like. They are content, not decoration, and they never push the trail's state out of view.

**Order in the list header.** Conditions card, then stats summary, then photo with its credit, then description, then the line's credit, then Trail details fold, then filters. (The first pass put the photo before the stats line; the critique showed that on a phone's sheet the photo then hid the trail's length and sports, so the numbers lead.) The conditions card stays first because a closure ("Closed by Draper City", or riders saying closed) is the one thing that must show at the phone sheet's low detent; the user chose this. Without a photo or description, the header is exactly as before.

**Photo.**
- **Size.** Full width of the header column, inside its 16 dp / pt inset. Aspect: 16:9, cropped to fill from the centre (the viewer shows the whole photo). That gives 328 dp wide by 185 dp tall in the 360 dp pane. A 4:3 crop was tried first, but at the phone sheet's middle detent it filled the whole visible sheet and hid the trail's stats line.
- **Look.** The theme's medium corner radius (8). No stroke and no shadow (the Hairline Not Shadow rule doesn't apply to a photo, which has its own edge). One tonal step (surface variant / `secondarySystemFill`) is drawn while it loads. A photo that fails to load collapses, leaving its credit line, so the page never shows a dead box.
- **Tapping** opens the trail photo viewer with the official photo first, followed by the riders' photos.
- **Accessibility.** Alt text is the trail's name, from the record. The control's label is "Photo of Oak Vista Trail. Opens the trail's photos." It is a button for VoiceOver and TalkBack.

**Description.**
- **Text.** Body text (`bodyMedium` / `.body`), on-surface colour. Shown whole, each paragraph is its own text, 8 apart; folded, the paragraphs run on consecutive lines, so the fold never spends a line on a gap or ends an ellipsis after a full stop.
- **Folding.** Folded to 4 lines with a trailing ellipsis and no fade (a fade is decoration and reads as a missing scroll). A text button below the text, "More" / "Less", lines up with the text's leading edge, in the brand colour (`labelLarge` / `.subheadline` weight medium), with a 44 pt target.
- **When the control shows.** Only when the folded text actually overflows. Compose measures this with `onTextLayout`'s `hasVisualOverflow`, and iOS compares a hidden full-height layout with the 4-line one.
- **Accessibility.** The control's label is "Show the whole description" / "Show less of the description". It is local UI state (the presenter's `descriptionExpanded`, like `detailsExpanded`, so it survives scrolling a lazy list away and back).

**Credit.**
- **Look.** One muted `bodySmall` / `.footnote` line in secondary colour, the Credit block's style. The licence name links to its deed (`SegmentCreditTexts`' names and deeds: "CC BY 4.0", "ODC-By 1.0"; a public-domain licence shows no link).
- **When the photo and description come from the same source** (both Draper), there is one line directly under the photo: "Photo and text: Draper City GIS Division · CC BY 4.0", so the photo never reads as a rider's. The description then carries no credit of its own.
- **When they come from different sources, or there is only one**, each is credited where it sits: "Photo: … · …" just under the photo, and "Text: … · …" after the description. The trail line's own credit (OpenStreetMap or the agency) stays where it is, under these.
- **Wrapping.** Long attributions (up to 100 graphemes) wrap. The middle dot never starts a line: Compose uses `\u00A0·` and iOS uses a non-breaking space before the dot.

**iOS.** The same order, as rows in `PathPage`'s header section. The photo is `RemoteImage` clipped to an 8 pt rounded rectangle with the row's insets. The description is `Text` with `lineLimit(expanded ? nil : 4)` and an `AppTextButton`. The credit is `.footnote` in `.secondary`, with the licence as a `Link`. Everything follows Dynamic Type.

**Trail photo viewer.** The official photo is first, and its caption shows the credit line where a rider's photo shows the author. The path conditions strip (riders' 5 newest) is unchanged, since the photo already leads the page; its count includes the official photo.

## Risks / Trade-offs

- **The city's photo server is slow or down.** The fetch has a timeout, a held photo is kept on failure, and the run reports the failure.
- **Large source images.** The download is capped at 20 MB. Decoding a 4032×3024 JPEG needs about 50 MB of heap, which is fine for the importer's JVM.
- **ImageIO can't read some JPEGs (CMYK).** Those are reported as "not an image", and the path goes without a photo. Draper's photos are ordinary RGB.
- **The output shape departs from the proposal.** A separate `official` field is safer than changing what `trailPhotoView` requires. It is noted in the trail-reports delta.

## Migration Plan

1. The lexicon change is additive.
2. Migration V82 adds nullable columns.
3. Paths files of version 7 are refused, as earlier format bumps were, so re-run `extract`.
4. The next `publish-paths` rewrites the Draper paths that gain media.
