# Design

## Context

See proposal.md for why. Every image def the app writes already has an `alt` (`feed.activity#image`, which `gear.item#photo` reuses, and the trail report, site report and club thread images), but nothing in the app asks for one:

- **Activity forms.** `DetailsForm` (`:app-common-presenter`) holds the form's photos as `EditMedia.Picked(PickedPhoto)` and `EditMedia.Existing(cid, MediaItem)`. `ActivityRepository.publish` and `ActivityManager.edit` turn them into `NewPhoto`s and `MediaEdit.Keep(cid)`/`Add(NewPhoto)`. `SessionClients.upload` builds `ActivityMedia.Image` with no `alt`, and `Keep` reuses the stored image as it is. Four forms share `DetailsForm`: Edit, Add activity, the save after recording, and a single import. Batch import saves carry no photos.
- **Gear.** `GearRepository` has its own upload, which also leaves `alt` out. `GearPhotoEdit` is Keep, Remove or Replace. The AppView indexes only the photo's CID and MIME type, and `gearView.photo` is a bare URL.
- **Reports and threads.** `ReportDraft`'s `ReportPick` and the club discussions' `ThreadPhoto` accept an `alt`, but they only fill it from a shared ride photo that already has one.
- **Photo strips.** On Compose every strip is `PhotoTilesRow` over `RemovablePhotoTile` (`ActivityFormFields.kt`), whose only control is a corner remove button. The tile's image has no content description. On iOS the strips are `ActivityPhotoTiles` and `RemovablePhotoTile`, and the gear photo is `GearPhotoView`.
- **How photos are labelled today.** `LabelText.photoDescription(alt)` labels a drawn photo by its `alt`, or "Photo". The iOS tiles don't treat a blank `alt` as none, and gear photos aren't labelled at all.
- **AppView.** Activity views already serve `alt`.

The design round chose the interaction:
- An ALT chip on each photo tile opens a description sheet.
- An inline note above the save control reminds, but never blocks.
- Every photo strip in the app gets this, not only activities and gear.

## Goals / Non-Goals

**Goals:**
- One description editor and one reminder, shared by every photo strip and drawn natively on iOS.
- A photo's description reaches its record through every write path: publish, edit, gear save and move, reports and threads.

**Non-Goals:**
- Describing photos on the live recording screen. Its photos are described on the Save step.
- Keeping a description typed for an in-recording photo through a process restart before Save.
- Avatars, banners and route maps.

## Decisions

### D1. Descriptions ride on the photo, not beside it
`alt: String?` goes on the types that already carry a photo to its record:
- `PickedPhoto`, which `EditMedia.Picked`, the report, thread and trail update drafts all hold, so `toNewPhoto()` carries it everywhere.
- `EditMedia.Existing`, through its `MediaItem.Photo.alt`.
- `NewPhoto`.
- `MediaEdit.Keep(cid, alt)`.
- `GearPhotoEdit.Describe(alt)`, which keeps the photo with a new description (`Keep` leaves it as it is).
- `ReportPick`.
- `ThreadPhoto`, which already has the field.

`SessionClients.upload(photo, held)` and the gear upload write `photo.alt` into the image. `ActivityManager.edit` rewrites a kept image's `alt` and nothing else, so the blob and its CID stay the same. The text is trimmed when stored, and a blank one becomes `null`.

*Alternative:* a separate map from index to description sent with the save. Rejected because removing or adding photos would shift the indexes, and every write path would need a second argument.

**No Room migration.** The outbox and upload queue persist the whole record as JSON, so the `alt` travels inside it. Recording photos (`recording_photo`) get no column (see Non-Goals).

### D2. One shared description editor: `PhotoDescriptions`
A sub-state with its own sink (compose-screens "Shared pieces of a screen"):
- **State.** `PhotoDescriptions` lives in `:app-common-api` (`app.edit`) and holds:
  - `editing`: the index of the photo being described, or none;
  - `field`: the app's `TextFieldState`, which the presenter owns so iOS's native sheet edits the same state;
  - `count` and `canSave`: the 300-grapheme limit, counted with the lexicon's grapheme rule (`MAX_ALT_GRAPHEMES`);
  - `remind` and `undescribed`, for D3.
- **Events.** `Open(index)` fills the field from that photo's description. `Done` commits it. `Cancel` drops it. `DismissReminder` is D3's Don't remind me.
- **Holder.** `rememberPhotoDescriptions(count, describedAt, onDescribe)` in `:app-common-presenter`, given how many photos there are, a lookup of each one's description, and a callback that stores one. `DetailsForm` uses it over its `media`. The gear, trail report, site report and club thread presenters use it over their own photo lists.
- **Hosts.** A host only places the state. It adds no event and no `when` branch.

*Alternative:* an editor local to the UI that sends the finished text in one event. Rejected because the iOS sheet would then need its own copy of the counting and limit rules, and the app's text field rule puts presenter-needed text in the presenter.

