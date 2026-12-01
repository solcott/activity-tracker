# Design

## Context

- **Path media** (`segments/path-media`, archived `path-description-photo`):
  - `PathEntry.description: OfficialText?` and `photo: PhotoSource?` (a URL plus credit) live in the paths file.
  - `publish-paths` (`PathMedia`) fetches, re-encodes and uploads the photo, reusing a held blob when the encoded CID matches.
  - The AppView keeps the text and `photo_cid` on `paths` (V82) and serves the photo through `/img` (`isServedPathPhoto`).
- **Sections:**
  - `PathEntry.sections` is a `List<PathSection>`, the lexicon type (name and segment record keys).
  - The AppView writes them to `path_section_segments` (V73) in `PathSectionIndex`, keyed by path, `section_order` and segment.
  - `getPath` returns `sectionView {name, segments}`.
- **Name folds** (`fold-named-trail-paths`): `PathFolds.sectionJoins` puts an absorbed agency path's candidates into the first section whose name agrees with its own.
  - `folded` passes an absorbed path's media to the keeping path only when their names agree (`sameTrail`), so Limelight's text no longer lands on Rush.
  - Nothing carries that media anywhere else yet.

## Goals / Non-Goals

**Goals**
- Media of an agency trail folded into a section shows on that section, credited to its source, on both shells.
- Reuse path media's cleaning, hosting, refresh and credit rules unchanged.
- Leave sections without media, and every path's own media, as they are.

**Non-Goals**
- Media on segments.
- Media for sections built purely from OSM names with no agency path folded in.
- More than one photo per section.
- A section page of its own.

## Decisions

### Which media a section gets

In `sectionJoins`, every absorbed path that joins a section offers its `description` and `photo`. The section takes the first description and the first photo from those paths, in absorbed-id order. This is the same rule `withMediaFrom` uses for a path, so the result is stable regardless of input order.

An absorbed path whose name agrees with the keeping path's own name passes its media to the path (as now), never to a section.

A geometric (90%) fold whose name agrees with neither the path nor any section passes its media nowhere. Text written about another trail shouldn't land on this one.

### Paths file shape

`PathSection` is the lexicon type. Its description (`OfficialText`) means the same in the file as in a record, so it rides on the section itself. Its photo is a blob in a record but a URL in the file, so the photo's source is kept beside it:

```
PathEntry.sectionPhotos: Map<String, PhotoSource>?   // by section name; null for none
```

Section names are unique within a path, because sections are grouped by name. `PATHS_VERSION` moves to 9, and an older file is refused as now.

### Record and publish

`feed.path#section` gains `description` (`#officialText`) and `photo` (`#officialPhoto`, alt = the section's name).

`PathMedia.photoFor` generalises from a path to any media owner. Each held section photo is matched by section name to its planned photo, so its blob is reused by CID exactly as a path photo is, and fetches stay cached by URL for the run.

`staleFor` also compares each section's description text and photo CID. A failed fetch keeps the held section photo and reports `"<path> › <section>: <reason>"`.

Size: a path may now hold several 2 MB blobs. Blobs live outside the record, so the record itself grows only by refs and text. The rough bound is 3,000 graphemes times the number of sections with media. For Draper that is a few sections per path, well inside the record limit.

### AppView

A new table:

```
path_section_media(path_uri, section_order, description_text, description_attribution, description_license,
                   photo_cid, photo_alt, photo_aspect_w, photo_aspect_h, photo_attribution, photo_license,
                   PRIMARY KEY (path_uri, section_order))
```

`PathSectionIndex` writes it beside `path_section_segments`, in the same transaction, and replaces it whole on every path write.

It's a separate table because `path_section_segments` holds one row per segment, not per section. Adding columns there would repeat the text for every segment.

`getPath`'s `sectionView` gains `description` and `photo` (`officialTextView`, `officialPhotoView`). These are served only for the importer's records, as path media is.

`isServedPathPhoto` also accepts a CID found in `path_section_media` for that author.

### UI

These are the decisions as built after the `impeccable:impeccable` pass (tasks 5.1 and 8.1). They extend the path page's media design (archived `path-description-photo`).

- **Where:** an expanded section shows its media as the first thing under its section row, above its rows:
  - Compose: a list item of its own, `${key}:media`.
  - iOS: the first view in the `DisclosureGroup`'s content.

  The inset is the rows' indent: `SECTION_INDENT` plus the list's 16dp in Compose, and the disclosure content's own on iOS. A collapsed section shows nothing extra.
- **What, and why it is small:** a 72-point square photo, cropped from the centre with the theme's small corner (8 on iOS), beside the description folded to **3** lines, with More/Less and the credit lines under the text in the same column.
  - The first build used the trail's own full-width 16:9 photo here. The design pass dropped it: on a phone's sheet one section's photo filled all of the visible list and pushed the section's own rows off it, and with sections open by default, a trail with several sections with media read as a feed of photos.
  - A section ranks below its trail, so the trail's photo stays the page's one large picture. The square is about the height of the three folded lines, so the row stays as tall as its text.
  - Its pieces: Compose `OfficialThumbnail` with `OfficialTextBlock` (which the trail's `OfficialDescription` also wraps); iOS `OfficialThumbnail` with `OfficialDescription(lines: 3)`.
  - Without a description, the square stands beside its credit. Without a photo, the text takes the row's whole width.
  - A photo that fails to load is left out, so the text takes the whole row and the credit still says whose it was.
- **Credit:** `PathMediaTexts.photoCredit(photo, text)` and `descriptionCredit(text, photo)`, the trail page's rule, below the text. When both come from the same source, one line reads "Photo and text: Draper City GIS Division · CC BY 4.0", with the licence name linking to its deed.
- **Photo label:** "Photo of Limelight. Opens the trail's photos." It uses `path_photo_label` with the photo's alt, the section's name, so no new string. The square is the button, at 72 points, above the 44-point minimum.
- **Tap:** opens `TrailPhotosScreen(path, start = 0, section = name)`.
  - The viewer reads the path's view and leads with the section's official photo, then the trail's official photo, then riders' photos.
  - Links leave `section` out, since it only says how the viewer was reached.
- **State:**
  - `PathListItem.Section` gains `officialText` and `photo`. The field isn't called `description`, because Swift export drops members with that name.
  - The section also gains the derived `hasMedia`, `paragraphs`, `photoCredit`, `descriptionCredit` and `photoLabel`.
  - `PathState.sectionTextsExpanded` holds which sections show their text whole. `isTextExpanded`, `toggleTextEvent` and `openPhotoEvent` serve both UIs.
  - The events are `ToggleSectionDescription(name)` and `OpenSectionPhoto(name)`.
- **One-row section:** `itemsOf` (presenter) and `PathFilter.narrowedSection` keep a section with media even when it lists one row.

## Risks / Trade-offs

- **Single-row sections now always fold.** A one-row section with media now shows as a section row instead of a plain row. That adds one tap for those sections, in exchange for keeping its text visible. It applies only where media exists.
- **Record churn:** a Draper photo replaced for one section rewrites the whole path record. That is acceptable, since it already happens for path photos.
- **Section names change:** if OSM renames a section, its media key moves with it. The held blob is matched by name, so a renamed section uploads its photo once more. This is rare and harmless.