### D3. The reminder is device-local, counted in Kotlin
- `undescribed` counts the photos about to be published that have no description.
- `remind` is true while the device setting is on and `undescribed > 0`.
- The setting is one `key_value` flag (`PhotoReminderSetting`, `:core-data-base`), as the imports-paused flag is (`UploadQueue`). It starts on. Don't remind me turns it off for this device.
- Activity defaults gets a "Remind me to describe photos" toggle row, under a note that it applies to this device, to turn it back on.

*Alternative:* a synced `self`-space setting. Rejected because a reminder is about how this device's athlete works, and syncing it would need a lexicon field and a record write for a hint.

### D4. What each platform draws
- **Tile.** `RemovablePhotoTile`, Compose and iOS, gains an optional `described: Boolean?` and `onDescribe`. When set, a pill chip in the lower-leading corner reads "+ ALT" or "ALT ✓". Tapping the chip or the photo sends `Open(index)`. The chip has a 44pt/48dp touch area and the label "Add description to photo 2" / "Edit description of photo 2". The chip's own fill is ink on a white scrim, the same scrim as the remove button, so it reads on any photo. It never uses violet (DESIGN.md: violet is for actions in the chrome, not overlays).
- **Description sheet.** Compose uses an `AppSheet` with a header (Cancel, the title "Describe photo", Done), the photo at up to 240dp tall, a multiline `AppTextField` labelled "Description" with the hint "What's in the photo, for people who can't see it", and the live count as supporting text, red over 300 with Done held back. iOS uses a SwiftUI `.sheet` holding a `NavigationStack` with the same header, the photo, and an `AppTextField(layout: .multiline)`. Both focus the field when the sheet opens.
- **Reminder note.** An ink note card (the sign-in-again notice's style, not error red) sits directly above the save bar in forms that have one: the activity forms, gear, Edit. In sheets that save from their header (reports, the thread composer) it sits under the photo strip. It reads "1 photo has no description" or "2 photos have no description", with text buttons Describe (`Open` on the first undescribed photo) and Don't remind me.
- **Gallery badge.** `MediaGalleryUi` and iOS `MediaGalleryView` show an "ALT" pill in the photo's lower-leading corner when it has a description. Tapping it shows the description in a scrim panel over the bottom of the photo, up to half its height and scrolling past that. Tapping again, or paging, hides it. Whether it is open is the gallery state's `altShown` (`MediaGalleryEvent.ToggleAlt`), so the native gallery follows the same rule.

### D5. Labels are chosen once, in Kotlin
`LabelText.photoDescription` is replaced by `PhotoLabels.of(alt, position, count, subject)` in `:app-common-api`:
- a description that isn't blank is the label as written;
- else "Photo 2 of 4 of Morning ride", "Photo of Trail bike" for gear, or "Photo 2 of 3" when there's no title.

Every place that draws a photo asks it:
- the card and page mosaics (`MediaMosaicUi`, iOS `MediaMosaicView` and `MediaPhotoTile`);
- the gallery (`MediaGalleryTexts.description`);
- gear rows and pages (now labelled, no longer hidden);
- report and thread photos;
- the form tiles.

The mosaic's "+N" stays in the accessibility value.

### D6. Gear serves its description
- **Lexicon.** `gear.defs#gearView` gains `photoAlt` (string, `maxGraphemes` 300), through the lexicon-change skill.
- **AppView.** `V134__gear_photo_alt.sql` adds `gear_items.photo_alt`. The indexer stores the photo's `alt`, capped as activities cap theirs (`MAX_ALT_LENGTH`), and `GearViews` serves it.
- **Client.** It reads `photoAlt` where it reads `photo`. The owner's own list reads the record's photo `alt` directly.

### D7. Reports and threads
- The trail report and site report sheets (`ReportFieldsHolder`, `ReportDraft`) describe each pick through the holder. A shared ride photo's existing description pre-fills it.
- The club thread composer (`ClubDiscussions`) and stewards' trail update sheet (`TrailStatusDraft`) carry each photo's description the same way. Thread replies are comments, which take no photos.
- Their records already accept `alt`, so no lexicon or AppView change is needed for them.

## Risks / Trade-offs

- **[Grapheme counting differs between platforms]** → The count and limit come from Kotlin (`count`, `canSave`) on every platform. Neither UI counts.
- **[A description typed for an in-recording photo is lost if the app is killed before Save]** → It's typed on the Save form, minutes from publishing. Accepted, since no Room migration is needed.
- **[Rewriting `alt` on a kept image could change its CID]** → Only the record's image object changes. The blob ref is copied, as the gear move already does (`GearSaves.upload`).
- **[Screenshot churn]** → Every form with photos, the gallery and gear rows change, so the Compose references and iOS snapshots are re-recorded and checked by eye in the task that changes them.

## Migration Plan

`V134` adds a nullable column, so existing gear rows serve no `photoAlt` until reindexed. A photo whose description was already in its record shows it after the athlete next edits it, or after a repo reindex. Rollback: the column is unused by older code.
